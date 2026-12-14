package com.jbncode.angelitord.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.text.contextmenu.data.TextContextMenuKeys
import androidx.compose.foundation.text.contextmenu.modifier.filterTextContextMenuComponents
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.firebase.auth.FirebaseAuth
import com.jbncode.angelitord.R
import com.jbncode.angelitord.models.InvitePreview
import com.jbncode.angelitord.ui.components.AngelitoCard
import com.jbncode.angelitord.ui.components.UserAvatar
import com.jbncode.angelitord.ui.components.formWidth
import com.jbncode.angelitord.utils.InviteCodes
import com.jbncode.angelitord.utils.QrScanResult
import com.jbncode.angelitord.utils.formatEventLongDay
import com.jbncode.angelitord.utils.scanInviteQr
import com.jbncode.angelitord.viewmodel.GroupUiState
import com.jbncode.angelitord.viewmodel.GroupViewModel
import com.jbncode.angelitord.viewmodel.JoinPreviewState
import android.content.Context
import kotlinx.coroutines.launch

/**
 * Unirme a un grupo (diseño `Unirse`) [E-05, E-06, E-07, R-10]:
 * - Escanear el QR con Google Code Scanner: sin permiso de cámara; acepta el enlace o el código.
 * - O escribir el código en 6 casillas (mayúsculas automáticas, ignora guiones y espacios).
 * - "Usar el código copiado" si hay uno en el portapapeles, y "Pegar código" siempre [R-36].
 * - Con los 6 caracteres, la vista previa del grupo (1 lectura) y "Solicitar unirme".
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JoinGroupScreen(
    viewModel: GroupViewModel,
    onRequestSent: () -> Unit,
    onAlreadyMember: (String) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var code by remember { mutableStateOf("") }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val clipboard = LocalClipboard.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val preview by viewModel.joinPreview.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val currentUserId = FirebaseAuth.getInstance().currentUser?.uid
    val colors = MaterialTheme.colorScheme

    // Código copiado (por ejemplo, el mensaje de invitación completo de WhatsApp) [E-05]
    var clipboardCode by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        viewModel.clearJoinPreview()
        clipboardCode = clipboard.readText(context)?.let { InviteCodes.findIn(it) }
    }

    // Llegó desde un enlace o un QR escaneado con la cámara: llenar el código [E-03]
    val linkCode by viewModel.linkInviteCode.collectAsStateWithLifecycle()
    LaunchedEffect(linkCode) {
        linkCode?.let {
            code = it
            viewModel.consumeInviteLink()
        }
    }

    // Con los 6 caracteres, buscar la vista previa (1 lectura)
    LaunchedEffect(code) {
        if (InviteCodes.isValid(code)) {
            focusManager.clearFocus()
            viewModel.loadJoinPreview(code)
        } else {
            viewModel.clearJoinPreview()
        }
    }

    LaunchedEffect(uiState) {
        when (val state = uiState) {
            is GroupUiState.JoinRequestSent -> {
                viewModel.resetState()
                onRequestSent()
            }
            is GroupUiState.AlreadyMember -> {
                viewModel.resetState()
                onAlreadyMember(state.groupId)
            }
            is GroupUiState.Error -> {
                snackbarHostState.showSnackbar(message = state.message, duration = SnackbarDuration.Long)
                viewModel.resetState()
            }
            else -> {}
        }
    }

    val pasteNone = stringResource(R.string.join_paste_none)
    // "Pegar código": acepta el código (con o sin guion), un enlace o el mensaje completo [R-36]
    val pasteFromClipboard: () -> Unit = {
        scope.launch {
            val pasted = clipboard.readText(context)?.let(::codeFromPastedText)
            if (pasted != null) code = pasted else snackbarHostState.showSnackbar(pasteNone)
        }
    }

    val notInvite = stringResource(R.string.scan_not_invite)
    val scanFailed = stringResource(R.string.scan_failed)
    val openScanner: () -> Unit = {
        scope.launch {
            when (val result = scanInviteQr(context)) {
                is QrScanResult.Code -> code = result.code
                QrScanResult.NotAnInvite -> snackbarHostState.showSnackbar(notInvite)
                is QrScanResult.Failed -> snackbarHostState.showSnackbar(scanFailed, duration = SnackbarDuration.Long)
                QrScanResult.Cancelled -> Unit
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.join_title), fontSize = 20.sp, fontWeight = FontWeight.Medium) },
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
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(padding)
                // El teclado no tapa el campo del código [UI-02]
                .consumeWindowInsets(padding)
                .imePadding()
                .formWidth() // máximo 600 dp en tablet [R-03]
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            ScanCard(enabled = uiState !is GroupUiState.Loading, onScan = openScanner)

            Row(verticalAlignment = Alignment.CenterVertically) {
                HorizontalDivider(Modifier.weight(1f), color = colors.outlineVariant)
                Text(
                    stringResource(R.string.join_or_type),
                    fontSize = 13.sp,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
                HorizontalDivider(Modifier.weight(1f), color = colors.outlineVariant)
            }

            CodeBoxesField(
                code = code,
                onCodeChange = { code = it },
                enabled = uiState !is GroupUiState.Loading,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )

            // El código detectado al abrir; si no hay, "Pegar código" lee el portapapeles al tocarlo [R-36]
            val detected = clipboardCode
            if (detected != null && detected != code) {
                PasteButton(
                    onClick = { code = detected },
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
            } else {
                TextButton(
                    onClick = pasteFromClipboard,
                    enabled = uiState !is GroupUiState.Loading,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Outlined.ContentPaste, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.join_paste_code), fontSize = 14.sp, fontWeight = FontWeight.Medium)
                }
            }

            // Vista previa del grupo [E-06]
            when (val state = preview) {
                is JoinPreviewState.Loading -> Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(12.dp))
                    Text(stringResource(R.string.join_searching), color = colors.onSurfaceVariant)
                }
                is JoinPreviewState.NotFound -> InfoCard(text = stringResource(R.string.join_not_found), isError = true)
                is JoinPreviewState.Failed -> InfoCard(text = state.message, isError = true)
                is JoinPreviewState.Found -> GroupPreviewCard(
                    preview = state.preview,
                    isJoining = uiState is GroupUiState.Loading,
                    onJoin = {
                        if (currentUserId != null) viewModel.requestToJoin(state.code, state.preview, currentUserId)
                    }
                )
                JoinPreviewState.Idle -> InfoCard(
                    title = stringResource(R.string.join_help_title),
                    text = stringResource(R.string.join_help_body)
                )
            }
        }
    }
}

/** "Escanear código QR" en la tarjeta resaltada (es la forma más fácil de entrar). */
@Composable
private fun ScanCard(enabled: Boolean, onScan: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(colors.primaryContainer)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.primary),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.QrCodeScanner, null, tint = colors.onPrimary, modifier = Modifier.size(26.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    stringResource(R.string.scan_title),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Medium,
                    color = colors.onPrimaryContainer,
                    modifier = Modifier.semantics { heading() }
                )
                Text(
                    stringResource(R.string.scan_body),
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    color = colors.onPrimaryContainer
                )
            }
        }
        Button(
            onClick = onScan,
            enabled = enabled,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Text(stringResource(R.string.scan_button), fontSize = 15.sp, fontWeight = FontWeight.Medium)
        }
    }
}

