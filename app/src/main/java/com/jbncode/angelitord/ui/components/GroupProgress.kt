package com.jbncode.angelitord.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape
import com.jbncode.angelitord.R
import com.jbncode.angelitord.models.AngelitoGroup
import com.jbncode.angelitord.models.GroupStatus
import com.jbncode.angelitord.models.User
import com.jbncode.angelitord.utils.GroupStep
import com.jbncode.angelitord.utils.NextAction
import com.jbncode.angelitord.utils.currentStep
import com.jbncode.angelitord.utils.missingMembers
import com.jbncode.angelitord.utils.nextAction
import com.jbncode.angelitord.utils.participants

private val stepLabels: List<Pair<GroupStep, Int>> = listOf(
    GroupStep.CREATE to R.string.steps_create,
    GroupStep.INVITE to R.string.steps_invite,
    GroupStep.DRAW to R.string.steps_draw,
    GroupStep.EXCHANGE to R.string.steps_exchange
)

/**
 * Pasos Crear → Invitar → Sortear → Intercambio y, debajo, qué le toca hacer ahora a
 * esta persona según el estado y si es admin. [UI-03, T-03] Reemplaza GroupStatusCard.
 *
 * @param status el que ve el usuario (displayStatus), para que COMPLETED cuente.
 */
@Composable
fun GroupProgressCard(
    group: AngelitoGroup,
    status: GroupStatus,
    currentUserId: String?,
    modifier: Modifier = Modifier
) {
    Card(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            StepIndicator(current = currentStep(status))
            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
            NextActionMessage(group = group, action = group.nextAction(status, currentUserId))
        }
    }
}

