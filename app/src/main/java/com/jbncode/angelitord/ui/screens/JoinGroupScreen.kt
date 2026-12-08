package com.jbncode.angelitord.ui.screens

import com.jbncode.angelitord.ui.components.formWidth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Group
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.firebase.auth.FirebaseAuth
import com.jbncode.angelitord.R
import com.jbncode.angelitord.models.InvitePreview
import com.jbncode.angelitord.utils.InviteCodes
import com.jbncode.angelitord.utils.formatEventDate
import com.jbncode.angelitord.viewmodel.GroupUiState
import com.jbncode.angelitord.viewmodel.GroupViewModel
import com.jbncode.angelitord.viewmodel.JoinPreviewState

/**
 * Solicitar entrada con un código de 6 caracteres. [E-05, E-06, E-07]
 * - 6 casillas, mayúsculas automáticas, ignora guiones y espacios.
 * - Detecta un código copiado y ofrece pegarlo.
 * - Al completar los 6 caracteres muestra la vista previa del grupo antes de solicitar.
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
    val focusManager = LocalFocusManager.current
    val clipboard = LocalClipboardManager.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val preview by viewModel.joinPreview.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val currentUserId = FirebaseAuth.getInstance().currentUser?.uid

    // Código copiado (por ejemplo, el mensaje de invitación completo de WhatsApp) [E-05]
    var clipboardCode by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        viewModel.clearJoinPreview()
        clipboardCode = clipboard.getText()?.text?.let { InviteCodes.findIn(it) }
    }

    // Llegó desde un enlace o un QR: llenar el código [E-03]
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
                snackbarHostState.showSnackbar(
                    message = state.message,
                    duration = SnackbarDuration.Long
                )
                viewModel.resetState()
            }
            else -> {}
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.join_title)) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.common_back))
                    }
                }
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
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Default.Group,
                contentDescription = null,
                modifier = Modifier.size(72.dp),
                tint = MaterialTheme.colorScheme.primary
            )

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = stringResource(R.string.join_subtitle),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(24.dp))

            CodeBoxesField(
                code = code,
                onCodeChange = { code = it },
                enabled = uiState !is GroupUiState.Loading
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Pegar: el código detectado al abrir, o lo que haya en el portapapeles
            val detected = clipboardCode
            if (detected != null && detected != code) {
                AssistChip(
                    onClick = { code = detected },
                    label = { Text(stringResource(R.string.join_paste_detected, InviteCodes.format(detected))) },
                    leadingIcon = { Icon(Icons.Default.ContentPaste, contentDescription = null) }
                )
            } else if (code.isEmpty()) {
                TextButton(onClick = {
                    clipboard.getText()?.text
                        ?.let { InviteCodes.findIn(it) ?: InviteCodes.normalize(it) }
                        ?.let { code = it }
                }) {
                    Icon(Icons.Default.ContentPaste, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.join_paste))
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Vista previa del grupo [E-06]
            when (val state = preview) {
                is JoinPreviewState.Loading -> {
                    CircularProgressIndicator()
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(stringResource(R.string.join_searching))
                }
                is JoinPreviewState.NotFound -> InfoCard(
                    text = stringResource(R.string.join_not_found),
                    isError = true
                )
                is JoinPreviewState.Failed -> InfoCard(text = state.message, isError = true)
                is JoinPreviewState.Found -> GroupPreviewCard(
                    preview = state.preview,
                    isJoining = uiState is GroupUiState.Loading,
                    onJoin = {
                        if (currentUserId != null) {
                            viewModel.requestToJoin(state.code, state.preview, currentUserId)
                        }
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

/**
 * Un solo campo de texto (para que pegar funcione) dibujado como 6 casillas K 7 P - Q X 4.
 */
@Composable
private fun CodeBoxesField(
    code: String,
    onCodeChange: (String) -> Unit,
    enabled: Boolean
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    val label = stringResource(R.string.join_code_field)
    BasicTextField(
        value = TextFieldValue(code, selection = TextRange(code.length)),
        onValueChange = { onCodeChange(InviteCodes.normalize(it.text)) },
        enabled = enabled,
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Characters,
            keyboardType = KeyboardType.Ascii,
            autoCorrectEnabled = false,
            imeAction = ImeAction.Done
        ),
        modifier = Modifier
            .focusRequester(focusRequester)
            .semantics { contentDescription = label },
        decorationBox = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(InviteCodes.LENGTH) { index ->
                    if (index == 3) {
                        Text(
                            "–",
                            style = MaterialTheme.typography.headlineMedium,
                            modifier = Modifier.clearAndSetSemantics {}
                        )
                    }
                    val char = code.getOrNull(index)
                    val isCurrent = index == code.length
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(
                            width = if (isCurrent) 2.dp else 1.dp,
                            color = if (isCurrent) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outline
                        ),
                        // Tamaño mínimo: con letra grande la casilla crece [UI-08]
                        modifier = Modifier.sizeIn(minWidth = 44.dp, minHeight = 56.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        ) {
                            Text(
                                text = char?.toString().orEmpty(),
                                fontSize = 26.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    )
}

@Composable
private fun GroupPreviewCard(
    preview: InvitePreview,
    isJoining: Boolean,
    onJoin: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = preview.groupName,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            if (preview.adminName.isNotBlank()) {
                Text(stringResource(R.string.join_preview_organizer, preview.adminName))
            }
            Text(
                pluralStringResource(
                    R.plurals.join_preview_members,
                    preview.memberCount,
                    preview.memberCount
                )
            )
            preview.eventDate?.let { date ->
                Text(
                    stringResource(
                        R.string.join_preview_date,
                        formatEventDate(date)
                    )
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (!preview.acceptingMembers) {
                Text(
                    text = stringResource(R.string.join_preview_closed),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium
                )
            } else {
                Text(
                    text = stringResource(R.string.join_request_hint),
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = onJoin,
                    enabled = !isJoining,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                ) {
                    if (isJoining) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.join_joining))
                    } else {
                        Text(stringResource(R.string.join_button))
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoCard(text: String, title: String? = null, isError: Boolean = false) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (isError) MaterialTheme.colorScheme.errorContainer
            else MaterialTheme.colorScheme.secondaryContainer
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            if (title != null) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }
            Text(text = text, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
