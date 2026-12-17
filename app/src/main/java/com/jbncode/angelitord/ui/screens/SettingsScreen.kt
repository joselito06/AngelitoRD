package com.jbncode.angelitord.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.RadioButton
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.firebase.auth.FirebaseAuth
import com.jbncode.angelitord.R
import com.jbncode.angelitord.ui.components.AngelitoPasswordField
import com.jbncode.angelitord.ui.components.AppTopBar
import com.jbncode.angelitord.ui.components.SettingsDivider
import com.jbncode.angelitord.ui.components.SettingsLinkRow
import com.jbncode.angelitord.ui.components.SettingsSection
import com.jbncode.angelitord.ui.components.SettingsSwitchRow
import com.jbncode.angelitord.ui.components.formWidth
import com.jbncode.angelitord.ui.components.needsNotificationPermission
import com.jbncode.angelitord.ui.components.openAppNotificationSettings
import com.jbncode.angelitord.ui.components.rememberNotificationPermissionRequester
import com.jbncode.angelitord.ui.components.CountryPickerSheet
import com.jbncode.angelitord.ui.components.LanguagePickerDialog
import com.jbncode.angelitord.ui.components.displayName
import com.jbncode.angelitord.utils.AdAnalytics
import com.jbncode.angelitord.utils.AdManager
import com.jbncode.angelitord.utils.AppNotices
import com.jbncode.angelitord.BuildConfig
import androidx.compose.foundation.combinedClickable
import com.jbncode.angelitord.utils.findActivity
import com.jbncode.angelitord.ui.components.RemoveAdsSheet
import com.jbncode.angelitord.ui.components.formatAdFreeUntil
import com.jbncode.angelitord.utils.LanguageManager
import com.jbncode.angelitord.utils.RegionManager
import com.jbncode.angelitord.utils.countryName
import com.jbncode.angelitord.utils.flagEmoji
import com.jbncode.angelitord.utils.hasPassword
import com.jbncode.angelitord.utils.requestGoogleIdToken
import com.jbncode.angelitord.viewmodel.SettingsUiState
import com.jbncode.angelitord.viewmodel.SettingsViewModel
import kotlinx.coroutines.launch

