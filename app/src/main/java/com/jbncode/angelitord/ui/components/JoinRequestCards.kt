package com.jbncode.angelitord.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jbncode.angelitord.R
import com.jbncode.angelitord.models.JoinRequest
import com.jbncode.angelitord.models.MyJoinRequest
import com.jbncode.angelitord.models.MyRequestState

/** Una solicitud mía en la pantalla principal. [E-08, N-05] */
@Composable
fun MyRequestCard(request: MyJoinRequest, onRemove: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer
        )
    ) {
        Column(modifier = Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 4.dp)) {
            Text(
                text = request.groupName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = stringResource(
                    when (request.state) {
                        MyRequestState.WAITING -> R.string.my_request_waiting
                        MyRequestState.REJECTED -> R.string.my_request_rejected
                        MyRequestState.CANCELLED -> R.string.my_request_cancelled
                    }
                ),
                style = MaterialTheme.typography.bodyMedium
            )
            TextButton(onClick = onRemove, modifier = Modifier.align(Alignment.End)) {
                Text(
                    stringResource(
                        if (request.state == MyRequestState.WAITING) R.string.my_request_cancel
                        else R.string.my_request_dismiss
                    )
                )
            }
        }
    }
}

/** Solicitudes pendientes, para el admin. [E-09, E-10] */
@Composable
fun JoinRequestsCard(
    requests: List<JoinRequest>,
    enabled: Boolean,
    onAccept: (List<JoinRequest>) -> Unit,
    onReject: (request: JoinRequest, block: Boolean) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = pluralStringResource(R.plurals.requests_pending, requests.size, requests.size),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                if (requests.size > 1) {
                    TextButton(onClick = { onAccept(requests) }, enabled = enabled) {
                        Text(stringResource(R.string.request_accept_all))
                    }
                }
            }

            requests.forEach { request ->
                HorizontalDivider()
                Text(text = request.name, style = MaterialTheme.typography.bodyLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onAccept(listOf(request)) },
                        enabled = enabled,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(stringResource(R.string.request_accept))
                    }
                    OutlinedButton(
                        onClick = { onReject(request, false) },
                        enabled = enabled,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(stringResource(R.string.request_reject))
                    }
                }
                TextButton(
                    onClick = { onReject(request, true) },
                    enabled = enabled,
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text(stringResource(R.string.request_reject_block))
                }
            }
        }
    }
}

/** Personas bloqueadas (rechazadas con bloqueo o expulsadas), para el admin. [E-10] */
@Composable
fun BlockedUsersCard(blocked: Map<String, String>, onUnblock: (userId: String) -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = stringResource(R.string.blocked_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = stringResource(R.string.blocked_body),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            blocked.forEach { (userId, name) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = name.ifBlank { stringResource(R.string.blocked_no_name) },
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { onUnblock(userId) }) {
                        Text(stringResource(R.string.blocked_unblock))
                    }
                }
            }
        }
    }
}
