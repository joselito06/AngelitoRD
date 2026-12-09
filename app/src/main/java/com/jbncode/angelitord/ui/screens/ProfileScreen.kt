package com.jbncode.angelitord.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.firebase.auth.FirebaseAuth
import com.jbncode.angelitord.R
import com.jbncode.angelitord.models.AngelitoGroup
import com.jbncode.angelitord.models.GroupStatus
import com.jbncode.angelitord.repository.MAX_USER_NAME
import com.jbncode.angelitord.ui.components.AngelitoCard
import com.jbncode.angelitord.ui.components.AngelitoPasswordField
import com.jbncode.angelitord.ui.components.AngelitoTextField
import com.jbncode.angelitord.ui.components.AppTopBar
import com.jbncode.angelitord.ui.components.SettingsDivider
import com.jbncode.angelitord.ui.components.SettingsLinkRow
import com.jbncode.angelitord.ui.components.formWidth
import com.jbncode.angelitord.ui.theme.cardBorder
import com.jbncode.angelitord.utils.hasPassword
import com.jbncode.angelitord.utils.initialsOf
import com.jbncode.angelitord.viewmodel.ProfileUiState
import com.jbncode.angelitord.viewmodel.ProfileViewModel
import java.util.Calendar

/**
 * Mi perfil (diseño `Perfil`) [R-05]: avatar con iniciales, nombre, correo y "Verificado";
 * tres cifras calculadas con la lista de grupos que la app ya tiene en memoria ([groups]):
 * 0 lecturas nuevas. El nombre se cambia en el mismo campo con "Guardar".
 *
 * @param groups los grupos que ya recibió la lista (null si todavía no llegaron).
 * @param openChangePassword abrir "Cambiar contraseña" al entrar (desde Configuración).
 */
