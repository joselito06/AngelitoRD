package com.jbncode.angelitord.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AvatarsTest {

    @Test
    fun `iniciales de nombre y apellido, de un solo nombre y de usuario eliminado`() {
        assertEquals("AM", initialsOf("Ana María"))
        assertEquals("JP", initialsOf("  josé   pérez  gómez "))
        assertEquals("PE", initialsOf("Pedro"))
        assertEquals("L", initialsOf("L"))
        assertEquals("?", initialsOf(""))
        assertEquals("?", initialsOf("   "))
    }

    @Test
    fun `ignora emojis y signos al sacar las iniciales`() {
        assertEquals("MR", initialsOf("🎄 María Rosa"))
        assertEquals("JU", initialsOf("¡Juan!"))
    }

    @Test
    fun `el color depende solo del uid y siempre cae en la paleta`() {
        val uid = "f3K9aZ0qLmP2"
        assertEquals(avatarColorIndex(uid, 10), avatarColorIndex(uid, 10))
        listOf("", "a", "zzzzzzzzzzzzzzzzzzzzzzzzzzzz", uid).forEach {
            assertTrue(avatarColorIndex(it, 10) in 0 until 10)
        }
    }
}
