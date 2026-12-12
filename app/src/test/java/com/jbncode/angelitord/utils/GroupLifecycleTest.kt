package com.jbncode.angelitord.utils

import com.jbncode.angelitord.models.AngelitoGroup
import com.jbncode.angelitord.models.GroupStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.util.Locale
import java.util.concurrent.TimeUnit

class GroupLifecycleTest {

    private val event = Instant.parse("2027-12-24T00:00:00Z").toEpochMilli()
    private val RD = Locale.forLanguageTag("es-DO")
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

    // ---- Marcar como completado [R-11] ----

    private val drawn = AngelitoGroup(
        adminId = "a", members = listOf("a", "b", "c"), status = GroupStatus.ASSIGNED, eventDate = event
    )

    @Test
    fun `completar desde la medianoche de RD del dia del evento`() {
        val hour = TimeUnit.HOURS.toMillis(1)
        assertFalse(drawn.canMarkCompleted(event + 3 * hour))
        assertTrue(drawn.canMarkCompleted(event + 4 * hour))
        assertTrue(drawn.copy(status = GroupStatus.REVEALED).canMarkCompleted(event + 4 * hour))
        assertFalse(drawn.copy(eventDate = null).canMarkCompleted(event + days(1)))
        assertFalse(drawn.copy(status = GroupStatus.READY).canMarkCompleted(event + days(1)))
        // Ya completado (guardado o por los 7 días): no hace falta
        assertFalse(drawn.copy(status = GroupStatus.COMPLETED).canMarkCompleted(event + days(1)))
        assertFalse(drawn.canMarkCompleted(event + days(8)))
    }

    @Test
    fun `COMPLETED guardado cuenta como completado aunque no pasen 7 dias`() {
        val completed = drawn.copy(status = GroupStatus.COMPLETED)
        assertTrue(completed.isCompleted(event + days(1)))
        assertEquals(GroupStatus.COMPLETED, completed.displayStatus(event + days(1)))
    }

    @Test
    fun `la lista revelada sigue visible si se completo despues de revelar`() {
        assertTrue(drawn.copy(status = GroupStatus.REVEALED).isRevealed())
        assertTrue(drawn.copy(status = GroupStatus.COMPLETED, wasRevealed = true).isRevealed())
        assertFalse(drawn.copy(status = GroupStatus.COMPLETED, wasRevealed = false).isRevealed())
        assertFalse(drawn.isRevealed())
    }

    // ---- Zona horaria del evento [R-33] ----

    private val hour = TimeUnit.HOURS.toMillis(1)
    private fun inZone(zone: String, offset: Int) = drawn.copy(timeZone = zone, utcOffsetMinutes = offset)

    @Test
    fun `el dia del evento empieza y termina a medianoche en la zona del grupo`() {
        // RD (-240): de event + 4 h a event + 28 h, como antes
        assertEquals(event + 4 * hour, eventDayStart(event, -240))
        assertEquals(event + 28 * hour, eventDayEnd(event, -240))
        // España en invierno (+60): de event - 1 h a event + 23 h
        assertEquals(event - hour, eventDayStart(event, 60))
        assertEquals(event + 23 * hour, eventDayEnd(event, 60))
        // Nueva York (-300): de event + 5 h a event + 29 h
        assertEquals(event + 5 * hour, eventDayStart(event, -300))
        assertEquals(event + 29 * hour, eventDayEnd(event, -300))
    }

    @Test
    fun `revelar y completar segun la zona del grupo`() {
        val es = inZone("Europe/Madrid", 60)
        val ny = inZone("America/New_York", -300)
        val now = event + 30 * 60_000L // las 12:30 a. m. UTC del 24
        assertTrue(es.isRevealTime(now)) // en Madrid ya es la 1:30 a. m. del 24
        assertFalse(drawn.isRevealTime(now)) // en RD todavía es el 23
        assertFalse(ny.isRevealTime(now))
        assertTrue(es.canMarkCompleted(now))
        assertFalse(ny.canMarkCompleted(event + 4 * hour + 30 * 60_000L))
        assertTrue(ny.canMarkCompleted(event + 5 * hour))
    }

    @Test
    fun `el evento termina antes en Espana que en RD y en Nueva York`() {
        val now = event + 23 * hour + 30 * 60_000L
        assertTrue(inZone("Europe/Madrid", 60).isEventOver(now))
        assertFalse(drawn.isEventOver(now))
        assertFalse(inZone("America/New_York", -300).isEventOver(now))
        assertTrue(inZone("America/New_York", -300).isEventOver(event + 29 * hour + 1))
    }

