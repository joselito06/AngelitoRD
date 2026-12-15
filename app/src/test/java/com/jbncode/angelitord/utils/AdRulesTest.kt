package com.jbncode.angelitord.utils

import com.jbncode.angelitord.ui.theme.ColorTheme
import com.jbncode.angelitord.utils.AdRules.AdFreeTime
import com.jbncode.angelitord.utils.AdRules.BlockConfig
import com.jbncode.angelitord.utils.AdRules.ClockReading
import com.jbncode.angelitord.utils.AdRules.InterstitialCaps
import com.jbncode.angelitord.utils.AdRules.RewardProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

/** Reglas de los anuncios [R-41, R-46]. */
class AdRulesTest {

    private val minute = 60 * 1000L
    private val hour = 60 * minute
    private val t0 = 1_800_000_000_000L
    private val day = "2026-12-14"
    private val config = BlockConfig.DEFAULT

    /** Lectura del reloj en el arranque 7, [at] ms después de t0 (reloj y elapsed avanzan igual). */
    private fun clock(at: Long = 0L, boot: Int = 7, wallShift: Long = 0L) =
        ClockReading(wall = t0 + at + wallShift, elapsed = 1_000_000L + at, boot = boot)

    private data class Sim(var progress: RewardProgress = RewardProgress(), var adFree: AdFreeTime = AdFreeTime())

    private fun Sim.watch(clock: ClockReading, today: String = day): AdRules.RewardResult {
        val r = AdRules.rewardVideo(progress, adFree, config, clock, today)
        progress = r.progress
        adFree = r.adFree
        return r
    }

    // ───────── Bloques ─────────

    @Test
    fun `los 5 bloques suman 1 h 30, 4 h, 8 h, 14 h y 24 h`() {
        val sim = Sim()
        val expectedTotals = listOf(90, 240, 480, 840, 1440)
        expectedTotals.forEachIndexed { index, total ->
            repeat(3) { sim.watch(clock()) }
            assertEquals(index + 1, sim.progress.blocksDone)
            assertEquals(total * minute, sim.adFree.remaining(clock()))
        }
        assertEquals(listOf(90, 240, 480, 840, 1440), config.cumulativeMinutes)
        assertTrue(sim.progress.isDayDone(config))
    }

    @Test
    fun `solo el ultimo video del bloque suma tiempo`() {
        val sim = Sim()
        val first = sim.watch(clock())
        assertEquals(1, first.block)
        assertEquals(1, first.video)
        assertFalse(first.blockCompleted)
        assertEquals(0L, sim.adFree.remaining(clock()))
        sim.watch(clock())
        assertEquals(0L, sim.adFree.remaining(clock()))
        val third = sim.watch(clock())
        assertTrue(third.blockCompleted)
        assertEquals(3, third.video)
        assertEquals(90 * minute, sim.adFree.remaining(clock()))
    }

    @Test
    fun `el tiempo se suma a lo que queda, no se pisa`() {
        val sim = Sim()
        repeat(3) { sim.watch(clock()) }
        // 30 minutos después termina el bloque 2: quedan 60 + 150
        repeat(3) { sim.watch(clock(30 * minute)) }
        assertEquals((60 + 150) * minute, sim.adFree.remaining(clock(30 * minute)))
    }

    @Test
    fun `al completar el ultimo bloque no se ofrece mas hasta manana`() {
        val sim = Sim()
        repeat(15) { sim.watch(clock()) }
        val extra = sim.watch(clock())
        assertFalse(extra.counted)
        assertEquals(5, sim.progress.blocksDone)
        assertEquals(0, sim.progress.currentBlockMinutes(config))
        // Al otro día vuelve a empezar
        assertFalse(sim.progress.forDay("2026-12-15").isDayDone(config))
    }

    @Test
    fun `salir a mitad de bloque y volver mas tarde conserva el avance`() {
        val sim = Sim()
        sim.watch(clock())
        sim.watch(clock())
        // Lo guardado (2 de 3) sigue igual horas después el mismo día
        val later = sim.progress.forDay(day)
        assertEquals(2, later.videosInBlock)
        assertEquals(1, later.videosLeftInBlock(config))
        val r = sim.watch(clock(5 * hour))
        assertTrue(r.blockCompleted)
        assertEquals(90 * minute, sim.adFree.remaining(clock(5 * hour)))
    }

    @Test
    fun `medianoche con un bloque a medias empieza de cero sin quitar lo ganado`() {
        val sim = Sim()
        repeat(3) { sim.watch(clock()) }
        sim.watch(clock(minute))
        assertEquals(1, sim.progress.videosInBlock)
        val tomorrow = "2026-12-15"
        val r = sim.watch(clock(30 * minute), tomorrow)
        // Video 1 del bloque 1 otra vez; el tiempo ganado ayer sigue (90 - 30 min)
        assertEquals(1, r.block)
        assertEquals(1, r.video)
        assertEquals(0, sim.progress.blocksDone)
        assertEquals(1, sim.progress.videosInBlock)
        assertEquals(tomorrow, sim.progress.day)
        assertEquals(60 * minute, sim.adFree.remaining(clock(30 * minute)))
    }

