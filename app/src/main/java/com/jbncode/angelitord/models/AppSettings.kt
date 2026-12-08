package com.jbncode.angelitord.models


data class AppSettings(
    val notificationsEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val soundEnabled: Boolean = true,
    val analyticsEnabled: Boolean = true,
    val debugModeEnabled: Boolean = false
)