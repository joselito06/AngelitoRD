package com.jbncode.angelitord.utils

import androidx.annotation.StringRes
import com.jbncode.angelitord.R
import com.jbncode.angelitord.models.AngelitoGroup

/** Iguales en firestore.rules. [G-03, G-10] */
const val MAX_GROUP_NAME = 50
const val MAX_GROUP_MEMBERS = 50

/** Tamaños máximos contra abuso. Iguales en firestore.rules (detailsTextOk, adminListsOk). [R-42] */
const val MAX_DESCRIPTION = 1000
const val MAX_LOCATION_TEXT = 300
const val MAX_BLOCKED = 100

/** Grupos que una persona puede crear en [GROUP_LIMIT_WINDOW_DAYS] días. Igual en firestore.rules (groupCounterOk). [R-42] */
const val GROUP_LIMIT = 20
const val GROUP_LIMIT_WINDOW_DAYS = 30L

/** Cambiar el nombre: como mucho una vez cada tantos segundos. Igual en firestore.rules (nameThrottleOk). [R-42] */
const val NAME_CHANGE_SECONDS = 5L

/**
 * Contador de grupos creados en users/{uid} [R-42]. Devuelve el contador nuevo, o null si
 * ya llegó al límite. Una ventana de 30 días empieza con el primer grupo; cuando termina,
 * el contador vuelve a 1. Se deja 1 hora de margen por si el reloj del teléfono está
 * adelantado (las reglas usan la hora del servidor).
 *
 * @return (grupos en la ventana, true si empieza una ventana nueva)
 */
fun nextGroupCount(count: Long, windowStart: Long?, now: Long): Pair<Long, Boolean>? {
    val windowMs = GROUP_LIMIT_WINDOW_DAYS * 24 * 60 * 60 * 1000
    val margin = 60 * 60 * 1000L
    val expired = windowStart == null || now > windowStart + windowMs + margin
    return when {
        expired -> 1L to true
        count >= GROUP_LIMIT -> null
        else -> (count + 1) to false
    }
}

/** Hora del evento: minutos desde la medianoche (0 a 1439). Igual en firestore.rules (isEventTimeOk). */
const val EVENT_TIME_MAX = 23 * 60 + 59

/** Mínimo para sortear. Igual en firestore.rules y en el repositorio. */
const val MIN_GROUP_MEMBERS = 3

/** Cuántas personas faltan para poder sortear (0 si ya alcanza). Sin contar a quien solo organiza. [UI-05, S-10] */
fun AngelitoGroup.missingMembers(): Int = (MIN_GROUP_MEMBERS - participants().size).coerceAtLeast(0)

/**
 * Qué está mal en los datos de un grupo, o null si todo está bien. [G-03]
 * Devuelve el texto de strings.xml [UI-07]; el de nombre largo lleva MAX_GROUP_NAME.
 *
 * @param previous al editar: lo que no cambió no se revisa, para no trabar grupos viejos.
 * @param offsetMinutes diferencia con UTC de la zona del evento ese día [R-33].
 */
@StringRes
fun groupDetailsError(
    name: String,
    budget: Double?,
    eventDate: Long?,
    previous: AngelitoGroup? = null,
    now: Long = System.currentTimeMillis(),
    currency: String? = null,
    offsetMinutes: Int = DEFAULT_UTC_OFFSET_MINUTES
): Int? = when {
    // Código ISO de 3 letras mayúsculas, igual que isCurrencyOk en firestore.rules [R-32]
    currency != null && currency != previous?.currency && !isValidCurrency(currency) -> R.string.validation_currency
    name != previous?.groupName && name.isBlank() -> R.string.validation_name_required
    name != previous?.groupName && name.length > MAX_GROUP_NAME -> R.string.validation_name_too_long
    budget != previous?.budget && budget != null && budget <= 0 -> R.string.validation_budget_positive
    offsetMinutes != previous?.utcOffsetMinutes && !isValidUtcOffset(offsetMinutes) -> R.string.validation_time_zone
    eventDate != previous?.eventDate && hasEventPassed(eventDate, now, offsetMinutes) -> R.string.validation_date_passed
    else -> null
}
