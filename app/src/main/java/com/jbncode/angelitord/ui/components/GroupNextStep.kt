package com.jbncode.angelitord.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.TextButton
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import com.jbncode.angelitord.ui.theme.cardBorder
import com.jbncode.angelitord.ui.theme.divider
import com.jbncode.angelitord.utils.canMarkCompleted
import com.jbncode.angelitord.utils.formatEventDay
import com.jbncode.angelitord.utils.isRevealed
import com.jbncode.angelitord.utils.nextEditionYear
import com.jbncode.angelitord.utils.placeText
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jbncode.angelitord.R
import com.jbncode.angelitord.models.AngelitoGroup
import com.jbncode.angelitord.models.GroupStatus
import com.jbncode.angelitord.utils.InviteCodes
import com.jbncode.angelitord.utils.MIN_GROUP_MEMBERS
import com.jbncode.angelitord.utils.NextAction
import com.jbncode.angelitord.utils.daysUntilEvent
import com.jbncode.angelitord.utils.displayStatus
import com.jbncode.angelitord.utils.formatBudget
import com.jbncode.angelitord.utils.budgetText
import com.jbncode.angelitord.utils.currencyCode
import com.jbncode.angelitord.utils.currencySymbol
import com.jbncode.angelitord.utils.formatCount
import com.jbncode.angelitord.utils.formatEventDate
import com.jbncode.angelitord.utils.missingMembers
import com.jbncode.angelitord.utils.nextAction
import com.jbncode.angelitord.utils.participants

/**
 * La tarjeta "Siguiente paso" del detalle según el estado y el rol [R-17, R-18]:
 * - Esperando (admin): faltan N, código, WhatsApp y más opciones (E1).
 * - Listo (admin): "Realizar sorteo" abre la hoja de confirmación [R-26] (Grupo).
 * - Sorteado: "Ver mi angelito" [R-15] (GrupoOscuro, E4).
 * - Día del evento (admin): revelar, en verde "solo para ti" (Angelito).
 * - Revelado: ver la lista (E5). Completado tiene su propia tarjeta: [CompletedSummaryCard].
 * Una sola acción principal por estado. Todo sale del grupo en pantalla: 0 lecturas.
 */