/** Texto del portapapeles (o null si está vacío o no es texto). */
private suspend fun Clipboard.readText(context: Context): String? =
    getClipEntry()?.clipData
        ?.takeIf { it.itemCount > 0 }
        ?.getItemAt(0)
        ?.coerceToText(context)
        ?.toString()
        ?.takeIf { it.isNotBlank() }

/**
 * Código dentro de lo que pegó la persona: enlace de invitación, mensaje completo o el
 * código solo ("k7p qx4"). Solo normaliza textos cortos, para no inventar un código
 * con las letras de un mensaje cualquiera.
 */
private fun codeFromPastedText(text: String): String? =
    InviteCodes.findIn(text)
        ?: InviteCodes.normalize(text).takeIf { InviteCodes.isValid(it) && text.trim().length <= 12 }

/** "Usar el código copiado": botón pequeño tonal. */
@Composable
private fun PasteButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, colors.outlineVariant),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = colors.surfaceContainerLow),
        contentPadding = PaddingValues(horizontal = 12.dp),
        modifier = modifier.heightIn(min = 40.dp)
    ) {
        Icon(Icons.Outlined.ContentCopy, null, tint = colors.onSurfaceVariant, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(8.dp))
        Text(stringResource(R.string.join_use_copied), fontSize = 13.sp, fontWeight = FontWeight.Medium, color = colors.onSurfaceVariant)
    }
}

