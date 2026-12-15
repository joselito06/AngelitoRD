package com.jbncode.angelitord.utils

import android.content.Context
import android.os.Bundle
import com.google.firebase.analytics.FirebaseAnalytics

/**
 * Eventos de Analytics de los videos con premio [R-46]. Respetan el interruptor de
 * "Estadísticas de uso" de Configuración (setAnalyticsCollectionEnabled).
 */
object AdAnalytics {
    const val REWARDED_OFFER_SHOWN = "rewarded_offer_shown"
    const val REWARDED_VIDEO_COMPLETED = "rewarded_video_completed"
    const val REWARDED_BLOCK_COMPLETED = "rewarded_block_completed"
    const val REWARDED_UNAVAILABLE = "rewarded_unavailable"
    const val AD_FREE_EXPIRED = "ad_free_expired"

    /** Hoja que pide un video para seguir (parámetro "type") y video terminado [R-47]. */
    const val GATE_SHOWN = "gate_shown"
    const val GATE_UNLOCKED = "gate_unlocked"

    /** Lugares del aviso (parámetro "place"). */
    const val PLACE_SETTINGS = "settings"
    const val PLACE_INTERSTITIAL = "after_interstitial"
    const val PLACE_BANNER = "banner"

    @Volatile private var analytics: FirebaseAnalytics? = null

    fun init(context: Context) {
        if (analytics == null) {
            analytics = runCatching { FirebaseAnalytics.getInstance(context.applicationContext) }.getOrNull()
        }
    }

    fun log(event: String, vararg params: Pair<String, Any>) {
        val bundle = Bundle().apply {
            params.forEach { (key, value) ->
                when (value) {
                    is Int -> putLong(key, value.toLong())
                    is Long -> putLong(key, value)
                    else -> putString(key, value.toString())
                }
            }
        }
        analytics?.logEvent(event, bundle)
    }
}