@Composable
fun GroupNextStep(
    group: AngelitoGroup,
    currentUserId: String?,
    hasUnseenDraw: Boolean,
    revealedLoaded: Boolean,
    showInviteTip: Boolean,
    onInviteTipDismissed: () -> Unit,
    showDrawTip: Boolean,
    onDrawTipDismissed: () -> Unit,
    onShareWhatsApp: () -> Unit,
    onShowInviteOptions: () -> Unit,
    onCopyCode: () -> Unit,
    onUnlock: () -> Unit,
    onDraw: () -> Unit,
    onSeeAngelito: () -> Unit,
    onReveal: () -> Unit,
    onLoadRevealed: () -> Unit,
    onComplete: () -> Unit,
    revealedPairs: Map<String, String>?,
    modifier: Modifier = Modifier
) {
    val status = group.displayStatus()
    val action = group.nextAction(status, currentUserId)
    val countdown = group.eventDate?.takeIf { daysUntilEvent(it) >= 0 }?.let { eventCountdownText(it) }
    val isParticipant = currentUserId != null && currentUserId in group.participants()
    val isAdmin = currentUserId != null && currentUserId == group.adminId

    // Sorteado (diseño Angelito): "TU ANGELITO" para quien participa y, desde el día del
    // evento, la tarjeta verde del admin para completar o revelar [R-11, R-15, R-18]
    if (status == GroupStatus.ASSIGNED) {
        val adminDay = isAdmin && group.canMarkCompleted()
        Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (isParticipant) {
                MyAngelitoCard(
                    group = group,
                    hasUnseenDraw = hasUnseenDraw,
                    hasViewed = currentUserId in group.viewedBy,
                    onSeeAngelito = onSeeAngelito
                )
            }
            if (adminDay) {
                AdminEventDayCard(group = group, onComplete = onComplete, onReveal = onReveal)
            } else if (!isParticipant) {
                NextStepCard(
                    title = stringResource(R.string.step_organizer_title),
                    body = buildString {
                        append(stringResource(R.string.next_organizer_only))
                        // Cuándo podrá revelar y completar [V-02, R-11]
                        group.eventDate?.let {
                            append("\n\n").append(stringResource(R.string.reveal_from_date, formatEventDate(it)))
                        }
                    }
                )
            }
        }
        return
    }

    // Revelado (diseño Etapa5): quién fue mi angelito, en verde
    if (status == GroupStatus.REVEALED) {
        val myGiver = revealedPairs?.entries?.firstOrNull { it.value == currentUserId }?.key
        RevealedBanner(
            giverName = myGiver?.let { group.memberNames[it]?.ifEmpty { null } ?: stringResource(R.string.member_deleted) },
            onLoad = onLoadRevealed.takeIf { !revealedLoaded },
            modifier = modifier
        )
        return
    }

    when (action) {
        NextAction.INVITE_AS_ADMIN, NextAction.DRAW_AS_ADMIN -> if (group.isLocked) {
            NextStepCard(
                title = stringResource(R.string.step_locked_title),
                body = stringResource(R.string.step_locked_body),
                primary = NextStepAction(stringResource(R.string.detail_unlock), onUnlock, Icons.Default.LockOpen),
                modifier = modifier
            )
        } else if (action == NextAction.INVITE_AS_ADMIN) {
            InviteStep(
                group = group,
                showInviteTip = showInviteTip,
                onInviteTipDismissed = onInviteTipDismissed,
                onShareWhatsApp = onShareWhatsApp,
                onShowInviteOptions = onShowInviteOptions,
                onCopyCode = onCopyCode,
                modifier = modifier
            )
        } else {
            val count = group.participants().size
            val drawText = stringResource(R.string.detail_draw)
            NextStepCard(
                title = stringResource(R.string.step_draw_title),
                body = pluralStringResource(R.plurals.step_draw_body, count, count),
                primary = NextStepAction(drawText, onDraw, Icons.Default.Shuffle),
                secondary = NextStepAction(stringResource(R.string.step_invite_more_people), onShowInviteOptions)
                    .takeIf { group.inviteCode.isNotBlank() },
                // La primera vez que se puede sortear, después del consejo de Invitar [T-02]
                primaryWrapper = { button ->
                    CoachMark(
                        show = showDrawTip,
                        title = stringResource(R.string.tip_draw_title),
                        text = stringResource(R.string.tip_draw_body),
                        onDismiss = onDrawTipDismissed,
                        content = button
                    )
                },
                modifier = modifier
            )
        }

        NextAction.WAIT_FOR_MEMBERS -> {
            val missing = group.missingMembers()
            NextStepCard(
                title = stringResource(R.string.step_wait_members_title),
                body = if (missing > 0) pluralStringResource(R.plurals.next_wait_members, missing, missing)
                else stringResource(R.string.next_wait_draw),
                modifier = modifier
            )
        }

        NextAction.WAIT_FOR_DRAW -> NextStepCard(
            title = stringResource(R.string.step_wait_draw_title),
            body = stringResource(R.string.next_wait_draw),
            modifier = modifier
        )

        NextAction.SEE_ANGELITO, NextAction.PREPARE_GIFT -> {
            val firstLook = action == NextAction.SEE_ANGELITO
            NextStepCard(
                // N-06: hasta que vea su angelito de este sorteo
                title = stringResource(
                    when {
                        hasUnseenDraw -> R.string.step_new_draw_title
                        firstLook -> R.string.step_see_title
                        else -> R.string.step_gift_title
                    }
                ),
                body = when {
                    firstLook && countdown != null -> stringResource(R.string.step_see_body_countdown, countdown)
                    firstLook -> stringResource(R.string.step_see_body)
                    countdown != null -> stringResource(R.string.step_gift_body_countdown, countdown)
                    else -> stringResource(R.string.step_gift_body)
                },
                primary = NextStepAction(stringResource(R.string.detail_see_angelito), onSeeAngelito),
                modifier = modifier
            )
        }

        NextAction.REVEAL_AS_ADMIN -> NextStepCard(
            label = stringResource(R.string.step_admin_label),
            title = stringResource(R.string.step_reveal_title),
            body = stringResource(R.string.reveal_ready),
            tone = NextStepTone.Secondary,
            primary = NextStepAction(stringResource(R.string.step_reveal_button), onReveal),
            secondary = NextStepAction(stringResource(R.string.detail_see_angelito), onSeeAngelito)
                .takeIf { currentUserId != null && currentUserId in group.participants() },
            secondaryOutlined = true,
            modifier = modifier
        )

        NextAction.ORGANIZER_ONLY -> NextStepCard(
            title = stringResource(R.string.step_organizer_title),
            body = buildString {
                append(stringResource(R.string.next_organizer_only))
                // Cuándo podrá revelar [V-02]
                group.eventDate?.let { append("\n\n").append(stringResource(R.string.reveal_from_date, formatEventDate(it))) }
            },
            modifier = modifier
        )

        NextAction.SEE_REVEAL -> NextStepCard(
            title = stringResource(R.string.step_revealed_title),
            body = stringResource(R.string.step_revealed_body),
            primary = NextStepAction(stringResource(R.string.step_revealed_button), onLoadRevealed)
                .takeIf { !revealedLoaded },
            modifier = modifier
        )

        NextAction.FINISHED -> Unit // CompletedSummaryCard
    }
}

