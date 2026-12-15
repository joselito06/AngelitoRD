package com.jbncode.angelitord.utils

import android.text.format.DateFormat
import com.google.firebase.Timestamp
import com.jbncode.angelitord.models.AngelitoGroup
import java.time.format.FormatStyle
import com.jbncode.angelitord.models.GroupStatus
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale
import java.time.ZoneId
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

/*
 * Zona horaria del evento [R-33]
 *
 * eventDate es la medianoche UTC del día elegido. Cada grupo guarda la zona de su evento
 * (timeZone) y su diferencia con UTC en esa fecha (utcOffsetMinutes). Con ella:
 *   inicio del día = eventDate - utcOffsetMinutes * 60000
 *   fin del día    = inicio + 24 h
 * Los grupos viejos no tienen los campos: se toman como República Dominicana (-240), que da
 * lo mismo de antes (inicio = +4 h, fin = +28 h). Igual en firestore.rules (eventDayStart).
 */

const val DEFAULT_TIME_ZONE = "America/Santo_Domingo"
const val DEFAULT_UTC_OFFSET_MINUTES = -240

/** Límites de las zonas reales: UTC-12 a UTC+14. Iguales en firestore.rules (isUtcOffsetOk). */
const val MIN_UTC_OFFSET_MINUTES = -720
const val MAX_UTC_OFFSET_MINUTES = 840

private val DAY_MILLIS = TimeUnit.DAYS.toMillis(1)

fun isValidUtcOffset(minutes: Int?): Boolean =
    minutes != null && minutes in MIN_UTC_OFFSET_MINUTES..MAX_UTC_OFFSET_MINUTES

/** La diferencia con UTC del grupo; los grupos viejos (o con un valor raro), la de RD. */
fun AngelitoGroup.offsetMinutes(): Int = utcOffsetMinutes?.takeIf { isValidUtcOffset(it) } ?: DEFAULT_UTC_OFFSET_MINUTES

/** La zona del grupo; los grupos viejos (o con un nombre que el teléfono no conoce), la de RD. */
fun AngelitoGroup.zone(): ZoneId = zoneOrDefault(timeZone)

fun zoneOrDefault(id: String?): ZoneId =
    id?.let { runCatching { ZoneId.of(it) }.getOrNull() } ?: ZoneId.of(DEFAULT_TIME_ZONE)

/** La fecha del evento (el día del calendario, sin hora). */
fun eventLocalDate(eventDate: Long): LocalDate = Instant.ofEpochMilli(eventDate).atZone(ZoneOffset.UTC).toLocalDate()

/**
 * Diferencia con UTC de [zone] al empezar el día del evento (así se respeta el horario de
 * verano). Sin fecha, la de hoy. Es lo que se guarda en utcOffsetMinutes. [R-33]
 */
fun utcOffsetMinutesOn(eventDate: Long?, zone: ZoneId, today: LocalDate = LocalDate.now(zone)): Int {
    val day = eventDate?.let { eventLocalDate(it) } ?: today
    return day.atStartOfDay(zone).offset.totalSeconds / 60
}

/** Cuándo empieza el día del evento en la zona del grupo (milisegundos). */
fun eventDayStart(eventDate: Long, offsetMinutes: Int = DEFAULT_UTC_OFFSET_MINUTES): Long =
    eventDate - offsetMinutes * 60_000L

/** Cuándo termina el día del evento en la zona del grupo: 24 horas después de empezar. */
fun eventDayEnd(eventDate: Long, offsetMinutes: Int = DEFAULT_UTC_OFFSET_MINUTES): Long =
    eventDayStart(eventDate, offsetMinutes) + DAY_MILLIS

/**
 * El admin ya puede revelar quién le regaló a quién: desde que empieza el día del evento en la
 * zona del grupo. Sin fecha del evento, nunca. Igual que revealOk en firestore.rules. [V-02, R-33]
 */
fun canReveal(
    eventDate: Long?,
    now: Long = System.currentTimeMillis(),
    offsetMinutes: Int = DEFAULT_UTC_OFFSET_MINUTES
): Boolean = eventDate != null && now >= eventDayStart(eventDate, offsetMinutes)

/** Ya terminó el día del evento en la zona del grupo. Sin fecha, nunca pasa. [M-10, S-08, G-03, R-33] */
fun hasEventPassed(
    eventDate: Long?,
    now: Long = System.currentTimeMillis(),
    offsetMinutes: Int = DEFAULT_UTC_OFFSET_MINUTES
): Boolean = eventDate != null && now > eventDayEnd(eventDate, offsetMinutes)

/** Ya empezó el día del evento en la zona del grupo: se puede revelar y completar. */
fun AngelitoGroup.isRevealTime(now: Long = System.currentTimeMillis()): Boolean =
    canReveal(eventDate, now, offsetMinutes())

