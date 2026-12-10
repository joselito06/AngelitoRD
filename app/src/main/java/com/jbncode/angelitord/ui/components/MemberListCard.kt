package com.jbncode.angelitord.ui.components

import android.text.format.DateUtils
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.PersonRemove
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jbncode.angelitord.R
import com.jbncode.angelitord.models.AcceptProgress
import com.jbncode.angelitord.models.JoinRequest
import com.jbncode.angelitord.models.User

/**
 * Miembros dentro de una tarjeta tonal [R-14]: encabezado "Miembros · 6" con un conteo a la
 * derecha, filas de 56 dp con avatar de 36 dp, chip "Admin" y separador desde 64 dp.
 * Los nombres salen de memberNames (0 lecturas [P-01]).
 *
 * @param onRemove si no es null, el admin puede expulsar (antes del sorteo [M-03]).
 * @param processingIds miembros con una operación en curso: fila atenuada con indicador [R-27].
 */
@Composable
fun MemberListCard(
    members: List<User>,
    adminId: String,
    currentUserId: String?,
    headerCount: String?,
    modifier: Modifier = Modifier,
    isLocked: Boolean = false,
    processingIds: Set<String> = emptySet(),
    onRemove: ((User) -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    AngelitoCard(modifier = modifier) {
        CardSectionHeader(title = stringResource(R.string.members_header, members.size)) {
            if (isLocked) {
                SmallChip(
                    text = stringResource(R.string.detail_locked_badge),
                    container = colors.surfaceContainerHighest,
                    content = colors.onSurfaceVariant,
                    modifier = Modifier.padding(end = 8.dp)
                )
            }
            headerCount?.let { HeaderCount(it) }
        }
        members.forEachIndexed { index, member ->
            MemberRow(
                member = member,
                isAdmin = member.userId == adminId,
                isMe = member.userId == currentUserId,
                isProcessing = member.userId in processingIds,
                onRemove = onRemove?.takeIf { member.userId != adminId }?.let { { it(member) } }
            )
            if (index < members.lastIndex) ListDivider()
        }
    }
}

@Composable
private fun MemberRow(
    member: User,
    isAdmin: Boolean,
    isMe: Boolean,
    isProcessing: Boolean,
    onRemove: (() -> Unit)?
) {
    val colors = MaterialTheme.colorScheme
    // "" en memberNames = cuenta eliminada [C-07, P-01]
    val name = if (member.isAnonymized) stringResource(R.string.member_deleted) else member.name
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(start = 16.dp, end = if (onRemove != null) 4.dp else 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val dim = Modifier.alpha(if (isProcessing) PROCESSING_ALPHA else 1f)
        UserAvatar(
            name = if (member.isAnonymized) "" else member.name,
            uid = member.userId,
            size = 36.dp,
            modifier = dim
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = if (isMe) stringResource(R.string.member_me, name) else name,
            fontSize = 15.sp,
            color = colors.onSurface,
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 8.dp)
                .then(dim)
        )
        if (isAdmin) {
            SmallChip(
                text = stringResource(R.string.member_admin_chip),
                container = colors.secondaryContainer,
                content = colors.onSecondaryContainer
            )
        }
        if (onRemove != null && isProcessing) {
            // Mismo ancho que el botón (48 dp): la fila no salta [R-27]
            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                RowProgress(name)
            }
        } else if (onRemove != null) {
            IconButton(onClick = onRemove) {
                // Con el nombre: TalkBack no dice solo "Expulsar" en cada fila [UI-08]
                Icon(
                    Icons.Outlined.PersonRemove,
                    contentDescription = stringResource(R.string.detail_remove_member, name),
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

/**
 * Solicitudes por responder, para el admin (diseño `Etapa1-Esperando`) [E-09, E-10, R-14]:
 * filas de 64 dp con avatar, nombre y hace cuánto; botones redondos de 44 dp para rechazar
 * (con la opción de bloquear) y aceptar.
 */
@Composable
fun JoinRequestsListCard(
    requests: List<JoinRequest>,
    enabled: Boolean,
    onAccept: (List<JoinRequest>) -> Unit,
    onReject: (request: JoinRequest, block: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    processingIds: Set<String> = emptySet(),
    acceptProgress: AcceptProgress? = null
) {
    val colors = MaterialTheme.colorScheme
    // Mientras corre "Aceptar todas", ningún botón de solicitudes responde [R-27]
    val buttonsEnabled = enabled && acceptProgress == null
    AngelitoCard(modifier = modifier) {
        CardSectionHeader(title = stringResource(R.string.requests_header, requests.size)) {
            if (acceptProgress != null) {
                TextButton(onClick = {}, enabled = false) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = colors.primary
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        stringResource(R.string.request_accepting_progress, acceptProgress.current, acceptProgress.total),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            } else if (requests.size > 1) {
                val idle = requests.filter { it.userId !in processingIds }
                TextButton(onClick = { onAccept(idle) }, enabled = buttonsEnabled && idle.isNotEmpty()) {
                    Text(stringResource(R.string.request_accept_all), fontSize = 14.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
        requests.forEachIndexed { index, request ->
            val isProcessing = request.userId in processingIds
            val dim = Modifier.alpha(if (isProcessing) PROCESSING_ALPHA else 1f)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 64.dp)
                    .padding(start = 16.dp, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                UserAvatar(name = request.name, uid = request.userId, size = 36.dp, modifier = dim)
                Spacer(Modifier.width(12.dp))
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 8.dp)
                        .then(dim)
                        .semantics(mergeDescendants = true) {}
                ) {
                    Text(request.name, fontSize = 15.sp, color = colors.onSurface)
                    request.requestedAt?.let {
                        Text(
                            text = DateUtils.getRelativeTimeSpanString(it.toDate().time).toString(),
                            fontSize = 12.sp,
                            color = colors.onSurfaceVariant
                        )
                    }
                }
                if (isProcessing) {
                    // Mismo ancho que los dos botones (44 + 12 + 44 dp): la fila no salta [R-27]
                    Box(Modifier.width(100.dp).heightIn(min = 44.dp), contentAlignment = Alignment.Center) {
                        RowProgress(request.name)
                    }
                } else {
                    RequestButtons(request, buttonsEnabled, onAccept, onReject)
                }
            }
            if (index < requests.lastIndex) ListDivider(start = 0.dp)
        }
    }
}

/** Indicador de 20 dp de una fila en proceso, con el nombre para TalkBack. [R-27, UI-08] */
@Composable
private fun RowProgress(name: String) {
    val description = stringResource(R.string.request_processing, name)
    CircularProgressIndicator(
        modifier = Modifier
            .size(20.dp)
            .semantics { contentDescription = description },
        strokeWidth = 2.dp,
        color = MaterialTheme.colorScheme.primary
    )
}

/** Atenuación de una fila en proceso (como un elemento desactivado de Material 3). */
private const val PROCESSING_ALPHA = 0.38f

/** Rechazar (con la opción de bloquear) y aceptar, botones redondos de 44 dp. */
@Composable
private fun RequestButtons(
    request: JoinRequest,
    enabled: Boolean,
    onAccept: (List<JoinRequest>) -> Unit,
    onReject: (request: JoinRequest, block: Boolean) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically) {
        var showRejectMenu by remember { mutableStateOf(false) }
        Box {
            OutlinedIconButton(
                onClick = { showRejectMenu = true },
                enabled = enabled,
                border = BorderStroke(1.dp, colors.outline),
                modifier = Modifier.size(44.dp)
            ) {
                Icon(
                    Icons.Default.Close,
                    contentDescription = stringResource(R.string.request_reject_person, request.name),
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
            DropdownMenu(expanded = showRejectMenu, onDismissRequest = { showRejectMenu = false }) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.request_reject)) },
                    onClick = {
                        showRejectMenu = false
                        onReject(request, false)
                    }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.request_reject_block), color = colors.error) },
                    onClick = {
                        showRejectMenu = false
                        onReject(request, true)
                    }
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        FilledIconButton(
            onClick = { onAccept(listOf(request)) },
            enabled = enabled,
            shape = CircleShape,
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = colors.secondary,
                contentColor = colors.onSecondary
            ),
            modifier = Modifier.size(44.dp)
        ) {
            Icon(
                Icons.Default.Check,
                contentDescription = stringResource(R.string.request_accept_person, request.name),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

/** Personas bloqueadas (rechazadas con bloqueo o expulsadas), para el admin. [E-10] */
@Composable
fun BlockedListCard(blocked: Map<String, String>, onUnblock: (userId: String) -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val entries = blocked.entries.toList()
    AngelitoCard(modifier = modifier) {
        CardSectionHeader(title = stringResource(R.string.blocked_header, blocked.size))
        Text(
            text = stringResource(R.string.blocked_body),
            fontSize = 13.sp,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 4.dp)
        )
        entries.forEachIndexed { index, (userId, name) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .padding(start = 16.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                UserAvatar(name = name, uid = userId, size = 36.dp)
                Spacer(Modifier.width(12.dp))
                Text(
                    text = name.ifBlank { stringResource(R.string.blocked_no_name) },
                    fontSize = 15.sp,
                    color = colors.onSurface,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = { onUnblock(userId) }) {
                    Text(stringResource(R.string.blocked_unblock))
                }
            }
            if (index < entries.lastIndex) ListDivider()
        }
    }
}
