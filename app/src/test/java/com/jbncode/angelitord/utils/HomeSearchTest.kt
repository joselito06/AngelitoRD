package com.jbncode.angelitord.utils

import com.jbncode.angelitord.models.AngelitoGroup
import com.jbncode.angelitord.models.GroupStatus
import com.jbncode.angelitord.ui.components.isSmallScreenForBanner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

/** Buscador flotante de Mis grupos y tamaño del banner [R-50]. */
class HomeSearchTest {
    // 16 dic 2026, 15:00 UTC (11:00 en Santo Domingo)
    private val now = LocalDate.of(2026, 12, 16).atTime(15, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
    /** Medianoche UTC de un día de diciembre de 2026 (como eventDate). */
    private fun day(@Suppress("SameParameterValue") month: Int, dayOfMonth: Int) =
        LocalDate.of(2026, month, dayOfMonth).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    private val navidad = AngelitoGroup(
        groupId = "g1", groupName = "Navidad Pérez", adminId = "yo", status = GroupStatus.READY,
        members = listOf("yo", "b"), memberNames = mapOf("yo" to "Yo", "b" to "José Ángel"),
        eventDate = day(12, 23), timeZone = "America/Santo_Domingo"
    )
    private val oficina = AngelitoGroup(
        groupId = "g2", groupName = "Oficina", adminId = "otro", status = GroupStatus.ASSIGNED,
        members = listOf("otro", "yo"), memberNames = mapOf("otro" to "Marta", "yo" to "Yo"),
        eventDate = day(12, 30), timeZone = "America/Santo_Domingo"
    )
    private val viejo = AngelitoGroup(
        groupId = "g3", groupName = "Navidad 2025", adminId = "yo", status = GroupStatus.COMPLETED,
        members = listOf("yo"), memberNames = mapOf("yo" to "Yo")
    )

    @Test
    fun `sin texto y con Todos salen todos, activos primero y sin repetir`() {
        val results = homeSearch(listOf(navidad, oficina), listOf(viejo, navidad), "", HomeSearchFilter.ALL, "yo", now)
        assertEquals(listOf("g1", "g2", "g3"), results.map { it.group.groupId })
        assertEquals(listOf(false, false, true), results.map { it.archived })
    }

    @Test
    fun `busca sin tildes ni mayusculas, en el grupo y en los miembros`() {
        assertEquals(listOf("g1", "g3"), homeSearch(listOf(navidad, oficina), listOf(viejo), "NAVIDAD", HomeSearchFilter.ALL, "yo", now).map { it.group.groupId })
        val byMember = homeSearch(listOf(navidad, oficina), emptyList(), "angel", HomeSearchFilter.ALL, "yo", now)
        assertEquals(listOf("g1"), byMember.map { it.group.groupId })
        assertEquals("José Ángel", byMember.single().matchedMember)
        // Si coincide el nombre del grupo, no se muestra el miembro
        assertNull(homeSearch(listOf(navidad), emptyList(), "perez", HomeSearchFilter.ALL, "yo", now).single().matchedMember)
    }

    @Test
    fun `filtros Organizo y Sin sortear`() {
        assertEquals(listOf("g1", "g3"), homeSearch(listOf(navidad, oficina), listOf(viejo), "", HomeSearchFilter.ORGANIZER, "yo", now).map { it.group.groupId })
        assertEquals(listOf("g1"), homeSearch(listOf(navidad, oficina), listOf(viejo), "", HomeSearchFilter.UNDRAWN, "yo", now).map { it.group.groupId })
        assertTrue(homeSearch(listOf(navidad), emptyList(), "", HomeSearchFilter.ORGANIZER, null, now).isEmpty())
    }

    @Test
    fun `Esta semana - de hoy a 7 dias en la zona del grupo`() {
        assertTrue(navidad.matchesHomeFilter(HomeSearchFilter.THIS_WEEK, "yo", now)) // en 7 días
        assertFalse(oficina.matchesHomeFilter(HomeSearchFilter.THIS_WEEK, "yo", now)) // en 14
        assertFalse(viejo.matchesHomeFilter(HomeSearchFilter.THIS_WEEK, "yo", now)) // sin fecha
        assertTrue(navidad.copy(eventDate = day(12, 16)).matchesHomeFilter(HomeSearchFilter.THIS_WEEK, "yo", now)) // hoy
        assertFalse(navidad.copy(eventDate = day(12, 15)).matchesHomeFilter(HomeSearchFilter.THIS_WEEK, "yo", now)) // ayer
        // 17 dic 01:00 UTC = 16 dic en Santo Domingo: el evento del 16 todavía es hoy allá
        val lateNight = LocalDate.of(2026, 12, 17).atTime(1, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
        assertTrue(navidad.copy(eventDate = day(12, 16)).matchesHomeFilter(HomeSearchFilter.THIS_WEEK, "yo", lateNight))
    }

    @Test
    fun `letras que coinciden, en posiciones del texto original`() {
        assertEquals(listOf(8..12), searchMatchRanges("Navidad Pérez", "perez"))
        assertEquals(listOf(5..9), searchMatchRanges("José Ángel", "ANGEL"))
        assertEquals(listOf(0..1, 2..3), searchMatchRanges("anana", "an"))
        assertTrue(searchMatchRanges("Oficina", "  ").isEmpty())
        assertTrue(searchMatchRanges("Oficina", "xyz").isEmpty())
    }

    @Test
    fun `banner normal en pantallas pequenas, grande en las demas`() {
        assertTrue(isSmallScreenForBanner(360, 640))
        assertTrue(isSmallScreenForBanner(320, 800))
        assertFalse(isSmallScreenForBanner(412, 915))
        // Horizontal: el alto es poco, banner normal
        assertTrue(isSmallScreenForBanner(915, 412))
    }
}
