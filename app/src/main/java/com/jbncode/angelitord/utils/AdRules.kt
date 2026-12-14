package com.jbncode.angelitord.utils

/**
 * Reglas de los anuncios sin Android ni DataStore, para poder probarlas. [R-41]
 * Las horas son de reloj (System.currentTimeMillis) porque se guardan entre sesiones;
 * el "día" es la fecha del teléfono (yyyy-MM-dd) y cambia a medianoche.
 */
object AdRules {

    private const val HOUR_MS = 60 * 60 * 1000L

    // ───────────── "Quitar anuncios": escalera de videos por día ─────────────

    /** Horas sin anuncios en total después del video 1, 2 y 3 del día. */
    val NO_ADS_TOTAL_HOURS = listOf(3, 8, 24)
    val MAX_NO_ADS_VIDEOS_PER_DAY = NO_ADS_TOTAL_HOURS.size

    /**
     * @param day día de [videosToday] y [ladderStart].
     * @param ladderStart cuándo terminó el primer video de ese día (las horas cuentan desde ahí).
     * @param adFreeUntil hasta cuándo no hay anuncios (0 = nunca).
     */
    data class NoAdsLadder(
        val day: String = "",
        val videosToday: Int = 0,
        val ladderStart: Long = 0L,
        val adFreeUntil: Long = 0L,
    ) {
        /** La escalera vuelve a empezar a medianoche; lo ganado ([adFreeUntil]) se conserva. */
        fun forDay(today: String): NoAdsLadder =
            if (day == today) this else copy(day = today, videosToday = 0, ladderStart = 0L)

        fun canWatchMore(today: String): Boolean = forDay(today).videosToday < MAX_NO_ADS_VIDEOS_PER_DAY

        /**
         * Premio de un video terminado. Video 1 = 3 h, video 2 = 8 h en total, video 3 = 24 h en
         * total, contadas desde el primer video del día. Nunca acorta lo que ya tenía.
         */
        fun reward(now: Long, today: String): NoAdsLadder {
            val current = forDay(today)
            if (current.videosToday >= MAX_NO_ADS_VIDEOS_PER_DAY) return current
            val start = if (current.videosToday == 0) now else current.ladderStart
            val until = start + NO_ADS_TOTAL_HOURS[current.videosToday] * HOUR_MS
            return current.copy(
                videosToday = current.videosToday + 1,
                ladderStart = start,
                adFreeUntil = maxOf(current.adFreeUntil, until)
            )
        }
    }

    // ───────────── "Temas especiales": 2 videos por tema ─────────────

    const val THEME_VIDEOS_REQUIRED = 2

    // ───────────── Intersticial: límite global ─────────────

    const val INTERSTITIAL_MIN_GAP_MS = 3 * 60 * 1000L
    const val INTERSTITIAL_MAX_PER_DAY = 4

    /** Intersticiales mostrados: el último y cuántos lleva [day]. */
    data class InterstitialCaps(
        val day: String = "",
        val shownToday: Int = 0,
        val lastShownAt: Long = 0L,
    ) {
        /** Máximo 1 cada 3 minutos y 4 por día. */
        fun canShow(now: Long, today: String): Boolean {
            val count = if (day == today) shownToday else 0
            return count < INTERSTITIAL_MAX_PER_DAY && now - lastShownAt >= INTERSTITIAL_MIN_GAP_MS
        }

        fun recordShown(now: Long, today: String): InterstitialCaps = InterstitialCaps(
            day = today,
            shownToday = (if (day == today) shownToday else 0) + 1,
            lastShownAt = now
        )
    }

    /**
     * Nunca un intersticial en la primera sesión después de instalar. Quien ya tenía la app
     * instalada desde antes (más de un día) cuando llegó esta regla no cuenta como nuevo.
     */
    fun isFirstSession(sessionCount: Int, installedAt: Long, now: Long): Boolean =
        sessionCount <= 1 && now - installedAt < 24 * HOUR_MS
}