    @Test
    fun `video cerrado antes de terminar no cuenta`() {
        // Sin onUserEarnedReward no se llama rewardVideo: el avance queda igual
        val sim = Sim()
        sim.watch(clock())
        val before = sim.progress
        assertEquals(1, before.videosInBlock)
        assertEquals(before, sim.progress.forDay(day))
        assertEquals(0L, sim.adFree.remaining(clock()))
    }

    // ───────── Reloj ─────────

    @Test
    fun `adelantar el reloj en el mismo arranque no gasta ni alarga el tiempo`() {
        val sim = Sim()
        repeat(3) { sim.watch(clock()) }
        // Adelanta 10 horas el reloj: con elapsedRealtime quedan 90 - 10 min
        val moved = clock(at = 10 * minute, wallShift = 10 * hour)
        assertEquals(80 * minute, sim.adFree.remaining(moved))
    }

    @Test
    fun `atrasar el reloj mas de 5 minutos termina el tiempo y mantiene el avance`() {
        val sim = Sim()
        repeat(3) { sim.watch(clock()) }
        sim.watch(clock())
        val back = clock(at = minute, wallShift = -2 * hour)
        val check = AdRules.checkClock(
            lastSeenWall = clock().wall, adFree = sim.adFree,
            interstitials = InterstitialCaps(), lastOffer = ClockReading(), clock = back
        )
        assertTrue(check.rolledBack)
        assertEquals(0L, check.adFree.remaining(back))
        // La hora vista vuelve a la actual: no castiga para siempre
        assertEquals(back.wall, check.lastSeenWall)
        // El día va hacia atrás: el avance no se reinicia
        assertEquals(sim.progress, sim.progress.forDay("2026-12-13"))
    }

    @Test
    fun `atrasar menos de 5 minutos no cuenta como trampa`() {
        val check = AdRules.checkClock(
            lastSeenWall = t0, adFree = AdFreeTime(t0 + hour, clock()),
            interstitials = InterstitialCaps(), lastOffer = ClockReading(),
            clock = ClockReading(wall = t0 - 4 * minute, elapsed = 1L, boot = 7)
        )
        assertFalse(check.rolledBack)
        assertEquals(t0, check.lastSeenWall)
    }

    @Test
    fun `la ultima hora vista siempre es la mayor`() {
        val check = AdRules.checkClock(t0, AdFreeTime(), InterstitialCaps(), ClockReading(), clock(hour))
        assertEquals(t0 + hour, check.lastSeenWall)
    }

    @Test
    fun `al reiniciar el telefono se usa el reloj normal`() {
        val sim = Sim()
        repeat(3) { sim.watch(clock()) }
        // Arranque 8: elapsed vuelve casi a cero; pasaron 30 minutos de reloj
        val afterReboot = ClockReading(wall = t0 + 30 * minute, elapsed = 5_000L, boot = 8)
        assertEquals(60 * minute, sim.adFree.remaining(afterReboot))
    }

    @Test
    fun `sin numero de arranque se usa el reloj normal`() {
        val time = AdFreeTime(until = t0 + hour, anchor = ClockReading(t0, 100L, -1))
        assertEquals(hour - minute, time.remaining(ClockReading(t0 + minute, 100L + 30 * minute, -1)))
    }

    @Test
    fun `cambiar de zona horaria cambia el dia solo si la fecha avanza`() {
        val wall = 1_797_212_000_000L // 2026-12-14 01:33 UTC
        val utc = AdRules.dayOf(wall, ZoneId.of("UTC"))
        val santoDomingo = AdRules.dayOf(wall, ZoneId.of("America/Santo_Domingo"))
        val tokyo = AdRules.dayOf(wall, ZoneId.of("Asia/Tokyo"))
        assertEquals("2026-12-14", utc)
        assertEquals("2026-12-13", santoDomingo)
        assertEquals("2026-12-14", tokyo)

        val progress = RewardProgress(day = utc, blocksDone = 2, videosInBlock = 1)
        // A Santo Domingo: la fecha va hacia atrás, nada se reinicia
        assertEquals(progress, progress.forDay(santoDomingo))
        // Misma fecha en Tokio: sigue igual
        assertEquals(progress, progress.forDay(tokyo))
        // El tiempo sin anuncios no depende de la zona
        val time = AdFreeTime(until = wall + hour, anchor = ClockReading(wall, 10L, 3))
        assertEquals(hour, time.remaining(ClockReading(wall, 10L, 3)))
    }

    // ───────── Remote Config ─────────

