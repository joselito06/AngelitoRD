package com.jbncode.angelitord.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jbncode.angelitord.R
import com.jbncode.angelitord.models.AngelitoGroup
import com.jbncode.angelitord.utils.AngelitoAssigner
import com.jbncode.angelitord.utils.DrawResult
import com.jbncode.angelitord.utils.MIN_GROUP_MEMBERS
import com.jbncode.angelitord.utils.activeExclusions
import com.jbncode.angelitord.utils.exclusionKey
import com.jbncode.angelitord.utils.participants
import kotlin.random.Random

/**
 * Para el admin, antes del sorteo: "Solo organizo" [S-10] y las parejas que no pueden
 * tocarse [S-09]. Avisa antes de sortear si con estas exclusiones no hay sorteo posible.
 * Todo sale del grupo que ya se escucha: 0 lecturas.
 */
@Composable
fun DrawSettingsCard(
    group: AngelitoGroup,
    currentUserId: String,
    onOrganizerOnlyChange: (Boolean) -> Unit,
    onExclusionChange: (a: String, b: String, excluded: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val deletedName = stringResource(R.string.member_deleted)
    fun nameOf(uid: String) = group.memberNames[uid]?.ifEmpty { deletedName } ?: deletedName
    val exclusions = group.activeExclusions().sortedBy { (a, b) -> "${nameOf(a)} ${nameOf(b)}" }
    var showAddDialog by rememberSaveable { mutableStateOf(false) }

    // ¿Se puede sortear así? Se calcula en el teléfono, sin lecturas
    val participants = group.participants()
    val problem = remember(group.members, group.exclusions, group.organizerOnlyUid) {
        if (participants.size < MIN_GROUP_MEMBERS) null
        else AngelitoAssigner.assign(participants, group.activeExclusions(), Random(0)) as? DrawResult.Impossible
    }

    Card(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = stringResource(R.string.draw_settings_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() }
            )
            Spacer(modifier = Modifier.height(8.dp))

            // Toda la fila es el interruptor [UI-08]
            val organizerOnly = group.organizerOnlyUid == currentUserId
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .toggleable(
                        value = organizerOnly,
                        role = Role.Switch,
                        onValueChange = onOrganizerOnlyChange
                    ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.organizer_only), style = MaterialTheme.typography.bodyLarge)
                    Text(
                        stringResource(R.string.organizer_only_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Switch(checked = organizerOnly, onCheckedChange = null)
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

            Text(
                text = stringResource(R.string.exclusions_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            if (exclusions.isEmpty()) {
                Text(
                    text = stringResource(R.string.exclusions_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                exclusions.forEach { (a, b) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stringResource(R.string.exclusion_pair, nameOf(a), nameOf(b)),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { onExclusionChange(a, b, false) }) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = stringResource(R.string.exclusion_remove, nameOf(a), nameOf(b))
                            )
                        }
                    }
                }
                Text(
                    text = stringResource(R.string.exclusions_visible_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Aviso antes de sortear: con el ícono y el texto, no solo el color [UI-08]
            problem?.let {
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.semantics(mergeDescendants = true) {}) {
                    Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = it.stuck?.let { uid -> stringResource(R.string.repo_exclusions_stuck, nameOf(uid)) }
                            ?: stringResource(R.string.repo_exclusions_impossible),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            TextButton(
                onClick = { showAddDialog = true },
                enabled = participants.size >= 2,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.exclusion_add))
            }
        }
    }

    if (showAddDialog) {
        AddExclusionDialog(
            people = participants.map { it to nameOf(it) },
            existing = group.exclusions.toSet(),
            onDismiss = { showAddDialog = false },
            onAdd = { a, b ->
                showAddDialog = false
                onExclusionChange(a, b, true)
            }
        )
    }
}

/** Elegir dos personas. Con dos marcadas, las demás se desactivan. */
@Composable
private fun AddExclusionDialog(
    people: List<Pair<String, String>>,
    existing: Set<String>,
    onDismiss: () -> Unit,
    onAdd: (String, String) -> Unit
) {
    var selected by rememberSaveable { mutableStateOf(listOf<String>()) }
    val pair = selected.takeIf { it.size == 2 }
    val alreadyExists = pair != null && exclusionKey(pair[0], pair[1]) in existing

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.exclusion_add_title)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(stringResource(R.string.exclusion_add_body))
                Spacer(modifier = Modifier.height(8.dp))
                people.forEach { (uid, name) ->
                    val checked = uid in selected
                    val enabled = checked || selected.size < 2
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .toggleable(
                                value = checked,
                                enabled = enabled,
                                role = Role.Checkbox,
                                onValueChange = { on -> selected = if (on) selected + uid else selected - uid }
                            ),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = checked, onCheckedChange = null, enabled = enabled)
                        Spacer(modifier = Modifier.width(8.dp))
                        UserAvatar(name = name, uid = uid, size = 32.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(name, style = MaterialTheme.typography.bodyLarge)
                    }
                }
                if (alreadyExists) {
                    Text(
                        stringResource(R.string.exclusion_already),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { pair?.let { onAdd(it[0], it[1]) } },
                enabled = pair != null && !alreadyExists
            ) {
                Text(stringResource(R.string.exclusion_add))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
        }
    )
}
