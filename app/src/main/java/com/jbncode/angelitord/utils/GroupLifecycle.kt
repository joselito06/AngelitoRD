package com.jbncode.angelitord.utils

import com.jbncode.angelitord.models.AngelitoGroup
import com.jbncode.angelitord.models.GroupStatus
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
    !isCompleted(now) && (eventDate == null || eventDate > now)

/** Días completos desde la última vez que el admin abrió la app. [M-10] */
fun daysInactive(lastActiveMillis: Long?, now: Long = System.currentTimeMillis()): Long =
    TimeUnit.MILLISECONDS.toDays(now - (lastActiveMillis ?: LIFECYCLE_BASELINE_MILLIS)).coerceAtLeast(0)