/** Los cuatro pasos con el actual resaltado. TalkBack lo lee de una vez: "Paso 2 de 4: Invitar". */
@Composable
private fun StepIndicator(current: GroupStep?) {
    // null = terminó: todos los pasos hechos
    val currentIndex = current?.ordinal ?: stepLabels.size
    val description = if (current == null) {
        stringResource(R.string.steps_all_done)
    } else {
        stringResource(
            R.string.steps_description,
            currentIndex + 1,
            stepLabels.size,
            stringResource(stepLabels[currentIndex].second)
        )
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clearAndSetSemantics { contentDescription = description }
    ) {
        stepLabels.forEachIndexed { index, (_, label) ->
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                StepCircle(
                    number = index + 1,
                    isDone = index < currentIndex,
                    isCurrent = index == currentIndex,
                    lineBefore = if (index == 0) null else index <= currentIndex,
                    lineAfter = if (index == stepLabels.lastIndex) null else index < currentIndex
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(label),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (index == currentIndex) FontWeight.Bold else FontWeight.Normal,
                    color = if (index == currentIndex) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

/**
 * Círculo del paso con las líneas que lo unen a los vecinos (null = no hay línea de ese lado;
 * true = tramo ya recorrido). El número no crece con la letra del teléfono para caber en el
 * círculo; el nombre del paso, debajo, sí crece. [UI-08]
 */
@Composable
private fun StepCircle(
    number: Int,
    isDone: Boolean,
    isCurrent: Boolean,
    lineBefore: Boolean?,
    lineAfter: Boolean?
) {
    val reached = MaterialTheme.colorScheme.primary
    val pending = MaterialTheme.colorScheme.outlineVariant
    val circleSize = 28.dp
    val fontSize = with(LocalDensity.current) { 13.dp.toSp() }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(circleSize),
        contentAlignment = Alignment.Center
    ) {
        lineBefore?.let { done ->
            Box(
                Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxWidth(0.5f)
                    .height(2.dp)
                    .background(if (done) reached else pending)
            )
        }
        lineAfter?.let { done ->
            Box(
                Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxWidth(0.5f)
                    .height(2.dp)
                    .background(if (done) reached else pending)
            )
        }
        val circle = Modifier
            .size(circleSize)
            .clip(CircleShape)
        when {
            isDone -> Box(
                circle.background(MaterialTheme.colorScheme.secondary),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }

            isCurrent -> Box(circle.background(reached), contentAlignment = Alignment.Center) {
                Text(
                    "$number",
                    color = MaterialTheme.colorScheme.onPrimary,
                    fontSize = fontSize,
                    fontWeight = FontWeight.Bold
                )
            }

            else -> Box(
                circle
                    .background(MaterialTheme.colorScheme.surface)
                    .border(2.dp, pending, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "$number",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = fontSize
                )
            }
        }
    }
}

/** "Qué toca ahora" para esta persona. [T-03] */
@Composable
private fun NextActionMessage(group: AngelitoGroup, action: NextAction) {
    val missing = group.missingMembers()
    // Sin contar a quien solo organiza [S-10]
    val count = group.participants().size
    val message = when (action) {
        NextAction.INVITE_AS_ADMIN ->
            if (missing > 0) pluralStringResource(R.plurals.next_invite_admin, missing, missing)
            else stringResource(R.string.next_invite_admin_more)
        NextAction.WAIT_FOR_MEMBERS ->
            if (missing > 0) pluralStringResource(R.plurals.next_wait_members, missing, missing)
            else stringResource(R.string.next_wait_draw)
        NextAction.DRAW_AS_ADMIN -> pluralStringResource(R.plurals.next_draw_admin, count, count)
        NextAction.WAIT_FOR_DRAW -> stringResource(R.string.next_wait_draw)
        NextAction.SEE_ANGELITO -> stringResource(R.string.next_see_angelito)
        NextAction.PREPARE_GIFT -> stringResource(R.string.next_prepare_gift)
        NextAction.REVEAL_AS_ADMIN -> stringResource(R.string.next_reveal_admin)
        NextAction.SEE_REVEAL -> stringResource(R.string.next_see_reveal)
        NextAction.ORGANIZER_ONLY -> stringResource(R.string.next_organizer_only)
        NextAction.FINISHED -> stringResource(R.string.next_finished)
    }
    // Antes del intercambio, la cuenta regresiva como recordatorio [V-05]
    val countdown = group.eventDate
        ?.takeIf { action == NextAction.SEE_ANGELITO || action == NextAction.PREPARE_GIFT }
        ?.let { eventCountdownText(it) }

    Row(
        modifier = Modifier.semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            Icons.Default.Lightbulb,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.tertiary,
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(
                text = stringResource(R.string.next_title),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            countdown?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(text = message, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/**
 * Para el admin, con el grupo sorteado: cuántos y quiénes ya abrieron su angelito. [M-14]
 * Solo usa viewedBy del grupo [S-07]: dice QUIÉN lo abrió, nunca a quién le tocó. Las
 * asignaciones no se leen (el admin no puede, por las reglas).
 *
 * @param members los miembros ya cargados con sus nombres (memberNames, 0 lecturas [P-01]).
 */
@Composable
fun ViewedByCard(
    group: AngelitoGroup,
    members: List<User>,
    modifier: Modifier = Modifier
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    // Solo quienes participan tienen angelito [S-10]
    val participants = group.participants()
    val total = participants.size
    val viewed = participants.count { it in group.viewedBy }

    val colors = MaterialTheme.colorScheme
    val deletedName = stringResource(R.string.member_deleted)
    // "Faltan: Luis y Carmen" (primer nombre, en el orden de la lista)
    val missing = participants.filter { it !in group.viewedBy }
        .map { uid -> group.memberNames[uid]?.ifEmpty { deletedName }?.substringBefore(' ') ?: deletedName }

    // Diseño `Angelito`: título y conteo, barra verde de 6 dp y quiénes faltan
    AngelitoCard(modifier = modifier) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.semantics(mergeDescendants = true) {}
            ) {
                Text(
                    text = stringResource(R.string.viewed_title_short),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = colors.onSurface,
                    modifier = Modifier
                        .weight(1f)
                        .semantics { heading() }
                )
                Text(
                    text = stringResource(R.string.viewed_count, viewed, total),
                    fontSize = 14.sp,
                    color = colors.onSurfaceVariant
                )
            }
            // El texto de arriba ya dice el número: la barra es solo visual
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
                        .fillMaxWidth(if (total == 0) 0f else viewed.toFloat() / total)
                        .height(6.dp)
                        .background(colors.secondary)
                )
            }
            Text(
                text = when {
                    missing.isEmpty() -> stringResource(R.string.viewed_all)
                    else -> stringResource(R.string.viewed_missing, joinNames(missing, stringResource(R.string.list_and)))
                },
                fontSize = 13.sp,
                color = colors.onSurfaceVariant
            )
            // Solo ves quién lo abrió, nunca a quién le tocó [S-07]
            Text(
                text = stringResource(R.string.viewed_privacy),
                fontSize = 12.sp,
                color = colors.onSurfaceVariant
            )

            TextButton(
                onClick = { expanded = !expanded },
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(stringResource(if (expanded) R.string.viewed_hide else R.string.viewed_show))
            }

            if (expanded) {
                // Primero quienes ya lo vieron; dentro de cada grupo, el orden de la lista de miembros
                members.filter { it.userId in participants }
                    .sortedByDescending { it.userId in group.viewedBy }.forEach { member ->
                    ViewedRow(member = member, hasViewed = member.userId in group.viewedBy)
                }
            }
        }
    }
}

/** "Luis, Carmen y Ana". */
internal fun joinNames(names: List<String>, and: String): String = when (names.size) {
    0 -> ""
    1 -> names[0]
    else -> names.dropLast(1).joinToString(", ") + " $and " + names.last()
}

@androidx.compose.ui.tooling.preview.Preview(heightDp = 900)
@Composable
private fun GroupProgressPreview() {
    val group = AngelitoGroup(
        adminId = "a",
        members = listOf("a", "b", "c", "d", "e"),
        viewedBy = listOf("a", "c", "e"),
        eventDate = System.currentTimeMillis() + 12L * 24 * 60 * 60 * 1000
    )
    val members = listOf(
        User(userId = "a", name = "Ana María"), User(userId = "b", name = "Luis Pérez"),
        User(userId = "c", name = "Carmen"), User(userId = "d", name = "Diego Rosa"),
        User(userId = "e", name = "", isAnonymized = true)
    )
    com.jbncode.angelitord.ui.theme.AngelitoRDTheme(darkTheme = true) {
        androidx.compose.material3.Surface {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                GroupProgressCard(group.copy(members = listOf("a")), GroupStatus.PENDING, "a")
                GroupProgressCard(group, GroupStatus.ASSIGNED, "c")
                ViewedByCard(group, members)
            }
        }
    }
}

@Composable
private fun ViewedRow(member: User, hasViewed: Boolean) {
    val name = if (member.isAnonymized) stringResource(R.string.member_deleted) else member.name
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically
    ) {
        UserAvatar(name = if (member.isAnonymized) "" else member.name, uid = member.userId, size = 32.dp)
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = name,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(8.dp))
        // Ícono y texto: el estado no depende solo del color [UI-08]
        Icon(
            if (hasViewed) Icons.Default.CheckCircle else Icons.Default.Schedule,
            contentDescription = null,
            tint = if (hasViewed) MaterialTheme.colorScheme.secondary
            else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = stringResource(if (hasViewed) R.string.viewed_yes else R.string.viewed_no),
            style = MaterialTheme.typography.labelLarge,
            color = if (hasViewed) MaterialTheme.colorScheme.secondary
            else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
