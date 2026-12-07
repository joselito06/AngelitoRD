package com.jbncode.angelitord.utils

import com.jbncode.angelitord.models.AngelitoGroup
import com.jbncode.angelitord.models.GroupStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.util.concurrent.TimeUnit

class GroupLifecycleTest {

    private val event = Instant.parse("2027-12-24T00:00:00Z").toEpochMilli()
    private fun days(n: Long) = TimeUnit.DAYS.toMillis(n)

    @Test
    fun `cuenta regresiva usa el dia UTC del evento y la fecha del telefono`() {
        // eventDate = medianoche UTC del 24: en RD (UTC-4) sería el 23 a las 8 p. m.,
        // pero el día elegido es el 24 [V-05]
        assertEquals(1L, daysUntilEvent(event, LocalDate.of(2027, 12, 23)))
        assertEquals(0L, daysUntilEvent(event, LocalDate.of(2027, 12, 24)))
        assertEquals(-1L, daysUntilEvent(event, LocalDate.of(2027, 12, 25)))
        assertEquals(23L, daysUntilEvent(event, LocalDate.of(2027, 12, 1)))
    }

    @Test
    fun `faltan miembros hasta llegar a 3`() {
        assertEquals(2, AngelitoGroup(members = listOf("a")).missingMembers())
        assertEquals(0, AngelitoGroup(members = listOf("a", "b", "c")).missingMembers())
        assertEquals(0, AngelitoGroup(members = listOf("a", "b", "c", "d")).missingMembers())
    }

    @Test
    fun `la fecha base es el 1 de enero de 2027`() {
        assertEquals(Instant.parse("2027-01-01T00:00:00Z").toEpochMilli(), LIFECYCLE_BASELINE_MILLIS)
    }

    @Test
    fun `se completa 7 dias despues del evento`() {
        val group = AngelitoGroup(status = GroupStatus.ASSIGNED, eventDate = event)
        assertFalse(group.isCompleted(event + days(7)))
        assertTrue(group.isCompleted(event + days(7) + 1))
        assertEquals(GroupStatus.COMPLETED, group.displayStatus(event + days(8)))
    }

    @Test
    fun `sin sorteo no se completa`() {
        val group = AngelitoGroup(status = GroupStatus.READY, eventDate = event, members = listOf("a", "b", "c"))
        assertEquals(GroupStatus.READY, group.displayStatus(event + days(30)))
    }

    @Test
    fun `sorteo viejo sin fechas se completa 60 dias despues de la fecha base`() {
        val group = AngelitoGroup(status = GroupStatus.ASSIGNED)
        assertFalse(group.isCompleted(LIFECYCLE_BASELINE_MILLIS + days(60)))
        assertTrue(group.isCompleted(LIFECYCLE_BASELINE_MILLIS + days(61)))
    }

    @Test
    fun `solo se reclama antes del evento`() {
        val group = AngelitoGroup(status = GroupStatus.ASSIGNED, eventDate = event)
        // 24 de diciembre a las 11 p. m. y a las 12:01 a. m. del 25, hora dominicana
        assertTrue(group.isBeforeEvent(Instant.parse("2027-12-25T03:00:00Z").toEpochMilli()))
        assertFalse(group.isBeforeEvent(Instant.parse("2027-12-25T04:01:00Z").toEpochMilli()))
        assertTrue(AngelitoGroup(status = GroupStatus.PENDING).isBeforeEvent(event))
    }

    @Test
    fun `muestra el dia elegido, no el anterior`() {
        assertEquals("24/12/2027", formatEventDate(event))
    }

    @Test
    fun `un admin sin actividad guardada cuenta desde la fecha base`() {
        assertEquals(0, daysInactive(null, LIFECYCLE_BASELINE_MILLIS - days(5)))
        assertEquals(31, daysInactive(null, LIFECYCLE_BASELINE_MILLIS + days(31)))
        assertEquals(2, daysInactive(event, event + days(2)))
    }
}
