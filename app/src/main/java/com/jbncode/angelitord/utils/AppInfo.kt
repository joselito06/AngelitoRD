package com.jbncode.angelitord.utils

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/** Datos fijos de la app que se muestran en varias pantallas. */
object AppInfo {

    /** Único correo de soporte de toda la app (también en hosting/privacidad.html y terminos.html). */
    const val SUPPORT_EMAIL = "soporte.angelitord@gmail.com"

    /**
     * Fecha de la última versión de la Política de Privacidad y los Términos (AAAA-MM-DD).
     * Cambiarla al editarlos. Se muestra en el idioma de la app con [legalLastUpdated]. [R-30]
     */
    const val LEGAL_LAST_UPDATED = "2026-12-11"

    /** "11 de diciembre de 2026", "December 11, 2026"… */
    fun legalLastUpdated(locale: Locale = appLocale()): String =
        DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(locale)
            .format(LocalDate.parse(LEGAL_LAST_UPDATED))
}
