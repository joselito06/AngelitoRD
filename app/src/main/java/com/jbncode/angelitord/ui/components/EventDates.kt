package com.jbncode.angelitord.ui.components

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SelectableDates
import com.jbncode.angelitord.utils.hasEventPassed
import com.jbncode.angelitord.utils.utcOffsetMinutesOn
import com.jbncode.angelitord.utils.zoneOrDefault

/**
 * En el calendario solo se puede elegir de hoy en adelante, en la zona del evento [G-03, R-33]:
 * un día deja de poder elegirse cuando termina en esa zona.
 */
@OptIn(ExperimentalMaterial3Api::class)
class EventDates(private val timeZone: String?) : SelectableDates {
    override fun isSelectableDate(utcTimeMillis: Long): Boolean {
        val offset = utcOffsetMinutesOn(utcTimeMillis, zoneOrDefault(timeZone))
        return !hasEventPassed(utcTimeMillis, offsetMinutes = offset)
    }
}
