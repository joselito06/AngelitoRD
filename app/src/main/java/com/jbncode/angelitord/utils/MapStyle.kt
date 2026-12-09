package com.jbncode.angelitord.utils

import android.content.Context
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import org.maplibre.android.MapLibre

/**
 * Estilo del mapa: MapLibre + OpenFreeMap, gratis y sin clave [R-20].
 * Las URL se leen de Remote Config para poder cambiar de proveedor sin publicar:
 * - `map_style_url`: modo claro (por defecto, liberty).
 * - `map_style_url_dark`: modo oscuro (por defecto, dark), para que el mapa no encandile (`GrupoOscuro`).
 * Solo se aceptan URL https; si el valor está vacío o mal escrito se usa el de por defecto.
 */
object MapStyle {
    const val KEY_LIGHT = "map_style_url"
    const val KEY_DARK = "map_style_url_dark"
    const val DEFAULT_LIGHT = "https://tiles.openfreemap.org/styles/liberty"
    const val DEFAULT_DARK = "https://tiles.openfreemap.org/styles/dark"

    fun url(dark: Boolean): String {
        val value = runCatching {
            FirebaseRemoteConfig.getInstance().getString(if (dark) KEY_DARK else KEY_LIGHT).trim()
        }.getOrDefault("")
        return value.takeIf { it.startsWith("https://") } ?: if (dark) DEFAULT_DARK else DEFAULT_LIGHT
    }

    /** MapLibre debe iniciarse antes de crear un mapa o una imagen del mapa. Sin clave. */
    fun ensureInitialized(context: Context) {
        MapLibre.getInstance(context.applicationContext)
    }
}
