package com.jbncode.angelitord.utils

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.jbncode.angelitord.ui.theme.ColorTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

private val Context.adsDataStore: DataStore<Preferences> by preferencesDataStore(name = "ads")

/** Lo que se guarda de los anuncios en el teléfono (DataStore "ads"). */
data class AdState(
    /** Avance de hoy en los bloques de "Quitar anuncios" [R-46]. */
    val progress: AdRules.RewardProgress = AdRules.RewardProgress(),
    val adFree: AdRules.AdFreeTime = AdRules.AdFreeTime(),
    /** La hora más alta vista: si el reloj queda por detrás, se atrasó [R-46]. */
    val lastSeenWall: Long = 0L,
    /** Videos vistos de cada tema especial (2 = desbloqueado para siempre). */
    val themeVideos: Map<ColorTheme, Int> = emptyMap(),
    val interstitials: AdRules.InterstitialCaps = AdRules.InterstitialCaps(),
    val sessionCount: Int = 0,
    /** Último aviso "¿Quitar anuncios?" al cerrar un intersticial. */
    val lastOffer: AdRules.ClockReading = AdRules.ClockReading(),
    /** Día del último aviso junto al banner. */
    val bannerOfferDay: String = "",
    /** [AdRules.AdFreeTime.until] del que ya se mandó ad_free_expired. */
    val expiredLoggedFor: Long = 0L,
    /** Videos de "grupo extra" vistos que todavía no se usaron para crear un grupo [R-47]. */
    val extraGroupCredits: Int = 0,
) {
    fun isUnlocked(theme: ColorTheme): Boolean =
        !theme.special || (themeVideos[theme] ?: 0) >= AdRules.THEME_VIDEOS_REQUIRED
}

/**
 * Premios de los videos, temas desbloqueados y límites del intersticial, guardados solo en
 * este teléfono con DataStore: cero lecturas de Firebase. [R-41, R-46]
 *
 * No se borra al cerrar sesión ([PreferencesManager.clearAll] no lo toca): lo ganado es del
 * teléfono, igual que el tema.
 */
object AdStore {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var store: DataStore<Preferences>? = null

    private val _state = MutableStateFlow<AdState?>(null)
    /** `null` hasta leer el archivo la primera vez (unos milisegundos al abrir la app). */
    val state: StateFlow<AdState?> = _state.asStateFlow()

    private val REWARD_DAY = stringPreferencesKey("reward_day")
    private val REWARD_BLOCKS = intPreferencesKey("reward_blocks_done")
    private val REWARD_VIDEOS = intPreferencesKey("reward_videos_in_block")
    // Misma clave que en R-41: lo ganado con la escalera anterior se respeta (sin ancla = reloj)
    private val AD_FREE_UNTIL = longPreferencesKey("ad_free_until")
    private val AD_FREE_ANCHOR = ClockKeys("ad_free_anchor")
    private val LAST_SEEN_WALL = longPreferencesKey("last_seen_wall_clock")
    private val INTERSTITIAL_DAY = stringPreferencesKey("interstitial_day")
    private val INTERSTITIAL_COUNT = intPreferencesKey("interstitial_count_today")
    // "interstitial_last_shown" es la hora de reloj de R-41: se sigue leyendo
    private val INTERSTITIAL_LAST = ClockKeys("interstitial_last", wallName = "interstitial_last_shown")
    private val SESSION_COUNT = intPreferencesKey("session_count")
    private val OFFER_LAST = ClockKeys("offer_last")
    private val BANNER_OFFER_DAY = stringPreferencesKey("banner_offer_day")
    private val EXPIRED_LOGGED = longPreferencesKey("ad_free_expired_logged")
    private val EXTRA_GROUP_CREDITS = intPreferencesKey("extra_group_credits")
    private fun themeKey(theme: ColorTheme) = intPreferencesKey("theme_videos_${theme.name}")

    /** Escalera de R-41 (ya no se usa): se borra la primera vez. */
    private val OLD_KEYS = listOf(
        stringPreferencesKey("no_ads_day"),
        intPreferencesKey("no_ads_videos_today"),
        longPreferencesKey("no_ads_ladder_start")
    )

