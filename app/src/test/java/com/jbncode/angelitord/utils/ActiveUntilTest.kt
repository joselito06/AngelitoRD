package com.jbncode.angelitord.utils

import com.google.firebase.Timestamp
import com.jbncode.angelitord.models.AngelitoGroup
import com.jbncode.angelitord.models.GroupStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.TimeUnit

/** activeUntil y archivar [R-48]. Mismo cálculo que firestore.rules (activeUntilOk). */
class ActiveUntilTest {
    private fun days(n: Long) = TimeUnit.DAYS.toMillis(n)
    private val now = 1_800_000_000_000L
    private fun ts(millis: Long) = Timestamp(millis / 1000, ((millis % 1000) * 1_000_000).toInt())
    private val open = AngelitoGroup(status = GroupStatus.READY, members = listOf("a", "b", "c"))

    @Test
    fun `sin fecha y sin sortear - ahora mas 365 dias`() {
        assertEquals(now + days(365), activeUntilFor(open, now))
    }

    @Test
    fun `con fecha - eventDate mas 7 dias, sorteado o no`() {
        val date = now + days(10)
        assertEquals(date + days(7), activeUntilFor(open.copy(eventDate = date), now))
        assertEquals(date + days(7), activeUntilFor(open.copy(eventDate = date, status = GroupStatus.ASSIGNED), now))
    }

    @Test
    fun `sorteado sin fecha - drawnAt mas 60 o la fecha base`() {
        val drawn = open.copy(status = GroupStatus.ASSIGNED, drawnAt = ts(now))
        assertEquals(now + days(60), activeUntilFor(drawn, now + days(5)))
        assertEquals(
            LIFECYCLE_BASELINE_MILLIS + days(60),
            activeUntilFor(drawn.copy(drawnAt = null), now)
        )
    }

    @Test
    fun `completado por el admin - completedAt`() {
        val done = open.copy(status = GroupStatus.COMPLETED, completedAt = ts(now - days(1)), eventDate = now)
        assertEquals(now - days(1), activeUntilFor(done, now))
    }

    @Test
    fun `archivado y archivar ya`() {
        val date = now - days(2) // el día ya terminó
        val expired = open.copy(eventDate = date, activeUntil = ts(date + days(7)))
        assertFalse(expired.isArchived(now))
        assertTrue(expired.isExpiredUndrawn(now))
        assertTrue(expired.canArchiveNow(now))
        assertTrue(expired.isArchived(date + days(8)))
        assertFalse(expired.canArchiveNow(date + days(8))) // ya está en Archivados

        val running = open.copy(eventDate = now + days(3), activeUntil = ts(now + days(10)))
        assertFalse(running.canArchiveNow(now))
        // Sin el campo (grupo viejo sin migrar): activo
        assertFalse(open.isArchived(now))
    }

    @Test
    fun `buscar por grupo o miembro sin tildes ni mayusculas`() {
        val g = open.copy(groupName = "Navidad Oficina", memberNames = mapOf("a" to "Darío Pérez"))
        assertTrue(g.matchesSearch("oficina"))
        assertTrue(g.matchesSearch("dario"))
        assertTrue(g.matchesSearch("PEREZ"))
        assertTrue(g.matchesSearch("  "))
        assertFalse(g.matchesSearch("familia"))
    }
}
