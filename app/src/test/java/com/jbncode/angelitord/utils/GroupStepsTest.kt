package com.jbncode.angelitord.utils

import com.jbncode.angelitord.models.AngelitoGroup
import com.jbncode.angelitord.models.GroupStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
        assertEquals(NextAction.SEE_ANGELITO, drawn.nextAction(GroupStatus.REVEALED, "admin"))
        assertEquals(NextAction.FINISHED, drawn.nextAction(GroupStatus.COMPLETED, "ana"))
    }
}
