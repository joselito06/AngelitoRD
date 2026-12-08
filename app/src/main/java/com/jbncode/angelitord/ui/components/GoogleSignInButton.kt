package com.jbncode.angelitord.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jbncode.angelitord.R
import com.jbncode.angelitord.utils.googleWebClientId
import com.jbncode.angelitord.utils.requestGoogleIdToken
import kotlinx.coroutines.launch

/** true si el proyecto de Firebase tiene configurado el inicio con Google. [C-11] */
@Composable
fun rememberGoogleSignInAvailable(): Boolean {
    val context = LocalContext.current
    return remember { context.googleWebClientId() != null }
}

/**
 * "Continuar con Google" / "Registrarme con Google" (diseño `Main` y `CrearCuenta`):
 * 48 dp, píldora, borde 1 dp `outline`. No aparece si Google no está configurado. [C-11, R-01]
 */
@Composable
fun GoogleSignInButton(
    text: String,
    enabled: Boolean,
    onIdToken: (String) -> Unit,
    onError: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (!rememberGoogleSignInAvailable()) return

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    OutlinedButton(
        onClick = {
            scope.launch {
                requestGoogleIdToken(context)
                    .onSuccess { token -> token?.let(onIdToken) }
                    .onFailure { onError(it.message.orEmpty()) }
            }
        },
        enabled = enabled,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            contentColor = MaterialTheme.colorScheme.onSurface
        ),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp) // crece con letra grande [UI-08]
    ) {
        Image(
            painter = painterResource(R.drawable.ic_google),
            contentDescription = null,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(text = text, fontSize = 15.sp, fontWeight = FontWeight.Medium)
    }
}
