package com.jbncode.angelitord.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.PersonOff
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jbncode.angelitord.R
import com.jbncode.angelitord.models.AngelitoGroup
import com.jbncode.angelitord.utils.AngelitoAssigner
import com.jbncode.angelitord.utils.DrawResult
import com.jbncode.angelitord.utils.MIN_GROUP_MEMBERS
import com.jbncode.angelitord.utils.activeExclusions
import com.jbncode.angelitord.utils.participants
import kotlin.random.Random

/**
 * Confirmar el sorteo [R-26] (diseño `Etapa3-ConfirmarSorteo`): cuántos participan, las
 * exclusiones, "Solo organizo" y qué pasa después. Reemplaza el sorteo directo del botón
 * flotante. Todo sale del grupo que ya se escucha: 0 lecturas.
 *
 * @param onEditExclusions cierra la hoja y lleva a las exclusiones del detalle.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DrawConfirmSheet(
    group: AngelitoGroup,
    currentUserId: String,
    onOrganizerOnlyChange: (Boolean) -> Unit,
    onEditExclusions: () -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val deletedName = stringResource(R.string.member_deleted)
    fun nameOf(uid: String) = group.memberNames[uid]?.ifEmpty { deletedName } ?: deletedName

    val participants = group.participants()
    val exclusions = group.activeExclusions()
    val organizerOnly = group.organizerOnlyUid == currentUserId
    // El mismo aviso que DrawSettingsCard: se sabe antes de tocar "Sortear ahora"
    val problem: String? = when {
        participants.size < MIN_GROUP_MEMBERS -> stringResource(R.string.repo_min_participants)
        else -> (remember(group.members, group.exclusions, group.organizerOnlyUid) {
            AngelitoAssigner.assign(participants, exclusions, Random(0)) as? DrawResult.Impossible
        })?.let { impossible ->
            impossible.stuck?.let { stringResource(R.string.repo_exclusions_stuck, nameOf(it)) }
                ?: stringResource(R.string.repo_exclusions_impossible)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = {
            Box(
                Modifier
                    .padding(top = 10.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(colors.outline)
            )
        }
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.draw_sheet_title),
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Medium,
                    color = colors.onSurface
                )
                Text(
                    text = stringResource(
                        R.string.draw_sheet_subtitle,
                        group.groupName,
                        pluralStringResource(R.plurals.draw_sheet_participants, participants.size, participants.size)
                    ),
                    fontSize = 14.sp,
                    color = colors.onSurfaceVariant
                )
            }

            AngelitoCard {
                // Exclusiones: toda la fila lleva a editarlas
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 60.dp)
                        .clickable(role = Role.Button, onClick = onEditExclusions)
                        .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Outlined.PersonOff, null, tint = colors.onSurfaceVariant, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.draw_sheet_exclusions), fontSize = 15.sp, color = colors.onSurface)
                        Text(
                            text = if (exclusions.isEmpty()) stringResource(R.string.draw_sheet_exclusions_none)
                            else pluralStringResource(
                                R.plurals.draw_sheet_exclusions_summary,
                                exclusions.size,
                                exclusions.size,
                                exclusions.joinToString { (a, b) ->
                                    // Solo el primer nombre, como en el diseño ("Ana y Luis")
                                    context.getString(
                                        R.string.exclusion_pair,
                                        nameOf(a).substringBefore(' '),
                                        nameOf(b).substringBefore(' ')
                                    )
                                }
                            ),
                            fontSize = 12.sp,
                            color = colors.onSurfaceVariant
                        )
                    }
                    Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = colors.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                ListDivider(start = 0.dp)
                // "Solo organizo": toda la fila es el interruptor [S-10, UI-08]
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 60.dp)
                        .toggleable(value = organizerOnly, role = Role.Switch, onValueChange = onOrganizerOnlyChange)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Outlined.PersonOutline, null, tint = colors.onSurfaceVariant, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.organizer_only), fontSize = 15.sp, color = colors.onSurface)
                        Text(stringResource(R.string.draw_sheet_organizer_hint), fontSize = 12.sp, color = colors.onSurfaceVariant)
                    }
                    Switch(checked = organizerOnly, onCheckedChange = null)
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf<Int>(
                    R.string.draw_sheet_point_secret,
                    R.string.draw_sheet_point_locked,
                    R.string.draw_sheet_point_undo
                ).forEach { point ->
                    Row(modifier = Modifier.semantics(mergeDescendants = true) {}) {
                        Icon(
                            Icons.Default.Check,
                            contentDescription = null,
                            tint = colors.secondary,
                            modifier = Modifier
                                .padding(top = 1.dp)
                                .size(18.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(stringResource(point), fontSize = 14.sp, lineHeight = 19.sp, color = colors.onSurfaceVariant)
                    }
                }
            }

            // Con ícono y texto, no solo el color [UI-08]
            problem?.let {
                Row(modifier = Modifier.semantics(mergeDescendants = true) {}) {
                    Icon(Icons.Default.Warning, null, tint = colors.error, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(it, fontSize = 14.sp, lineHeight = 19.sp, color = colors.error)
                }
            }

            Column {
                Button(
                    onClick = onConfirm,
                    enabled = problem == null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                ) {
                    Text(stringResource(R.string.draw_sheet_confirm), fontSize = 16.sp, fontWeight = FontWeight.Medium)
                }
                Spacer(Modifier.height(4.dp))
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 44.dp)
                ) {
                    Text(stringResource(R.string.common_cancel), fontSize = 14.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}
