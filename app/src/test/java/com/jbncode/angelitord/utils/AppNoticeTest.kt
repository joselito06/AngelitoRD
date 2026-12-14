package com.jbncode.angelitord.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.OffsetDateTime
import java.time.ZoneId

/** Avisos de mantenimiento y novedades [R-43]. Robolectric: org.json de verdad. */
@RunWith(RobolectricTestRunner::class)
class AppNoticeTest {

    private fun t(iso: String) = OffsetDateTime.parse(iso).toInstant().toEpochMilli()

    private val maintenanceJson = """
        {
          "id": "mant-2026-12-20",
          "type": "maintenance",
          "showFrom": "2026-12-17T00:00:00-04:00",
          "start": "2026-12-20T02:00:00-04:00",
          "end": "2026-12-20T04:00:00-04:00",
          "block": true,
          "message": { "es": "Mejoramos el sorteo", "en": "We're improving the draw" }
        }
    """.trimIndent()

    private val notice get() = AppNoticeRules.parse(maintenanceJson)!!

    // ---- Leer el JSON ----

    @Test
    fun `lee el aviso del ejemplo`() {
        assertEquals("mant-2026-12-20", notice.id)
        assertEquals(NoticeType.MAINTENANCE, notice.type)
        assertEquals(t("2026-12-20T06:00:00Z"), notice.start)
        assertTrue(notice.block)
    }

    @Test
    fun `vacio, roto, sin id, tipo desconocido o fecha mal escrita no es aviso`() {
        assertNull(AppNoticeRules.parse(null))
        assertNull(AppNoticeRules.parse("{}"))
        assertNull(AppNoticeRules.parse("{ roto"))
        assertNull(AppNoticeRules.parse("""{"type":"info"}"""))
        assertNull(AppNoticeRules.parse("""{"id":"a","type":"otro"}"""))
        assertNull(AppNoticeRules.parse("""{"id":"a","type":"info","end":"20 de diciembre"}"""))
    }

    @Test
    fun `mensaje en el idioma del telefono, si no en espanol, si no textos de la app`() {
        assertEquals("We're improving the draw", notice.message("en"))
        assertEquals("Mejoramos el sorteo", notice.message("fr"))
        val sinMensaje = AppNoticeRules.parse("""{"id":"a","type":"info"}""")!!
        assertNull(sinMensaje.message("es"))
    }

    // ---- Antes, durante y después ----

    @Test
    fun `antes de showFrom no hay nada`() {
        val state = AppNoticeRules.state(notice, false, t("2026-12-16T23:59:00-04:00"), emptySet())
        assertNull(state.card)
        assertNull(state.block)
    }

    @Test
    fun `entre showFrom y start se ve la tarjeta, sin bloquear`() {
        val state = AppNoticeRules.state(notice, false, t("2026-12-19T20:00:00-04:00"), emptySet())
        assertNotNull(state.card)
        assertNull(state.block)
    }

    @Test
    fun `entre start y end con block, pantalla de mantenimiento hasta end`() {
        val state = AppNoticeRules.state(notice, false, t("2026-12-20T03:00:00-04:00"), emptySet())
        assertNull(state.card)
        assertEquals(t("2026-12-20T04:00:00-04:00"), state.block?.until)
    }

    @Test
    fun `sin block, durante el mantenimiento solo la tarjeta`() {
        val soft = notice.copy(block = false)
        val state = AppNoticeRules.state(soft, false, t("2026-12-20T03:00:00-04:00"), emptySet())
        assertNotNull(state.card)
        assertNull(state.block)
    }

    @Test
    fun `desde end desaparece todo`() {
        val state = AppNoticeRules.state(notice, false, t("2026-12-20T04:00:00-04:00"), emptySet())
        assertNull(state.card)
        assertNull(state.block)
    }

    @Test
    fun `cerrada por id no vuelve, con otro id si`() {
        val now = t("2026-12-18T12:00:00-04:00")
        assertNull(AppNoticeRules.card(notice, now, setOf("mant-2026-12-20")))
        assertNotNull(AppNoticeRules.card(notice.copy(id = "mant-2026-12-27"), now, setOf("mant-2026-12-20")))
    }

    // ---- Sin end ----

