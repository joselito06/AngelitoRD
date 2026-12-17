package com.jbncode.angelitord.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import com.jbncode.angelitord.utils.searchMatchRanges
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jbncode.angelitord.R
import com.jbncode.angelitord.models.AngelitoGroup
import com.jbncode.angelitord.models.GroupStatus
import com.jbncode.angelitord.models.MyJoinRequest
import com.jbncode.angelitord.models.MyRequestState
import com.jbncode.angelitord.ui.theme.cardBorder
import com.jbncode.angelitord.utils.MIN_GROUP_MEMBERS
import com.jbncode.angelitord.utils.daysUntilEvent
import com.jbncode.angelitord.utils.zone
import java.time.LocalDate
import java.time.ZoneId
import com.jbncode.angelitord.utils.budgetText
import com.jbncode.angelitord.utils.formatEventDay
import com.jbncode.angelitord.utils.isDrawn
import com.jbncode.angelitord.utils.missingMembers
import com.jbncode.angelitord.utils.participants

/** "ACTIVOS · 3", "SOLICITUDES ENVIADAS · 1": 13 sp/500, espaciado 0.4 (diseño `Inicio`). */
@Composable
fun HomeSectionHeader(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.4.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier
            .padding(start = 4.dp, top = 4.dp)
            .semantics { heading() }
    )
}

/**
 * Tarjeta de un grupo en Mis grupos (diseño `Inicio`) [R-13, UI-05]: tarjeta tonal que se
 * toca entera, con nombre, chip de estado y lo que importa según el estado:
 * - Esperando: barra de los 3 mínimos y las solicitudes por revisar (admin);
 * - Listo (admin): franja "Siguiente paso: realizar el sorteo";
 * - Sorteado: "Mira quién es tu angelito" hasta que lo vea [N-06].
 * Todo sale del grupo que ya se escucha: 0 lecturas.
 *
 * @param group con el estado que ve el usuario (displayStatus).
 */
@Composable
fun HomeGroupCard(
    group: AngelitoGroup,
    isAdmin: Boolean,
    hasUnseenDraw: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    // Abierto en el detalle de al lado (tablet, diseño Tablet): borde de 2 dp `primary`
    selected: Boolean = false,
    // En Archivados [R-48]: chip "Completado" o "Vencido sin sortear" y solo el resumen
    archived: Boolean = false,
    // Buscador [R-50]: letras que coinciden resaltadas, el miembro que coincide (si no es el
    // nombre del grupo) y la etiqueta "Activo" o "Archivado" (null = sin etiqueta)
    highlight: String = "",
    matchedMember: String? = null,
    searchTagArchived: Boolean? = null
) {
    val colors = MaterialTheme.colorScheme
    val showDrawStrip = !archived && isAdmin && group.status == GroupStatus.READY && !group.isLocked
    AngelitoCard(
        modifier = modifier
            .then(if (selected) Modifier.border(2.dp, colors.primary, RoundedCornerShape(16.dp)) else Modifier)
            .semantics { this.selected = selected },
        onClick = onClick
    ) {
        Column(
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = if (showDrawStrip) 12.dp else 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            searchTagArchived?.let { SearchTag(archived = it) }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = highlighted(group.groupName, highlight),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Medium,
                    color = colors.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (archived) ArchivedChip(expiredUndrawn = !group.isDrawn())
                else StatusChip(group.status)
            }

            when {
                archived -> MembersSummary(group)
                group.status == GroupStatus.PENDING -> {
                    val count = group.participants().size.coerceAtMost(MIN_GROUP_MEMBERS)
                    val missing = group.missingMembers()
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.semantics(mergeDescendants = true) {}) {
                            Text(
                                stringResource(R.string.step_invite_progress, count, MIN_GROUP_MEMBERS),
                                fontSize = 13.sp,
                                color = colors.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            if (missing > 0) {
                                Text(
                                    pluralStringResource(R.plurals.home_missing_short, missing, missing),
                                    fontSize = 13.sp,
                                    color = colors.onSurfaceVariant
                                )
                            }
                        }
                        ProgressBar(count.toFloat() / MIN_GROUP_MEMBERS)
                    }
                }
                else -> MembersSummary(group)
            }

            // Buscador: la persona que coincide [R-50]
            matchedMember?.let { member ->
                val line = stringResource(R.string.home_search_member_match, member)
                Text(
                    // Solo dentro del nombre, no en "Miembro:"
                    text = highlighted(line, highlight, from = line.lastIndexOf(member).coerceAtLeast(0)),
                    fontSize = 13.sp,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Contador de solicitudes para el admin, sin lecturas extra [E-09, N-04]
            if (!archived && isAdmin && group.pendingRequests.isNotEmpty()) {
                Text(
                    pluralStringResource(R.plurals.home_requests_to_review, group.pendingRequests.size, group.pendingRequests.size),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = colors.primary
                )
            }
            // N-06: hasta que vea su angelito de este sorteo
            if (hasUnseenDraw) {
                Text(
                    stringResource(R.string.home_see_angelito),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = colors.primary
                )
            }
        }
        // Única franja resaltada: el siguiente paso del admin [R-17]
        if (showDrawStrip) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.primaryContainer)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Shuffle, null, tint = colors.onPrimaryContainer, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    stringResource(R.string.home_next_draw),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = colors.onPrimaryContainer,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    null,
                    tint = colors.onPrimaryContainer,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

/**
 * [text] con las letras que coinciden con [query] sobre tertiaryContainer (buscador) [R-50].
 * Solo se busca desde la posición [from].
 */
@Composable
fun highlighted(text: String, query: String, from: Int = 0): AnnotatedString {
    val colors = MaterialTheme.colorScheme
    val ranges = remember(text, query, from) {
        searchMatchRanges(text.substring(from), query).map { (it.first + from)..(it.last + from) }
    }
    if (ranges.isEmpty()) return AnnotatedString(text)
    val style = SpanStyle(background = colors.tertiaryContainer, color = colors.onTertiaryContainer)
    return buildAnnotatedString {
        append(text)
        ranges.forEach { addStyle(style, it.first, it.last + 1) }
    }
}

/** "Activo" o "Archivado" arriba de la tarjeta, en los resultados del buscador [R-50]. */
@Composable
private fun SearchTag(archived: Boolean) {
    val colors = MaterialTheme.colorScheme
    Text(
        text = stringResource(if (archived) R.string.home_search_tag_archived else R.string.home_search_tag_active),
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        color = if (archived) colors.onSurfaceVariant else colors.onSecondaryContainer,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (archived) colors.surfaceContainerHighest else colors.secondaryContainer)
            .padding(horizontal = 8.dp, vertical = 2.dp)
    )
}