/** Ya terminó el día del evento en la zona del grupo. */
fun AngelitoGroup.isEventOver(now: Long = System.currentTimeMillis()): Boolean =
    hasEventPassed(eventDate, now, offsetMinutes())

/**
 * Fecha media en el idioma de la app ("24 dic 2027", "Dec 24, 2027") [R-30]. Siempre en UTC:
 * con la hora del teléfono saldría el día anterior.
 */
fun formatEventDate(eventDate: Long, locale: Locale = appLocale()): String =
    DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale).withZone(ZoneOffset.UTC)
        .format(Instant.ofEpochMilli(eventDate))

/**
 * Días que faltan para el evento: 0 = hoy, 1 = mañana, negativo = ya pasó. [V-05]
 * El día del evento es la fecha de eventDate; [today] es la fecha de hoy en la zona del grupo
 * (así "¡Es hoy!" sale el mismo día para todos los miembros) [R-33].
 */
fun daysUntilEvent(eventDate: Long, today: LocalDate = LocalDate.now(ZoneId.of(DEFAULT_TIME_ZONE))): Long =
    ChronoUnit.DAYS.between(today, eventLocalDate(eventDate))

fun AngelitoGroup.daysUntilEvent(today: LocalDate = LocalDate.now(zone())): Long? =
    eventDate?.let { daysUntilEvent(it, today) }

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
 * y desde que empieza el día del evento en la zona del grupo. Igual que isMarkingCompleted en
 * firestore.rules. [R-11, R-33]
 */
fun AngelitoGroup.canMarkCompleted(now: Long = System.currentTimeMillis()): Boolean =
    (status == GroupStatus.ASSIGNED || status == GroupStatus.REVEALED) &&
        !isCompleted(now) && isRevealTime(now)

/** Todos pueden ver quién le regaló a quién: revelado, o completado después de revelar. [V-02, R-11] */
fun AngelitoGroup.isRevealed(): Boolean =
    status == GroupStatus.REVEALED || (status == GroupStatus.COMPLETED && wasRevealed)

/**
 * "Mié 24 dic": día de la semana, día y mes abreviado. En UTC, como formatEventDate (con la
 * hora del teléfono saldría el día anterior). Para tarjetas; en campos se usa formatEventDate.
 */
fun formatEventDay(eventDate: Long, locale: Locale = appLocale()): String =
    DateTimeFormatter.ofPattern(dayPattern(locale, "EEE d MMM", "EEEdMMM"), locale).withZone(ZoneOffset.UTC)
        .format(Instant.ofEpochMilli(eventDate))
        .replace(".", "")
        .replaceFirstChar { it.titlecase(locale) }

/**
 * "miércoles 24 de diciembre" / "Wednesday, December 24" (vista previa al unirse) [R-30].
 * En UTC, como formatEventDate.
 */
fun formatEventLongDay(eventDate: Long, locale: Locale = appLocale()): String =
    DateTimeFormatter.ofPattern(dayPattern(locale, "EEEE d 'de' MMMM", "EEEEdMMMM"), locale)
        .withZone(ZoneOffset.UTC)
        .format(Instant.ofEpochMilli(eventDate))

/**
 * La hora con el formato del idioma ("7:00 p. m.", "7:00 PM", "19:00") a partir de los
 * minutos desde la medianoche [R-30].
 */
fun formatEventTime(minutes: Int, locale: Locale = appLocale()): String =
    formatClock(LocalTime.of(minutes / 60, minutes % 60), locale)

private fun formatClock(time: LocalTime, locale: Locale): String =
    DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale).format(time)

/** "Santo Domingo" de "America/Santo_Domingo"; "Buenos Aires" de "America/Argentina/Buenos_Aires". */
fun zoneCity(zoneId: String): String = zoneId.substringAfterLast('/').replace('_', ' ')

/**
 * La hora del evento en la zona de quien mira, solo si es distinta de la del grupo (si no,
 * null). Para "7:00 p. m. hora de Santo Domingo (6:00 p. m. tu hora)". [R-33]
 */
fun AngelitoGroup.eventTimeInZone(viewer: ZoneId = ZoneId.systemDefault(), locale: Locale = appLocale()): String? {
    val date = eventDate ?: return null
    val minutes = eventTime ?: return null
    val atEvent = eventLocalDate(date).atTime(minutes / 60, minutes % 60).atZone(zone())
    val local = atEvent.withZoneSameInstant(viewer)
    if (local.offset == atEvent.offset) return null
    return formatClock(local.toLocalTime(), locale)
}

/**
 * Patrón de día sin año: en español, el del diseño ("Mié 24 dic"); en los demás idiomas, el
 * que recomienda Android para ese idioma ("Wed, Dec 24", "mer. 24 déc."). [R-30]
 */
