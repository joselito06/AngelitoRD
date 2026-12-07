package com.jbncode.angelitord.utils

import com.jbncode.angelitord.models.AngelitoGroup
import com.jbncode.angelitord.models.GroupStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GroupStepsTest {

    private val group = AngelitoGroup(adminId = "admin", members = listOf("admin", "ana", "luis"))

    @Test
    fun `cada estado tiene su paso y completado termina todos`() {
        assertEquals(GroupStep.INVITE, currentStep(GroupStatus.PENDING))
        assertEquals(GroupStep.DRAW, currentStep(GroupStatus.READY))
        assertEquals(GroupStep.EXCHANGE, currentStep(GroupStatus.ASSIGNED))
        assertEquals(GroupStep.EXCHANGE, currentStep(GroupStatus.REVEALED))
        assertNull(currentStep(GroupStatus.COMPLETED))
    }

    @Test
    fun `antes del sorteo el mensaje depende de si es admin`() {
        assertEquals(NextAction.INVITE_AS_ADMIN, group.nextAction(GroupStatus.PENDING, "admin"))
        assertEquals(NextAction.WAIT_FOR_MEMBERS, group.nextAction(GroupStatus.PENDING, "ana"))
        assertEquals(NextAction.DRAW_AS_ADMIN, group.nextAction(GroupStatus.READY, "admin"))
        assertEquals(NextAction.WAIT_FOR_DRAW, group.nextAction(GroupStatus.READY, "ana"))
    }

    @Test
    fun `despues del sorteo depende de si ya vio su angelito, tambien el admin`() {
        val drawn = group.copy(viewedBy = listOf("ana"))
        assertEquals(NextAction.PREPARE_GIFT, drawn.nextAction(GroupStatus.ASSIGNED, "ana"))
        assertEquals(NextAction.SEE_ANGELITO, drawn.nextAction(GroupStatus.ASSIGNED, "luis"))
        assertEquals(NextAction.SEE_REVEAL, drawn.nextAction(GroupStatus.REVEALED, "admin"))
        assertEquals(NextAction.SEE_REVEAL, drawn.nextAction(GroupStatus.REVEALED, "luis"))
        assertEquals(NextAction.FINISHED, drawn.nextAction(GroupStatus.COMPLETED, "ana"))
    }

    @Test
    fun `quien solo organiza no tiene angelito, pero revela el dia del evento`() {
        val hour = 60 * 60 * 1000L
        val event = 1_800_000_000_000L - (1_800_000_000_000L % (24 * hour))
        val drawn = group.copy(organizerOnlyUid = "admin", eventDate = event)
        assertEquals(NextAction.ORGANIZER_ONLY, drawn.nextAction(GroupStatus.ASSIGNED, "admin", event - hour))
        assertEquals(NextAction.REVEAL_AS_ADMIN, drawn.nextAction(GroupStatus.ASSIGNED, "admin", event + 5 * hour))
        assertEquals(NextAction.SEE_ANGELITO, drawn.nextAction(GroupStatus.ASSIGNED, "ana", event - hour))
    }

    @Test
    fun `el admin puede revelar desde la medianoche de RD del dia del evento`() {
        val hour = 60 * 60 * 1000L
        val event = 1_800_000_000_000L - (1_800_000_000_000L % (24 * hour)) // medianoche UTC
        val drawn = group.copy(viewedBy = listOf("admin", "ana"), eventDate = event)
        // Antes de las 4 h UTC (medianoche en RD): todavía no
        assertEquals(NextAction.PREPARE_GIFT, drawn.nextAction(GroupStatus.ASSIGNED, "admin", event + 3 * hour))
        assertEquals(NextAction.REVEAL_AS_ADMIN, drawn.nextAction(GroupStatus.ASSIGNED, "admin", event + 4 * hour))
        // Un miembro no revela; sin fecha, nadie
        assertEquals(NextAction.PREPARE_GIFT, drawn.nextAction(GroupStatus.ASSIGNED, "ana", event + 5 * hour))
        assertEquals(
            NextAction.PREPARE_GIFT,
            drawn.copy(eventDate = null).nextAction(GroupStatus.ASSIGNED, "admin", event + 5 * hour)
        )
        assertFalse(canReveal(null))
        assertTrue(canReveal(event, event + 4 * hour))
    }
}