/**
 * Configuración (diseño `Configuracion`) [R-08]: secciones con título en mayúsculas y una
 * tarjeta tonal por sección con filas separadas por una línea fina. Todo es local salvo
 * eliminar la cuenta. Sin opciones de depuración.
 */
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onNavigateBack: () -> Unit,
    onNavigateToAbout: () -> Unit,
    onNavigateToTerms: () -> Unit,
    onNavigateToPrivacy: () -> Unit,
    onNavigateToHelp: () -> Unit,
    onNavigateToAppearance: () -> Unit,
    onNavigateToProfile: () -> Unit,
    onNavigateToGuide: () -> Unit,
    onChangePassword: () -> Unit,
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val remindersEnabled by viewModel.remindersEnabled.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val colorTheme by viewModel.colorTheme.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val versionName = stringResource(R.string.app_version_name)
    // Quien entró con Google no tiene contraseña que cambiar [C-11]
    val usesPassword = remember { FirebaseAuth.getInstance().currentUser?.hasPassword() == true }
    // Solo donde la ley lo pide (Europa y Reino Unido), según UMP [R-40]
    val adPrivacyRequired by AdManager.privacyOptionsRequired.collectAsStateWithLifecycle()
    // "Quitar anuncios" con videos: solo si se pueden pedir anuncios (consentimiento) [R-41]
    val adsReady by AdManager.adsReady.collectAsStateWithLifecycle()
    val adFreeUntil by AdManager.adFreeUntil.collectAsStateWithLifecycle()
    var showRemoveAds by remember { mutableStateOf(false) }
    // Solo debug: mantener presionada la versión abre el simulador de avisos [R-43]
    var showDebugNotices by remember { mutableStateOf(false) }

    var showDeleteAccountDialog by remember { mutableStateOf(false) }
    // Idioma de la app: solo en el teléfono, se aplica sin reiniciar [R-30]
    var showLanguageDialog by remember { mutableStateOf(false) }
    val language = remember { LanguageManager.current(context) }
    // País: moneda por defecto y formato de fechas y números, solo en el teléfono [R-32]
    var showCountryPicker by remember { mutableStateOf(false) }
    var country by remember { mutableStateOf(RegionManager.current(context)) }
    // Error de eliminar cuenta: se muestra dentro del diálogo para poder reintentar
    var deleteAccountError by remember { mutableStateOf<String?>(null) }

    // Activar notificaciones en Android 13+ sin permiso: pedirlo primero. [N-03]
    // Si lo niega (o lo negó para siempre), ofrecer abrir los ajustes del teléfono.
    val scope = rememberCoroutineScope()
    val permissionDeniedMessage = stringResource(R.string.notification_permission_denied)
    val openSettingsLabel = stringResource(R.string.notification_permission_open_settings)
    val requestNotificationPermission = rememberNotificationPermissionRequester { granted ->
        viewModel.markNotificationPermissionAsked()
        if (granted) {
            viewModel.updateNotificationsSetting(true)
        } else {
            scope.launch {
                val result = snackbarHostState.showSnackbar(
                    message = permissionDeniedMessage,
                    actionLabel = openSettingsLabel,
                    duration = SnackbarDuration.Long
                )
                if (result == SnackbarResult.ActionPerformed) {
                    context.openAppNotificationSettings()
                }
            }
        }
    }

    LaunchedEffect(uiState) {
        when (val state = uiState) {
            is SettingsUiState.Success -> {
                snackbarHostState.showSnackbar(state.message, duration = SnackbarDuration.Short)
                viewModel.resetState()
            }
            is SettingsUiState.Error -> {
                if (showDeleteAccountDialog) {
                    deleteAccountError = state.message
                } else {
                    snackbarHostState.showSnackbar(state.message, duration = SnackbarDuration.Long)
                }
                viewModel.resetState()
            }
            is SettingsUiState.AccountDeleted -> {
                // El usuario ya no existe en Auth: la sesión se cerró y AngelitoApp
                // navega al login al ver currentUser == null, donde sale "Tu cuenta se eliminó".
                // No volver atrás aquí: quitaría el login y la pila quedaría vacía [R-50].
                showDeleteAccountDialog = false
                viewModel.resetState()
            }
            else -> {}
        }
    }

    Scaffold(
        topBar = {
            AppTopBar(
                title = stringResource(R.string.settings_title),
                onNavigationClick = onNavigateBack,
                navigationIcon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                useStyledTitle = false
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        SettingsContent(
            themeSummary = stringResource(
                R.string.settings_theme_summary,
                stringResource(colorTheme.labelRes()),
                stringResource(themeMode.summaryRes())
            ),
            languageSummary = language.displayName(),
            onLanguageClick = { showLanguageDialog = true },
            countrySummary = "${flagEmoji(country)}  ${countryName(country)}",
            onCountryClick = { showCountryPicker = true },
            notificationsEnabled = settings.notificationsEnabled,
            remindersEnabled = remindersEnabled,
            vibrationEnabled = settings.vibrationEnabled,
            soundEnabled = settings.soundEnabled,
            analyticsEnabled = settings.analyticsEnabled,
            usesPassword = usesPassword,
            versionName = versionName,
            onNotificationsChange = { enabled ->
                if (enabled && context.needsNotificationPermission()) {
                    requestNotificationPermission()
                } else {
                    viewModel.updateNotificationsSetting(enabled)
                }
            },
            onRemindersChange = viewModel::setRemindersEnabled,
            onVibrationChange = viewModel::updateVibrationSetting,
            onSoundChange = viewModel::updateSoundSetting,
            onAnalyticsChange = viewModel::updateAnalyticsSetting,
            showAdPrivacyOptions = adPrivacyRequired,
            onAdPrivacyOptions = { context.findActivity()?.let(AdManager::showPrivacyOptions) },
            showRemoveAds = adsReady,
            removeAdsSummary = if (adFreeUntil > 0L) {
                stringResource(R.string.remove_ads_until, formatAdFreeUntil(adFreeUntil))
            } else {
                stringResource(R.string.remove_ads_row_hint)
            },
            onRemoveAds = { showRemoveAds = true },
            onVersionLongPress = if (BuildConfig.DEBUG) { { showDebugNotices = true } } else null,
            onNavigateToAppearance = onNavigateToAppearance,
            onNavigateToProfile = onNavigateToProfile,
            onChangePassword = onChangePassword,
            onNavigateToGuide = onNavigateToGuide,
            onNavigateToHelp = onNavigateToHelp,
            onNavigateToTerms = onNavigateToTerms,
            onNavigateToPrivacy = onNavigateToPrivacy,
            onNavigateToAbout = onNavigateToAbout,
            onDeleteAccount = { showDeleteAccountDialog = true },
            modifier = Modifier.padding(padding)
        )
    }

    if (showRemoveAds) {
        RemoveAdsSheet(place = AdAnalytics.PLACE_SETTINGS, onDismiss = { showRemoveAds = false })
    }

    if (showDebugNotices) {
        DebugNoticesDialog(onDismiss = { showDebugNotices = false })
    }

    if (showLanguageDialog) {
        LanguagePickerDialog(
            selected = language,
            onSelect = { chosen ->
                showLanguageDialog = false
                if (chosen != language) LanguageManager.set(context, chosen)
            },
            onDismiss = { showLanguageDialog = false }
        )
    }

    if (showCountryPicker) {
        CountryPickerSheet(
            selected = country,
            onSelect = { chosen ->
                showCountryPicker = false
                if (chosen != country) {
                    // Fechas y números con el país nuevo en todas las pantallas, sin recrear la
                    // Activity: RegionManager.countryFlow → LocalCountry en MainActivity [R-45]
                    RegionManager.setCountry(context, chosen)
                    country = chosen
                }
            },
            onDismiss = { showCountryPicker = false }
        )
    }

    // Diálogo: Eliminar Cuenta
    if (showDeleteAccountDialog) {
        // Quien entró con Google no tiene contraseña: confirma con Google [C-11]
        val confirmWithPassword = remember { FirebaseAuth.getInstance().currentUser?.hasPassword() != false }
        DeleteAccountDialog(
            usesPassword = confirmWithPassword,
            isDeleting = uiState is SettingsUiState.Loading,
            errorMessage = deleteAccountError,
            onDismiss = {
                showDeleteAccountDialog = false
                deleteAccountError = null
            },
            onConfirm = { password ->
                deleteAccountError = null
                if (confirmWithPassword) {
                    viewModel.deleteAccountWithPassword(password)
                } else {
                    scope.launch {
                        requestGoogleIdToken(context)
                            .onSuccess { token -> token?.let { viewModel.deleteAccountWithGoogle(it) } }
                            .onFailure { deleteAccountError = it.message }
                    }
                }
            }
        )
    }
}

/** Contenido de Configuración sin ViewModel (así también se puede ver en las vistas previas). */
@Composable
fun SettingsContent(
    themeSummary: String,
    languageSummary: String,
    onLanguageClick: () -> Unit,
    countrySummary: String,
    onCountryClick: () -> Unit,
    notificationsEnabled: Boolean,
    remindersEnabled: Boolean,
    vibrationEnabled: Boolean,
    soundEnabled: Boolean,
    analyticsEnabled: Boolean,
    usesPassword: Boolean,
    versionName: String,
    onNotificationsChange: (Boolean) -> Unit,
    onRemindersChange: (Boolean) -> Unit,
    onVibrationChange: (Boolean) -> Unit,
    onSoundChange: (Boolean) -> Unit,
    onAnalyticsChange: (Boolean) -> Unit,
    onNavigateToAppearance: () -> Unit,
    onNavigateToProfile: () -> Unit,
    onChangePassword: () -> Unit,
    onNavigateToGuide: () -> Unit,
    onNavigateToHelp: () -> Unit,
    onNavigateToTerms: () -> Unit,
    onNavigateToPrivacy: () -> Unit,
    onNavigateToAbout: () -> Unit,
    onDeleteAccount: () -> Unit,
    modifier: Modifier = Modifier,
    showAdPrivacyOptions: Boolean = false,
    onAdPrivacyOptions: () -> Unit = {},
    showRemoveAds: Boolean = false,
    removeAdsSummary: String = "",
    onRemoveAds: () -> Unit = {},
    onVersionLongPress: (() -> Unit)? = null
) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .formWidth() // máximo 600 dp en tablet [R-03]
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // APARIENCIA: tema y modo actuales; se cambian en Apariencia [R-08, R-09]
            SettingsSection(stringResource(R.string.settings_appearance)) {
                SettingsLinkRow(
                    title = stringResource(R.string.settings_theme_row),
                    subtitle = themeSummary,
                    onClick = onNavigateToAppearance
                )
                SettingsDivider()
                SettingsLinkRow(
                    title = stringResource(R.string.settings_language),
                    subtitle = languageSummary,
                    onClick = onLanguageClick
                )
                SettingsDivider()
                SettingsLinkRow(
                    title = stringResource(R.string.region_country),
                    subtitle = countrySummary,
                    onClick = onCountryClick
                )
            }

            // NOTIFICACIONES
            SettingsSection(stringResource(R.string.settings_notifications)) {
                SettingsSwitchRow(
                    title = stringResource(R.string.settings_notifications),
                    subtitle = stringResource(R.string.settings_notifications_hint),
                    checked = notificationsEnabled,
                    onCheckedChange = onNotificationsChange
                )
                SettingsDivider()
                SettingsSwitchRow(
                    title = stringResource(R.string.settings_reminders),
                    subtitle = stringResource(R.string.settings_reminders_hint),
                    checked = remindersEnabled && notificationsEnabled,
                    onCheckedChange = onRemindersChange,
                    enabled = notificationsEnabled
                )
                SettingsDivider()
                SettingsSwitchRow(
                    title = stringResource(R.string.settings_vibration),
                    checked = vibrationEnabled,
                    onCheckedChange = onVibrationChange,
                    enabled = notificationsEnabled
                )
                SettingsDivider()
                SettingsSwitchRow(
                    title = stringResource(R.string.settings_sound),
                    checked = soundEnabled,
                    onCheckedChange = onSoundChange,
                    enabled = notificationsEnabled
                )
            }

            // CUENTA
            SettingsSection(stringResource(R.string.settings_section_account)) {
                SettingsLinkRow(
                    title = stringResource(R.string.profile_title),
                    subtitle = stringResource(R.string.settings_profile_hint),
                    onClick = onNavigateToProfile
                )
                if (usesPassword) {
                    SettingsDivider()
                    SettingsLinkRow(
                        title = stringResource(R.string.profile_change_password),
                        onClick = onChangePassword
                    )
                }
            }

            // ANUNCIOS: videos opcionales para quitar los anuncios un tiempo [R-41]
            if (showRemoveAds) {
                SettingsSection(stringResource(R.string.settings_section_ads)) {
                    SettingsLinkRow(
                        title = stringResource(R.string.remove_ads_title),
                        subtitle = removeAdsSummary,
                        onClick = onRemoveAds
                    )
                }
            }

            // PRIVACIDAD: la política de privacidad menciona este interruptor
            SettingsSection(stringResource(R.string.settings_section_privacy)) {
                SettingsSwitchRow(
                    title = stringResource(R.string.settings_analytics),
                    subtitle = stringResource(R.string.settings_analytics_hint),
                    checked = analyticsEnabled,
                    onCheckedChange = onAnalyticsChange
                )
                // Cambiar o retirar el consentimiento de anuncios [R-40]
                if (showAdPrivacyOptions) {
                    SettingsDivider()
                    SettingsLinkRow(
                        title = stringResource(R.string.settings_ad_privacy),
                        subtitle = stringResource(R.string.settings_ad_privacy_hint),
                        onClick = onAdPrivacyOptions
                    )
                }
            }

            // AYUDA
            SettingsSection(stringResource(R.string.settings_section_help)) {
                SettingsLinkRow(
                    title = stringResource(R.string.settings_guide),
                    subtitle = stringResource(R.string.settings_guide_hint),
                    onClick = onNavigateToGuide
                )
                SettingsDivider()
                SettingsLinkRow(
                    title = stringResource(R.string.settings_help),
                    subtitle = stringResource(R.string.settings_help_hint),
                    onClick = onNavigateToHelp
                )
                SettingsDivider()
                SettingsLinkRow(title = stringResource(R.string.settings_terms), onClick = onNavigateToTerms)
                SettingsDivider()
                SettingsLinkRow(title = stringResource(R.string.settings_privacy), onClick = onNavigateToPrivacy)
            }

            // ZONA PELIGROSA
            SettingsSection(
                title = stringResource(R.string.settings_danger_zone),
                titleColor = MaterialTheme.colorScheme.error
            ) {
                SettingsLinkRow(
                    title = stringResource(R.string.settings_delete_account),
                    subtitle = stringResource(R.string.settings_delete_account_hint),
                    titleColor = MaterialTheme.colorScheme.error,
                    onClick = onDeleteAccount
                )
            }

            // Versión: abre "Acerca de"
            Text(
                text = stringResource(R.string.settings_footer, versionName),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .combinedClickable(
                        role = Role.Button,
                        onClick = onNavigateToAbout,
                        onLongClick = onVersionLongPress
                    )
                    .padding(vertical = 12.dp)
            )
        }
}