@Composable
fun ProfileScreen(
    viewModel: ProfileViewModel,
    groups: List<AngelitoGroup>?,
    onNavigateBack: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
    openChangePassword: Boolean = false
) {
    val currentUser = remember { FirebaseAuth.getInstance().currentUser }
    val userInfo by viewModel.userInfo.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    // Quien entró con Google no tiene contraseña [C-11]
    val usesPassword = currentUser?.hasPassword() == true

    var showChangePasswordDialog by rememberSaveable { mutableStateOf(openChangePassword && usesPassword) }
    val savedName = userInfo?.name.orEmpty()
    var name by rememberSaveable(savedName) { mutableStateOf(savedName) }

    LaunchedEffect(currentUser?.uid) {
        currentUser?.uid?.let { viewModel.loadUserInfo(it) } // no vuelve a leer si ya está [P-03]
    }

    LaunchedEffect(uiState) {
        when (val state = uiState) {
            is ProfileUiState.UpdateSuccess -> {
                showChangePasswordDialog = false
                snackbarHostState.showSnackbar(state.message, duration = SnackbarDuration.Short)
                viewModel.resetState()
            }
            is ProfileUiState.Error -> {
                snackbarHostState.showSnackbar(state.message, duration = SnackbarDuration.Long)
                viewModel.resetState()
            }
            else -> {}
        }
    }

    Scaffold(
        topBar = {
            AppTopBar(
                title = stringResource(R.string.profile_title),
                onNavigationClick = onNavigateBack,
                navigationIcon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                useStyledTitle = false,
                actions = {
                    IconButton(onClick = onNavigateToSettings) {
                        Icon(Icons.Outlined.Settings, contentDescription = stringResource(R.string.profile_settings))
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        val memberSince = remember(userInfo?.createdAt) {
            val millis = userInfo?.createdAt?.takeIf { it > 0 }
                ?: currentUser?.metadata?.creationTimestamp
            millis?.let { Calendar.getInstance().apply { timeInMillis = it }.get(Calendar.YEAR) }
        }
        ProfileContent(
            savedName = savedName,
            email = currentUser?.email.orEmpty(),
            verified = currentUser?.isEmailVerified == true,
            // Cifras: de la lista en memoria, sin consultas [P-03]
            totalGroups = groups?.size,
            drawnGroups = groups?.count { it.status != GroupStatus.PENDING && it.status != GroupStatus.READY },
            memberSince = memberSince,
            name = name,
            onNameChange = { name = it.take(MAX_USER_NAME) },
            nameEnabled = userInfo != null,
            isSaving = uiState is ProfileUiState.Loading,
            onSaveName = { currentUser?.uid?.let { viewModel.updateUserName(it, name.trim()) } },
            usesPassword = usesPassword,
            onChangePassword = { showChangePasswordDialog = true },
            onNavigateToSettings = onNavigateToSettings,
            onSignOut = onSignOut,
            modifier = modifier.padding(padding)
        )
    }

    if (showChangePasswordDialog) {
        ChangePasswordDialog(
            onDismiss = { showChangePasswordDialog = false },
            onConfirm = { current, new, confirm -> viewModel.changePassword(current, new, confirm) },
            isLoading = uiState is ProfileUiState.Loading
        )
    }
}

/** Contenido de Mi perfil sin ViewModel (así también se puede ver en las vistas previas). */
@Composable
fun ProfileContent(
    savedName: String,
    email: String,
    verified: Boolean,
    totalGroups: Int?,
    drawnGroups: Int?,
    memberSince: Int?,
    name: String,
    onNameChange: (String) -> Unit,
    nameEnabled: Boolean,
    isSaving: Boolean,
    onSaveName: () -> Unit,
    usesPassword: Boolean,
    onChangePassword: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .formWidth() // máximo 600 dp en tablet [R-03]
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            val colors = MaterialTheme.colorScheme
            val focusManager = LocalFocusManager.current
            ProfileHeader(name = savedName, email = email, verified = verified)

            val total = totalGroups
            val drawn = drawnGroups
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatTile(
                    value = total?.toString() ?: "…",
                    label = pluralStringResource(R.plurals.profile_stat_groups, total ?: 2),
                    modifier = Modifier.weight(1f)
                )
                StatTile(
                    value = drawn?.toString() ?: "…",
                    label = pluralStringResource(R.plurals.profile_stat_drawn, drawn ?: 2),
                    modifier = Modifier.weight(1f)
                )
                StatTile(
                    value = memberSince?.toString() ?: "…",
                    label = stringResource(R.string.profile_stat_member_since),
                    modifier = Modifier.weight(1f)
                )
            }

            // Nombre con "Guardar" dentro del campo
            val canSave = !isSaving && name.trim().isNotEmpty() && name.trim() != savedName
            val save = {
                focusManager.clearFocus()
                onSaveName()
            }
            AngelitoTextField(
                value = name,
                onValueChange = onNameChange,
                label = stringResource(R.string.profile_your_name),
                supportingText = stringResource(R.string.profile_name_help),
                enabled = nameEnabled,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = { if (canSave) save() else focusManager.clearFocus() }),
                trailing = {
                    Button(
                        onClick = { save() },
                        enabled = canSave,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.primaryContainer,
                            contentColor = colors.onPrimaryContainer,
                            // Sin cambios: el mismo botón del diseño, con el texto atenuado
                            disabledContainerColor = colors.primaryContainer,
                            disabledContentColor = colors.onPrimaryContainer.copy(alpha = 0.45f)
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp),
                        modifier = Modifier
                            .padding(end = 2.dp)
                            .heightIn(min = 40.dp)
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = colors.onPrimaryContainer,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Text(stringResource(R.string.common_save), fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )

            AngelitoCard {
                if (usesPassword) {
                    SettingsLinkRow(
                        title = stringResource(R.string.profile_change_password),
                        onClick = onChangePassword
                    )
                    SettingsDivider()
                }
                SettingsLinkRow(
                    title = stringResource(R.string.profile_settings),
                    onClick = onNavigateToSettings
                )
            }

            OutlinedButton(
                onClick = onSignOut,
                shape = CircleShape,
                border = BorderStroke(1.dp, colors.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                Text(
                    stringResource(R.string.menu_sign_out),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = colors.primary
                )
            }
        }
}

/** Avatar de 84 dp con iniciales, nombre (22 sp) y correo con el chip "Verificado". */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProfileHeader(name: String, email: String, verified: Boolean) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(84.dp)
                .background(colors.primary, CircleShape)
                .clearAndSetSemantics {}
        ) {
            // Las iniciales no crecen con la letra del teléfono: no cabrían en el círculo
            Text(
                text = if (name.isBlank()) "" else initialsOf(name),
                color = colors.onPrimary,
                fontSize = with(LocalDensity.current) { 30.dp.toSp() },
                fontWeight = FontWeight.Medium
            )
        }
        Text(
            text = name.ifBlank { "…" },
            fontSize = 22.sp,
            fontWeight = FontWeight.Medium,
            color = colors.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .padding(top = 6.dp)
                .semantics { heading() }
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            itemVerticalAlignment = Alignment.CenterVertically
        ) {
            Text(email, fontSize = 14.sp, color = colors.onSurfaceVariant)
            if (verified) {
                Text(
                    text = stringResource(R.string.profile_verified),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = colors.onSecondaryContainer,
                    modifier = Modifier
                        .background(colors.secondaryContainer, RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
    }
}

/** Cifra del perfil: tarjeta tonal de radio 14 dp, valor 20 sp/500 y etiqueta 12 sp. */
@Composable
private fun StatTile(value: String, label: String, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .fillMaxHeight()
            .background(colors.surfaceContainerLow, RoundedCornerShape(14.dp))
            .border(1.dp, colors.cardBorder, RoundedCornerShape(14.dp))
            .padding(12.dp)
            // TalkBack lo lee de una vez: "4 grupos" [UI-08]
            .semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(value, fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.Medium, color = colors.onSurface)
        Text(label, fontSize = 12.sp, lineHeight = 16.sp, color = colors.onSurfaceVariant)
    }
}

@Composable
fun ChangePasswordDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String, String) -> Unit,
    isLoading: Boolean
) {
    var currentPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.profile_change_password)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AngelitoPasswordField(
                    value = currentPassword,
                    onValueChange = { currentPassword = it },
                    label = stringResource(R.string.profile_current_password),
                    enabled = !isLoading,
                    imeAction = ImeAction.Next,
                    modifier = Modifier.fillMaxWidth()
                )
                AngelitoPasswordField(
                    value = newPassword,
                    onValueChange = { newPassword = it },
                    label = stringResource(R.string.profile_new_password),
                    enabled = !isLoading,
                    imeAction = ImeAction.Next,
                    modifier = Modifier.fillMaxWidth()
                )
                AngelitoPasswordField(
                    value = confirmPassword,
                    onValueChange = { confirmPassword = it },
                    label = stringResource(R.string.signup_confirm_password),
                    errorText = if (confirmPassword.isNotEmpty() && confirmPassword != newPassword) {
                        stringResource(R.string.auth_passwords_mismatch)
                    } else null,
                    enabled = !isLoading,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(currentPassword, newPassword, confirmPassword) },
                enabled = currentPassword.isNotBlank() &&
                    newPassword.isNotBlank() &&
                    confirmPassword.isNotBlank() &&
                    !isLoading
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Text(stringResource(R.string.profile_change))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isLoading) {
                Text(stringResource(R.string.common_cancel))
            }
        }
    )
}