    /** Las tres partes de un [AdRules.ClockReading] guardado. */
    private class ClockKeys(prefix: String, wallName: String = "${prefix}_wall") {
        val wall = longPreferencesKey(wallName)
        val elapsed = longPreferencesKey("${prefix}_elapsed")
        val boot = intPreferencesKey("${prefix}_boot")
    }

    private fun Preferences.clock(keys: ClockKeys) = AdRules.ClockReading(
        wall = this[keys.wall] ?: 0L,
        elapsed = this[keys.elapsed] ?: 0L,
        boot = this[keys.boot] ?: -1
    )

    private fun MutablePreferences.setClock(keys: ClockKeys, value: AdRules.ClockReading) {
        this[keys.wall] = value.wall
        this[keys.elapsed] = value.elapsed
        this[keys.boot] = value.boot
    }

    /** Idempotente. Se llama en `MainActivity.onCreate`. */
    @Synchronized
    fun init(context: Context) {
        if (store != null) return
        AdClock.init(context)
        AdAnalytics.init(context)
        val dataStore = context.applicationContext.adsDataStore
        store = dataStore
        scope.launch { dataStore.data.collect { _state.value = it.toAdState() } }
        update { prefs -> OLD_KEYS.forEach { prefs.remove(it) } }
        checkClock()
    }

    /** Bloques de Remote Config (o los de por defecto si vienen raros). [R-46] */
    fun blockConfig(): AdRules.BlockConfig = runCatching {
        val rc = FirebaseRemoteConfig.getInstance()
        AdRules.BlockConfig.parse(
            rc.getLong(AdRules.BlockConfig.KEY_VIDEOS_PER_BLOCK),
            rc.getString(AdRules.BlockConfig.KEY_BLOCK_MINUTES)
        )
    }.getOrDefault(AdRules.BlockConfig.DEFAULT)

    /** Fecha del teléfono: el avance de los bloques y el tope diario cambian a medianoche. */
    fun today(): String = AdClock.today()

    /**
     * Revisa si el reloj se atrasó (el tiempo sin anuncios termina) y guarda la última hora
     * vista. Al abrir la app, al volver a ella y antes de cada premio. [R-46]
     */
    fun checkClock() = update { prefs -> prefs.applyClockCheck(AdClock.now()) }

    private fun MutablePreferences.applyClockCheck(clock: AdRules.ClockReading) {
        val current = toAdState()
        val check = AdRules.checkClock(
            current.lastSeenWall, current.adFree, current.interstitials, current.lastOffer, clock
        )
        this[LAST_SEEN_WALL] = check.lastSeenWall
        if (check.adFree != current.adFree) setAdFree(check.adFree)
        if (check.interstitials != current.interstitials) setClock(INTERSTITIAL_LAST, check.interstitials.lastShown)
        if (check.lastOffer != current.lastOffer) setClock(OFFER_LAST, check.lastOffer)
    }

    private fun MutablePreferences.setAdFree(value: AdRules.AdFreeTime) {
        this[AD_FREE_UNTIL] = value.until
        setClock(AD_FREE_ANCHOR, value.anchor)
    }

    /**
     * Un video de "Quitar anuncios" terminado (onUserEarnedReward). Solo el último de cada
     * bloque suma tiempo. [R-46]
     */
    fun rewardNoAdsVideo() {
        val dataStore = store ?: return
        val config = blockConfig()
        scope.launch {
            var result: AdRules.RewardResult? = null
            dataStore.edit { prefs ->
                val clock = AdClock.now()
                prefs.applyClockCheck(clock)
                val current = prefs.toAdState()
                val reward = AdRules.rewardVideo(
                    current.progress, current.adFree, config, clock, AdClock.today(clock)
                )
                prefs[REWARD_DAY] = reward.progress.day
                prefs[REWARD_BLOCKS] = reward.progress.blocksDone
                prefs[REWARD_VIDEOS] = reward.progress.videosInBlock
                if (reward.blockCompleted) prefs.setAdFree(reward.adFree)
                result = reward
            }
            val reward = result ?: return@launch
            if (!reward.counted) return@launch
            AdAnalytics.log(
                AdAnalytics.REWARDED_VIDEO_COMPLETED,
                "block" to reward.block,
                "video" to reward.video
            )
            if (reward.blockCompleted) {
                AdAnalytics.log(AdAnalytics.REWARDED_BLOCK_COMPLETED, "block" to reward.block)
            }
        }
    }

