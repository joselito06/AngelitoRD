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
import com.jbncode.angelitord.ui.theme.ColorTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate

private val Context.adsDataStore: DataStore<Preferences> by preferencesDataStore(name = "ads")

/** Lo que se guarda de los anuncios en el teléfono (DataStore "ads"). */
data class AdState(
    val noAds: AdRules.NoAdsLadder = AdRules.NoAdsLadder(),
    /** Videos vistos de cada tema especial (2 = desbloqueado para siempre). */
    val themeVideos: Map<ColorTheme, Int> = emptyMap(),
    val interstitials: AdRules.InterstitialCaps = AdRules.InterstitialCaps(),
    val sessionCount: Int = 0,
) {
    fun isUnlocked(theme: ColorTheme): Boolean =
        !theme.special || (themeVideos[theme] ?: 0) >= AdRules.THEME_VIDEOS_REQUIRED
}

/**
 * Premios de los videos, temas desbloqueados y límites del intersticial, guardados solo en
 * este teléfono con DataStore: cero lecturas de Firebase. [R-41]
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

    private val NO_ADS_DAY = stringPreferencesKey("no_ads_day")
    private val NO_ADS_VIDEOS = intPreferencesKey("no_ads_videos_today")
    private val NO_ADS_START = longPreferencesKey("no_ads_ladder_start")
    private val AD_FREE_UNTIL = longPreferencesKey("ad_free_until")
    private val INTERSTITIAL_DAY = stringPreferencesKey("interstitial_day")
    private val INTERSTITIAL_COUNT = intPreferencesKey("interstitial_count_today")
    private val INTERSTITIAL_LAST = longPreferencesKey("interstitial_last_shown")
    private val SESSION_COUNT = intPreferencesKey("session_count")
    private fun themeKey(theme: ColorTheme) = intPreferencesKey("theme_videos_${theme.name}")

    /** Idempotente. Se llama en `MainActivity.onCreate`. */
    @Synchronized
    fun init(context: Context) {
        if (store != null) return
        val dataStore = context.applicationContext.adsDataStore
        store = dataStore
        scope.launch { dataStore.data.collect { _state.value = it.toAdState() } }
    }

    /** Fecha del teléfono: la escalera de "Quitar anuncios" y el tope diario cambian a medianoche. */
    fun today(): String = LocalDate.now().toString()

    fun rewardNoAdsVideo() = update { prefs ->
        val next = prefs.toAdState().noAds.reward(System.currentTimeMillis(), today())
        prefs[NO_ADS_DAY] = next.day
        prefs[NO_ADS_VIDEOS] = next.videosToday
        prefs[NO_ADS_START] = next.ladderStart
        prefs[AD_FREE_UNTIL] = next.adFreeUntil
    }

    fun rewardThemeVideo(theme: ColorTheme) = update { prefs ->
        val seen = prefs[themeKey(theme)] ?: 0
        prefs[themeKey(theme)] = minOf(seen + 1, AdRules.THEME_VIDEOS_REQUIRED)
    }

    fun recordInterstitialShown() = update { prefs ->
        val next = prefs.toAdState().interstitials.recordShown(System.currentTimeMillis(), today())
        prefs[INTERSTITIAL_DAY] = next.day
        prefs[INTERSTITIAL_COUNT] = next.shownToday
        prefs[INTERSTITIAL_LAST] = next.lastShownAt
    }

    fun recordSessionStart() = update { prefs ->
        prefs[SESSION_COUNT] = (prefs[SESSION_COUNT] ?: 0) + 1
    }

    private fun update(block: (MutablePreferences) -> Unit) {
        val dataStore = store ?: return
        scope.launch { dataStore.edit { block(it) } }
    }

    private fun Preferences.toAdState() = AdState(
        noAds = AdRules.NoAdsLadder(
            day = this[NO_ADS_DAY] ?: "",
            videosToday = this[NO_ADS_VIDEOS] ?: 0,
            ladderStart = this[NO_ADS_START] ?: 0L,
            adFreeUntil = this[AD_FREE_UNTIL] ?: 0L
        ),
        themeVideos = ColorTheme.entries.filter { it.special }
            .associateWith { this[themeKey(it)] ?: 0 },
        interstitials = AdRules.InterstitialCaps(
            day = this[INTERSTITIAL_DAY] ?: "",
            shownToday = this[INTERSTITIAL_COUNT] ?: 0,
            lastShownAt = this[INTERSTITIAL_LAST] ?: 0L
        ),
        sessionCount = this[SESSION_COUNT] ?: 0
    )
}
