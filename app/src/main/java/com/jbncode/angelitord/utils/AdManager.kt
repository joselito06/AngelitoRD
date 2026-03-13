package com.jbncode.angelitord.utils

import android.app.Activity
import android.content.Context
import android.util.Log
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.jbncode.angelitord.R
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.FullScreenContentCallback

/**
 * AdManager optimizado para AngelitoRD.
 * Gestiona la carga y visualización de anuncios intersticiales de forma segura.
 */
object AdManager {
    private var interstitialAd: InterstitialAd? = null
    private const val TAG = "AdManager"

    // Usamos el ID de prueba por defecto
    private const val TEST_INTERSTITIAL_ID = "ca-app-pub-3940256099942544/1033173712"

    /**
     * Obtiene el ID del anuncio. 
     * NOTA: Aquí es donde podrías obtener el ID desde Firebase Remote Config
     * para máxima seguridad y flexibilidad.
     */

    private fun getInterstitialAdId(context: Context): String {
        // Por ahora retornamos el de prueba, pero aquí podrías usar:
         //return FirebaseRemoteConfig.getInstance().getString("interstitial_ad_id")
        //return TEST_INTERSTITIAL_ID
        return context.getString(R.string.interstitial_ad_id)
    }

    /**
     * Cargar el anuncio intersticial de forma asíncrona.
     * Se recomienda llamar a esto al iniciar la pantalla (LaunchedEffect).
     */
    fun loadInterstitial(context: Context) {
        val adRequest = AdRequest.Builder().build()
        
        InterstitialAd.load(
            context,
            getInterstitialAdId(context),
            adRequest,
            object : InterstitialAdLoadCallback() {
                override fun onAdFailedToLoad(adError: LoadAdError) {
                    Log.e(TAG, "Error al cargar anuncio: ${adError.message}")
                    interstitialAd = null
                }

                override fun onAdLoaded(ad: InterstitialAd) {
                    Log.d(TAG, "Anuncio intersticial cargado y listo")
                    interstitialAd = ad
                }
            }
        )
    }

    /**
     * Muestra el anuncio. Solo se ejecuta si el anuncio ya está cargado.
     * @param onAdDismissed Acción a realizar después de que el usuario cierre el anuncio.
     */
    fun showInterstitial(activity: Activity, onAdDismissed: () -> Unit) {
        val ad = interstitialAd
        if (ad != null) {
            ad.fullScreenContentCallback = object : FullScreenContentCallback() {
                override fun onAdDismissedFullScreenContent() {
                    Log.d(TAG, "El usuario cerró el anuncio")
                    interstitialAd = null
                    // Precargamos el siguiente anuncio inmediatamente
                    loadInterstitial(activity)
                    onAdDismissed()
                }

                override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                    Log.e(TAG, "Fallo al mostrar anuncio: ${adError.message}")
                    interstitialAd = null
                    onAdDismissed()
                }
            }
            ad.show(activity)
        } else {
            Log.w(TAG, "Intento de mostrar anuncio no cargado. Continuando flujo...")
            onAdDismissed()
            // Intentar cargar uno para la próxima vez
            loadInterstitial(activity)
        }
    }
}
