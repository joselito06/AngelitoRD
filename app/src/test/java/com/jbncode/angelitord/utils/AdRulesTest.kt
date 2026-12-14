package com.jbncode.angelitord.utils

import com.jbncode.angelitord.ui.theme.ColorTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Reglas de los anuncios [R-41]. */
class AdRulesTest {

    private val hour = 60 * 60 * 1000L
    private val minute = 60 * 1000L
    private val t0 = 1_800_000_000_000L

    // ───────── Escalera de "Quitar anuncios" ─────────

    @Test
    fun `video 1 da 3 horas, video 2 8 en total y video 3 24 en total`() {
        var ladder = AdRules.NoAdsLadder()
        ladder = ladder.reward(t0, "2026-12-13")
        assertEquals(t0 + 3 * hour, ladder.adFreeUntil)
        ladder = ladder.reward(t0 + 10 * minute, "2026-12-13")
        assertEquals(t0 + 8 * hour, ladder.adFreeUntil)
        ladder = ladder.reward(t0 + 20 * minute, "2026-12-13")
        assertEquals(t0 + 24 * hour, ladder.adFreeUntil)
        assertEquals(3, ladder.videosToday)
    }

    @Test
    fun `cada premio queda aunque no vea los siguientes`() {
        val ladder = AdRules.NoAdsLadder().reward(t0, "2026-12-13")
        assertEquals(1, ladder.videosToday)
        assertEquals(t0 + 3 * hour, ladder.adFreeUntil)
    }

    @Test
    fun `maximo 3 videos al dia`() {
        var ladder = AdRules.NoAdsLadder()
        repeat(3) { ladder = ladder.reward(t0 + it * minute, "2026-12-13") }
        assertFalse(ladder.canWatchMore("2026-12-13"))
        val again = ladder.reward(t0 + hour, "2026-12-13")
        assertEquals(ladder, again)
    }

    @Test
    fun `a medianoche se reinicia sin quitar lo ganado`() {
        var ladder = AdRules.NoAdsLadder()
        repeat(3) { ladder = ladder.reward(t0, "2026-12-13") }
        val ganado = ladder.adFreeUntil
        assertTrue(ladder.canWatchMore("2026-12-14"))
        // Al otro día, el video 1 no acorta las 24 horas que ya tenía
        val nextDay = ladder.reward(t0 + 2 * hour, "2026-12-14")
        assertEquals(1, nextDay.videosToday)
        assertEquals(ganado, nextDay.adFreeUntil)
    }

    @Test
    fun `las horas cuentan desde el primer video del dia`() {
        var ladder = AdRules.NoAdsLadder().reward(t0, "2026-12-13")
        // Vuelve 5 horas después: el video 2 lleva a 8 horas desde el primero
        ladder = ladder.reward(t0 + 5 * hour, "2026-12-13")
        assertEquals(t0 + 8 * hour, ladder.adFreeUntil)
    }

    // ───────── Temas especiales ─────────

    @Test
    fun `tema especial se desbloquea con 2 videos y los demas son gratis`() {
        assertTrue(AdState().isUnlocked(ColorTheme.CLASSIC))
        assertTrue(AdState().isUnlocked(ColorTheme.PINE))
        assertFalse(AdState().isUnlocked(ColorTheme.NEW_YEAR))
        assertFalse(AdState(themeVideos = mapOf(ColorTheme.NEW_YEAR to 1)).isUnlocked(ColorTheme.NEW_YEAR))
        assertTrue(AdState(themeVideos = mapOf(ColorTheme.NEW_YEAR to 2)).isUnlocked(ColorTheme.NEW_YEAR))
        assertFalse(AdState(themeVideos = mapOf(ColorTheme.NEW_YEAR to 2)).isUnlocked(ColorTheme.DOMINICAN_PARTY))
    }

    // ───────── Intersticial ─────────

    @Test
    fun `intersticial maximo 1 cada 3 minutos`() {
        val caps = AdRules.InterstitialCaps().recordShown(t0, "2026-12-13")
        assertFalse(caps.canShow(t0 + 2 * minute, "2026-12-13"))
        assertTrue(caps.canShow(t0 + 3 * minute, "2026-12-13"))
    }

    @Test
    fun `intersticial maximo 4 por dia y se reinicia al otro dia`() {
        var caps = AdRules.InterstitialCaps()
        repeat(4) { caps = caps.recordShown(t0 + it * 10 * minute, "2026-12-13") }
        assertFalse(caps.canShow(t0 + 5 * hour, "2026-12-13"))
        assertTrue(caps.canShow(t0 + 5 * hour, "2026-12-14"))
    }

    @Test
    fun `nunca en la primera sesion despues de instalar`() {
        assertTrue(AdRules.isFirstSession(sessionCount = 1, installedAt = t0, now = t0 + hour))
        assertFalse(AdRules.isFirstSession(sessionCount = 2, installedAt = t0, now = t0 + hour))
        // Ya tenía la app antes de esta regla
        assertFalse(AdRules.isFirstSession(sessionCount = 1, installedAt = t0, now = t0 + 48 * hour))
    }
}
