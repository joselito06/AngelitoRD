package com.jbncode.angelitord.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Sugerencias de la lista de deseos [R-28]. */
class WishlistTextTest {

    @Test
    fun `agregar una sugerencia a una lista vacia`() {
        assertEquals("• Perfume", WishlistText.toggleSuggestion("", "Perfume"))
    }

    @Test
    fun `agregar va en una linea nueva despues de lo escrito`() {
        assertEquals(
            "Algo de Real Madrid\n• Perfume",
            WishlistText.toggleSuggestion("Algo de Real Madrid\n", "Perfume")
        )
    }

    @Test
    fun `tocarlo otra vez lo quita y deja lo demas`() {
        val text = "Algo bonito\n• Perfume\n• Libro"
        assertEquals("Algo bonito\n• Libro", WishlistText.toggleSuggestion(text, "Perfume"))
    }

    @Test
    fun `marcado si la linea ya esta, aunque la haya escrito a mano`() {
        assertTrue(WishlistText.hasSuggestion("perfume\nRopa", "Perfume"))
        assertTrue(WishlistText.hasSuggestion("- Libro", "Libro"))
        // Solo como línea propia, no dentro de otra frase
        assertFalse(WishlistText.hasSuggestion("Un perfume dulce", "Perfume"))
    }

    @Test
    fun `dato util se agrega, se cambia y se quita`() {
        var text = WishlistText.setDetail("• Perfume", "Talla de ropa", "M")
        assertEquals("• Perfume\nTalla de ropa: M", text)
        assertEquals("M", WishlistText.detailValue(text, "Talla de ropa"))

        text = WishlistText.setDetail(text, "Talla de ropa", " L ")
        assertEquals("• Perfume\nTalla de ropa: L", text)

        text = WishlistText.setDetail(text, "Talla de ropa", "")
        assertEquals("• Perfume", text)
        assertNull(WishlistText.detailValue(text, "Talla de ropa"))
    }

    @Test
    fun `talla de ropa no se confunde con talla de zapatos`() {
        val text = "Talla de ropa: M\nTalla de zapatos: 9"
        assertEquals("9", WishlistText.detailValue(text, "Talla de zapatos"))
        assertEquals("Talla de ropa: S\nTalla de zapatos: 9", WishlistText.setDetail(text, "Talla de ropa", "S"))
    }
}
