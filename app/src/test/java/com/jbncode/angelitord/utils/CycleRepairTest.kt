package com.jbncode.angelitord.utils

import com.jbncode.angelitord.models.AngelitoGroup
import com.jbncode.angelitord.models.GroupStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Cuenta eliminada: reparar el ciclo [R-21] y avisar si ya no alcanzan [R-23]. */
class CycleRepairTest {

    private val drawn = AngelitoGroup(
        adminId = "a",
        members = listOf("a", "b", "c", "d"),
        memberNames = mapOf("a" to "Ana", "b" to "Beto", "c" to "", "d" to "Darío"),
        status = GroupStatus.ASSIGNED
    )

    @Test
    fun `los eliminados son los que tienen el nombre vacio`() {
        assertEquals(setOf("c"), drawn.anonymizedMembers())
        assertEquals(emptySet<String>(), drawn.copy(memberNames = mapOf("c" to "Carla")).anonymizedMembers())
    }

    @Test
    fun `solo se intenta reparar sorteado, participando y con alguien eliminado`() {
        assertTrue(drawn.needsCycleRepair("b"))
        assertFalse(drawn.needsCycleRepair(null))
        assertFalse(drawn.copy(status = GroupStatus.REVEALED).needsCycleRepair("b"))
        assertFalse(drawn.copy(memberNames = mapOf("c" to "Carla")).needsCycleRepair("b"))
        // Quien solo organiza no tiene angelito [S-10]
        assertFalse(drawn.copy(organizerOnlyUid = "a").needsCycleRepair("a"))
    }

    @Test
    fun `antes del sorteo avisa cuando baja de 3 participantes`() {
        val two = AngelitoGroup(adminId = "a", members = listOf("a", "b"), status = GroupStatus.PENDING)
        assertTrue(two.becameShortHanded(previousParticipants = 3))
        assertFalse(two.becameShortHanded(previousParticipants = 2)) // ya eran pocos
        assertFalse(two.becameShortHanded(previousParticipants = -1)) // primera vez: no se sabe
        val three = two.copy(members = listOf("a", "b", "c"), status = GroupStatus.READY)
        assertFalse(three.becameShortHanded(previousParticipants = 4))
        // Con "solo organizo" cuentan los participantes, no los miembros [S-10]
        assertTrue(three.copy(organizerOnlyUid = "a").becameShortHanded(previousParticipants = 3))
        // Después del sorteo no aplica
        assertFalse(two.copy(status = GroupStatus.ASSIGNED).becameShortHanded(previousParticipants = 3))
    }

    @Test
    fun `el QR acepta el enlace o el codigo solo`() {
        assertEquals("K7PQX4", InviteCodes.findIn("https://angelitord.web.app/j/K7PQX4"))
        assertEquals("K7PQX4", InviteCodes.findIn("K7P-QX4"))
        assertEquals("K7PQX4", InviteCodes.findIn("k7pqx4"))
        assertEquals(null, InviteCodes.findIn("https://ejemplo.com/otra-cosa"))
    }
}
