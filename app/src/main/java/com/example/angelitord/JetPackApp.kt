package com.example.angelitord

import android.app.Application
import com.google.firebase.FirebaseApp
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.firebase.remoteconfig.FirebaseRemoteConfigSettings
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class JetPackApp : Application() {

    override fun onCreate() {
        super.onCreate()

        // Inicializar Firebase
        FirebaseApp.initializeApp(this)
        setupRemoteConfig()
    }

    private fun setupRemoteConfig() {
        val remoteConfig: FirebaseRemoteConfig =
            FirebaseRemoteConfig.getInstance()

        // Configuración de intervalo de escaneo (ej. cada 1 hora en producción)
        val configSettings = FirebaseRemoteConfigSettings.Builder()
            .setMinimumFetchIntervalInSeconds(30)
            .build()
        remoteConfig.setConfigSettingsAsync(configSettings)

        // Valores por defecto (coinciden con tu versionName actual)
        val defaultValues = mapOf(
            "min_version_required" to "1.0.0",
            "latest_version" to "1.0.0"
        )
        remoteConfig.setDefaultsAsync(defaultValues)

        // Cargar los valores desde la nube
        remoteConfig.fetchAndActivate()
    }
}