/**
 * Un solo campo de texto (para que pegar funcione) dibujado como 6 casillas K 7 P – Q X 4:
 * 42×54 dp, radio 12, borde 1.5 dp `outline`; la casilla actual con 2 dp `primary`.
 *
 * El campo real (`innerTextField`) se coloca encima de las casillas, invisible: tiene que
 * estar en pantalla para que el menú de copiar/pegar sepa dónde mostrarse [R-36].
 * El `TextFieldValue` vive en el estado (no se crea en cada recomposición) para no perder
 * la selección ni el menú de pegar.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CodeBoxesField(
    code: String,
    onCodeChange: (String) -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    val focusRequester = remember { FocusRequester() }
    // Las letras no crecen con la letra del teléfono: deben caber 6 casillas en 360 dp [UI-08]
    val charSize = with(LocalDensity.current) { 22.dp.toSp() }

    var fieldValue by remember { mutableStateOf(TextFieldValue(code, TextRange(code.length))) }
    // El código cambió desde fuera (QR, enlace, "Pegar código"): poner el cursor al final
    LaunchedEffect(code) {
        if (fieldValue.text != code) fieldValue = TextFieldValue(code, TextRange(code.length))
    }

    val label = stringResource(R.string.join_code_field)
    BasicTextField(
        value = fieldValue,
        onValueChange = { new ->
            val normalized = InviteCodes.normalize(new.text)
            fieldValue = if (normalized == new.text) new else TextFieldValue(normalized, TextRange(normalized.length))
            if (normalized != code) onCodeChange(normalized)
        },
        enabled = enabled,
        singleLine = true,
        cursorBrush = SolidColor(Color.Transparent),
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Characters,
            keyboardType = KeyboardType.Ascii,
            autoCorrectEnabled = false,
            imeAction = ImeAction.Done
        ),
        modifier = modifier
            .focusRequester(focusRequester)
            // Sin "Autocompletar" en el menú de texto: en este campo invisible, Android 15+
            // cerraba la app ("LayoutNode should be attached to an owner" en requestAutofill).
            // Un código de invitación nunca se autocompleta; pegar sigue funcionando [R-45]
            .filterTextContextMenuComponents { it.key != TextContextMenuKeys.AutofillKey }
            .semantics { contentDescription = label },
        decorationBox = { innerTextField ->
            Box {
                CodeBoxes(code = code, charSize = charSize)
                // El campo real, del tamaño de las casillas pero invisible
                Box(
                    Modifier
                        .matchParentSize()
                        .alpha(0f)
                ) {
                    innerTextField()
                }
            }
        }
    )
}

@Composable
private fun CodeBoxes(code: String, charSize: TextUnit) {
    val colors = MaterialTheme.colorScheme
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(InviteCodes.LENGTH) { index ->
            if (index == 3) {
                Box(
                    Modifier
                        .padding(horizontal = 2.dp)
                        .size(width = 10.dp, height = 2.dp)
                        .background(colors.outline)
                        .clearAndSetSemantics {}
                )
            }
            val isCurrent = index == code.length
            val shape = RoundedCornerShape(12.dp)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(width = 42.dp, height = 54.dp)
                    .clip(shape)
                    .background(colors.surfaceContainerLowest)
                    .border(if (isCurrent) 2.dp else 1.5.dp, if (isCurrent) colors.primary else colors.outline, shape)
            ) {
                Text(
                    text = code.getOrNull(index)?.toString().orEmpty(),
                    fontSize = charSize,
                    fontWeight = FontWeight.Medium,
                    color = colors.onSurface
                )
            }
        }
    }
}

/** Vista previa del grupo antes de pedir entrar (diseño `Unirse`). */
@Composable
private fun GroupPreviewCard(
    preview: InvitePreview,
    isJoining: Boolean,
    onJoin: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val members = pluralStringResource(R.plurals.join_preview_members, preview.memberCount, preview.memberCount)
    AngelitoCard(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            UserAvatar(name = preview.adminName.ifBlank { preview.groupName }, uid = preview.groupId, size = 44.dp)
            Spacer(Modifier.width(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(preview.groupName, fontSize = 17.sp, fontWeight = FontWeight.Medium, color = colors.onSurface)
                Text(
                    text = if (preview.adminName.isNotBlank()) stringResource(R.string.join_preview_admin_members, preview.adminName, members)
                    else members,
                    fontSize = 13.sp,
                    color = colors.onSurfaceVariant
                )
            }
        }
        preview.eventDate?.let { date ->
            Text(stringResource(R.string.join_preview_exchange, formatEventLongDay(date)), fontSize = 13.sp, color = colors.onSurfaceVariant)
        }
        if (!preview.acceptingMembers) {
            Text(stringResource(R.string.join_preview_closed), fontSize = 14.sp, color = colors.error)
        } else {
            Button(
                onClick = onJoin,
                enabled = !isJoining,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                if (isJoining) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = colors.onPrimary)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.join_joining))
                } else {
                    Text(stringResource(R.string.join_button), fontSize = 15.sp, fontWeight = FontWeight.Medium)
                }
            }
            Text(
                text = if (preview.adminName.isNotBlank()) {
                    stringResource(R.string.join_request_hint_named, preview.adminName.substringBefore(' '))
                } else stringResource(R.string.join_request_hint),
                fontSize = 12.sp,
                lineHeight = 17.sp,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun InfoCard(text: String, title: String? = null, isError: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    if (isError) {
        Text(
            text = text,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            color = colors.onErrorContainer,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(colors.errorContainer)
                .padding(16.dp)
        )
    } else {
        AngelitoCard(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (title != null) {
                Text(title, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = colors.onSurface)
            }
            Text(text, fontSize = 13.sp, lineHeight = 19.sp, color = colors.onSurfaceVariant)
        }
    }
}

