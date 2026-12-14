package com.jbncode.angelitord.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Límites contra abuso [R-42]: contador de grupos y reintentos con tope. */
class AbuseLimitsTest {

    private val day = 24 * 60 * 60 * 1000L
    private val now = 1_800_000_000_000L

    @Test
    fun `primer grupo empieza la ventana`() {
        assertEquals(1L to true, nextGroupCount(0, null, now))
    }

    @Test
    fun `dentro de la ventana suma de a 1 hasta 20`() {
        assertEquals(2L to false, nextGroupCount(1, now - day, now))
        assertEquals(20L to false, nextGroupCount(19, now - day, now))
        assertNull(nextGroupCount(20, now - day, now))
    }

    @Test
    fun `pasados 30 dias vuelve a 1`() {
        assertEquals(1L to true, nextGroupCount(20, now - 31 * day, now))
    }

    @Test
    fun `justo al vencer espera el margen de una hora`() {
        // 30 días y 30 minutos: el servidor podría ir atrasado; todavía cuenta la ventana vieja
        assertNull(nextGroupCount(20, now - 30 * day - 30 * 60_000L, now))
    }

    @Test
    fun `RetryGate espera el doble cada vez y se rinde despues de 5`() {
        var clock = 0L
        val gate = RetryGate(maxAttempts = 5, baseDelayMs = 1_000, maxDelayMs = 10_000) { clock }
        assertTrue(gate.canTry("g"))
        gate.failed("g")
        assertFalse(gate.canTry("g"))
        clock = 1_000
        assertTrue(gate.canTry("g"))
        gate.failed("g") // espera 2 s
        clock = 2_500
        assertFalse(gate.canTry("g"))
        clock = 3_000
        assertTrue(gate.canTry("g"))
        gate.failed("g"); clock += 4_000
        gate.failed("g"); clock += 8_000
        gate.failed("g"); clock += 60_000
        assertFalse(gate.canTry("g")) // 5 fallas: no más en esta sesión
        assertTrue(gate.canTry("otro"))
    }

    @Test
    fun `RetryGate tiene tope de espera y se reinicia al salir bien`() {
        var clock = 0L
        val gate = RetryGate(maxAttempts = 10, baseDelayMs = 1_000, maxDelayMs = 5_000) { clock }
        repeat(6) { gate.failed("g") }
        clock = 5_000
        assertTrue(gate.canTry("g")) // 32 s sin tope; con tope, 5 s
        gate.succeeded("g")
        assertTrue(gate.canTry("g"))
    }
}