/**
 * "TU ANGELITO" (diseño `Angelito`) [R-15]: tarjeta tonal con el regalo, el botón de 52 dp
 * "Ver mi angelito" y, abajo, presupuesto, día y lugar. 0 lecturas: abrir el angelito lee
 * solo la asignación propia.
 */
@Composable
fun MyAngelitoCard(
    group: AngelitoGroup,
    hasUnseenDraw: Boolean,
    hasViewed: Boolean,
    onSeeAngelito: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(20.dp)
    val facts = listOfNotNull(
        group.budgetText(), // con la moneda del grupo [R-32]
        group.eventDate?.let { formatEventDay(it) },
        group.placeText()
    )
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surfaceContainerLow)
            .border(1.dp, colors.cardBorder, shape)
            .padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            // N-06: hasta que vea su angelito de este sorteo
            text = stringResource(if (hasUnseenDraw) R.string.angelito_label_new else R.string.angelito_label),
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.6.sp,
            color = if (hasUnseenDraw) colors.primary else colors.onSurfaceVariant,
            modifier = Modifier.semantics { heading() }
        )
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(colors.tertiaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Outlined.CardGiftcard, null, tint = colors.tertiary, modifier = Modifier.size(40.dp))
        }
        Text(
            text = stringResource(if (hasViewed) R.string.angelito_body_seen else R.string.angelito_body),
            fontSize = 15.sp,
            lineHeight = 21.sp,
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Button(
            onClick = onSeeAngelito,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
        ) {
            Text(stringResource(R.string.detail_see_angelito), fontSize = 16.sp, fontWeight = FontWeight.Medium)
        }
        if (facts.isNotEmpty()) {
            HorizontalDivider(color = colors.divider, modifier = Modifier.padding(top = 4.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                facts.forEach { Text(it, fontSize = 13.sp, color = colors.onSurfaceVariant, maxLines = 1) }
            }
        }
    }
}

/**
 * Solo para el admin, desde el día del evento (diseño `Angelito`): marcar como completado
 * [R-11] y, si todavía no se reveló, revelar [V-02].
 */
@Composable
fun AdminEventDayCard(group: AngelitoGroup, onComplete: () -> Unit, onReveal: () -> Unit, modifier: Modifier = Modifier) {
    val days = group.eventDate?.let { daysUntilEvent(it) } ?: 0
    NextStepCard(
        label = stringResource(R.string.step_admin_label),
        title = if (days >= 0) stringResource(R.string.admin_day_title_today)
        else stringResource(R.string.admin_day_title_past, group.eventDate?.let { formatEventDay(it) }.orEmpty()),
        body = stringResource(R.string.admin_day_body),
        tone = NextStepTone.Secondary,
        primary = NextStepAction(stringResource(R.string.complete_button), onComplete),
        secondary = NextStepAction(stringResource(R.string.step_reveal_button), onReveal)
            .takeIf { group.status == GroupStatus.ASSIGNED },
        secondaryOutlined = true,
        modifier = modifier
    )
}

