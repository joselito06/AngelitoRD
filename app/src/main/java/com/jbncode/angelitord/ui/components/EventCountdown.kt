package com.jbncode.angelitord.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.jbncode.angelitord.R
import com.jbncode.angelitord.utils.daysUntilEvent
import com.jbncode.angelitord.utils.formatEventDate

/**
 * "Faltan 12 días", "¡Es mañana!", "¡Es hoy!" o "Fue el 24/12/2027". [V-05]
 * Se calcula con la fecha del grupo que ya está en pantalla: 0 lecturas.
 */
@Composable
fun eventCountdownText(eventDate: Long): String {
    val days = daysUntilEvent(eventDate)
    return when {
        days > 1 -> pluralStringResource(R.plurals.countdown_days, days.toInt(), days.toInt())
        days == 1L -> stringResource(R.string.countdown_tomorrow)
        days == 0L -> stringResource(R.string.countdown_today)
        else -> stringResource(R.string.countdown_passed, formatEventDate(eventDate))
    }
}
