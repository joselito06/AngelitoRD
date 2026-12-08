package com.jbncode.angelitord.ui.components

import androidx.compose.ui.text.AnnotatedString
import org.junit.Assert.assertEquals
import org.junit.Test

/** Presupuesto con separador de miles (AngelitoBudgetField) [R-06] */
class ThousandsTransformationTest {

    private fun transform(digits: String) = ThousandsTransformation.filter(AnnotatedString(digits))

    @Test
    fun `agrega comas cada tres digitos`() {
        assertEquals("", transform("").text.text)
        assertEquals("500", transform("500").text.text)
        assertEquals("1,500", transform("1500").text.text)
        assertEquals("150,000", transform("150000").text.text)
        assertEquals("123,456,789", transform("123456789").text.text)
    }

    @Test
    fun `el cursor va y vuelve sin salirse del texto`() {
        for (digits in listOf("", "5", "15", "150", "1500", "15000", "150000", "1500000", "123456789")) {
            val result = transform(digits)
            val mapping = result.offsetMapping
            val shown = result.text.text
            for (offset in 0..digits.length) {
                val transformed = mapping.originalToTransformed(offset)
                assert(transformed in 0..shown.length) { "$digits: $offset -> $transformed" }
                assertEquals("$digits: ida y vuelta de $offset", offset, mapping.transformedToOriginal(transformed))
            }
            for (offset in 0..shown.length) {
                assert(mapping.transformedToOriginal(offset) in 0..digits.length)
            }
        }
    }

    @Test
    fun `el cursor queda despues del digito, no antes de la coma`() {
        val mapping = transform("1500").offsetMapping
        assertEquals(0, mapping.originalToTransformed(0))
        assertEquals(1, mapping.originalToTransformed(1)) // 1|,500
        assertEquals(3, mapping.originalToTransformed(2)) // 1,5|00
        assertEquals(5, mapping.originalToTransformed(4)) // 1,500|
    }
}
