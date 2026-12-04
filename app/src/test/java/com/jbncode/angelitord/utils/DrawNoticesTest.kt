package com.jbncode.angelitord.utils

import com.jbncode.angelitord.models.GroupStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DrawNoticesTest {

    private fun group(status: GroupStatus, drawnAt: Long? = null, id: String = "g1") =
        GroupDrawState(groupId = id, groupName = "Familia", status = status, drawnAtSeconds = drawnAt)

    @Test
    fun `grupo nuevo en el telefono se guarda sin avisar`() {
        val (changes, snapshot) = detectDrawChanges(emptyMap(), listOf(group(GroupStatus.ASSIGNED, 100)))
        assertTrue(changes.isEmpty())
        assertEquals("g1:100", snapshot["g1"])
    }

    @Test
    fun `avisa cuando se hace el sorteo`() {
        val (changes, _) = detectDrawChanges(mapOf("g1" to ""), listOf(group(GroupStatus.ASSIGNED, 100)))
        assertEquals(listOf(DrawChangeType.DRAWN), changes.map { it.type })
    }

    @Test
    fun `avisa cuando se disuelve el sorteo`() {
        val (changes, snapshot) = detectDrawChanges(mapOf("g1" to "g1:100"), listOf(group(GroupStatus.READY)))
        assertEquals(listOf(DrawChangeType.DISSOLVED), changes.map { it.type })
        assertEquals("", snapshot["g1"])
    }

    @Test
    fun `avisa si se disolvio y se rehizo entre dos revisiones`() {
        val (changes, _) = detectDrawChanges(mapOf("g1" to "g1:100"), listOf(group(GroupStatus.ASSIGNED, 200)))
        assertEquals(listOf(DrawChangeType.DRAWN), changes.map { it.type })
    }

    @Test
    fun `sin cambios no avisa`() {
        val (changes, _) = detectDrawChanges(mapOf("g1" to "g1:100"), listOf(group(GroupStatus.ASSIGNED, 100)))
        assertTrue(changes.isEmpty())
    }

    @Test
    fun `pasar a COMPLETED no es disolver`() {
        val (changes, _) = detectDrawChanges(mapOf("g1" to "g1:100"), listOf(group(GroupStatus.COMPLETED, 100)))
        assertTrue(changes.isEmpty())
    }

    @Test
    fun `los grupos que ya no estan se olvidan`() {
        val (_, snapshot) = detectDrawChanges(mapOf("viejo" to "viejo:1"), listOf(group(GroupStatus.PENDING)))
        assertFalse(snapshot.containsKey("viejo"))
    }

    @Test
    fun `aviso en la app hasta ver el angelito de este sorteo`() {
        val drawn = group(GroupStatus.ASSIGNED, 100)
        assertTrue(drawn.hasUnseenDraw(emptySet()))
        assertFalse(drawn.hasUnseenDraw(setOf("g1:100")))
        // Sorteo rehecho: hay que verlo de nuevo
        assertTrue(group(GroupStatus.ASSIGNED, 200).hasUnseenDraw(setOf("g1:100")))
        // Sorteo viejo sin drawnAt: no se avisa
        assertFalse(group(GroupStatus.ASSIGNED, null).hasUnseenDraw(emptySet()))
    }
}
