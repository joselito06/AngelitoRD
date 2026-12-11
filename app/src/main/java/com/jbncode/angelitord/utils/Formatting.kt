package com.jbncode.angelitord.utils

import com.jbncode.angelitord.models.AngelitoGroup
import java.text.NumberFormat
import java.util.Locale

/**
 * 1500.0 -> "1,500" en español (RD) e inglés, "1 500" en francés, "1.500" en italiano y
 * portugués [R-30]. La moneda sigue siendo RD$: va con "RD$ %1$s". [UI-05, A-03]
 */
fun formatBudget(budget: Double, locale: Locale = appLocale()): String =
    NumberFormat.getIntegerInstance(locale).format(budget.toLong())

/** Una cantidad con los separadores del idioma de la app ("1,234"). [R-30] */
fun formatCount(count: Int, locale: Locale = appLocale()): String =
    NumberFormat.getIntegerInstance(locale).format(count)

/**
 * El lugar del evento como texto: nombre, lo escrito a mano (grupos viejos) o la dirección.
 * null si no hay nada que mostrar. [U-03, A-03]
 */
fun AngelitoGroup.placeText(): String? =
    listOf(locationPlaceName, locationName, locationAddress).firstOrNull { it.isNotBlank() }