    fun rewardThemeVideo(theme: ColorTheme) = update { prefs ->
        val seen = prefs[themeKey(theme)] ?: 0
        prefs[themeKey(theme)] = minOf(seen + 1, AdRules.THEME_VIDEOS_REQUIRED)
    }

    fun recordInterstitialShown() = update { prefs ->
        val clock = AdClock.now()
        val next = prefs.toAdState().interstitials.recordShown(clock, AdClock.today(clock))
        prefs[INTERSTITIAL_DAY] = next.day
        prefs[INTERSTITIAL_COUNT] = next.shownToday
        prefs.setClock(INTERSTITIAL_LAST, next.lastShown)
    }

    fun recordSessionStart() = update { prefs ->
        prefs[SESSION_COUNT] = (prefs[SESSION_COUNT] ?: 0) + 1
    }

    /** Se mostró el aviso al cerrar un intersticial (cuenta para "una vez cada 2 horas"). */
    fun recordOfferAfterInterstitial() = update { prefs -> prefs.setClock(OFFER_LAST, AdClock.now()) }

    /** Se mostró el aviso junto al banner (una vez al día). */
    fun recordBannerOffer(today: String) = update { prefs ->
        prefs[BANNER_OFFER_DAY] = maxOf(prefs[BANNER_OFFER_DAY] ?: "", today)
    }

    fun markExpiredLogged(until: Long) = update { prefs -> prefs[EXPIRED_LOGGED] = until }

    /**
     * Terminó el video de "grupo extra" (onUserEarnedReward) [R-47]. Queda guardado hasta que
     * cree un grupo: si sale del formulario sin crearlo, no tiene que verlo otra vez. 1 video = 1
     * grupo (como mucho 1 guardado: con uno guardado no se pide otro).
     */
    fun addExtraGroupCredit() = update { prefs ->
        prefs[EXTRA_GROUP_CREDITS] = ((prefs[EXTRA_GROUP_CREDITS] ?: 0) + 1).coerceAtMost(1)
    }

    /** Se creó el grupo extra: el video ganado ya se usó. [R-47] */
    fun consumeExtraGroupCredit() = update { prefs ->
        prefs[EXTRA_GROUP_CREDITS] = ((prefs[EXTRA_GROUP_CREDITS] ?: 0) - 1).coerceAtLeast(0)
    }

    private fun update(block: (MutablePreferences) -> Unit) {
        val dataStore = store ?: return
        scope.launch { dataStore.edit { block(it) } }
    }

    private fun Preferences.toAdState() = AdState(
        progress = AdRules.RewardProgress(
            day = this[REWARD_DAY] ?: "",
            blocksDone = this[REWARD_BLOCKS] ?: 0,
            videosInBlock = this[REWARD_VIDEOS] ?: 0
        ),
        adFree = AdRules.AdFreeTime(
            until = this[AD_FREE_UNTIL] ?: 0L,
            anchor = clock(AD_FREE_ANCHOR)
        ),
        lastSeenWall = this[LAST_SEEN_WALL] ?: 0L,
        themeVideos = ColorTheme.entries.filter { it.special }
            .associateWith { this[themeKey(it)] ?: 0 },
        interstitials = AdRules.InterstitialCaps(
            day = this[INTERSTITIAL_DAY] ?: "",
            shownToday = this[INTERSTITIAL_COUNT] ?: 0,
            lastShown = clock(INTERSTITIAL_LAST)
        ),
        sessionCount = this[SESSION_COUNT] ?: 0,
        lastOffer = clock(OFFER_LAST),
        bannerOfferDay = this[BANNER_OFFER_DAY] ?: "",
        expiredLoggedFor = this[EXPIRED_LOGGED] ?: 0L,
        extraGroupCredits = this[EXTRA_GROUP_CREDITS] ?: 0
    )
}
