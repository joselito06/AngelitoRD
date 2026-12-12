package com.jbncode.angelitord.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jbncode.angelitord.R
import com.jbncode.angelitord.models.AngelitoGroup
import com.jbncode.angelitord.utils.isRevealTime
import com.jbncode.angelitord.utils.formatEventDate

/**
 * Para el admin, con el sorteo hecho: revelar desde el día del evento, o cuándo podrá. [V-02]
 * La confirmación la pide la pantalla.
 */
@Composable
fun AdminRevealCard(group: AngelitoGroup, onReveal: () -> Unit, modifier: Modifier = Modifier) {
    val eventDate = group.eventDate
    val ready = group.isRevealTime() // desde que empieza el día en la zona del grupo [R-33]
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = if (ready) CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
        else CardDefaults.cardColors()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = stringResource(R.string.reveal_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() }
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = when {
                    ready -> stringResource(R.string.reveal_ready)
                    eventDate == null -> stringResource(R.string.reveal_needs_date)
                    else -> stringResource(R.string.reveal_from_date, formatEventDate(eventDate))
                },
                style = MaterialTheme.typography.bodyMedium
            )
            if (ready) {
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = onReveal,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Default.Celebration, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.reveal_button))
                }
            }
        }
    }
}

/**
 * Con el grupo revelado, para todos: la lista completa de quién le regaló a quién. [V-02]
 * Se lee solo al tocar el botón (1 lectura por miembro).
 *
 * @param pairs giverId -> receiverId, o null si todavía no se pidió.
 * @param isLoading se está leyendo; si falla vuelve a false y se puede reintentar.
 */
@Composable
fun RevealedListCard(
    group: AngelitoGroup,
    pairs: Map<String, String>?,
    isLoading: Boolean,
    currentUserId: String?,
    onLoad: () -> Unit,
    modifier: Modifier = Modifier
) {
    val deletedName = stringResource(R.string.member_deleted)
    fun nameOf(uid: String) = group.memberNames[uid]?.ifEmpty { deletedName } ?: deletedName

    AngelitoCard(modifier = modifier) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = stringResource(R.string.revealed_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() }
            )
            Spacer(modifier = Modifier.height(12.dp))

            when {
                pairs != null -> {
                    // Primero, quién me regaló a mí
                    pairs.entries.firstOrNull { it.value == currentUserId }?.let { (giver, _) ->
                        Text(
                            text = stringResource(R.string.revealed_my_giver, nameOf(giver)),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        // En el orden de la lista de miembros
                        group.members.filter { it in pairs }.forEach { giver ->
                            val receiver = pairs.getValue(giver)
                            RevealedPairRow(
                                giverId = giver,
                                giverName = nameOf(giver),
                                receiverId = receiver,
                                receiverName = nameOf(receiver),
                                currentUserId = currentUserId
                            )
                        }
                    }
                }

                isLoading -> Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(stringResource(R.string.revealed_loading))
                }

                else -> OutlinedButton(
                    onClick = onLoad,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Text(stringResource(R.string.revealed_show))
                }
            }
        }
    }
}

/** "Ana → Luis" con sus avatares. TalkBack lee "Ana le regaló a Luis". */
@Composable
private fun RevealedPairRow(
    giverId: String,
    giverName: String,
    receiverId: String,
    receiverName: String,
    currentUserId: String?
) {
    val you = stringResource(R.string.revealed_you)
    val giverLabel = if (giverId == currentUserId) you else giverName
    val receiverLabel = if (receiverId == currentUserId) you else receiverName
    val description = stringResource(R.string.revealed_pair, giverLabel, receiverLabel)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clearAndSetSemantics { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            UserAvatar(name = giverName, uid = giverId, size = 32.dp)
            Spacer(modifier = Modifier.width(8.dp))
            Text(giverLabel, style = MaterialTheme.typography.bodyMedium)
        }
        Icon(
            Icons.AutoMirrored.Filled.ArrowForward,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 8.dp)
        )
        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            UserAvatar(name = receiverName, uid = receiverId, size = 32.dp)
            Spacer(modifier = Modifier.width(8.dp))
            Text(receiverLabel, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
