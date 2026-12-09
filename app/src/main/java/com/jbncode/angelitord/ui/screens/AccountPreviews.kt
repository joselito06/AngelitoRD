package com.jbncode.angelitord.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.jbncode.angelitord.ui.components.AppTopBar
import com.jbncode.angelitord.ui.theme.AngelitoRDTheme

/**
 * Vistas previas de Configuración y Mi perfil (diseños `Configuracion` y `Perfil`) con datos de
 * ejemplo: en 360×640 con letra al 130 % y en modo oscuro. No se incluyen en la app.
 */
@Composable
private fun SettingsSample() {
    Column {
        AppTopBar(title = "Configuración", onNavigationClick = {}, navigationIcon = Icons.AutoMirrored.Filled.KeyboardArrowLeft, useStyledTitle = false)
        SettingsContent(
            themeSummary = "Navidad clásica · según el teléfono",
            notificationsEnabled = true,
            remindersEnabled = true,
            vibrationEnabled = true,
            soundEnabled = false,
            analyticsEnabled = true,
            usesPassword = true,
            versionName = "1.2.0",
            onNotificationsChange = {}, onRemindersChange = {}, onVibrationChange = {}, onSoundChange = {},
            onAnalyticsChange = {}, onNavigateToAppearance = {}, onNavigateToProfile = {}, onChangePassword = {},
            onNavigateToGuide = {}, onNavigateToHelp = {}, onNavigateToTerms = {}, onNavigateToPrivacy = {},
            onNavigateToAbout = {}, onDeleteAccount = {}
        )
    }
}

@Composable
private fun ProfileSample() {
    Column {
        AppTopBar(title = "Mi perfil", onNavigationClick = {}, navigationIcon = Icons.AutoMirrored.Filled.KeyboardArrowLeft, useStyledTitle = false)
        ProfileContent(
            savedName = "Ana Pérez",
            email = "ana.perez@gmail.com",
            verified = true,
            totalGroups = 4,
            drawnGroups = 2,
            memberSince = 2025,
            name = "Ana Pérez",
            onNameChange = {},
            nameEnabled = true,
            isSaving = false,
            onSaveName = {},
            usesPassword = true,
            onChangePassword = {},
            onNavigateToSettings = {},
            onSignOut = {}
        )
    }
}

@Preview(name = "Configuración · 360 · letra 130 %", widthDp = 360, heightDp = 1500, fontScale = 1.3f)
@Composable
private fun SettingsLargeTextPreview() {
    AngelitoRDTheme(darkTheme = false) { Surface { SettingsSample() } }
}

@Preview(name = "Configuración oscuro", widthDp = 360, heightDp = 1100)
@Composable
private fun SettingsDarkPreview() {
    AngelitoRDTheme(darkTheme = true) { Surface { SettingsSample() } }
}

@Preview(name = "Perfil · 360×640 · letra 130 %", widthDp = 360, heightDp = 640, fontScale = 1.3f)
@Composable
private fun ProfileLargeTextPreview() {
    AngelitoRDTheme(darkTheme = false) { Surface { ProfileSample() } }
}

@Preview(name = "Perfil oscuro", widthDp = 360, heightDp = 760)
@Composable
private fun ProfileDarkPreview() {
    AngelitoRDTheme(darkTheme = true) { Surface { ProfileSample() } }
}
