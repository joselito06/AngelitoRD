package com.jbncode.angelitord.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jbncode.angelitord.R
import com.jbncode.angelitord.ui.components.AngelitoTextField
import com.jbncode.angelitord.ui.components.ForgotPasswordDialog
import com.jbncode.angelitord.ui.components.GoogleSignInButton
import com.jbncode.angelitord.ui.components.rememberGoogleSignInAvailable
import com.jbncode.angelitord.viewmodel.AuthState
import com.jbncode.angelitord.viewmodel.AuthViewModel

/** Pestañas de la pantalla de la cuenta. */
enum class AuthTab { SignIn, SignUp }

/**
 * Entrar y Crear cuenta en una sola pantalla con pestañas arriba. [R-01]
 * Diseño: `docs/diseno/pantallas/Main.png` y `CrearCuenta.png` (medidas en `html/`).
 *
 * En un teléfono de 360×640 todo se ve sin deslizar, con "Continuar con Google" arriba
 * del formulario. Con letra grande o con el teclado abierto se puede desplazar.
 */
@Composable
fun LoginScreen(
    viewModel: AuthViewModel,
    onLoginSuccess: () -> Unit,
    onNavigateToTerms: () -> Unit,
    onNavigateToPrivacy: () -> Unit,
    initialTab: AuthTab = AuthTab.SignIn
) {
    var tab by rememberSaveable { mutableStateOf(initialTab) }
    var name by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var showForgotPasswordDialog by remember { mutableStateOf(false) }

    val authState by viewModel.authState.collectAsState()
    val isLoading = authState is AuthState.Loading
    val focusManager = LocalFocusManager.current
    val snackbarHostState = remember { SnackbarHostState() }
    val googleAvailable = rememberGoogleSignInAvailable()

    LaunchedEffect(authState) {
        when (val state = authState) {
            is AuthState.Success -> {
                onLoginSuccess()
                viewModel.resetAuthState()
            }
            is AuthState.PasswordResetSent -> {
                snackbarHostState.showSnackbar(state.message, duration = SnackbarDuration.Long)
                viewModel.resetAuthState()
            }
            is AuthState.Error -> {
                snackbarHostState.showSnackbar(state.message, duration = SnackbarDuration.Long)
                viewModel.resetAuthState()
            }
            else -> {}
        }
    }

    val submit = {
        focusManager.clearFocus()
        when (tab) {
            AuthTab.SignIn -> viewModel.signIn(email, password)
            AuthTab.SignUp -> viewModel.signUp(name, email, password)
        }
    }

    Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { padding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                // El teclado no tapa los campos [UI-02]
                .consumeWindowInsets(padding)
                .imePadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            val screenHeight = maxHeight
            // Teléfono bajo con letra grande (360×640 al 130 %): menos espacio y sin la frase,
            // para que el botón principal se vea sin deslizar [R-02]
            val compact = screenHeight.value / LocalDensity.current.fontScale < 480f
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(
                    modifier = Modifier
                        // Altura mínima = la pantalla: el aviso de términos queda abajo
                        .heightIn(min = screenHeight)
                        .widthIn(max = 600.dp) // formularios en tablet [R-03]
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 20.dp, top = if (compact) 12.dp else 20.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(
                        when {
                            compact -> 8.dp
                            tab == AuthTab.SignIn -> 14.dp
                            else -> 12.dp
                        }
                    )
                ) {
                    AuthHeader(
                        tagline = stringResource(
                            if (tab == AuthTab.SignIn) R.string.login_tagline else R.string.signup_tagline
                        ).takeIf { !compact }
                    )

                    AuthTabs(selected = tab, onSelect = { tab = it })

                    if (googleAvailable) {
                        GoogleSignInButton(
                            text = stringResource(
                                if (tab == AuthTab.SignIn) R.string.google_continue else R.string.google_sign_up
                            ),
                            enabled = !isLoading,
                            onIdToken = { viewModel.signInWithGoogle(it) },
                            onError = { viewModel.showError(it) }
                        )
                        OrWithEmailDivider()
                    }

                    if (tab == AuthTab.SignUp) {
                        AngelitoTextField(
                            value = name,
                            onValueChange = { name = it },
                            label = stringResource(R.string.signup_name),
                            leadingIcon = Icons.Outlined.Person,
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Words,
                                imeAction = ImeAction.Next
                            ),
                            keyboardActions = KeyboardActions(
                                onNext = { focusManager.moveFocus(FocusDirection.Down) }
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    AngelitoTextField(
                        value = email,
                        onValueChange = { email = it.trim() },
                        label = stringResource(R.string.login_email),
                        leadingIcon = Icons.Outlined.Email,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Email,
                            imeAction = ImeAction.Next
                        ),
                        keyboardActions = KeyboardActions(
                            onNext = { focusManager.moveFocus(FocusDirection.Down) }
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        AngelitoTextField(
                            value = password,
                            onValueChange = { password = it },
                            label = stringResource(R.string.common_password),
                            leadingIcon = Icons.Outlined.Lock,
                            isPassword = true,
                            supportingText = if (tab == AuthTab.SignUp) {
                                stringResource(R.string.signup_password_hint)
                            } else null,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(onDone = { if (!isLoading) submit() }),
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (tab == AuthTab.SignIn) {
                            TextButton(
                                onClick = { showForgotPasswordDialog = true },
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
                                modifier = Modifier.align(Alignment.End)
                            ) {
                                Text(
                                    text = stringResource(R.string.login_forgot_password),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }

                    Button(
                        onClick = { submit() },
                        enabled = !isLoading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp) // crece con letra grande [UI-08]
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Text(
                                text = stringResource(
                                    if (tab == AuthTab.SignIn) R.string.login_button else R.string.login_create_account
                                ),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    TermsNotice(onTerms = onNavigateToTerms, onPrivacy = onNavigateToPrivacy)
                }
            }
        }
    }

    if (showForgotPasswordDialog) {
        ForgotPasswordDialog(
            onDismiss = { showForgotPasswordDialog = false },
            onSendEmail = {
                viewModel.resetPassword(it)
                showForgotPasswordDialog = false
            }
        )
    }
}

/** Logo de 44 dp con el regalo, nombre de la app y frase. */
@Composable
private fun AuthHeader(tagline: String?) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.primary),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_gift),
                contentDescription = stringResource(R.string.common_logo_description),
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(26.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(
                text = stringResource(R.string.app_name),
                fontSize = 22.sp,
                lineHeight = 28.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (tagline != null) Text(
                text = tagline,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** Pestañas Entrar / Crear cuenta: píldora de 40 dp con borde `outline`. */
@Composable
private fun AuthTabs(selected: AuthTab, onSelect: (AuthTab) -> Unit) {
    val outline = MaterialTheme.colorScheme.outline
    Row(
        modifier = Modifier
            .fillMaxWidth()
            // Las dos mitades y la línea del medio con la misma altura (crece con letra grande)
            .height(IntrinsicSize.Min)
            .heightIn(min = 40.dp)
            .clip(CircleShape)
            .border(1.dp, outline, CircleShape)
            .selectableGroup()
    ) {
        AuthTabItem(
            text = stringResource(R.string.login_tab),
            selected = selected == AuthTab.SignIn,
            onClick = { onSelect(AuthTab.SignIn) },
            modifier = Modifier.weight(1f)
        )
        VerticalDivider(color = outline, modifier = Modifier.fillMaxHeight())
        AuthTabItem(
            // Texto corto para la pestaña: con letra grande no pasa a dos líneas [R-30]
            text = stringResource(R.string.signup_tab),
            selected = selected == AuthTab.SignUp,
            onClick = { onSelect(AuthTab.SignUp) },
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun AuthTabItem(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val contentColor = if (selected) colors.onPrimaryContainer else colors.onSurface
    Row(
        modifier = modifier
            .fillMaxHeight()
            .heightIn(min = 40.dp)
            .background(if (selected) colors.primaryContainer else Color.Transparent)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (selected) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(text = text, color = contentColor, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}

/** Línea — "o con tu correo" — línea */
@Composable
private fun OrWithEmailDivider() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        HorizontalDivider(modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.outlineVariant)
        Text(
            text = stringResource(R.string.login_or_email),
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 12.dp)
        )
        HorizontalDivider(modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.outlineVariant)
    }
}

/** "Al continuar aceptas los Términos y la Política de privacidad", con enlaces. */
@Composable
private fun TermsNotice(onTerms: () -> Unit, onPrivacy: () -> Unit) {
    val terms = stringResource(R.string.login_terms)
    val privacy = stringResource(R.string.login_privacy)
    val full = stringResource(R.string.login_terms_notice, terms, privacy)
    val linkStyles = TextLinkStyles(
        style = SpanStyle(
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Medium,
            textDecoration = TextDecoration.Underline
        )
    )
    val text = buildAnnotatedString {
        append(full)
        listOf(terms to onTerms, privacy to onPrivacy).forEach { (part, action) ->
            val start = full.indexOf(part)
            if (start >= 0) {
                addLink(LinkAnnotation.Clickable(part, linkStyles) { action() }, start, start + part.length)
            }
        }
    }
    Text(
        text = text,
        fontSize = 12.sp,
        lineHeight = 17.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth()
    )
}
