package com.jbncode.angelitord.ui.components

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SelectableDates
import com.jbncode.angelitord.utils.hasEventPassed

/** En el calendario solo se puede elegir de hoy en adelante. [G-03] */
@OptIn(ExperimentalMaterial3Api::class)
object EventDates : SelectableDates {
    override fun isSelectableDate(utcTimeMillis: Long): Boolean = !hasEventPassed(utcTimeMillis)
}
