package com.jbncode.angelitord.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.jbncode.angelitord.R
import com.jbncode.angelitord.ui.components.AppTopBar
import com.jbncode.angelitord.ui.theme.AngelitoRDTheme

/**
 * Vistas previas de Configuración y Mi perfil (diseños `Configuracion` y `Perfil`) con datos de
 * ejemplo: en 360×640 con letra al 130 % y en modo oscuro. No se incluyen en la app.
 */
@Composable
private fun SettingsSample() {
    Column {
        AppTopBar(title = stringResource(R.string.settings_title), onNavigationClick = {}, navigationIcon = Icons.AutoMirrored.Filled.KeyboardArrowLeft, useStyledTitle = false)
        SettingsContent(
            themeSummary = stringResource(
                R.string.settings_theme_summary,
                stringResource(R.string.theme_classic),
                stringResource(R.string.appearance_summary_system)
            ),
            languageSummary = stringResource(R.string.language_system),
            onLanguageClick = {},
            countrySummary = "🇩🇴  República Dominicana",
            onCountryClick = {},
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
        AppTopBar(title = stringResource(R.string.profile_title), onNavigationClick = {}, navigationIcon = Icons.AutoMirrored.Filled.KeyboardArrowLeft, useStyledTitle = false)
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

// Inglés a 360 dp y letra al 130 %: nada debe cortarse [R-30]
@Preview(name = "EN · Configuración · 360 · letra 130 %", locale = "en", widthDp = 360, heightDp = 1500, fontScale = 1.3f)
@Composable
private fun SettingsEnglishPreview() = SettingsLargeTextPreview()

@Preview(name = "EN · Perfil · 360×640 · letra 130 %", locale = "en", widthDp = 360, heightDp = 640, fontScale = 1.3f)
@Composable
private fun ProfileEnglishPreview() = ProfileLargeTextPreview()

// Francés, portugués e italiano [R-31]
@Preview(name = "FR · Configuración · 360 · 130 %", locale = "fr", widthDp = 360, heightDp = 1600, fontScale = 1.3f)
@Preview(name = "PT · Configuración · 360 · 130 %", locale = "pt-rBR", widthDp = 360, heightDp = 1600, fontScale = 1.3f)
@Preview(name = "IT · Configuración · 360 · 130 %", locale = "it", widthDp = 360, heightDp = 1600, fontScale = 1.3f)
@Composable
private fun SettingsOtherLanguagesPreview() = SettingsLargeTextPreview()

@Preview(name = "FR · Perfil · 360×640 · 130 %", locale = "fr", widthDp = 360, heightDp = 640, fontScale = 1.3f)
@Preview(name = "PT · Perfil · 360×640 · 130 %", locale = "pt-rBR", widthDp = 360, heightDp = 640, fontScale = 1.3f)
@Preview(name = "IT · Perfil · 360×640 · 130 %", locale = "it", widthDp = 360, heightDp = 640, fontScale = 1.3f)
@Composable
private fun ProfileOtherLanguagesPreview() = ProfileLargeTextPreview()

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
