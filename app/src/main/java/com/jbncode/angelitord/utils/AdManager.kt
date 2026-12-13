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
 * AdManager optimizado para Angelito KLK.
 * Gestiona la carga y visualización de anuncios intersticiales de forma segura.
 */
object AdManager {
    private var interstitialAd: InterstitialAd? = null
    private const val TAG = "AdManager"

    /**
     * Ya se mostró el anuncio de pantalla completa en esta sesión (mientras la app siga en
     * memoria). Máximo uno por sesión, al salir del detalle de un grupo. [AD-02]
     */
    private var shownThisSession = false
    private var isLoading = false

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
        // Si ya salió en esta sesión, o ya hay uno listo o cargando, no se pide otro
        if (shownThisSession || interstitialAd != null || isLoading) return
        isLoading = true
        val adRequest = AdRequest.Builder().build()
        
        InterstitialAd.load(
            context,
            getInterstitialAdId(context),
            adRequest,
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
        if (shownThisSession || ad == null) {
            onContinue()
            return
        }
        shownThisSession = true
        interstitialAd = null
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                Log.d(TAG, "El usuario cerró el anuncio")
                onContinue()
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                Log.e(TAG, "Fallo al mostrar anuncio: ${adError.message}")
                onContinue()
            }
        }
        ad.show(activity)
    }
}
