package com.jbncode.angelitord.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JoinRequestNoticesTest {

    @Test
    fun `cuenta solo las solicitudes que no se conocian`() {
        val result = countNewRequests(
            previous = mapOf("g1" to setOf("ana")),
            current = mapOf("g1" to listOf("ana", "luis", "eva"))
        )
        assertEquals(mapOf("g1" to 2), result)
    }

    @Test
    fun `un grupo sin datos guardados avisa de todas`() {
        assertEquals(
            mapOf("g1" to 1),
            countNewRequests(emptyMap(), mapOf("g1" to listOf("ana")))
        )
    }

    @Test
    fun `sin solicitudes nuevas no avisa`() {
        val result = countNewRequests(
            previous = mapOf("g1" to setOf("ana", "luis")),
            current = mapOf("g1" to listOf("ana"), "g2" to emptyList())
        )
        assertTrue(result.isEmpty())
    }
}
