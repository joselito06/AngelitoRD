package com.jbncode.angelitord.utils

import java.time.Instant
import java.time.ZoneId

/**
 * Reglas de los anuncios sin Android ni DataStore, para poder probarlas. [R-41, R-46]
 *
 * Reloj [R-46]: cada hora se lee como un [ClockReading] (hora de reloj, `elapsedRealtime` y
 * número de arranque). Dentro del mismo arranque los plazos se miden con `elapsedRealtime`, que
 * no cambia aunque la persona mueva el reloj; si el teléfono se reinició, con el reloj normal.
 * El "día" es la fecha del teléfono (yyyy-MM-dd) y cambia a medianoche; si la fecha va hacia
 * atrás, nada se reinicia.
 */
object AdRules {

    private const val MINUTE_MS = 60 * 1000L
    private const val HOUR_MS = 60 * MINUTE_MS

    // ───────────── Reloj ─────────────

    /**
     * Una lectura del reloj.
     * @param wall hora de reloj (la de la red en Android 13+ si está disponible).
     * @param elapsed `SystemClock.elapsedRealtime()`: no cambia al mover el reloj; vuelve a 0 al reiniciar.
     * @param boot `Settings.Global.BOOT_COUNT` (-1 si no se pudo leer).
     */
    data class ClockReading(val wall: Long = 0L, val elapsed: Long = 0L, val boot: Int = -1) {
        val isSet: Boolean get() = wall > 0L || elapsed > 0L

        /** [other] es del mismo arranque del teléfono: se puede comparar con `elapsed`. */
        fun sameBootAs(other: ClockReading): Boolean =
            boot >= 0 && boot == other.boot && elapsed >= other.elapsed

        /**
         * Milisegundos desde [earlier] (nunca negativo). Mismo arranque: con `elapsed`;
         * si se reinició, con el reloj. `null` si [earlier] nunca pasó.
         */
        fun msSince(earlier: ClockReading): Long? {
            if (!earlier.isSet) return null
            val diff = if (sameBootAs(earlier)) elapsed - earlier.elapsed else wall - earlier.wall
            return diff.coerceAtLeast(0L)
        }
    }

    /** Fecha del teléfono (yyyy-MM-dd) de una hora, en la zona dada. */
    fun dayOf(wall: Long, zone: ZoneId): String =
        Instant.ofEpochMilli(wall).atZone(zone).toLocalDate().toString()

    /** Empieza un día nuevo solo si la fecha avanzó: si va hacia atrás, no se reinicia nada. */
    fun isNewDay(storedDay: String, today: String): Boolean = today > storedDay

    /** Si el reloj está más de esto por detrás de la última hora vista, se atrasó a propósito. */
    const val CLOCK_ROLLBACK_TOLERANCE_MS = 5 * MINUTE_MS

    /** Hora guardada que quedó en el futuro (de otro arranque: en el mismo manda `elapsed`). */
    private fun isInFuture(saved: ClockReading, clock: ClockReading): Boolean =
        saved.wall > clock.wall && !clock.sameBootAs(saved)

    /** Resultado de revisar el reloj: lo que hay que guardar. */
    data class ClockCheck(
        val lastSeenWall: Long,
        val adFree: AdFreeTime,
        val interstitials: InterstitialCaps,
        val lastOffer: ClockReading,
        val rolledBack: Boolean,
    )

    /**
     * Revisa el reloj al abrir la app y antes de cada premio:
     * - guarda la última hora vista (siempre la mayor);
     * - si el reloj quedó más de 5 min por detrás, se atrasó: el tiempo sin anuncios termina
     *   (el avance del día se mantiene) y la hora vista vuelve a la actual, para no castigar
     *   para siempre;
     * - horas guardadas que quedaron en el futuro (intersticial, aviso) se toman como ahora.
     */
    fun checkClock(
        lastSeenWall: Long,
        adFree: AdFreeTime,
        interstitials: InterstitialCaps,
        lastOffer: ClockReading,
        clock: ClockReading,
    ): ClockCheck {
        val rolledBack = lastSeenWall > 0L && clock.wall < lastSeenWall - CLOCK_ROLLBACK_TOLERANCE_MS
        return ClockCheck(
            lastSeenWall = if (rolledBack) clock.wall else maxOf(lastSeenWall, clock.wall),
            adFree = if (rolledBack) AdFreeTime() else adFree,
            interstitials = if (isInFuture(interstitials.lastShown, clock)) {
                interstitials.copy(lastShown = clock)
            } else interstitials,
            lastOffer = if (isInFuture(lastOffer, clock)) clock else lastOffer,
            rolledBack = rolledBack
        )
    }

    // ───────────── Tiempo sin anuncios ─────────────

