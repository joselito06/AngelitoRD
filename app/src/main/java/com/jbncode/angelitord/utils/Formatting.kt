package com.jbncode.angelitord.utils

import com.jbncode.angelitord.models.AngelitoGroup
import java.text.NumberFormat
import java.util.Locale

/** 1500.0 -> "1,500" (formato de República Dominicana). Va con "RD$ %1$s". [UI-05, A-03] */
fun formatBudget(budget: Double): String =
    NumberFormat.getIntegerInstance(Locale.forLanguageTag("es-DO")).format(budget.toLong())

/**
 * El lugar del evento como texto: nombre, lo escrito a mano (grupos viejos) o la dirección.
 * null si no hay nada que mostrar. [U-03, A-03]
 */
fun AngelitoGroup.placeText(): String? =
    listOf(locationPlaceName, locationName, locationAddress).firstOrNull { it.isNotBlank() }
