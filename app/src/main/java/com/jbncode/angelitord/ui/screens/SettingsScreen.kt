package com.jbncode.angelitord.ui.screens

import com.jbncode.angelitord.ui.components.formWidth

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Help
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jbncode.angelitord.R
import com.jbncode.angelitord.ui.components.AngelitoPasswordField
import com.jbncode.angelitord.ui.components.AppTopBar
import com.jbncode.angelitord.ui.components.needsNotificationPermission
import com.jbncode.angelitord.ui.components.openAppNotificationSettings
import com.jbncode.angelitord.ui.components.rememberNotificationPermissionRequester
import kotlinx.coroutines.launch
import com.google.firebase.auth.FirebaseAuth
import com.jbncode.angelitord.utils.hasPassword
import com.jbncode.angelitord.utils.requestGoogleIdToken
import com.jbncode.angelitord.viewmodel.SettingsUiState
import com.jbncode.angelitord.viewmodel.SettingsViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onNavigateBack: () -> Unit,
    onNavigateToAbout: () -> Unit,
    onNavigateToTerms: () -> Unit,
    onNavigateToPrivacy: () -> Unit,
    onNavigateToHelp: () -> Unit,
    onNavigateToAppearance: () -> Unit,
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val versionName = stringResource(id = com.jbncode.angelitord.R.string.app_version_name)


    // Debug: Imprimir cada vez que cambian las configuraciones
    LaunchedEffect(settings) {
        android.util.Log.d("SettingsScreen", "Settings changed: $settings")
    }

    var showClearCacheDialog by remember { mutableStateOf(false) }
    var showDeleteAccountDialog by remember { mutableStateOf(false) }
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
                snackbarHostState.showSnackbar(
                    state.message,
                    duration = SnackbarDuration.Short
                )
                viewModel.resetState()
            }
            is SettingsUiState.Error -> {
                if (showDeleteAccountDialog) {
                    deleteAccountError = state.message
                    viewModel.resetState()
                } else {
                    snackbarHostState.showSnackbar(
                        state.message,
                        duration = SnackbarDuration.Long
                    )
                    viewModel.resetState()
                }
            }
            is SettingsUiState.AccountDeleted -> {
                // El usuario ya no existe en Auth: la sesión se cerró y AngelitoApp
                // navega al login al ver currentUser == null.
                showDeleteAccountDialog = false
                viewModel.resetState()
                onNavigateBack()
            }
            else -> {}
        }
    }

    Scaffold(
        topBar = {
            AppTopBar(
                title = stringResource(R.string.settings_title),
                onNavigationClick = onNavigateBack
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .formWidth() // máximo 600 dp en tablet [R-03]
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            // SECCIÓN: NOTIFICACIONES
            SectionHeader(
                icon = Icons.Default.Notifications,
                title = stringResource(R.string.settings_notifications)
            )

            SettingsSwitchItem(
                icon = Icons.Default.NotificationsActive,
                title = stringResource(R.string.settings_push),
                subtitle = stringResource(R.string.settings_push_hint),
                checked = settings.notificationsEnabled,
                onCheckedChange = { enabled ->
                    if (enabled && context.needsNotificationPermission()) {
                        requestNotificationPermission()
                    } else {
                        viewModel.updateNotificationsSetting(enabled)
                    }
                }
            )

            SettingsSwitchItem(
                icon = Icons.Default.Vibration,
                title = stringResource(R.string.settings_vibration),
                subtitle = stringResource(R.string.settings_vibration_hint),
                checked = settings.vibrationEnabled,
                onCheckedChange = { viewModel.updateVibrationSetting(it) },
                enabled = settings.notificationsEnabled
            )

            SettingsSwitchItem(
                icon = Icons.AutoMirrored.Filled.VolumeUp,
                title = stringResource(R.string.settings_sound),
                subtitle = stringResource(R.string.settings_sound_hint),
                checked = settings.soundEnabled,
                onCheckedChange = { viewModel.updateSoundSetting(it) },
                enabled = settings.notificationsEnabled
            )

            Spacer(modifier = Modifier.height(24.dp))

            // SECCIÓN: APARIENCIA
            SectionHeader(
                icon = Icons.Default.Palette,
                title = stringResource(R.string.settings_appearance)
            )

            // Modo y tema de color en su propia pantalla [R-08, R-09]
            val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
            val colorTheme by viewModel.colorTheme.collectAsStateWithLifecycle()
            SettingsClickableItem(
                icon = Icons.Default.Palette,
                title = stringResource(R.string.settings_theme_row),
                subtitle = stringResource(
                    R.string.settings_theme_summary,
                    stringResource(colorTheme.labelRes()),
                    stringResource(themeMode.summaryRes())
                ),
                onClick = onNavigateToAppearance
            )

            Spacer(modifier = Modifier.height(24.dp))

            // SECCIÓN: PRIVACIDAD
            /*SectionHeader(
                icon = Icons.Default.Security,
                title = "Privacidad y Seguridad"
            )

            SettingsSwitchItem(
                icon = Icons.Default.Analytics,
                title = "Análisis de Uso",
                subtitle = "Ayúdanos a mejorar la app compartiendo datos de uso",
                checked = settings.analyticsEnabled,
                onCheckedChange = { viewModel.updateAnalyticsSetting(it) }
            )

            SettingsClickableItem(
                icon = Icons.Default.Lock,
                title = "Privacidad",
                subtitle = "Administrar configuración de privacidad",
                onClick = { /* TODO: Navegar a pantalla de privacidad */ }
            )

            Spacer(modifier = Modifier.height(24.dp))*/

            // SECCIÓN: ALMACENAMIENTO
            SectionHeader(
                icon = Icons.Default.Storage,
                title = stringResource(R.string.settings_storage)
            )

            SettingsClickableItem(
                icon = Icons.Default.CleaningServices,
                title = stringResource(R.string.settings_clear_cache),
                subtitle = stringResource(R.string.settings_clear_cache_hint),
                onClick = { showClearCacheDialog = true }
            )

            Spacer(modifier = Modifier.height(24.dp))

            // SECCIÓN: ACERCA DE
            SectionHeader(
                icon = Icons.Default.Info,
                title = stringResource(R.string.settings_about_section)
            )

            SettingsClickableItem(
                icon = Icons.Default.Info,
                title = stringResource(R.string.settings_about),
                subtitle = stringResource(R.string.settings_version, versionName),
                onClick = onNavigateToAbout
            )

            SettingsClickableItem(
                icon = Icons.Default.Description,
                title = stringResource(R.string.settings_terms),
                subtitle = stringResource(R.string.settings_terms_hint),
                onClick = onNavigateToTerms
            )

            SettingsClickableItem(
                icon = Icons.Default.PrivacyTip,
                title = stringResource(R.string.settings_privacy),
                subtitle = stringResource(R.string.settings_privacy_hint),
                onClick = onNavigateToPrivacy
            )

            SettingsClickableItem(
                icon = Icons.AutoMirrored.Filled.Help,
                title = stringResource(R.string.settings_help),
                subtitle = stringResource(R.string.settings_help_hint),
                onClick = onNavigateToHelp
            )

            Spacer(modifier = Modifier.height(24.dp))

            // SECCIÓN: ZONA PELIGROSA
            SectionHeader(
                icon = Icons.Default.Warning,
                title = stringResource(R.string.settings_danger_zone),
                color = MaterialTheme.colorScheme.error
            )

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp)
                ) {
                    SettingsClickableItem(
                        icon = Icons.Default.DeleteForever,
                        title = stringResource(R.string.settings_delete_account),
                        subtitle = stringResource(R.string.settings_delete_account_hint),
                        onClick = { showDeleteAccountDialog = true },
                        iconTint = MaterialTheme.colorScheme.error,
                        titleColor = MaterialTheme.colorScheme.error
                    )
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            // Información de depuración (solo en desarrollo)
            if (settings.debugModeEnabled) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.settings_debug_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(
                                R.string.settings_debug_body,
                                versionName,
                                android.os.Build.VERSION.SDK_INT
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                }
            }
        }
    }

    // Diálogo: Limpiar Caché
    if (showClearCacheDialog) {
        AlertDialog(
            onDismissRequest = { showClearCacheDialog = false },
            icon = {
                Icon(
                    Icons.Default.CleaningServices,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = { Text(stringResource(R.string.settings_clear_cache)) },
            text = {
                Text(stringResource(R.string.settings_clear_cache_body))
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.clearCache(context)
                        showClearCacheDialog = false
                    }
                ) {
                    Text(stringResource(R.string.settings_clear_cache_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearCacheDialog = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }

    // Diálogo: Eliminar Cuenta
    if (showDeleteAccountDialog) {
        // Quien entró con Google no tiene contraseña: confirma con Google [C-11]
        val usesPassword = remember { FirebaseAuth.getInstance().currentUser?.hasPassword() != false }
        DeleteAccountDialog(
            usesPassword = usesPassword,
            isDeleting = uiState is SettingsUiState.Loading,
            errorMessage = deleteAccountError,
            onDismiss = {
                showDeleteAccountDialog = false
                deleteAccountError = null
            },
            onConfirm = { password ->
                deleteAccountError = null
                if (usesPassword) {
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

@Composable
fun SectionHeader(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    color: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = color,
            modifier = Modifier.semantics { heading() }
        )
    }
    HorizontalDivider(modifier = Modifier.padding(bottom = 8.dp))
}

@Composable
fun SettingsSwitchItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (enabled)
                MaterialTheme.colorScheme.surface
            else
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        )
    ) {
        // Toda la fila es el interruptor: se toca en cualquier parte y TalkBack lee el
        // título junto con el estado [UI-08]
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .toggleable(
                    value = checked,
                    enabled = enabled,
                    role = Role.Switch,
                    onValueChange = onCheckedChange
                )
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = if (enabled)
                    MaterialTheme.colorScheme.onSurface
                else
                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = if (enabled)
                        MaterialTheme.colorScheme.onSurface
                    else
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (enabled)
                        MaterialTheme.colorScheme.onSurfaceVariant
                    else
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = null,
                enabled = enabled
            )
        }
    }
}

@Composable
fun SettingsClickableItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    iconTint: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface,
    titleColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = iconTint
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = titleColor
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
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