    @Test
    fun `info sin end se ve hasta que la cierren`() {
        val info = AppNoticeRules.parse("""{"id":"nov-1","type":"info","message":{"es":"Hola"}}""")!!
        val muchoDespues = t("2030-01-01T00:00:00Z")
        assertNotNull(AppNoticeRules.card(info, muchoDespues, emptySet()))
        assertNull(AppNoticeRules.card(info, muchoDespues, setOf("nov-1")))
        assertNull(AppNoticeRules.block(info, false, muchoDespues)) // info nunca bloquea
    }

    @Test
    fun `mantenimiento con block y sin end bloquea sin hora de regreso`() {
        val open = notice.copy(end = null)
        val block = AppNoticeRules.block(open, false, t("2026-12-25T00:00:00Z"))
        assertNotNull(block)
        assertNull(block!!.until)
    }

    @Test
    fun `block sin start no bloquea`() {
        assertNull(AppNoticeRules.block(notice.copy(start = null), false, t("2026-12-20T03:00:00-04:00")))
    }

    // ---- maintenance_now ----

    @Test
    fun `maintenance_now bloquea ya, sin fin, aunque no haya aviso`() {
        val block = AppNoticeRules.block(null, true, t("2026-01-01T00:00:00Z"))
        assertNotNull(block)
        assertNull(block!!.until)
        assertNull(block.notice)
        // Con un aviso de mantenimiento usa su texto
        assertEquals(notice, AppNoticeRules.block(notice, true, t("2026-01-01T00:00:00Z"))!!.notice)
    }

    @Test
    fun `sin aviso y sin maintenance_now nunca bloquea`() {
        assertEquals(NoticeState(), AppNoticeRules.state(null, false, System.currentTimeMillis(), emptySet()))
    }

    // ---- Zonas horarias ----

    @Test
    fun `el mismo instante escrito en zonas distintas da lo mismo`() {
        val utc = AppNoticeRules.parse(
            """{"id":"a","type":"maintenance","start":"2026-12-20T06:00:00Z","end":"2026-12-20T08:00:00Z","block":true}"""
        )!!
        val madrid = AppNoticeRules.parse(
            """{"id":"a","type":"maintenance","start":"2026-12-20T07:00:00+01:00","end":"2026-12-20T09:00:00+01:00","block":true}"""
        )!!
        assertEquals(notice.start, utc.start)
        assertEquals(notice.end, madrid.end)
    }

    @Test
    fun `se muestra en la zona del telefono`() {
        val start = notice.start!!
        assertEquals(2, AppNoticeRules.inZone(start, ZoneId.of("America/Santo_Domingo")).hour)
        assertEquals(7, AppNoticeRules.inZone(start, ZoneId.of("Europe/Madrid")).hour)
        assertEquals(1, AppNoticeRules.inZone(start, ZoneId.of("America/New_York")).hour)
    }

    @Test
    fun `el mismo dia depende de la zona del telefono`() {
        val start = notice.start!!
        val end = notice.end!!
        assertTrue(AppNoticeRules.sameDay(start, end, ZoneId.of("America/Santo_Domingo")))
        // 15:00 a 17:00 en Tokio: mismo día
        assertTrue(AppNoticeRules.sameDay(start, end, ZoneId.of("Asia/Tokyo")))
        // Un mantenimiento de 23:00 a 01:00 en RD cruza la medianoche
        assertFalse(
            AppNoticeRules.sameDay(t("2026-12-20T23:00:00-04:00"), t("2026-12-21T01:00:00-04:00"), ZoneId.of("America/Santo_Domingo"))
        )
    }

    // ---- Próximo cambio ----

    @Test
    fun `proximo cambio es el siguiente borde`() {
        assertEquals(notice.showFrom, AppNoticeRules.nextChange(notice, t("2026-12-10T00:00:00Z")))
        assertEquals(notice.start, AppNoticeRules.nextChange(notice, t("2026-12-18T00:00:00Z")))
        assertEquals(notice.end, AppNoticeRules.nextChange(notice, t("2026-12-20T03:00:00-04:00")))
        assertNull(AppNoticeRules.nextChange(notice, t("2026-12-21T00:00:00Z")))
    }

    @Test
    fun `aviso activo para volver a pedir Remote Config`() {
        assertTrue(AppNoticeRules.isActive(notice, false, t("2026-12-18T00:00:00Z")))
        assertFalse(AppNoticeRules.isActive(notice, false, t("2026-12-21T00:00:00Z")))
        assertTrue(AppNoticeRules.isActive(null, true, t("2026-12-21T00:00:00Z")))
    }
}
