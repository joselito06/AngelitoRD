package com.jbncode.angelitord.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import android.os.Build
import kotlinx.coroutines.launch
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.firebase.auth.FirebaseAuth
import com.jbncode.angelitord.R
import com.jbncode.angelitord.ui.components.QrCode
import com.jbncode.angelitord.ui.components.formWidth
import com.jbncode.angelitord.ui.theme.cardBorder
import com.jbncode.angelitord.utils.InviteCodes
import com.jbncode.angelitord.utils.ShareHelper
import com.jbncode.angelitord.viewmodel.GroupUiState
import com.jbncode.angelitord.viewmodel.GroupViewModel

/**
 * Invitar al grupo (diseño `Invitar`) [E-02, E-04, E-14, E-16, R-10]: QR del enlace, código con
 * "Copiar", WhatsApp, otra app, copiar enlace y generar código nuevo. Usa el grupo que ya
 * está abierto en el detalle: 0 lecturas. Con el grupo bloqueado no hay QR (nadie puede entrar).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InviteScreen(
    groupId: String,
    viewModel: GroupViewModel,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val group by viewModel.currentGroup.collectAsStateWithLifecycle()
    val members by viewModel.groupMembers.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showRegenerateDialog by rememberSaveable { mutableStateOf(false) }
    val currentUserId = FirebaseAuth.getInstance().currentUser?.uid
    val current = group?.takeIf { it.groupId == groupId }
    val code = current?.inviteCode.orEmpty()
    val adminName = members.find { it.userId == current?.adminId }?.name
        ?: stringResource(R.string.detail_admin_fallback)

    val copiedCode = stringResource(R.string.invite_code_copied)
    val copiedLink = stringResource(R.string.invite_link_copied)
    val scope = rememberCoroutineScope()
    // Aviso corto al copiar. Android 13+ ya muestra su propio aviso del sistema.
    val showCopied: (String) -> Unit = { message ->
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            scope.launch { snackbarHostState.showSnackbar(message) }
        }
    }
    LaunchedEffect(uiState) {
        val state = uiState
        if (state is GroupUiState.InviteCodeRegenerated) {
            snackbarHostState.showSnackbar(
                context.getString(R.string.invite_code_regenerated, InviteCodes.format(state.code)),
                duration = SnackbarDuration.Long
            )
            viewModel.resetState()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.invite_title), fontSize = 20.sp, fontWeight = FontWeight.Medium) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = stringResource(R.string.common_back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.surface)
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        if (current == null || code.isBlank()) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .formWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // QR + código
            val shape = RoundedCornerShape(20.dp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(colors.surfaceContainerLow)
                    .border(1.dp, colors.cardBorder, shape)
                    .padding(horizontal = 16.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (!current.isLocked) {
                    // El QR siempre en blanco y negro para que la cámara lo lea, también en modo oscuro
                    Box(
                        Modifier
                            .size(210.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(androidx.compose.ui.graphics.Color.White)
                            .padding(14.dp)
                    ) {
                        QrCode(
                            text = ShareHelper.inviteLink(code),
                            contentDescription = stringResource(R.string.invite_qr_description),
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Text(
                        stringResource(R.string.invite_qr_scan_hint),
                        fontSize = 13.sp,
                        color = colors.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                } else {
                    Text(
                        stringResource(R.string.detail_locked_body),
                        fontSize = 14.sp,
                        color = colors.error,
                        textAlign = TextAlign.Center
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.surfaceContainerLowest)
                        .border(1.dp, colors.cardBorder, RoundedCornerShape(14.dp))
                        .padding(start = 16.dp, end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}) {
                        Text(stringResource(R.string.invite_code_short), fontSize = 11.sp, color = colors.onSurfaceVariant)
                        Text(
                            InviteCodes.format(code),
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 3.sp,
                            color = colors.onSurface
                        )
                    }
                    Button(
                        onClick = {
                            ShareHelper.copyToClipboard(context, code)
                            showCopied(copiedCode)
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.primaryContainer,
                            contentColor = colors.onPrimaryContainer
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp),
                        modifier = Modifier.heightIn(min = 40.dp)
                    ) {
                        Text(stringResource(R.string.invite_copy), fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }

            // WhatsApp, en verde (muy usado en RD)
            Button(
                onClick = { ShareHelper.shareViaWhatsApp(context, null, current.groupName, adminName, code) },
                colors = ButtonDefaults.buttonColors(containerColor = colors.secondary, contentColor = colors.onSecondary),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
            ) {
                Icon(Icons.AutoMirrored.Outlined.Chat, null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Text(stringResource(R.string.invite_whatsapp), fontSize = 16.sp, fontWeight = FontWeight.Medium)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SecondaryButton(stringResource(R.string.invite_other_app), Modifier.weight(1f)) {
                    ShareHelper.shareInvitation(context, current.groupName, adminName, code)
                }
                SecondaryButton(stringResource(R.string.invite_copy_link), Modifier.weight(1f)) {
                    ShareHelper.copyInviteLink(context, code)
                    showCopied(copiedLink)
                }
            }

            // Código nuevo [E-14]: solo el admin
            if (current.adminId == currentUserId) {
                HorizontalDivider(color = colors.outlineVariant)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(
                        onClick = { showRegenerateDialog = true },
                        colors = ButtonDefaults.textButtonColors(contentColor = colors.error),
                        contentPadding = PaddingValues(horizontal = 4.dp),
                        modifier = Modifier.heightIn(min = 44.dp)
                    ) {
                        Icon(Icons.Default.Refresh, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.invite_code_regenerate), fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    }
                    Text(
                        stringResource(R.string.invite_regenerate_hint),
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }
        }
    }

    if (showRegenerateDialog && currentUserId != null) {
        AlertDialog(
            onDismissRequest = { showRegenerateDialog = false },
            title = { Text(stringResource(R.string.invite_code_regenerate_title)) },
            text = { Text(stringResource(R.string.invite_code_regenerate_body)) },
            confirmButton = {
                Button(onClick = {
                    showRegenerateDialog = false
                    viewModel.regenerateInviteCode(groupId, currentUserId)
                }) { Text(stringResource(R.string.invite_code_regenerate_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { showRegenerateDialog = false }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
    }
}

/** Botón secundario de 48 dp con contorno `outline` y texto `primary` (Otra app, Copiar enlace). */
@Composable
private fun SecondaryButton(text: String, modifier: Modifier, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shape = CircleShape,
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Text(text, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.primary)
    }
}

