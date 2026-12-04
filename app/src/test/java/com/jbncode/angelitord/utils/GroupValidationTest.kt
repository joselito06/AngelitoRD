package com.jbncode.angelitord.utils

import com.jbncode.angelitord.models.AngelitoGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.concurrent.TimeUnit

class GroupValidationTest {

    private val now = 1_800_000_000_000L
    private val yesterday = now - TimeUnit.DAYS.toMillis(2)

    @Test
    fun `acepta datos correctos`() {
        assertNull(groupDetailsError("Familia", 1000.0, now, now = now))
        assertNull(groupDetailsError("F".repeat(50), null, null, now = now))
    }

    @Test
    fun `rechaza nombre, presupuesto y fecha incorrectos`() {
        assertNotNull(groupDetailsError("  ", null, null, now = now))
        assertNotNull(groupDetailsError("F".repeat(51), null, null, now = now))
        assertNotNull(groupDetailsError("Familia", 0.0, null, now = now))
        assertNotNull(groupDetailsError("Familia", null, yesterday, now = now))
    }

    @Test
    fun `al editar no revisa lo que no cambio`() {
        val old = AngelitoGroup(groupName = "F".repeat(80), budget = 0.0, eventDate = yesterday)
        assertNull(groupDetailsError(old.groupName, old.budget, old.eventDate, previous = old, now = now))
    }

    @Test
    fun `detecta que cambio en un grupo`() {
        val before = SeenGroup.from(AngelitoGroup(groupName = "Familia", budget = 500.0, eventDate = 1))
        val after = SeenGroup.from(AngelitoGroup(groupName = "Otro", budget = 800.0, eventDate = 2))
        assertEquals(setOf(GroupDetail.DATE, GroupDetail.BUDGET), before.changesTo(after))
        assertEquals(before, SeenGroup.decode(before.encode()))
    }
}
