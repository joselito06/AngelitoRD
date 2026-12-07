package com.jbncode.angelitord.utils

import com.jbncode.angelitord.models.AngelitoGroup
import com.jbncode.angelitord.models.GroupStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class AngelitoAssignerTest {

    private fun people(n: Int) = (1..n).map { "p$it" }

    private fun assertValid(result: DrawResult, participants: List<String>, exclusions: Set<Pair<String, String>>) {
        assertTrue("se esperaba un sorteo, no $result", result is DrawResult.Success)
        val map = (result as DrawResult.Success).assignments
        assertTrue(AngelitoAssigner.validateAssignments(map, participants, exclusions))
    }

    @Test
    fun `sin exclusiones, de 3 a 50 personas, siempre es valido`() {
        for (n in listOf(3, 4, 10, 50)) {
            repeat(50) { seed ->
                assertValid(AngelitoAssigner.assign(people(n), random = Random(seed)), people(n), emptySet())
            }
        }
    }

    @Test
    fun `respeta las exclusiones en los dos sentidos`() {
        val p = people(6)
        val exclusions = setOf("p1" to "p2", "p3" to "p4", "p5" to "p6")
        repeat(200) { seed ->
            val result = AngelitoAssigner.assign(p, exclusions, Random(seed))
            assertValid(result, p, exclusions)
            val map = (result as DrawResult.Success).assignments
            assertTrue(map["p1"] != "p2" && map["p2"] != "p1")
        }
    }

    @Test
    fun `con muchas exclusiones busca hasta encontrar la unica salida`() {
        // 4 personas: solo queda p1->p2->p3->p4->p1 o su inverso
        val p = people(4)
        val exclusions = setOf("p1" to "p3", "p2" to "p4")
        repeat(50) { seed -> assertValid(AngelitoAssigner.assign(p, exclusions, Random(seed)), p, exclusions) }
    }

    @Test
    fun `imposible si alguien tiene exclusion con todos, y dice quien`() {
        val p = people(4)
        val result = AngelitoAssigner.assign(p, setOf("p1" to "p2", "p1" to "p3", "p1" to "p4"))
        assertEquals(DrawResult.Impossible(stuck = "p1"), result)
        assertFalse(AngelitoAssigner.isPossible(p, setOf("p1" to "p2", "p1" to "p3", "p1" to "p4")))
    }

    @Test
    fun `imposible por la combinacion de exclusiones aunque nadie este solo`() {
        // 3 personas: p1 y p2 solo pueden darle a p3, y p3 solo a uno de ellos
        val p = people(3)
        val result = AngelitoAssigner.assign(p, setOf("p1" to "p2"))
        assertEquals(DrawResult.Impossible(stuck = null), result)
    }

    @Test
    fun `una exclusion que se rompe no pasa la revision final`() {
        val map = mapOf("p1" to "p2", "p2" to "p3", "p3" to "p1")
        assertTrue(AngelitoAssigner.validateAssignments(map))
        assertFalse(AngelitoAssigner.validateAssignments(map, exclusions = setOf("p2" to "p1")))
    }

    @Test
    fun `quien solo organiza no participa ni cuenta para llegar a 3`() {
        val group = AngelitoGroup(
            adminId = "admin",
            members = listOf("admin", "ana", "luis"),
            status = GroupStatus.READY,
            organizerOnlyUid = "admin",
            exclusions = listOf(exclusionKey("luis", "ana"), exclusionKey("admin", "ana"), "mal")
        )
        assertEquals(listOf("ana", "luis"), group.participants())
        assertFalse(group.isParticipant("admin"))
        assertEquals(1, group.missingMembers())
        assertEquals(GroupStatus.PENDING, group.displayStatus())
        // Solo la de dos participantes; la del organizador y la mal escrita se ignoran
        assertEquals(setOf("ana" to "luis"), group.activeExclusions())
        assertEquals("ana|luis", exclusionKey("luis", "ana"))
    }
}
