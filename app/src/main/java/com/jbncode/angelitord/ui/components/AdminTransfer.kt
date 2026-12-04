package com.jbncode.angelitord.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.jbncode.angelitord.R
import com.jbncode.angelitord.models.User

/**
 * Elegir quién administrará el grupo, al pasar la administración o al salir. [M-06, M-07]
 *
 * @param candidates del más antiguo al más nuevo. Vacío = no queda nadie (M-09).
 * @param isLeaving al salir viene marcado el más antiguo; al transferir hay que elegir.
 */
@Composable
fun AdminTransferDialog(
    candidates: List<User>,
    isLeaving: Boolean,
    isDrawn: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (newAdminId: String?) -> Unit
) {
    var selectedId by remember {
        mutableStateOf(if (isLeaving) candidates.firstOrNull()?.userId else null)
    }
    val title = stringResource(if (isLeaving) R.string.admin_leave else R.string.admin_transfer)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    stringResource(
                        when {
                            candidates.isEmpty() -> R.string.admin_leave_alone_body
                            !isLeaving -> R.string.admin_transfer_body
                            isDrawn -> R.string.admin_leave_drawn_body
                            else -> R.string.admin_leave_body
                        }
                    )
                )
                candidates.forEach { member ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectable(
                                selected = member.userId == selectedId,
                                role = Role.RadioButton,
                                onClick = { selectedId = member.userId }
                            )
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = member.userId == selectedId, onClick = null)
                        Text(text = member.name, modifier = Modifier.padding(start = 12.dp))
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selectedId) },
                enabled = isLeaving || selectedId != null
            ) {
                Text(
                    if (candidates.isEmpty()) stringResource(R.string.admin_leave_alone_confirm)
                    else title
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.delete_account_cancel))
            }
        }
    )
}

/** "Ahora administras este grupo", hasta que la persona toca "Entendido". [N-07] */
@Composable
fun AdminNoticeBanner(onDismiss: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.primary,
        shape = MaterialTheme.shapes.medium
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.admin_notice),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.admin_notice_dismiss),
                    color = MaterialTheme.colorScheme.onPrimary
                )
            }
        }
    }
}