    @Test
    fun `grupo viejo sin campos usa RD y valores raros tambien`() {
        assertEquals(-240, drawn.offsetMinutes())
        assertEquals("America/Santo_Domingo", drawn.zone().id)
        assertEquals(-240, drawn.copy(utcOffsetMinutes = 900).offsetMinutes())
        assertEquals("America/Santo_Domingo", drawn.copy(timeZone = "Marte/Base").zone().id)
    }

    @Test
    fun `la diferencia con UTC se calcula en la fecha del evento con horario de verano`() {
        val madrid = java.time.ZoneId.of("Europe/Madrid")
        val newYork = java.time.ZoneId.of("America/New_York")
        assertEquals(60, utcOffsetMinutesOn(event, madrid)) // diciembre: invierno
        val july = Instant.parse("2027-07-15T00:00:00Z").toEpochMilli()
        assertEquals(120, utcOffsetMinutesOn(july, madrid)) // julio: verano
        assertEquals(-300, utcOffsetMinutesOn(event, newYork))
        assertEquals(-240, utcOffsetMinutesOn(july, newYork))
        assertEquals(-240, utcOffsetMinutesOn(event, java.time.ZoneId.of("America/Santo_Domingo")))
    }

    @Test
    fun `la hora del evento en la zona de quien mira`() {
        val group = drawn.copy(eventTime = 19 * 60, timeZone = "America/Santo_Domingo", utcOffsetMinutes = -240)
        // En Nueva York (invierno, UTC-5) las 7 p. m. de RD son las 6 p. m.
        assertEquals("6:00", group.eventTimeInZone(java.time.ZoneId.of("America/New_York"), Locale.US)?.take(4))
        // Misma zona: no hace falta mostrarla
        assertEquals(null, group.eventTimeInZone(java.time.ZoneId.of("America/Santo_Domingo"), Locale.US))
        // Sin hora: nada
        assertEquals(null, group.copy(eventTime = null).eventTimeInZone(java.time.ZoneId.of("Europe/Madrid"), Locale.US))
        assertEquals("Santo Domingo", zoneCity("America/Santo_Domingo"))
        assertEquals("Buenos Aires", zoneCity("America/Argentina/Buenos_Aires"))
    }

    // ---- Repetir el próximo año ----

    @Test
    fun `repetir el proximo ano cambia el ano del nombre y de la fecha`() {
        val group = drawn.copy(groupName = "Familia Pérez 2027", budget = 1500.0, eventTime = 19 * 60)
        val next = nextYearCopy(group, today = LocalDate.of(2028, 1, 5))
        assertEquals("Familia Pérez 2028", next.groupName)
        assertEquals(Instant.parse("2028-12-24T00:00:00Z").toEpochMilli(), next.eventDate)
        assertEquals(1500.0, next.budget)
        assertEquals(19 * 60, next.eventTime)
        assertEquals(2028, group.nextEditionYear(LocalDate.of(2028, 1, 5)))
    }

    @Test
    fun `repetir sin ano en el nombre lo deja igual y sin fecha queda sin fecha`() {
        val next = nextYearCopy(drawn.copy(groupName = "Oficina", eventDate = null), today = LocalDate.of(2027, 6, 1))
        assertEquals("Oficina", next.groupName)
        assertEquals(null, next.eventDate)
    }

    // ---- Hora del evento ----

    @Test
    fun `la hora se muestra con a m y p m`() {
        assertTrue(formatEventTime(19 * 60, RD).startsWith("7:00"))
        assertTrue(formatEventTime(9 * 60 + 30, RD).startsWith("9:30"))
        assertTrue(formatEventTime(0, RD).startsWith("12:00"))
    }

    @Test
    fun `la hora y los numeros siguen el idioma de la app R-30`() {
        assertTrue(formatEventTime(19 * 60, Locale.US).startsWith("7:00"))
        assertTrue(formatEventTime(19 * 60, Locale.FRANCE).startsWith("19:00"))
        assertEquals("1,500", formatBudget(1500.0, RD))
        assertEquals("1,500", formatBudget(1500.0, Locale.US))
        assertEquals("1.500", formatBudget(1500.0, Locale.ITALY))
    }

    @Test
    fun `el dia corto empieza en mayuscula y usa el dia UTC`() {
        val day = formatEventDay(event, RD) // viernes 24 de diciembre de 2027
        assertTrue(day, day.first().isUpperCase())
        assertTrue(day, day.contains("24"))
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
        assertTrue(formatEventDate(event, RD).startsWith("24 dic"))
        assertEquals("Dec 24, 2027", formatEventDate(event, Locale.US))
    }

    @Test
    fun `un admin sin actividad guardada cuenta desde la fecha base`() {
        assertEquals(0, daysInactive(null, LIFECYCLE_BASELINE_MILLIS - days(5)))
        assertEquals(31, daysInactive(null, LIFECYCLE_BASELINE_MILLIS + days(31)))
        assertEquals(2, daysInactive(event, event + days(2)))
    }
}
