package com.jbncode.angelitord.utils

import com.jbncode.angelitord.models.AngelitoGroup
import java.text.NumberFormat
import java.util.Locale

/**
 * 1500.0 -> "1,500" en español (RD) e inglés, "1 500" en francés, "1.500" en italiano y
 * portugués [R-30]. Sin moneda: para el monto con su símbolo, [formatMoney]. [UI-05, A-03]
 */
fun formatBudget(budget: Double, locale: Locale = appLocale()): String =
    NumberFormat.getIntegerInstance(locale).format(budget.toLong())

/**
 * Monto con la moneda del grupo [R-32]: "RD$1,500", "US$1,500", "R$1.500", "€ 1.500".
 * Los símbolos con "$" van pegados, como en el diseño; los demás, con un espacio fino.
 */
fun formatMoney(amount: Double, currency: String, locale: Locale = appLocale()): String {
    val symbol = currencySymbol(currency, locale)
    val separator = if (symbol.endsWith("$")) "" else " "
    return symbol + separator + formatBudget(amount, locale)
}

/** El presupuesto del grupo con su moneda (RD$ en grupos viejos), o null si no tiene. */
fun AngelitoGroup.budgetText(locale: Locale = appLocale()): String? =
    budget?.let { formatMoney(it, currencyCode(), locale) }

/** Una cantidad con los separadores del idioma de la app ("1,234"). [R-30] */
fun formatCount(count: Int, locale: Locale = appLocale()): String =
    NumberFormat.getIntegerInstance(locale).format(count)

/**
 * El lugar del evento como texto: nombre, lo escrito a mano (grupos viejos) o la dirección.
 * null si no hay nada que mostrar. [U-03, A-03]
 */
fun AngelitoGroup.placeText(): String? =
    listOf(locationPlaceName, locationName, locationAddress).firstOrNull { it.isNotBlank() }
