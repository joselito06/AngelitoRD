package com.jbncode.angelitord.utils

import com.jbncode.angelitord.models.AngelitoGroup
import com.jbncode.angelitord.models.GroupStatus
import java.time.Instant
import java.time.ZoneOffset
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

/** Ya terminó el día del evento. Sin fecha, nunca pasa. [M-10, S-08, G-03] */
fun hasEventPassed(eventDate: Long?, now: Long = System.currentTimeMillis()): Boolean =
    eventDate != null && now > eventDate + TimeUnit.HOURS.toMillis(EVENT_DAY_HOURS)

/** dd/MM/yyyy. Siempre en UTC: con la hora del teléfono saldría el día anterior. */
fun formatEventDate(eventDate: Long): String =
    DateTimeFormatter.ofPattern("dd/MM/yyyy").withZone(ZoneOffset.UTC).format(Instant.ofEpochMilli(eventDate))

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

/** El estado que ve el usuario. [V-03] */
fun AngelitoGroup.displayStatus(now: Long = System.currentTimeMillis()): GroupStatus =
    if (isCompleted(now)) GroupStatus.COMPLETED else status

/** El evento todavía no pasa (o no tiene fecha): se puede reclamar la administración. [M-10] */
fun AngelitoGroup.isBeforeEvent(now: Long = System.currentTimeMillis()): Boolean =
    !isCompleted(now) && !hasEventPassed(eventDate, now)

/** Días completos desde la última vez que el admin abrió la app. [M-10] */
fun daysInactive(lastActiveMillis: Long?, now: Long = System.currentTimeMillis()): Long =
    TimeUnit.MILLISECONDS.toDays(now - (lastActiveMillis ?: LIFECYCLE_BASELINE_MILLIS)).coerceAtLeast(0)
