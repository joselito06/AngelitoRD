package com.jbncode.angelitord.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class InviteCodesTest {

    @Test
    fun `genera 6 caracteres sin caracteres confusos`() {
        val random = Random(42)
        repeat(1_000) {
            val code = InviteCodes.generate(random)
            assertTrue(InviteCodes.isValid(code))
            assertFalse(code.any { it in "0O1IL" })
        }
    }

    @Test
    fun `normaliza mayusculas guiones y espacios`() {
        assertEquals("K7PQX4", InviteCodes.normalize("k7p-qx4"))
        assertEquals("K7PQX4", InviteCodes.normalize(" k7p qx4 "))
        assertEquals("K7PQX4", InviteCodes.normalize("K7PQX4ZZZ"))
        // 0, O, 1, I y L no existen en los códigos
        assertEquals("K7P", InviteCodes.normalize("K7P0OIL1"))
    }

    @Test
    fun `formato con guion`() {
        assertEquals("K7P-QX4", InviteCodes.format("K7PQX4"))
    }

    @Test
    fun `encuentra el codigo en el mensaje de invitacion`() {
        val message = "Descarga Angelito KLK y CUANDO entres escribe el código: K7P-QX4 🎄"
        assertEquals("K7PQX4", InviteCodes.findIn(message))
    }

    @Test
    fun `acepta el codigo solo, con o sin guion`() {
        assertEquals("K7PQX4", InviteCodes.findIn("k7pqx4"))
        assertEquals("K7PQX4", InviteCodes.findIn(" K7P QX4 "))
    }

    @Test
    fun `lee el codigo de un enlace de invitacion`() {
        assertEquals("K7PQX4", InviteCodes.fromLink("https://angelitoklk.com/j/K7PQX4"))
        assertEquals("K7PQX4", InviteCodes.fromLink("https://dev.angelitoklk.com/j/k7p-qx4?x=1"))
        assertEquals("K7PQX4", InviteCodes.findIn("Entra aquí: https://angelitoklk.com/j/K7PQX4"))
        // Los enlaces viejos ya compartidos también se leen (QR o portapapeles) [R-38]
        assertEquals("K7PQX4", InviteCodes.fromLink("https://angelitord-dev.web.app/j/K7PQX4"))
        assertNull(InviteCodes.fromLink("https://angelitoklk.com/j/K7PQX4ZZ"))
        assertNull(InviteCodes.fromLink("https://angelitoklk.com/"))
    }

    @Test
    fun `no confunde palabras de 6 letras con un codigo`() {
        assertNull(InviteCodes.findIn("Hola, CUANDO nos vemos?"))
        assertNull(InviteCodes.findIn("K0P-QX4")) // tiene un 0
    }
}