private fun dayPattern(locale: Locale, spanish: String, skeleton: String): String =
    if (locale.language == "es") spanish
    else runCatching { DateFormat.getBestDateTimePattern(locale, skeleton) }.getOrNull() ?: spanish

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
    !isCompleted(now) && !isEventOver(now)

/** Días completos desde la última vez que el admin abrió la app. [M-10] */
fun daysInactive(lastActiveMillis: Long?, now: Long = System.currentTimeMillis()): Long =
    TimeUnit.MILLISECONDS.toDays(now - (lastActiveMillis ?: LIFECYCLE_BASELINE_MILLIS)).coerceAtLeast(0)

/*
 * Activos y archivados [R-48]
 *
 * activeUntil = hasta cuándo el grupo sale en "Activos". Mis grupos pide solo los activos
 * (activeUntil > ahora) en vivo, y los archivados de 10 en 10 cuando la persona abre la sección.
 * Mismo cálculo en firestore.rules (activeUntilOk):
 *   - COMPLETED guardado por el admin: completedAt;
 *   - con eventDate: eventDate + 7 días (sorteado o no);
 *   - sin eventDate y sorteado: drawnAt + 60 días (sin drawnAt, la fecha base);
 *   - sin eventDate y sin sortear: última edición del admin + 365 días.
 * Lo escribe el admin al crear, editar la fecha, sortear, disolver, completar y repetir el
 * próximo año. Cuando depende de "ahora" (sortear, o crear o editar sin fecha), las reglas lo
 * comparan con la hora del servidor con un margen de ACTIVE_UNTIL_MARGIN_HOURS: el teléfono no
 * puede escribir "hora del servidor + 365 días" (serverTimestamp no se puede sumar).
 */

const val ACTIVE_DAYS_WITHOUT_DATE = 365L
const val ACTIVE_UNTIL_MARGIN_HOURS = 24L

fun Timestamp.millis(): Long = TimeUnit.SECONDS.toMillis(seconds) + nanoseconds / 1_000_000

/** Sorteado (o revelado o completado). */
fun AngelitoGroup.isDrawn(): Boolean =
    status == GroupStatus.ASSIGNED || status == GroupStatus.REVEALED || status == GroupStatus.COMPLETED

/**
 * Hasta cuándo el grupo sale en Activos, en milisegundos [R-48]. [now] es la hora de la
 * escritura (la del teléfono, lo más cerca posible a la del servidor: AdClock).
 * Para el grupo recién sorteado, pasar el grupo con drawnAt = ahora.
 */
fun activeUntilFor(group: AngelitoGroup, now: Long): Long {
    if (group.status == GroupStatus.COMPLETED) return group.completedAt?.millis() ?: now
    group.eventDate?.let { return it + TimeUnit.DAYS.toMillis(COMPLETED_DAYS_AFTER_EVENT) }
    if (group.isDrawn()) {
        val drawn = group.drawnAt?.millis() ?: LIFECYCLE_BASELINE_MILLIS
        return drawn + TimeUnit.DAYS.toMillis(COMPLETED_DAYS_AFTER_DRAW)
    }
    return now + TimeUnit.DAYS.toMillis(ACTIVE_DAYS_WITHOUT_DATE)
}

fun activeUntilTimestamp(group: AngelitoGroup, now: Long): Timestamp {
    val millis = activeUntilFor(group, now)
    return Timestamp(millis / 1000, ((millis % 1000) * 1_000_000).toInt())
}

/** Ya pasó a Archivados (sin el campo: grupo viejo sin migrar, se toma como activo). */
fun AngelitoGroup.isArchived(now: Long = System.currentTimeMillis()): Boolean =
    activeUntil?.let { it.millis() <= now } ?: false

/** Sin sorteo y el día del evento ya terminó: no sirve para nada más. [R-48] */
fun AngelitoGroup.isExpiredUndrawn(now: Long = System.currentTimeMillis()): Boolean =
    !isDrawn() && isEventOver(now)

/**
 * Cualquier miembro puede pasarlo ya a Archivados (bajar activeUntil a ahora): completado o
 * vencido sin sortear, y todavía en Activos. Igual que isArchivingGroup en firestore.rules. [R-48]
 */
fun AngelitoGroup.canArchiveNow(now: Long = System.currentTimeMillis()): Boolean =
    !isArchived(now) && (isCompleted(now) || isExpiredUndrawn(now))

/**
 * Busca entre lo ya cargado, sin consultas [R-48]: el nombre del grupo o el de algún miembro,
 * sin importar mayúsculas ni tildes.
 */
fun AngelitoGroup.matchesSearch(query: String): Boolean {
    val q = normalizeForSearch(query)
    if (q.isEmpty()) return true
    return normalizeForSearch(groupName).contains(q) ||
        memberNames.values.any { normalizeForSearch(it).contains(q) }
}

fun normalizeForSearch(text: String): String =
    java.text.Normalizer.normalize(text.trim().lowercase(Locale.ROOT), java.text.Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "")
