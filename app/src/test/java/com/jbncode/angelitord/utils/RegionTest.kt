package com.jbncode.angelitord.utils

import com.jbncode.angelitord.R
import com.jbncode.angelitord.models.AngelitoGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

/** País y moneda [R-32]. */
class RegionTest {

    private val es = Locale.forLanguageTag("es-DO")

    @Test
    fun `moneda por defecto segun el pais`() {
        assertEquals("DOP", defaultCurrencyFor("DO"))
        assertEquals("USD", defaultCurrencyFor("US"))
        assertEquals("USD", defaultCurrencyFor("PR"))
        assertEquals("EUR", defaultCurrencyFor("ES"))
        assertEquals("BRL", defaultCurrencyFor("BR"))
        assertEquals("MXN", defaultCurrencyFor("MX"))
        assertEquals("COP", defaultCurrencyFor("CO"))
        // Antártida no tiene moneda: RD$
        assertEquals("DOP", defaultCurrencyFor("AQ"))
    }

    @Test
    fun `simbolos que se distinguen entre si`() {
        assertEquals("RD$", currencySymbol("DOP", es))
        assertEquals("US$", currencySymbol("USD", es))
        assertEquals("€", currencySymbol("EUR", es))
        assertEquals("R$", currencySymbol("BRL", es))
        assertEquals("MX$", currencySymbol("MXN", es))
        // Un código que Java no conoce se muestra tal cual
        assertEquals("XYZ", currencySymbol("XYZ", es))
    }

    @Test
    fun `monto con la moneda del grupo`() {
        assertEquals("RD$1,500", formatMoney(1500.0, "DOP", es))
        assertEquals("US$1,500", formatMoney(1500.0, "USD", Locale.US))
        assertEquals("€ 1.500", formatMoney(1500.0, "EUR", Locale.ITALY))
    }

    @Test
    fun `grupos viejos sin moneda se ven en RD$`() {
        assertEquals("DOP", AngelitoGroup().currencyCode())
        assertEquals("DOP", AngelitoGroup(currency = "rd$").currencyCode())
        assertEquals("EUR", AngelitoGroup(currency = "EUR").currencyCode())
        assertEquals("RD$1,500", AngelitoGroup(budget = 1500.0).budgetText(es))
        assertNull(AngelitoGroup().budgetText(es))
    }

    @Test
    fun `moneda valida igual que en firestore rules`() {
        assertTrue(isValidCurrency("DOP"))
        listOf(null, "", "dop", "RD$", "EURO", "US").forEach { assertFalse(it.toString(), isValidCurrency(it)) }
    }

    @Test
    fun `al editar solo se revisa la moneda si cambio`() {
        assertEquals(R.string.validation_currency, groupDetailsError("Grupo", null, null, currency = "usd"))
        assertNull(groupDetailsError("Grupo", null, null, currency = "USD"))
    }

    @Test
    fun `paises con RD, Estados Unidos, Espana y Puerto Rico primero`() {
        val options = countryOptions(es)
        assertEquals(listOf("DO", "US", "ES", "PR"), options.take(4).map { it.code })
        assertEquals("República Dominicana", options.first().title)
        assertEquals("🇩🇴", options.first().leading)
        // El resto, por orden alfabético en el idioma
        val rest = options.drop(4).map { it.title }
        val collator = java.text.Collator.getInstance(es)
        assertEquals(rest.sortedWith(collator), rest)
    }

    @Test
    fun `monedas con las de la app primero`() {
        assertEquals(listOf("DOP", "USD", "EUR", "BRL", "MXN"), currencyOptions(es).take(5).map { it.code })
    }

    @Test
    fun `buscar sin tildes ni mayusculas`() {
        val options = countryOptions(es)
        val found = options.filter { it.matches("republica dom") }.map { it.code }
        assertEquals(listOf("DO"), found)
        assertTrue(options.first { it.code == "ES" }.matches("ESPA"))
        assertTrue(options.first { it.code == "ES" }.matches("es"))
    }
}
