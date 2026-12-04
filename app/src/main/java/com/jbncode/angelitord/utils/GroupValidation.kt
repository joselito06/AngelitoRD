package com.jbncode.angelitord.utils

import com.jbncode.angelitord.models.AngelitoGroup

/** Iguales en firestore.rules. [G-03, G-10] */
const val MAX_GROUP_NAME = 50
const val MAX_GROUP_MEMBERS = 50

/**
 * Qué está mal en los datos de un grupo, o null si todo está bien. [G-03]
 *
 * @param previous al editar: lo que no cambió no se revisa, para no trabar grupos viejos.
 */
fun groupDetailsError(
    name: String,
    budget: Double?,
    eventDate: Long?,
    previous: AngelitoGroup? = null,
    now: Long = System.currentTimeMillis()
): String? = when {
    name != previous?.groupName && name.isBlank() -> "Escribe el nombre del grupo"
    name != previous?.groupName && name.length > MAX_GROUP_NAME ->
        "El nombre puede tener hasta $MAX_GROUP_NAME caracteres"
    budget != previous?.budget && budget != null && budget <= 0 -> "El presupuesto debe ser mayor que 0"
    eventDate != previous?.eventDate && hasEventPassed(eventDate, now) -> "La fecha del evento ya pasó"
    else -> null
}
