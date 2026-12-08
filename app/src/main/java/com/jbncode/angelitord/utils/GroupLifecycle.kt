package com.jbncode.angelitord.utils

import com.jbncode.angelitord.models.AngelitoGroup
import com.jbncode.angelitord.models.GroupStatus
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit

/*
 * Grupo completado o abandonado [M-10 a M-12, V-03]
 *
 * COMPLETED se calcula con la fecha (7 días después del evento o 60 del sorteo) o lo guarda
 * el admin desde el día del evento [R-11]. Aquí se usa la hora del teléfono solo para
 * mostrarlo; quien decide es firestore.rules con la hora del servidor. Los plazos y la
 * fecha base deben ser iguales en los dos lugares.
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

/** El grupo se sorteó y ya terminó: cualquiera puede salir. [M-11, M-12, R-11] */
fun AngelitoGroup.isCompleted(now: Long = System.currentTimeMillis()): Boolean {
    if (status == GroupStatus.COMPLETED) return true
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
 * El admin ya puede marcarlo como completado: sorteado (o revelado), no completado todavía,
 * y desde la medianoche de RD del día del evento. Igual que isMarkingCompleted en
 * firestore.rules. [R-11]
 */
fun AngelitoGroup.canMarkCompleted(now: Long = System.currentTimeMillis()): Boolean =
    (status == GroupStatus.ASSIGNED || status == GroupStatus.REVEALED) &&
        !isCompleted(now) && canReveal(eventDate, now)

/** Todos pueden ver quién le regaló a quién: revelado, o completado después de revelar. [V-02, R-11] */
fun AngelitoGroup.isRevealed(): Boolean =
    status == GroupStatus.REVEALED || (status == GroupStatus.COMPLETED && wasRevealed)

/**
 * "Mié 24 dic": día de la semana, día y mes abreviado. En UTC, como formatEventDate (con la
 * hora del teléfono saldría el día anterior). Para tarjetas; en campos se usa formatEventDate.
 */
fun formatEventDay(eventDate: Long): String =
    DateTimeFormatter.ofPattern("EEE d MMM", SPANISH_RD).withZone(ZoneOffset.UTC)
        .format(Instant.ofEpochMilli(eventDate))
        .replace(".", "")
        .replaceFirstChar { it.uppercase() }

/** "miércoles 24 de diciembre" (vista previa al unirse). En UTC, como formatEventDate. */
fun formatEventLongDay(eventDate: Long): String =
    DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", SPANISH_RD).withZone(ZoneOffset.UTC)
        .format(Instant.ofEpochMilli(eventDate))

/** "7:00 p. m." a partir de los minutos desde la medianoche. */
fun formatEventTime(minutes: Int): String =
    DateTimeFormatter.ofPattern("h:mm a", SPANISH_RD)
        .format(LocalTime.of(minutes / 60, minutes % 60))

private val SPANISH_RD: Locale = Locale.forLanguageTag("es-DO")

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

/** Año del próximo intercambio: el del evento + 1 (o el de hoy + 1 si no tiene fecha). */
fun AngelitoGroup.nextEditionYear(today: LocalDate = LocalDate.now()): Int =
    (eventDate?.let { Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().year } ?: today.year) + 1

/**
 * Datos del grupo para "Repetir el próximo año": la fecha un año después (si ya pasó, sin
 * fecha) y, si el nombre tiene el año del evento, con el año siguiente. Sin miembros ni
 * sorteo: solo se usan nombre, presupuesto, fecha, hora, descripción y lugar.
 */
fun nextYearCopy(group: AngelitoGroup, today: LocalDate = LocalDate.now()): AngelitoGroup {
    val eventDay = group.eventDate?.let { Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }
    val nextDay = eventDay?.plusYears(1)?.takeIf { !it.isBefore(today) }
    val nextYear = group.nextEditionYear(today)
    val yearInName = Regex("\\b${nextYear - 1}\\b")
    val name = if (yearInName.containsMatchIn(group.groupName)) {
        group.groupName.replace(yearInName, "$nextYear")
    } else group.groupName
    return group.copy(
        groupName = name.take(MAX_GROUP_NAME),
        eventDate = nextDay?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli()
    )
}

/** El evento todavía no pasa (o no tiene fecha): se puede reclamar la administración. [M-10] */
fun AngelitoGroup.isBeforeEvent(now: Long = System.currentTimeMillis()): Boolean =
    !isCompleted(now) && !hasEventPassed(eventDate, now)

/** Días completos desde la última vez que el admin abrió la app. [M-10] */
fun daysInactive(lastActiveMillis: Long?, now: Long = System.currentTimeMillis()): Long =
    TimeUnit.MILLISECONDS.toDays(now - (lastActiveMillis ?: LIFECYCLE_BASELINE_MILLIS)).coerceAtLeast(0)
