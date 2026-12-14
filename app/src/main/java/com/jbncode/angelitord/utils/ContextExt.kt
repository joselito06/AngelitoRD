package com.jbncode.angelitord.utils

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper

/** La actividad detrás del contexto de Compose (puede venir envuelto). */
fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}
