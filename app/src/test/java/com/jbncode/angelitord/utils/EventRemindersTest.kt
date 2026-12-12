package com.jbncode.angelitord.utils

import com.jbncode.angelitord.models.AngelitoGroup
import com.jbncode.angelitord.models.GroupStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

class EventRemindersTest {

    private val rd = ZoneId.of("America/Santo_Domingo") // UTC-4, sin horario de verano
    private val event = Instant.parse("2027-12-24T00:00:00Z").toEpochMilli() // así guarda la app el 24
    private val group = AngelitoGroup(groupId = "g1", groupName = "Familia", eventDate = event, status = GroupStatus.ASSIGNED)
    private fun at(text: String, zone: ZoneId = rd) = ZonedDateTime.of(java.time.LocalDateTime.parse(text), zone).toInstant().toEpochMilli()

    @Test
    fun `7 dias y 1 dia antes a las 9 de la manana hora del telefono`() {
        val reminders = planReminders(listOf(group), now = at("2027-12-01T12:00"), zone = rd)
        assertEquals(listOf(7, 1), reminders.map { it.daysBefore })
        assertEquals(at("2027-12-17T09:00"), reminders[0].triggerAt)
        assertEquals(at("2027-12-23T09:00"), reminders[1].triggerAt)
        assertEquals(listOf("g1:7", "g1:1"), reminders.map { it.key })
    }

    @Test
    fun `el dia es el elegido aunque en RD eventDate caiga el dia anterior`() {
        // Medianoche UTC del 24 = 23 a las 8 p. m. en RD; el aviso de 1 día sigue siendo el 23
        val reminder = planReminders(listOf(group), now = at("2027-12-01T12:00"), zone = rd).last()
        assertEquals(at("2027-12-23T09:00"), reminder.triggerAt)
    }

    @Test
    fun `grupo viejo sin zona usa la del telefono`() {
        val madrid = ZoneId.of("Europe/Madrid")
        val reminder = planReminders(listOf(group), now = at("2027-12-01T12:00"), zone = madrid).last()
        assertEquals(at("2027-12-23T09:00", madrid), reminder.triggerAt)
    }

    @Test
    fun `con zona del grupo avisa a las 9 de esa zona aunque el telefono este en otra R-33`() {
        val madrid = ZoneId.of("Europe/Madrid")
        val inMadrid = group.copy(timeZone = "Europe/Madrid", utcOffsetMinutes = 60)
        // El teléfono está en RD, pero el evento es en Madrid: 9:00 de Madrid
        val reminder = planReminders(listOf(inMadrid), now = at("2027-12-01T12:00"), zone = rd).last()
        assertEquals(at("2027-12-23T09:00", madrid), reminder.triggerAt)
    }

    @Test
    fun `no programa lo que ya paso`() {
        // Faltan 3 días: solo queda el de 1 día
        assertEquals(listOf(1), planReminders(listOf(group), now = at("2027-12-21T08:00"), zone = rd).map { it.daysBefore })
        // El 23 después de las 9: ninguno
        assertTrue(planReminders(listOf(group), now = at("2027-12-23T09:01"), zone = rd).isEmpty())
    }

    @Test
    fun `sin fecha o completado, ninguno`() {
        assertTrue(planReminders(listOf(group.copy(eventDate = null)), now = at("2027-12-01T12:00"), zone = rd).isEmpty())
        val old = group.copy(eventDate = Instant.parse("2027-01-01T00:00:00Z").toEpochMilli())
        assertTrue(planReminders(listOf(old), now = at("2027-12-01T12:00"), zone = rd).isEmpty())
    }

    @Test
    fun `cambiar la fecha o el nombre cambia la firma`() {
        val now = at("2027-12-01T12:00")
        val before = planReminders(listOf(group), now, rd).first()
        val moved = planReminders(listOf(group.copy(eventDate = event + 24 * 60 * 60 * 1000L)), now, rd).first()
        val renamed = planReminders(listOf(group.copy(groupName = "Oficina")), now, rd).first()
        assertEquals(before.key, moved.key)
        assertTrue(before.signature != moved.signature)
        assertTrue(before.signature != renamed.signature)
    }
}
