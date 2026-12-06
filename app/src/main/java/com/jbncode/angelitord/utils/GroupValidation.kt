package com.jbncode.angelitord.utils

import androidx.annotation.StringRes
import com.jbncode.angelitord.R
import com.jbncode.angelitord.models.AngelitoGroup

/** Iguales en firestore.rules. [G-03, G-10] */
const val MAX_GROUP_NAME = 50
const val MAX_GROUP_MEMBERS = 50

/**
 * Qué está mal en los datos de un grupo, o null si todo está bien. [G-03]
 * Devuelve el texto de strings.xml [UI-07]; el de nombre largo lleva MAX_GROUP_NAME.
 *
 * @param previous al editar: lo que no cambió no se revisa, para no trabar grupos viejos.
 */
@StringRes
fun groupDetailsError(
    name: String,
    budget: Double?,
    eventDate: Long?,
    previous: AngelitoGroup? = null,
    now: Long = System.currentTimeMillis()
): Int? = when {
    name != previous?.groupName && name.isBlank() -> R.string.validation_name_required
    name != previous?.groupName && name.length > MAX_GROUP_NAME -> R.string.validation_name_too_long
    budget != previous?.budget && budget != null && budget <= 0 -> R.string.validation_budget_positive
    eventDate != previous?.eventDate && hasEventPassed(eventDate, now) -> R.string.validation_date_passed
    else -> null
}