    @Test
    fun `remote config con valores raros usa los de por defecto`() {
        assertEquals(BlockConfig.parse(3, "[90, 150, 240, 360, 600]"), config)
        assertEquals(config, BlockConfig.parse(0, ""))
        assertEquals(config, BlockConfig.parse(-2, "[]"))
        assertEquals(config, BlockConfig.parse(3, "[90, -150, 240]"))
        assertEquals(config, BlockConfig.parse(3, "[90, 0]"))
        assertEquals(config, BlockConfig.parse(3, "no es json"))
        assertEquals(config, BlockConfig.parse(3, "[90, \"x\"]"))
        assertEquals(config, BlockConfig.parse(3, "[5000]"))
        assertEquals(3, BlockConfig.parse(500, "[60]").videosPerBlock)
    }

    @Test
    fun `remote config con valores validos se respeta`() {
        val custom = BlockConfig.parse(2, " [60,120] ")
        assertEquals(2, custom.videosPerBlock)
        assertEquals(listOf(60, 120), custom.blockMinutes)
        assertEquals(listOf(60, 180), custom.cumulativeMinutes)
    }

    @Test
    fun `si remote config baja a mitad del dia el avance se ajusta`() {
        val progress = RewardProgress(day = day, blocksDone = 4, videosInBlock = 2)
        val smaller = BlockConfig(2, listOf(60, 60))
        assertTrue(progress.isDayDone(smaller))
        val r = AdRules.rewardVideo(progress, AdFreeTime(), smaller, clock(), day)
        assertFalse(r.counted)
    }

    // ───────── Avisos ─────────

    @Test
    fun `aviso del intersticial como maximo una vez cada 2 horas`() {
        assertTrue(AdRules.canOfferAfterInterstitial(ClockReading(), clock()))
        val shown = clock()
        assertFalse(AdRules.canOfferAfterInterstitial(shown, clock(hour)))
        assertTrue(AdRules.canOfferAfterInterstitial(shown, clock(2 * hour)))
    }

    @Test
    fun `aviso del banner una vez al dia y no al atrasar la fecha`() {
        assertTrue(AdRules.canOfferNearBanner("", day))
        assertFalse(AdRules.canOfferNearBanner(day, day))
        assertFalse(AdRules.canOfferNearBanner(day, "2026-12-13"))
        assertTrue(AdRules.canOfferNearBanner(day, "2026-12-15"))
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
        val caps = InterstitialCaps().recordShown(clock(), day)
        assertFalse(caps.canShow(clock(2 * minute), day))
        assertTrue(caps.canShow(clock(3 * minute), day))
    }

    @Test
    fun `intersticial se mide con elapsedRealtime aunque se adelante el reloj`() {
        val caps = InterstitialCaps().recordShown(clock(), day)
        assertFalse(caps.canShow(clock(at = minute, wallShift = 5 * hour), day))
    }

    @Test
    fun `intersticial con la hora del ultimo en el futuro no se bloquea para siempre`() {
        // Se mostró con el reloj adelantado 1 año y luego se reinició el teléfono
        val future = ClockReading(wall = t0 + 365 * 24 * hour, elapsed = 50L, boot = 3)
        val caps = InterstitialCaps(day = day, shownToday = 1, lastShown = future)
        val now = ClockReading(wall = t0, elapsed = 10L, boot = 4)
        // Se toma como ahora: espera 3 minutos, no un año
        val fixed = AdRules.checkClock(0L, AdFreeTime(), caps, ClockReading(), now).interstitials
        assertEquals(now, fixed.lastShown)
        val later = ClockReading(wall = t0 + 3 * minute, elapsed = 10L + 3 * minute, boot = 4)
        assertTrue(fixed.canShow(later, day))
    }

    @Test
    fun `intersticial maximo 4 por dia y se reinicia al otro dia pero no hacia atras`() {
        var caps = InterstitialCaps()
        repeat(4) { caps = caps.recordShown(clock(it * 10 * minute), day) }
        assertFalse(caps.canShow(clock(5 * hour), day))
        assertTrue(caps.canShow(clock(5 * hour), "2026-12-15"))
        assertFalse(caps.canShow(clock(5 * hour), "2026-12-13"))
    }

    @Test
    fun `msSince nunca es negativo y es null si nunca paso`() {
        assertNull(clock().msSince(ClockReading()))
        val other = ClockReading(wall = t0 + hour, elapsed = 1L, boot = 1)
        assertEquals(0L, clock().msSince(other))
    }

    @Test
    fun `nunca en la primera sesion despues de instalar`() {
        assertTrue(AdRules.isFirstSession(sessionCount = 1, installedAt = t0, now = t0 + hour))
        assertFalse(AdRules.isFirstSession(sessionCount = 2, installedAt = t0, now = t0 + hour))
        // Ya tenía la app antes de esta regla
        assertFalse(AdRules.isFirstSession(sessionCount = 1, installedAt = t0, now = t0 + 48 * hour))
    }
}
