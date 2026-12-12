package com.jbncode.angelitord.utils

import com.jbncode.angelitord.models.AngelitoGroup
import com.jbncode.angelitord.models.GroupStatus
import java.time.LocalTime
import java.time.ZoneId

/*
 * Recordatorios del evento [N-08]: notificaciones locales 7 días y 1 día antes, a las 9:00
 * en la zona del grupo [R-33]. Salen de los grupos que la app ya tiene: 0 lecturas.
 */

/** Días antes del evento en que se avisa. */
val REMINDER_DAYS_BEFORE = listOf(7, 1)

/** Hora del aviso, en la zona del grupo. */
val REMINDER_TIME: LocalTime = LocalTime.of(9, 0)

/**
 * Un recordatorio programado.
 * @param triggerAt cuándo sale (milisegundos).
 */
data class EventReminder(
    val groupId: String,
    val groupName: String,
    val daysBefore: Int,
    val triggerAt: Long
) {
    /** Uno por grupo y por día de aviso: también es el nombre del trabajo en WorkManager. */
    val key: String get() = "$groupId:$daysBefore"

    /** Si cambia algo de esto (fecha, zona horaria o nombre), hay que volver a programarlo. */
    val signature: String get() = "$triggerAt|$groupName"
}

/**
 * Los recordatorios que deben existir ahora para estos grupos.
 *
 * - El día del evento es la fecha de eventDate (así se guarda) [V-05].
 * - Se avisa a las 9:00 de 7 y 1 días antes, en la zona del grupo [R-33]. Los grupos viejos
 *   sin timeZone usan [zone] (la del teléfono), como antes.
 * - Solo los que todavía no pasaron; sin fecha o completado, ninguno.
 */
fun planReminders(
    groups: List<AngelitoGroup>,
    now: Long = System.currentTimeMillis(),
    zone: ZoneId = ZoneId.systemDefault()
): List<EventReminder> = groups.flatMap { group ->
    val eventDate = group.eventDate
    if (eventDate == null || group.displayStatus(now) == GroupStatus.COMPLETED) return@flatMap emptyList()
    val eventDay = eventLocalDate(eventDate)
    val groupZone = if (group.timeZone != null) group.zone() else zone
    REMINDER_DAYS_BEFORE.mapNotNull { days ->
        val triggerAt = eventDay.minusDays(days.toLong()).atTime(REMINDER_TIME).atZone(groupZone).toInstant().toEpochMilli()
        if (triggerAt > now) EventReminder(group.groupId, group.groupName, days, triggerAt) else null
    }
}