/** "¡SE REVELÓ EL SORTEO! Tu angelito fue …" (diseño `Etapa5-Revelado`). */
@Composable
fun RevealedBanner(giverName: String?, onLoad: (() -> Unit)?, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(colors.secondaryContainer)
            .padding(horizontal = 16.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(colors.secondary),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Outlined.StarOutline, null, tint = colors.onSecondary, modifier = Modifier.size(30.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = stringResource(R.string.revealed_banner_label),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp,
                color = colors.secondary,
                modifier = Modifier.semantics { heading() }
            )
            if (giverName != null) {
                Text(
                    text = buildAnnotatedString {
                        append(stringResource(R.string.revealed_banner_giver))
                        append(" ")
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(giverName) }
                    },
                    fontSize = 17.sp,
                    lineHeight = 23.sp,
                    color = colors.onSecondaryContainer
                )
            } else {
                Text(
                    text = stringResource(R.string.step_revealed_body),
                    fontSize = 15.sp,
                    lineHeight = 21.sp,
                    color = colors.onSecondaryContainer
                )
                onLoad?.let {
                    TextButton(
                        onClick = it,
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                        colors = androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor = colors.secondary)
                    ) {
                        Text(stringResource(R.string.step_revealed_button), fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    }
}

/** Admin, con el sorteo revelado (diseño `Etapa5-Revelado`): completar para archivarlo. [R-11] */
@Composable
fun CompleteRevealedCard(onComplete: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    AngelitoCard(
        modifier = modifier,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(stringResource(R.string.complete_revealed_body), fontSize = 14.sp, lineHeight = 20.sp, color = colors.onSurfaceVariant)
        Button(
            onClick = onComplete,
            colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                containerColor = colors.secondary,
                contentColor = colors.onSecondary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Text(stringResource(R.string.complete_button), fontSize = 15.sp, fontWeight = FontWeight.Medium)
        }
    }
}

/** Esperando miembros, admin (diseño `Etapa1-Esperando`). */
@Composable
private fun InviteStep(
    group: AngelitoGroup,
    showInviteTip: Boolean,
    onInviteTipDismissed: () -> Unit,
    onShareWhatsApp: () -> Unit,
    onShowInviteOptions: () -> Unit,
    onCopyCode: () -> Unit,
    modifier: Modifier
) {
    val colors = MaterialTheme.colorScheme
    val missing = group.missingMembers()
    val count = group.participants().size
    val hasCode = group.inviteCode.isNotBlank()

    NextStepCard(
        title = if (missing > 0) pluralStringResource(R.plurals.card_missing_members, missing, missing)
        else stringResource(R.string.step_wait_members_title),
        primary = NextStepAction(stringResource(R.string.step_invite_whatsapp), onShareWhatsApp, enabled = hasCode),
        secondary = NextStepAction(stringResource(R.string.step_invite_more), onShowInviteOptions, enabled = hasCode),
        secondaryOutlined = true,
        // Espera a que haya código: el consejo señala un botón que ya funciona [T-02]
        primaryWrapper = { button ->
            CoachMark(
                show = showInviteTip && hasCode,
                title = stringResource(R.string.tip_invite_title),
                text = stringResource(R.string.tip_invite_body),
                onDismiss = onInviteTipDismissed,
                content = button
            )
        },
        modifier = modifier
    ) {
        // Barra de cuántos hay de los 3 mínimos. El texto de abajo dice el número.
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(colors.surfaceContainerLow)
                    .clearAndSetSemantics {}
            ) {
                Box(
                    Modifier
                        .fillMaxWidth((count.toFloat() / MIN_GROUP_MEMBERS).coerceIn(0f, 1f))
                        .fillMaxHeight()
                        .background(colors.primary)
                )
            }
            Text(
                text = stringResource(R.string.step_invite_progress, count.coerceAtMost(MIN_GROUP_MEMBERS), MIN_GROUP_MEMBERS),
                fontSize = 13.sp,
                color = colors.onPrimaryContainer
            )
        }
        // Código corto para unirse [E-02]
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(colors.surfaceContainerLowest)
                .padding(start = 16.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}) {
                Text(stringResource(R.string.step_invite_code), fontSize = 11.sp, color = colors.onSurfaceVariant)
                Text(
                    text = if (hasCode) InviteCodes.format(group.inviteCode) else stringResource(R.string.invite_code_generating),
                    fontSize = if (hasCode) 22.sp else 15.sp,
                    fontWeight = if (hasCode) FontWeight.Bold else FontWeight.Normal,
                    letterSpacing = if (hasCode) 3.sp else 0.sp,
                    color = colors.onSurface
                )
            }
            if (hasCode) {
                IconButton(onClick = onCopyCode, modifier = Modifier.size(44.dp)) {
                    Icon(
                        Icons.Default.ContentCopy,
                        contentDescription = stringResource(R.string.detail_copy_code),
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

/**
 * Grupo completado (diseño `Etapa6-Completado`): resumen y acciones finales. No usa la
 * tarjeta roja: ya no hay un siguiente paso. [M-11, M-13, V-03]
 */
@Composable
fun CompletedSummaryCard(group: AngelitoGroup, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val participants = group.participants()
    val viewed = participants.count { it in group.viewedBy }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(colors.surfaceContainerHighest)
            .padding(horizontal = 16.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = stringResource(R.string.completed_title),
            fontSize = 19.sp,
            fontWeight = FontWeight.Medium,
            color = colors.onSurface
        )
        Text(
            text = group.eventDate?.let { stringResource(R.string.completed_body_date, formatEventDate(it)) }
                ?: stringResource(R.string.completed_body),
            fontSize = 14.sp,
            lineHeight = 20.sp,
            color = colors.onSurfaceVariant
        )
        Row(
            modifier = Modifier.padding(top = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Stat(
                formatCount(group.members.size),
                pluralStringResource(R.plurals.completed_members, group.members.size),
                Modifier.weight(1f)
            )
            Stat(
                "${formatCount(viewed)}/${formatCount(participants.size)}",
                pluralStringResource(R.plurals.completed_viewed, viewed),
                Modifier.weight(1f)
            )
            group.budget?.let {
                Stat(
                    formatBudget(it),
                    stringResource(R.string.completed_budget, currencySymbol(group.currencyCode())), // [R-32]
                    Modifier.weight(1f)
                )
            }
                ?: Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
private fun Stat(value: String, label: String, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(colors.surface)
            .padding(10.dp)
            .semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(value, fontSize = 20.sp, fontWeight = FontWeight.Medium, color = colors.onSurface)
        Text(label, fontSize = 12.sp, color = colors.onSurfaceVariant)
    }
}

/** Acciones de un grupo completado: ver el sorteo, ocultar y salir. */
@Composable
fun CompletedActionsCard(
    group: AngelitoGroup,
    isHidden: Boolean,
    isAdmin: Boolean,
    onSeePairs: () -> Unit,
    onRepeat: () -> Unit,
    onHiddenChange: (Boolean) -> Unit,
    onLeave: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    AngelitoCard(modifier = modifier) {
        if (group.isRevealed()) {
            ActionRow(Icons.AutoMirrored.Filled.ArrowForward, stringResource(R.string.completed_see_pairs), onSeePairs, chevron = true)
            ListDivider(start = 0.dp)
        }
        // Repetir el próximo año: solo el admin [Etapa6]
        if (isAdmin) {
            ActionRow(
                Icons.Default.Autorenew,
                stringResource(R.string.repeat_title),
                onRepeat,
                subtitle = stringResource(R.string.repeat_hint, group.nextEditionYear())
            )
            ListDivider(start = 0.dp)
        }
        ActionRow(
            if (isHidden) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
            stringResource(if (isHidden) R.string.group_unhide else R.string.group_hide),
            { onHiddenChange(!isHidden) }
        )
        ListDivider(start = 0.dp)
        ActionRow(Icons.AutoMirrored.Filled.ExitToApp, stringResource(R.string.detail_leave), onLeave, color = colors.error)
    }
}

@Composable
private fun ActionRow(
    icon: ImageVector,
    text: String,
    onClick: () -> Unit,
    chevron: Boolean = false,
    color: Color = MaterialTheme.colorScheme.onSurface,
    subtitle: String? = null
) {
    val iconTint = if (color == MaterialTheme.colorScheme.onSurface) MaterialTheme.colorScheme.onSurfaceVariant else color
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(start = 16.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Column(
            Modifier
                .weight(1f)
                .padding(vertical = 8.dp)
        ) {
            Text(
                text = text,
                fontSize = 15.sp,
                fontWeight = if (color != MaterialTheme.colorScheme.onSurface) FontWeight.Medium else FontWeight.Normal,
                color = color
            )
            subtitle?.let { Text(it, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        if (chevron) {
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
