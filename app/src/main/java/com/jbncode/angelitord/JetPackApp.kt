package com.jbncode.angelitord

import android.app.Application
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.firebase.remoteconfig.FirebaseRemoteConfigSettings
import com.jbncode.angelitord.notifications.GroupChangesWorker
import com.jbncode.angelitord.utils.MapStyle
import com.jbncode.angelitord.utils.WishlistLinks
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class JetPackApp : Application() {

    override fun onCreate() {
        super.onCreate()

        // Inicializar Firebase
        FirebaseApp.initializeApp(this)
        // App Check antes de cualquier lectura [SD-06]. Play Integrity en las versiones de
        // Play; en devDebug, el proveedor de depuración (AppCheckFactory.kt de cada variante).
        // Mientras la consola no lo haga obligatorio, solo se mide: no bloquea a nadie.
        FirebaseAppCheck.getInstance().installAppCheckProviderFactory(appCheckProviderFactory())
        setupRemoteConfig()

        // Avisos de sorteo sin push entre usuarios: revisión cada ~12 h [N-01, N-06]
        GroupChangesWorker.schedule(this)
    }

    private fun setupRemoteConfig() {
        val remoteConfig: FirebaseRemoteConfig =
            FirebaseRemoteConfig.getInstance()

        // Cada cuánto se pueden pedir valores nuevos a Remote Config. [CF-04]
        // Debug: 30 s para probar cambios rápido. Release: 1 hora, para no pasar
        // los límites de Remote Config (con 30 s se bloquean las consultas).
        val configSettings = FirebaseRemoteConfigSettings.Builder()
            .setMinimumFetchIntervalInSeconds(if (BuildConfig.DEBUG) 30L else 3600L)
            .build()
        remoteConfig.setConfigSettingsAsync(configSettings)

        // Valores por defecto (coinciden con tu versionName actual)
        val defaultValues = mapOf(
            "min_version_required" to "1.0.0",
            "latest_version" to "1.0.0",
            // Estilo del mapa (OpenFreeMap), cambiable sin publicar [R-20]
            MapStyle.KEY_LIGHT to MapStyle.DEFAULT_LIGHT,
            MapStyle.KEY_DARK to MapStyle.DEFAULT_DARK,
            // Tiendas permitidas en los enlaces de la lista de deseos, cambiables sin publicar [R-29]
            WishlistLinks.KEY_DOMAINS to WishlistLinks.DEFAULT_DOMAINS_JSON
        )
        remoteConfig.setDefaultsAsync(defaultValues)

        // Cargar los valores desde la nube
        remoteConfig.fetchAndActivate()
    }
}