/** Solo debug: ver la tarjeta de aviso y la pantalla de mantenimiento sin tocar Remote Config. [R-43] */
@Composable
private fun DebugNoticesDialog(onDismiss: () -> Unit) {
    val options = listOf(
        R.string.debug_notice_soon to AppNotices.Simulation.MAINTENANCE_SOON,
        R.string.debug_notice_info to AppNotices.Simulation.INFO,
        R.string.debug_notice_block to AppNotices.Simulation.BLOCK_TWO_MINUTES,
        R.string.debug_notice_now to AppNotices.Simulation.MAINTENANCE_NOW,
        R.string.debug_notice_clear to AppNotices.Simulation.NONE
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.debug_notice_title)) },
        text = {
            Column {
                options.forEach { (label, simulation) ->
                    TextButton(
                        onClick = {
                            AppNotices.simulate(simulation)
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(stringResource(label), modifier = Modifier.fillMaxWidth()) }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
        }
    )
}

/**
 * Confirmar la eliminación de la cuenta pidiendo la contraseña (o la cuenta de Google),
 * porque Firebase exige una sesión reciente para borrar el usuario. [C-06, C-11]
 */
@Composable
fun DeleteAccountDialog(
    usesPassword: Boolean,
    isDeleting: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onConfirm: (password: String) -> Unit
) {
    var password by remember { mutableStateOf("") }

    AlertDialog(
        // Mientras se borra no se puede cerrar el diálogo
        onDismissRequest = { if (!isDeleting) onDismiss() },
        icon = {
            Icon(
                Icons.Default.Warning,
                contentDescription = null,
                modifier = Modifier.size(48.dp),
                tint = MaterialTheme.colorScheme.error
            )
        },
        title = {
            Text(
                stringResource(R.string.delete_account_title),
                color = MaterialTheme.colorScheme.error
            )
        },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(stringResource(R.string.delete_account_intro))
                Spacer(modifier = Modifier.height(12.dp))

                DeletionWarningItem(stringResource(R.string.delete_account_item_data))
                DeletionWarningItem(stringResource(R.string.delete_account_item_admin))
                DeletionWarningItem(stringResource(R.string.delete_account_item_drawn))
                DeletionWarningItem(stringResource(R.string.delete_account_item_open))

                Spacer(modifier = Modifier.height(12.dp))
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Error,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.delete_account_no_recovery),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = stringResource(
                        if (usesPassword) R.string.delete_account_password_hint
                        else R.string.delete_account_google_hint
                    ),
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(modifier = Modifier.height(8.dp))
                if (usesPassword) {
                    AngelitoPasswordField(
                        value = password,
                        onValueChange = { password = it },
                        label = stringResource(R.string.delete_account_password_label),
                        enabled = !isDeleting,
                        errorText = errorMessage,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else if (errorMessage != null) {
                    Text(text = errorMessage, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(password) },
                enabled = !isDeleting && (!usesPassword || password.isNotBlank()),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error
                )
            ) {
                if (isDeleting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onError
                    )
                } else {
                    Text(stringResource(R.string.delete_account_confirm))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isDeleting) {
                Text(stringResource(R.string.delete_account_cancel))
            }
        }
    )
}

@Composable
fun DeletionWarningItem(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.error,
        modifier = Modifier.padding(vertical = 2.dp)
    )
}
