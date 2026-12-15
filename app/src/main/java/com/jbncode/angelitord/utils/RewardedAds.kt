package com.jbncode.angelitord.utils

import android.app.Activity
import android.content.Context
import android.os.SystemClock
import android.util.Log
import androidx.annotation.StringRes
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.jbncode.angelitord.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Bloque de AdMob de cada premio (ID de prueba en debug, real en release). [R-41] */
enum class RewardSlot(@param:StringRes val adUnitRes: Int) {
    /** klk_rewarded_sin_anuncios */
    NO_ADS(R.string.rewarded_no_ads_id),
    /** klk_rewarded_tema */
    THEME(R.string.rewarded_theme_id),
    /** klk_rewarded_organizador: un video por cada grupo extra [R-47] */
    ORGANIZER(R.string.rewarded_organizer_id),
}

enum class VideoStatus { IDLE, LOADING, READY, UNAVAILABLE }

/**
 * Videos con premio, siempre opcionales [R-41]. Nunca protegen el contenido principal
 * (sorteo, ver tu angelito, lista de deseos): solo tiempo sin anuncios y temas especiales.
 *
 * Mientras se ve un video ya se pide el siguiente, para que "Ver otro" salga enseguida.
 * Respetan el consentimiento ([AdManager.adsReady]) pero no el tiempo sin anuncios: quien ya
 * tiene horas ganadas puede seguir sumando o desbloquear un tema.
 */
object RewardedAds {
    private const val TAG = "RewardedAds"

    private val ads = mutableMapOf<RewardSlot, Pair<RewardedAd, Long>>()

    private val _status = MutableStateFlow(RewardSlot.entries.associateWith { VideoStatus.IDLE })
    val status: StateFlow<Map<RewardSlot, VideoStatus>> = _status.asStateFlow()

    private fun setStatus(slot: RewardSlot, status: VideoStatus) =
        _status.update { it + (slot to status) }

    /** Pide un video si no hay uno listo. Se llama al abrir la hoja del premio. */
    fun load(context: Context, slot: RewardSlot) {
        val current = _status.value[slot]
        if (current == VideoStatus.LOADING) return
        ads[slot]?.let { (_, loadedAt) ->
            if (SystemClock.elapsedRealtime() - loadedAt < AdManager.AD_EXPIRATION_MS) return
            ads.remove(slot)
        }
        val appContext = context.applicationContext
        val adUnitId = appContext.getString(slot.adUnitRes)
        // Sin consentimiento o sin bloque creado en AdMob (ID vacío): no hay videos
        if (!AdManager.adsReady.value || adUnitId.isBlank()) {
            setStatus(slot, VideoStatus.UNAVAILABLE)
            return
        }
        setStatus(slot, VideoStatus.LOADING)
        RewardedAd.load(
            appContext,
            adUnitId,
            AdRequest.Builder().build(),
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) {
                    ads[slot] = ad to SystemClock.elapsedRealtime()
                    setStatus(slot, VideoStatus.READY)
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    Log.w(TAG, "Video $slot: ${error.message}")
                    setStatus(slot, VideoStatus.UNAVAILABLE)
                }
            }
        )
    }

    /**
     * Muestra el video si está listo. [onReward] se llama al terminarlo (antes de cerrarlo),
     * así el premio queda aunque no vea los siguientes.
     * @return false si no había video: la pantalla dice "No hay videos ahora".
     */
    fun show(activity: Activity, slot: RewardSlot, onReward: () -> Unit): Boolean {
        val (ad, loadedAt) = ads.remove(slot) ?: run {
            load(activity, slot)
            return false
        }
        val appContext = activity.applicationContext
        if (SystemClock.elapsedRealtime() - loadedAt >= AdManager.AD_EXPIRATION_MS) {
            setStatus(slot, VideoStatus.IDLE)
            load(appContext, slot)
            return false
        }
        setStatus(slot, VideoStatus.IDLE)
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdShowedFullScreenContent() {
                // Precarga el siguiente mientras ve este
                load(appContext, slot)
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                Log.w(TAG, "No se pudo mostrar el video $slot: ${error.message}")
                load(appContext, slot)
            }
        }
        ad.show(activity) { onReward() }
        return true
    }
}
