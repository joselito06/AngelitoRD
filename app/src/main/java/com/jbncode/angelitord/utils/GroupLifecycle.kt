package com.jbncode.angelitord.utils

import com.jbncode.angelitord.models.AngelitoGroup
import com.jbncode.angelitord.models.GroupStatus
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit

/*
 * Grupo completado o abandonado [M-10 a M-12, V-03]
 *
 * COMPLETED no se guarda en Firestore: se calcula. Aquí se usa la hora del teléfono solo
 * para mostrarlo; quien decide es firestore.rules con la hora del servidor. Los plazos y
 * la fecha base deben ser iguales en los dos lugares.
 */

const val COMPLETED_DAYS_AFTER_EVENT = 7L
const val COMPLETED_DAYS_AFTER_DRAW = 60L
const val ADMIN_INACTIVE_DAYS = 30L

/**
 * 1 de enero de 2027 (UTC). Se usa cuando falta drawnAt (sorteos viejos) o lastActiveAt
 * (usuarios que no han abierto la versión nueva), para que los plazos empiecen a contar ahí.
 */
const val LIFECYCLE_BASELINE_MILLIS = 1_798_761_600_000L

/**
 * eventDate es la medianoche UTC del día elegido (así la da el calendario). El día termina
 * 28 horas después: a la medianoche de República Dominicana (UTC-4).
 */
private const val EVENT_DAY_HOURS = 28L

/**
 * Desde cuándo se puede revelar: la medianoche de RD del día del evento, 4 horas después
 * de eventDate (medianoche UTC). Igual en firestore.rules (revealOk). [V-02]
 */
private const val REVEAL_FROM_HOURS = 4L

/** El admin ya puede revelar quién le regaló a quién. Sin fecha del evento, nunca. [V-02] */
fun canReveal(eventDate: Long?, now: Long = System.currentTimeMillis()): Boolean =
    eventDate != null && now >= eventDate + TimeUnit.HOURS.toMillis(REVEAL_FROM_HOURS)

/** Ya terminó el día del evento. Sin fecha, nunca pasa. [M-10, S-08, G-03] */
fun hasEventPassed(eventDate: Long?, now: Long = System.currentTimeMillis()): Boolean =
    eventDate != null && now > eventDate + TimeUnit.HOURS.toMillis(EVENT_DAY_HOURS)

/** dd/MM/yyyy. Siempre en UTC: con la hora del teléfono saldría el día anterior. */
fun formatEventDate(eventDate: Long): String =
    DateTimeFormatter.ofPattern("dd/MM/yyyy").withZone(ZoneOffset.UTC).format(Instant.ofEpochMilli(eventDate))

/**
 * Días que faltan para el evento: 0 = hoy, 1 = mañana, negativo = ya pasó. [V-05]
 * El día del evento es la fecha UTC de eventDate (así se guardó); [today] es la fecha
 * del teléfono, la que la persona ve en su calendario.
 */
fun daysUntilEvent(eventDate: Long, today: LocalDate = LocalDate.now()): Long {
    val eventDay = Instant.ofEpochMilli(eventDate).atZone(ZoneOffset.UTC).toLocalDate()
    return ChronoUnit.DAYS.between(today, eventDay)
}

/** El grupo se sorteó y ya terminó: cualquiera puede salir. [M-11, M-12] */
fun AngelitoGroup.isCompleted(now: Long = System.currentTimeMillis()): Boolean {
    if (status == GroupStatus.PENDING || status == GroupStatus.READY) return false
    val end = if (eventDate != null) {
        eventDate + TimeUnit.DAYS.toMillis(COMPLETED_DAYS_AFTER_EVENT)
    } else {
        val drawn = drawnAt?.let { TimeUnit.SECONDS.toMillis(it.seconds) } ?: LIFECYCLE_BASELINE_MILLIS
        drawn + TimeUnit.DAYS.toMillis(COMPLETED_DAYS_AFTER_DRAW)
    }
    return now > end
}

/**
 * El estado que ve el usuario. [V-03]
 * READY guardado = 3 o más miembros; si el admin solo organiza y quedan menos de 3
 * participantes, todavía no se puede sortear: se muestra como PENDING. [S-10]
 */
fun AngelitoGroup.displayStatus(now: Long = System.currentTimeMillis()): GroupStatus = when {
    isCompleted(now) -> GroupStatus.COMPLETED
    status == GroupStatus.READY && participants().size < MIN_GROUP_MEMBERS -> GroupStatus.PENDING
    else -> status
}

/** El evento todavía no pasa (o no tiene fecha): se puede reclamar la administración. [M-10] */
fun AngelitoGroup.isBeforeEvent(now: Long = System.currentTimeMillis()): Boolean =
    !isCompleted(now) && !hasEventPassed(eventDate, now)

/** Días completos desde la última vez que el admin abrió la app. [M-10] */
fun daysInactive(lastActiveMillis: Long?, now: Long = System.currentTimeMillis()): Long =
    TimeUnit.MILLISECONDS.toDays(now - (lastActiveMillis ?: LIFECYCLE_BASELINE_MILLIS)).coerceAtLeast(0)