/** Avatares encimados (máximo 3 y "+N") y "6 miembros · RD$1,500 · en 18 días". */
@Composable
private fun MembersSummary(group: AngelitoGroup) {
    val colors = MaterialTheme.colorScheme
    val parts = buildList {
        add(pluralStringResource(R.plurals.join_preview_members, group.members.size, group.members.size))
        group.budgetText()?.let { add(it) } // con la moneda del grupo [R-32]
        group.eventDate?.let { add(whenText(it, group.zone())) }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        AvatarStack(group)
        Spacer(Modifier.width(10.dp))
        Text(parts.joinToString(" · "), fontSize = 13.sp, color = colors.onSurfaceVariant)
    }
}

/** "en 18 días", "mañana", "hoy" o el día si ya pasó; "hoy" en la zona del grupo [R-33]. */
@Composable
private fun whenText(eventDate: Long, zone: ZoneId): String {
    val days = daysUntilEvent(eventDate, LocalDate.now(zone))
    return when {
        days > 1 -> pluralStringResource(R.plurals.home_in_days, days.toInt(), days.toInt())
        days == 1L -> stringResource(R.string.home_tomorrow)
        days == 0L -> stringResource(R.string.home_today)
        else -> formatEventDay(eventDate)
    }
}

/** Primeros 3 avatares de 28 dp, encimados 8 dp, y "+N". Decorativo: el texto dice cuántos. */
@Composable
private fun AvatarStack(group: AngelitoGroup) {
    val colors = MaterialTheme.colorScheme
    val ring = colors.surfaceContainerLow
    val extra = group.members.size - 3
    val fontSize = with(LocalDensity.current) { 11.dp.toSp() }
    Row(
        modifier = Modifier.clearAndSetSemantics {},
        horizontalArrangement = Arrangement.spacedBy((-8).dp)
    ) {
        group.members.take(3).forEach { uid ->
            UserAvatar(
                name = group.memberNames[uid].orEmpty(),
                uid = uid,
                size = 28.dp,
                modifier = Modifier.border(2.dp, ring, CircleShape)
            )
        }
        if (extra > 0) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(colors.surfaceContainerHighest)
                    .border(2.dp, ring, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text("+$extra", fontSize = fontSize, fontWeight = FontWeight.Medium, color = colors.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun ProgressBar(fraction: Float) {
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(colors.surfaceContainerHighest)
            .clearAndSetSemantics {}
    ) {
        Box(
            Modifier
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .height(6.dp)
                .background(colors.secondary)
        )
    }
}

/** Chip de estado: 12 sp/500, radio 8, con el color de cada estado (con texto, no solo color). */
@Composable
fun StatusChip(status: GroupStatus, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val (text, container, content) = when (status) {
        GroupStatus.PENDING -> Triple(R.string.chip_pending, colors.surfaceContainerHighest, colors.onSurfaceVariant)
        GroupStatus.READY -> Triple(R.string.chip_ready, colors.tertiaryContainer, colors.onTertiaryContainer)
        GroupStatus.ASSIGNED -> Triple(R.string.chip_assigned, colors.secondaryContainer, colors.onSecondaryContainer)
        GroupStatus.REVEALED -> Triple(R.string.chip_revealed, colors.secondaryContainer, colors.onSecondaryContainer)
        GroupStatus.COMPLETED -> Triple(R.string.completed_chip, colors.surfaceContainerHighest, colors.onSurfaceVariant)
    }
    Text(
        text = stringResource(text),
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        color = content,
        maxLines = 1,
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(container)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    )
}

/** Chip de un grupo archivado [R-48]: "Completado" o "Vencido sin sortear". */
@Composable
fun ArchivedChip(expiredUndrawn: Boolean, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Text(
        text = stringResource(if (expiredUndrawn) R.string.archived_chip_expired else R.string.completed_chip),
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        color = colors.onSurfaceVariant,
        maxLines = 1,
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(colors.surfaceContainerHighest)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    )
}

/**
 * Encabezado plegable de una sección de Mis grupos [R-48]: "ACTIVOS · 3" con el estilo de
 * [HomeSectionHeader] y la flecha a la derecha. TalkBack dice si está abierta.
 */
@Composable
fun SectionToggle(text: String, expanded: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val state = stringResource(if (expanded) R.string.groups_archived_expanded else R.string.groups_archived_collapsed)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onToggle)
            .semantics {
                heading()
                stateDescription = state
            }
            .padding(start = 4.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = text,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.4.sp,
            color = colors.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Icon(
            if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
            null,
            tint = colors.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
    }
}

/**
 * Una solicitud mía (diseño `Etapa2-Solicitud`) [E-08, N-05]: tarjeta con borde punteado
 * (todavía no es mi grupo), chip del estado, qué pasa ahora y cancelar o quitar.
 */
@Composable
fun MyRequestTonalCard(request: MyJoinRequest, onRemove: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val dash = colors.outline
    val (chip, chipBg, chipFg) = when (request.state) {
        MyRequestState.WAITING -> Triple(R.string.chip_request_waiting, colors.tertiaryContainer, colors.onTertiaryContainer)
        MyRequestState.REJECTED -> Triple(R.string.chip_request_rejected, colors.errorContainer, colors.onErrorContainer)
        MyRequestState.CANCELLED -> Triple(R.string.chip_request_cancelled, colors.surfaceContainerHighest, colors.onSurfaceVariant)
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surfaceContainerLow)
            .drawBehind {
                drawRoundRect(
                    color = dash,
                    cornerRadius = CornerRadius(16.dp.toPx()),
                    style = Stroke(width = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f)))
                )
            }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                request.groupName,
                fontSize = 17.sp,
                fontWeight = FontWeight.Medium,
                color = colors.onSurface,
                modifier = Modifier.weight(1f)
            )
            Text(
                stringResource(chip),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = chipFg,
                maxLines = 1,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(chipBg)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
        Text(
            text = stringResource(
                when (request.state) {
                    MyRequestState.WAITING -> R.string.home_request_waiting_body
                    MyRequestState.REJECTED -> R.string.my_request_rejected
                    MyRequestState.CANCELLED -> R.string.my_request_cancelled
                }
            ),
            fontSize = 14.sp,
            lineHeight = 20.sp,
            color = colors.onSurfaceVariant
        )
        OutlinedButton(
            onClick = onRemove,
            border = BorderStroke(1.dp, colors.outline),
            modifier = Modifier.heightIn(min = 40.dp)
        ) {
            Text(
                stringResource(if (request.state == MyRequestState.WAITING) R.string.my_request_cancel else R.string.my_request_dismiss),
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = colors.onSurfaceVariant
            )
        }
    }
}

/**
 * "Archivados · 2" plegable, con línea arriba (diseño `Inicio`). TalkBack dice si está abierto. [V-04]
 * Sin [count] (todavía no se sabe cuántos hay: se leen de 10 en 10), solo "Archivados". [R-48]
 */
@Composable
fun ArchivedToggle(count: Int?, expanded: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val state = stringResource(if (expanded) R.string.groups_archived_expanded else R.string.groups_archived_collapsed)
    Column(modifier = modifier.padding(top = 4.dp)) {
        HorizontalDivider(color = colors.outlineVariant)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .clickable(onClick = onToggle)
                .semantics {
                    heading()
                    stateDescription = state
                }
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                if (count != null) stringResource(R.string.home_archived, count)
                else stringResource(R.string.home_archived_title),
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = colors.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            Icon(
                if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                null,
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