    /**
     * Hasta cuándo no hay anuncios.
     * @param until hora de reloj del final (0 = no hay).
     * @param anchor lectura del reloj cuando se sumó tiempo por última vez.
     */
    data class AdFreeTime(val until: Long = 0L, val anchor: ClockReading = ClockReading()) {
        /** Lo que queda: con `elapsed` si es el mismo arranque, con el reloj si se reinició. */
        fun remaining(clock: ClockReading): Long {
            if (until <= 0L) return 0L
            val left = if (anchor.isSet && clock.sameBootAs(anchor)) {
                (until - anchor.wall) - (clock.elapsed - anchor.elapsed)
            } else {
                until - clock.wall
            }
            return left.coerceAtLeast(0L)
        }

        fun isActive(clock: ClockReading): Boolean = remaining(clock) > 0L

        /** adFreeUntil = max(ahora, adFreeUntil) + minutos, contado con lo que de verdad queda. */
        fun plusMinutes(minutes: Int, clock: ClockReading): AdFreeTime {
            val total = remaining(clock) + minutes * MINUTE_MS
            return AdFreeTime(until = clock.wall + total, anchor = clock)
        }
    }

    // ───────────── "Quitar anuncios": bloques de videos por día ─────────────

    /**
     * Bloques de Remote Config: [videosPerBlock] videos por bloque y lo que suma cada bloque
     * completo ([blockMinutes]). Por defecto 3 videos y 90, 150, 240, 360 y 600 minutos
     * (en total 1 h 30, 4 h, 8 h, 14 h y 24 h).
     */
    data class BlockConfig(val videosPerBlock: Int, val blockMinutes: List<Int>) {
        val blockCount: Int get() = blockMinutes.size

        /** Total acumulado al terminar cada bloque (para los pasos de la hoja). */
        val cumulativeMinutes: List<Int> get() = blockMinutes.runningReduce { acc, m -> acc + m }

        companion object {
            const val KEY_VIDEOS_PER_BLOCK = "rewarded_videos_per_block"
            const val KEY_BLOCK_MINUTES = "rewarded_block_minutes"
            const val DEFAULT_VIDEOS_PER_BLOCK = 3
            val DEFAULT_BLOCK_MINUTES = listOf(90, 150, 240, 360, 600)
            const val DEFAULT_BLOCK_MINUTES_JSON = "[90, 150, 240, 360, 600]"
            val DEFAULT = BlockConfig(DEFAULT_VIDEOS_PER_BLOCK, DEFAULT_BLOCK_MINUTES)

            private const val MAX_VIDEOS_PER_BLOCK = 10
            private const val MAX_BLOCKS = 10
            private const val MAX_BLOCK_MINUTES = 24 * 60

            /**
             * Valores de Remote Config. Si algo viene raro (vacío, negativo, cero, no es un
             * número o es demasiado grande), se usa el valor por defecto de esa parte.
             */
            fun parse(videosPerBlock: Long, blockMinutesJson: String): BlockConfig {
                val videos = videosPerBlock.takeIf { it in 1..MAX_VIDEOS_PER_BLOCK }?.toInt()
                    ?: DEFAULT_VIDEOS_PER_BLOCK
                return BlockConfig(videos, parseMinutes(blockMinutesJson) ?: DEFAULT_BLOCK_MINUTES)
            }

            /** Arreglo JSON de enteros positivos, sin org.json (se prueba sin Android). */
            private fun parseMinutes(json: String): List<Int>? {
                val text = json.trim()
                if (!text.startsWith("[") || !text.endsWith("]")) return null
                val body = text.substring(1, text.length - 1).trim()
                if (body.isEmpty()) return null
                val values = body.split(',').map { it.trim().toIntOrNull() ?: return null }
                if (values.size > MAX_BLOCKS) return null
                if (values.any { it <= 0 || it > MAX_BLOCK_MINUTES }) return null
                return values
            }
        }
    }

    /**
     * Avance de hoy.
     * @param day fecha del avance; a medianoche (fecha mayor) vuelve a empezar.
     * @param blocksDone bloques completos hoy.
     * @param videosInBlock videos vistos del bloque actual (no se pierden al salir).
     */
    data class RewardProgress(
        val day: String = "",
        val blocksDone: Int = 0,
        val videosInBlock: Int = 0,
    ) {
        /** Medianoche: empieza de cero. Si la fecha va hacia atrás, se queda como está. */
        fun forDay(today: String): RewardProgress =
            if (isNewDay(day, today)) RewardProgress(day = today) else this

        /** Por si Remote Config cambió a mitad del día (menos bloques o menos videos). */
        fun fitTo(config: BlockConfig): RewardProgress = copy(
            blocksDone = blocksDone.coerceIn(0, config.blockCount),
            videosInBlock = videosInBlock.coerceIn(0, config.videosPerBlock - 1)
        )

        fun isDayDone(config: BlockConfig): Boolean = fitTo(config).blocksDone >= config.blockCount

        /** Minutos que da el bloque actual (0 si ya terminó el día). */
        fun currentBlockMinutes(config: BlockConfig): Int =
            config.blockMinutes.getOrNull(fitTo(config).blocksDone) ?: 0

        /** Videos que faltan para terminar el bloque actual. */
        fun videosLeftInBlock(config: BlockConfig): Int =
            config.videosPerBlock - fitTo(config).videosInBlock
    }

