package com.jbncode.angelitord.utils

import androidx.annotation.StringRes
import com.jbncode.angelitord.R
import com.jbncode.angelitord.models.AngelitoGroup

/** Iguales en firestore.rules. [G-03, G-10] */
const val MAX_GROUP_NAME = 50
const val MAX_GROUP_MEMBERS = 50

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
