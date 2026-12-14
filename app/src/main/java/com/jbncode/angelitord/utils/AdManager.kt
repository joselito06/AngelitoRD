package com.jbncode.angelitord.utils

import android.app.Activity
import android.content.Context
import android.os.SystemClock
import android.util.Log
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdLoader
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.RequestConfiguration
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdOptions
import com.google.android.ump.ConsentDebugSettings
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import com.jbncode.angelitord.BuildConfig
import com.jbncode.angelitord.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Anuncios de Angelito KLK [R-40, R-41]: consentimiento (UMP), inicio de AdMob fuera del hilo
 * principal, banner, intersticial y anuncio nativo. Los videos con premio están en `RewardedAds`.
 *
 * Orden al abrir la app: [gatherConsent] → si `canRequestAds()` → `MobileAds.initialize` en
 * Dispatchers.IO → [adsReady] pasa a `true`. Banner, intersticial y nativo además esperan a que
 * no haya "Quitar anuncios" activo: [adsAllowed]. Nada de anuncios de apertura (App Open).
 */
@OptIn(ExperimentalCoroutinesApi::class)
object AdManager {
    private const val TAG = "AdManager"

    /**
     * Teléfonos de prueba: nunca reciben anuncios reales, ni siquiera con la app de release.
     * El ID sale en Logcat la primera vez que se pide un anuncio en el teléfono, en la línea
     * `Use RequestConfiguration.Builder().setTestDeviceIds(Arrays.asList("…"))`. Los
     * emuladores ya cuentan como de prueba. [R-40]
     */
    val TEST_DEVICE_IDS: List<String> = listOf(
        // "33BE2250B43518CCDA7DE426D04EE231", // ← pega aquí el ID de cada teléfono tuyo
    )

    /** Anuncios de pantalla completa y nativos caducan a la hora de cargados (regla de AdMob). */
    internal const val AD_EXPIRATION_MS = 60 * 60 * 1000L

    /** Tras 30 min en segundo plano empieza otra sesión (misma definición que Analytics). */
    private const val SESSION_TIMEOUT_MS = 30 * 60 * 1000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val initStarted = AtomicBoolean(false)
    private val initDone = AtomicBoolean(false)

    private val _adsReady = MutableStateFlow(false)
    /** AdMob ya se inició con consentimiento: se pueden pedir anuncios (también los videos). */
    val adsReady: StateFlow<Boolean> = _adsReady.asStateFlow()

    private val _privacyOptionsRequired = MutableStateFlow(false)
    /** Mostrar "Opciones de privacidad de anuncios" en Configuración (Europa y Reino Unido). */
    val privacyOptionsRequired: StateFlow<Boolean> = _privacyOptionsRequired.asStateFlow()

    /**
     * "Quitar anuncios" activo ahora. `null` mientras no se lee DataStore. Pasa a `false` solo
     * cuando llega la hora, sin que nadie tenga que revisar. [R-41]
     */
    private val adFree: StateFlow<Boolean?> = AdStore.state
        .map { it?.noAds?.adFreeUntil }
        .distinctUntilChanged()
        .flatMapLatest { until ->
            if (until == null) flowOf<Boolean?>(null) else flow<Boolean?> {
                val remaining = until - System.currentTimeMillis()
                if (remaining > 0) {
                    emit(true)
                    delay(remaining)
                }
                emit(false)
            }
        }
        .stateIn(scope, SharingStarted.Eagerly, null)

    /** Hasta cuándo no hay anuncios (0 si no ganó tiempo o ya pasó). */
    val adFreeUntil: StateFlow<Long> = combine(adFree, AdStore.state) { active, state ->
        if (active == true) state?.noAds?.adFreeUntil ?: 0L else 0L
    }.stateIn(scope, SharingStarted.Eagerly, 0L)

    /** Se pueden mostrar banner, intersticial y nativo: hay consentimiento y no hay tiempo sin anuncios. */
    val adsAllowed: StateFlow<Boolean> = combine(adsReady, adFree) { ready, free -> ready && free == false }
        .stateIn(scope, SharingStarted.Eagerly, false)

    // ───────────────────────────── Consentimiento ─────────────────────────────

    /** Cuándo se instaló la app (para no mostrar intersticiales en la primera sesión). */
    private var installedAt = 0L

