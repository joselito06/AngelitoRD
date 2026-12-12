package com.jbncode.angelitord.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.jbncode.angelitord.R
import com.jbncode.angelitord.models.AngelitoGroup
import com.jbncode.angelitord.utils.DEFAULT_TIME_ZONE
import com.jbncode.angelitord.utils.daysUntilEvent
import com.jbncode.angelitord.utils.formatEventDate
import com.jbncode.angelitord.utils.zone
import java.time.LocalDate
import java.time.ZoneId

/**
 * "Faltan 12 días", "¡Es mañana!", "¡Es hoy!" o "Fue el 24/12/2027". [V-05]
 * Se calcula con la fecha del grupo que ya está en pantalla: 0 lecturas. "Hoy" es la fecha
 * de hoy en la zona del evento, igual para todos los miembros [R-33].
 */
@Composable
fun eventCountdownText(eventDate: Long, zone: ZoneId = ZoneId.of(DEFAULT_TIME_ZONE)): String {
    val days = daysUntilEvent(eventDate, LocalDate.now(zone))
    return when {
        days > 1 -> pluralStringResource(R.plurals.countdown_days, days.toInt(), days.toInt())
        days == 1L -> stringResource(R.string.countdown_tomorrow)
        days == 0L -> stringResource(R.string.countdown_today)
        else -> stringResource(R.string.countdown_passed, formatEventDate(eventDate))
    }
}

/** La cuenta regresiva del grupo, en su zona; null si no tiene fecha. */
@Composable
fun AngelitoGroup.countdownText(): String? = eventDate?.let { eventCountdownText(it, zone()) }
