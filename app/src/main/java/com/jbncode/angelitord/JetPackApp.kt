package com.jbncode.angelitord

import android.app.Application
import android.content.res.Resources
import android.os.Build
import com.jbncode.angelitord.utils.LanguageManager
import com.jbncode.angelitord.utils.ExtraGroupGate
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.firebase.remoteconfig.FirebaseRemoteConfigSettings
import com.jbncode.angelitord.notifications.GroupChangesWorker
import com.jbncode.angelitord.utils.AdRules
import com.jbncode.angelitord.utils.MapStyle
import com.jbncode.angelitord.utils.AppNotices
import com.jbncode.angelitord.utils.RegionManager
import com.jbncode.angelitord.utils.WishlistLinks
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class JetPackApp : Application() {

    /**
     * Android 12 o menos: los textos que no salen de una actividad (ViewModels, Worker,
     * notificaciones) en el idioma elegido en la app. En Android 13+ lo hace el sistema. [R-30]
     */
    override fun getResources(): Resources {
        val base = super.getResources()
        val context = baseContext ?: return base
        return LanguageManager.localizedResources(context, base)
    }

    override fun onCreate() {
        super.onCreate()
        // Fechas y números en el idioma de la app (Android 12 o menos) [R-30]
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) LanguageManager.applyDefaultLocale(this)
        // País elegido (o el del teléfono) para fechas, números y moneda, sin Firestore [R-32]
        RegionManager.init(this)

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

        // Cada cuánto se pueden pedir valores nuevos a Remote Config. [CF-04, R-34]
        // Debug: 30 s para probar cambios rápido. Release: 6 horas (máximo 4 consultas
        // por usuario al día; el plan Spark permite 100,000 por día al proyecto).
        val configSettings = FirebaseRemoteConfigSettings.Builder()
            .setMinimumFetchIntervalInSeconds(if (BuildConfig.DEBUG) 30L else 21_600L)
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
            WishlistLinks.KEY_DOMAINS to WishlistLinks.DEFAULT_DOMAINS_JSON,
            // Avisos de mantenimiento y novedades, sin publicar versión [R-43, docs/mantenimiento.md]
            AppNotices.KEY_NOTICE to "{}",
            AppNotices.KEY_MAINTENANCE_NOW to false,
            // Bloques de videos para quitar anuncios [R-46]
            AdRules.BlockConfig.KEY_VIDEOS_PER_BLOCK to AdRules.BlockConfig.DEFAULT_VIDEOS_PER_BLOCK.toLong(),
            AdRules.BlockConfig.KEY_BLOCK_MINUTES to AdRules.BlockConfig.DEFAULT_BLOCK_MINUTES_JSON,
            // Grupos activos que se pueden organizar sin video [R-47]
            ExtraGroupGate.KEY_FREE_ACTIVE_GROUPS to ExtraGroupGate.DEFAULT_FREE_ACTIVE_GROUPS.toLong()
        )
        remoteConfig.setDefaultsAsync(defaultValues)

        // Aquí NO se piden valores a la nube: onCreate también corre cuando WorkManager
        // despierta la app en segundo plano y gastaría consultas sin que nadie la use.
        // El fetch está en MainActivity.fetchRemoteConfig; Workers y pantallas solo leen
        // los valores ya activados (o los de arriba por defecto). [R-34]
    }
}