    /**
     * Lo que pasó al terminar un video.
     * @param block bloque del video (1 = el primero); 0 si no contó.
     * @param video número del video dentro del bloque (1 = el primero); 0 si no contó.
     * @param blockCompleted era el último del bloque: se sumó su tiempo.
     */
    data class RewardResult(
        val progress: RewardProgress,
        val adFree: AdFreeTime,
        val block: Int,
        val video: Int,
        val blockCompleted: Boolean,
    ) {
        val counted: Boolean get() = video > 0
    }

    /**
     * Premio de un video terminado (onUserEarnedReward). Solo el último video de un bloque
     * suma tiempo: adFreeUntil = max(ahora, adFreeUntil) + minutos del bloque. Con el día
     * completo no cuenta nada más.
     */
    fun rewardVideo(
        progress: RewardProgress,
        adFree: AdFreeTime,
        config: BlockConfig,
        clock: ClockReading,
        today: String,
    ): RewardResult {
        val current = progress.forDay(today).fitTo(config)
        if (current.blocksDone >= config.blockCount) {
            return RewardResult(current, adFree, block = 0, video = 0, blockCompleted = false)
        }
        val block = current.blocksDone + 1
        val video = current.videosInBlock + 1
        return if (video >= config.videosPerBlock) {
            RewardResult(
                progress = current.copy(blocksDone = block, videosInBlock = 0),
                adFree = adFree.plusMinutes(config.blockMinutes[current.blocksDone], clock),
                block = block,
                video = video,
                blockCompleted = true
            )
        } else {
            RewardResult(current.copy(videosInBlock = video), adFree, block, video, blockCompleted = false)
        }
    }

    // ───────────── Avisos "¿Quitar anuncios?" ─────────────

    /** Al cerrar un intersticial, como máximo una vez cada 2 horas. */
    const val OFFER_AFTER_INTERSTITIAL_GAP_MS = 2 * HOUR_MS

    fun canOfferAfterInterstitial(lastOffer: ClockReading, clock: ClockReading): Boolean {
        val since = clock.msSince(lastOffer) ?: return true
        return since >= OFFER_AFTER_INTERSTITIAL_GAP_MS
    }

    /** Junto al banner, una vez al día. */
    fun canOfferNearBanner(bannerOfferDay: String, today: String): Boolean = isNewDay(bannerOfferDay, today)

    // ───────────── "Temas especiales": 2 videos por tema ─────────────

    const val THEME_VIDEOS_REQUIRED = 2

    // ───────────── Intersticial: límite global ─────────────

    const val INTERSTITIAL_MIN_GAP_MS = 3 * 60 * 1000L
    const val INTERSTITIAL_MAX_PER_DAY = 4

    /** Intersticiales mostrados: el último y cuántos lleva [day]. */
    data class InterstitialCaps(
        val day: String = "",
        val shownToday: Int = 0,
        val lastShown: ClockReading = ClockReading(),
    ) {
        fun countFor(today: String): Int = if (isNewDay(day, today)) 0 else shownToday

        /**
         * Máximo 1 cada 3 minutos (medidos con `elapsedRealtime` en el mismo arranque) y 4 por
         * día. Si la hora del último quedó en el futuro, se toma como ahora.
         */
        fun canShow(clock: ClockReading, today: String): Boolean {
            if (countFor(today) >= INTERSTITIAL_MAX_PER_DAY) return false
            val last = if (isInFuture(lastShown, clock)) clock else lastShown
            val since = clock.msSince(last) ?: return true
            return since >= INTERSTITIAL_MIN_GAP_MS
        }

        fun recordShown(clock: ClockReading, today: String): InterstitialCaps = InterstitialCaps(
            day = maxOf(day, today),
            shownToday = countFor(today) + 1,
            lastShown = clock
        )
    }

    /**
     * Nunca un intersticial en la primera sesión después de instalar. Quien ya tenía la app
     * instalada desde antes (más de un día) cuando llegó esta regla no cuenta como nuevo.
     */
    fun isFirstSession(sessionCount: Int, installedAt: Long, now: Long): Boolean =
        sessionCount <= 1 && now - installedAt < 24 * HOUR_MS
}
