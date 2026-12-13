package com.jbncode.angelitord.utils

import android.app.Activity
import android.content.Context
import android.os.SystemClock
import android.util.Log
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.RequestConfiguration
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.ump.ConsentDebugSettings
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import com.jbncode.angelitord.BuildConfig
import com.jbncode.angelitord.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Anuncios de Angelito KLK [R-40]: consentimiento (UMP), inicio de AdMob fuera del hilo
 * principal y el intersticial de la salida del detalle (uno por sesión) [AD-02].
 *
 * Orden al abrir la app: [gatherConsent] → si `canRequestAds()` → `MobileAds.initialize` en
 * Dispatchers.IO → [adsReady] pasa a `true` → recién ahí el banner y el intersticial cargan.
 */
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

    /** Un anuncio de pantalla completa caduca a la hora de cargado (regla de AdMob). */
    private const val AD_EXPIRATION_MS = 60 * 60 * 1000L

    /** Tras 30 min en segundo plano empieza otra sesión (misma definición que Analytics). */
    private const val SESSION_TIMEOUT_MS = 30 * 60 * 1000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val initStarted = AtomicBoolean(false)
    private val initDone = AtomicBoolean(false)

    private val _adsReady = MutableStateFlow(false)
    /** AdMob ya se inició con consentimiento: se pueden pedir anuncios. */
    val adsReady: StateFlow<Boolean> = _adsReady.asStateFlow()

    private val _privacyOptionsRequired = MutableStateFlow(false)
    /** Mostrar "Opciones de privacidad de anuncios" en Configuración (Europa y Reino Unido). */
    val privacyOptionsRequired: StateFlow<Boolean> = _privacyOptionsRequired.asStateFlow()

    // ───────────────────────────── Consentimiento ─────────────────────────────

    /**
     * Pide (si hace falta) el consentimiento al abrir la app y, cuando se pueda, inicia AdMob.
     * Llamar desde `MainActivity.onCreate`. Si ya había consentimiento de una vez anterior,
     * AdMob arranca enseguida, sin esperar la respuesta de la red.
     */
    fun gatherConsent(activity: Activity) {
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

    /**
     * Ya se mostró el anuncio de pantalla completa en esta sesión. Máximo uno por sesión,
     * al salir del detalle de un grupo. [AD-02]
     */
    private var shownThisSession = false
    private var backgroundSince = 0L

    /** `MainActivity.onStop`. */
    fun onAppBackground() {
        backgroundSince = SystemClock.elapsedRealtime()
    }

    /** `MainActivity.onStart`: tras 30 min fuera de la app empieza una sesión nueva. */
    fun onAppForeground() {
        if (backgroundSince != 0L &&
            SystemClock.elapsedRealtime() - backgroundSince >= SESSION_TIMEOUT_MS
        ) {
            shownThisSession = false
        }
        backgroundSince = 0L
    }

    // ───────────────────────────── Intersticial ─────────────────────────────

    private var interstitialAd: InterstitialAd? = null
    private var loadedAt = 0L
    private var isLoading = false

    private fun getInterstitialAdId(context: Context): String =
        // ID de prueba en debug, real en release (build.gradle.kts)
        context.getString(R.string.interstitial_ad_id)

    /**
     * Carga el intersticial si todavía no hay uno listo (o el que hay ya caducó).
     * Se llama al abrir el detalle (LaunchedEffect) y justo después de mostrar uno.
     */
    fun loadInterstitial(context: Context) {
        if (!_adsReady.value || isLoading) return
        if (interstitialAd != null && SystemClock.elapsedRealtime() - loadedAt < AD_EXPIRATION_MS) return
        interstitialAd = null
        isLoading = true
        val appContext = context.applicationContext

        InterstitialAd.load(
            appContext,
            getInterstitialAdId(appContext),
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
     * Al salir del detalle de un grupo: muestra el anuncio si ya está cargado y todavía no
     * salió en esta sesión; si no, sigue de inmediato. Nunca antes del sorteo ni en medio
     * de una acción. [AD-02]
     * @param onContinue lo que hacía el botón de volver (se llama al cerrar el anuncio).
     */
    fun showOnceOnExit(activity: Activity, onContinue: () -> Unit) {
        val ad = interstitialAd
        val expired = SystemClock.elapsedRealtime() - loadedAt >= AD_EXPIRATION_MS
        if (shownThisSession || ad == null || expired || !_adsReady.value) {
            onContinue()
            return
        }
        shownThisSession = true
        interstitialAd = null
        val appContext = activity.applicationContext
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                Log.d(TAG, "El usuario cerró el anuncio")
                onContinue()
                // Precargar el siguiente para la próxima sesión [R-40]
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
}
