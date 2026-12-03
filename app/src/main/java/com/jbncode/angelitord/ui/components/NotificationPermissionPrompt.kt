package com.jbncode.angelitord.ui.components

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import com.jbncode.angelitord.R

/**
 * true si estamos en Android 13+ y todavía no hay permiso para mostrar notificaciones. [N-03]
 */
fun Context.needsNotificationPermission(): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED

/**
 * Abre los ajustes de notificaciones de la app (para cuando el permiso se negó para siempre).
 */
fun Context.openAppNotificationSettings() {
    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
        putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    startActivity(intent)
}

/**
 * Devuelve una función que pide el permiso POST_NOTIFICATIONS.
 * En Android 12 o anterior no hace falta pedirlo y responde true de una vez.
 */
@Composable
fun rememberNotificationPermissionRequester(onResult: (granted: Boolean) -> Unit): () -> Unit {
    val currentOnResult by rememberUpdatedState(onResult)
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> currentOnResult(granted) }

    return remember(launcher) {
        {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                currentOnResult(true)
            }
        }
    }
}

/**
 * Diálogo que explica para qué sirven las notificaciones antes de pedir el permiso del sistema.
 * Solo si el usuario toca "Activar" se muestra el diálogo de Android. [N-03]
 *
 * @param visible si se debe mostrar.
 * @param onFinished se llama cuando termina (aceptó, negó o tocó "Ahora no").
 */
@Composable
fun NotificationPermissionPrompt(
    visible: Boolean,
    onFinished: (granted: Boolean) -> Unit
) {
    var requesting by remember { mutableStateOf(false) }
    val requestPermission = rememberNotificationPermissionRequester { granted ->
        requesting = false
        onFinished(granted)
    }

    if (!visible || requesting) return

    AlertDialog(
        onDismissRequest = { onFinished(false) },
        icon = { Icon(Icons.Default.NotificationsActive, contentDescription = null) },
        title = { Text(stringResource(R.string.notification_permission_title)) },
        text = { Text(stringResource(R.string.notification_permission_message)) },
        confirmButton = {
            Button(onClick = {
                requesting = true
                requestPermission()
            }) {
                Text(stringResource(R.string.notification_permission_accept))
            }
        },
        dismissButton = {
            TextButton(onClick = { onFinished(false) }) {
                Text(stringResource(R.string.notification_permission_later))
            }
        }
    )
}
