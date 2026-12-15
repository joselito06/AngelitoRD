package com.jbncode.angelitord.utils

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import java.time.ZoneId

/**
 * Reloj de los anuncios [R-46]: lo que mide [AdRules] sin que mover la hora del teléfono sirva
 * para ganar tiempo sin anuncios ni para saltarse los límites.
 *
 * - `elapsedRealtime` y el número de arranque (`Settings.Global.BOOT_COUNT`) en cada lectura.
 * - En Android 13+, la hora de la red (`SystemClock.currentNetworkTimeClock`) si está
 *   disponible. Se guarda como diferencia con `elapsedRealtime` y se pide otra vez cada 10 min,
 *   así no se pregunta al sistema en cada segundo de la cuenta regresiva.
 */
object AdClock {
    private const val NETWORK_REFRESH_MS = 10 * 60 * 1000L

    @Volatile private var bootCount: Int? = null
    @Volatile private var appContext: Context? = null

    /** Hora de la red menos elapsedRealtime (null = no disponible). */
    @Volatile private var networkOffset: Long? = null
    @Volatile private var networkCheckedAt = Long.MIN_VALUE

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    fun now(): AdRules.ClockReading {
        val elapsed = SystemClock.elapsedRealtime()
        return AdRules.ClockReading(wall = trustedWall(elapsed), elapsed = elapsed, boot = boot())
    }

    /** Fecha del teléfono (hora local) de esa lectura: cambia a medianoche. */
    fun today(clock: AdRules.ClockReading = now()): String = AdRules.dayOf(clock.wall, ZoneId.systemDefault())

    private fun boot(): Int {
        bootCount?.let { return it }
        val context = appContext ?: return -1
        // No cambia hasta que el teléfono se reinicia (y entonces el proceso ya es otro)
        val value = runCatching {
            Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1)
        }.getOrDefault(-1)
        bootCount = value
        return value
    }

    private fun trustedWall(elapsed: Long): Long {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (elapsed - networkCheckedAt >= NETWORK_REFRESH_MS || networkCheckedAt == Long.MIN_VALUE) {
                networkCheckedAt = elapsed
                // Lanza DateTimeException si todavía no sabe la hora de la red
                networkOffset = runCatching {
                    SystemClock.currentNetworkTimeClock().millis() - SystemClock.elapsedRealtime()
                }.getOrNull()
            }
            networkOffset?.let { return elapsed + it }
        }
        return System.currentTimeMillis()
    }
}