    /**
     * Pide (si hace falta) el consentimiento al abrir la app y, cuando se pueda, inicia AdMob.
     * Llamar desde `MainActivity.onCreate`. Si ya había consentimiento de una vez anterior,
     * AdMob arranca enseguida, sin esperar la respuesta de la red.
     */
    fun gatherConsent(activity: Activity) {
        AdStore.init(activity)
        if (installedAt == 0L) {
            installedAt = runCatching {
                activity.packageManager.getPackageInfo(activity.packageName, 0).firstInstallTime
            }.getOrDefault(0L)
        }
        val consentInfo = UserMessagingPlatform.getConsentInformation(activity)
        val params = ConsentRequestParameters.Builder().apply {
            if (BuildConfig.DEBUG && TEST_DEVICE_IDS.isNotEmpty()) {
                setConsentDebugSettings(
                    ConsentDebugSettings.Builder(activity)
                        .apply { TEST_DEVICE_IDS.forEach(::addTestDeviceHashedId) }
                        .build()
                )
            }
        }.build()

        consentInfo.requestConsentInfoUpdate(
            activity,
            params,
            {
                if (activity.isFinishing || activity.isDestroyed) {
                    onConsentUpdated(activity.applicationContext, consentInfo)
                    return@requestConsentInfoUpdate
                }
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { formError ->
                    formError?.let { Log.w(TAG, "Formulario de consentimiento: ${it.message}") }
                    onConsentUpdated(activity.applicationContext, consentInfo)
                }
            },
            { requestError ->
                Log.w(TAG, "No se pudo revisar el consentimiento: ${requestError.message}")
                onConsentUpdated(activity.applicationContext, consentInfo)
            }
        )

        // Consentimiento de una sesión anterior: no hace falta esperar a la red
        onConsentUpdated(activity.applicationContext, consentInfo)
    }

    /** Configuración > Privacidad > Opciones de privacidad de anuncios. */
    fun showPrivacyOptions(activity: Activity) {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { formError ->
            formError?.let { Log.w(TAG, "Opciones de privacidad: ${it.message}") }
            onConsentUpdated(
                activity.applicationContext,
                UserMessagingPlatform.getConsentInformation(activity)
            )
        }
    }

    private fun onConsentUpdated(context: Context, consentInfo: ConsentInformation) {
        _privacyOptionsRequired.value = consentInfo.privacyOptionsRequirementStatus ==
            ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
        if (!consentInfo.canRequestAds()) {
            // Retiró el consentimiento: no se piden más anuncios en esta sesión
            _adsReady.value = false
            interstitialAd = null
            return
        }
        if (initStarted.compareAndSet(false, true)) {
            // Fuera del hilo principal: así no se pierden cuadros al abrir la app [R-40]
            scope.launch {
                MobileAds.setRequestConfiguration(
                    RequestConfiguration.Builder()
                        .setMaxAdContentRating(RequestConfiguration.MAX_AD_CONTENT_RATING_G)
                        .setTestDeviceIds(TEST_DEVICE_IDS)
                        .build()
                )
                MobileAds.initialize(context) {}
                initDone.set(true)
                _adsReady.value = true
            }
        } else if (initDone.get()) {
            // Ya iniciado (o volvió a dar el consentimiento después de retirarlo). Nunca antes
            // de setRequestConfiguration: el límite G y los teléfonos de prueba van primero.
            _adsReady.value = true
        }
    }

    // ───────────────────────────── Sesión ─────────────────────────────

    private var sessionActive = false
    private var backgroundSince = 0L

    /** `MainActivity.onStop`. */
    fun onAppBackground() {
        backgroundSince = SystemClock.elapsedRealtime()
    }

    /** `MainActivity.onStart`: al abrir la app o tras 30 min fuera empieza una sesión nueva. */
    fun onAppForeground() {
        val expired = backgroundSince != 0L &&
            SystemClock.elapsedRealtime() - backgroundSince >= SESSION_TIMEOUT_MS
        if (!sessionActive || expired) {
            sessionActive = true
            AdStore.recordSessionStart()
        }
        backgroundSince = 0L
    }

    // ───────────────────────────── Intersticial ─────────────────────────────

    private var interstitialAd: InterstitialAd? = null
    private var loadedAt = 0L
    private var isLoading = false

    /**
     * Límite global [R-41]: máximo 1 cada 3 minutos y 4 por día, nunca en la primera sesión
     * después de instalar, nunca con "Quitar anuncios" activo ni sin consentimiento.
     */
    private fun interstitialAllowedNow(): Boolean {
        if (!adsAllowed.value) return false
        val state = AdStore.state.value ?: return false
        val now = System.currentTimeMillis()
        if (AdRules.isFirstSession(state.sessionCount, installedAt, now)) return false
        return state.interstitials.canShow(now, AdStore.today())
    }

    /**
     * Carga el intersticial si todavía no hay uno listo (o el que hay ya caducó) y hoy todavía
     * puede salir alguno. Se llama al abrir el detalle o el formulario de crear grupo y justo
     * después de mostrar uno.
     */
    fun loadInterstitial(context: Context) {
        // Sin consentimiento, con tiempo sin anuncios, primera sesión o tope del día: no se pide
        if (!adsAllowed.value || isLoading) return
        val state = AdStore.state.value ?: return
        if (AdRules.isFirstSession(state.sessionCount, installedAt, System.currentTimeMillis())) return
        val caps = state.interstitials
        if (caps.day == AdStore.today() && caps.shownToday >= AdRules.INTERSTITIAL_MAX_PER_DAY) return
        if (interstitialAd != null && SystemClock.elapsedRealtime() - loadedAt < AD_EXPIRATION_MS) return
        interstitialAd = null
        isLoading = true
        val appContext = context.applicationContext

        InterstitialAd.load(
            appContext,
            // ID de prueba en debug, real en release (build.gradle.kts)
            appContext.getString(R.string.interstitial_ad_id),
            AdRequest.Builder().build(),
            object : InterstitialAdLoadCallback() {
                override fun onAdFailedToLoad(adError: LoadAdError) {
                    Log.e(TAG, "Error al cargar anuncio: ${adError.message}")
                    isLoading = false
                    interstitialAd = null
                }

                override fun onAdLoaded(ad: InterstitialAd) {
                    Log.d(TAG, "Anuncio intersticial cargado y listo")
                    isLoading = false
                    interstitialAd = ad
                    loadedAt = SystemClock.elapsedRealtime()
                }
            }
        )
    }

    /**
     * En una pausa natural (salir del detalle de un grupo [AD-02] o al abrir el grupo recién
     * creado [R-41]): muestra el intersticial si ya está cargado y el límite global lo permite;
     * si no, sigue de inmediato. Quien llama se encarga de no hacerlo durante el sorteo, la
     * revelación ni un formulario.
     * @param onContinue lo que iba a pasar (se llama al cerrar el anuncio).
     */
    fun showInterstitial(activity: Activity, onContinue: () -> Unit) {
        val ad = interstitialAd
        val expired = SystemClock.elapsedRealtime() - loadedAt >= AD_EXPIRATION_MS
        if (ad == null || expired || !interstitialAllowedNow()) {
            onContinue()
            return
        }
        interstitialAd = null
        AdStore.recordInterstitialShown()
        val appContext = activity.applicationContext
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                Log.d(TAG, "El usuario cerró el anuncio")
                onContinue()
                // Precargar el siguiente [R-40]
                loadInterstitial(appContext)
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                Log.e(TAG, "Fallo al mostrar anuncio: ${adError.message}")
                onContinue()
                loadInterstitial(appContext)
            }
        }
        ad.show(activity)
    }

    // ───────────────────────────── Nativo (Mis grupos) ─────────────────────────────

    private val _nativeAd = MutableStateFlow<NativeAd?>(null)
    /** Una sola tarjeta de anuncio en Mis grupos [R-41]. */
    val nativeAd: StateFlow<NativeAd?> = _nativeAd.asStateFlow()
    private var nativeLoadedAt = 0L
    private var nativeLoading = false

    /** Pide el anuncio nativo si no hay uno (o ya tiene más de una hora). */
    fun loadNativeAd(context: Context) {
        if (!adsAllowed.value || nativeLoading) return
        if (_nativeAd.value != null && SystemClock.elapsedRealtime() - nativeLoadedAt < AD_EXPIRATION_MS) return
        nativeLoading = true
        val appContext = context.applicationContext
        AdLoader.Builder(appContext, appContext.getString(R.string.native_ad_id))
            .forNativeAd { ad ->
                nativeLoading = false
                _nativeAd.value?.destroy()
                _nativeAd.value = ad
                nativeLoadedAt = SystemClock.elapsedRealtime()
            }
            .withAdListener(object : AdListener() {
                override fun onAdFailedToLoad(error: LoadAdError) {
                    Log.w(TAG, "Anuncio nativo: ${error.message}")
                    nativeLoading = false
                }
            })
            .withNativeAdOptions(
                NativeAdOptions.Builder()
                    .setAdChoicesPlacement(NativeAdOptions.ADCHOICES_TOP_RIGHT)
                    .build()
            )
            .build()
            .loadAd(AdRequest.Builder().build())
    }
}
