package com.jbncode.angelitord.utils

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.edit
import androidx.core.os.LocaleListCompat
import java.util.Locale

/**
 * Idiomas de la app [R-30]. Español es el principal (values/). Deben coincidir con
 * res/xml/locales_config.xml y las carpetas values-xx.
 *
 * @param tag etiqueta BCP 47; "" = según el teléfono.
 * @param nativeName cómo se escribe en su propio idioma (no se traduce); null = SYSTEM.
 */
enum class AppLanguage(val tag: String, val nativeName: String?) {
    SYSTEM("", null),
    SPANISH("es", "Español"),
    ENGLISH("en", "English"),
    FRENCH("fr", "Français"),
    PORTUGUESE("pt-BR", "Português"),
    ITALIAN("it", "Italiano");

    companion object {
        /** El idioma de la lista que corresponde a una etiqueta ("en-US" -> ENGLISH). */
        fun fromTag(tag: String?): AppLanguage {
            if (tag.isNullOrBlank()) return SYSTEM
            val language = Locale.forLanguageTag(tag).language
            return entries.firstOrNull { it != SYSTEM && Locale.forLanguageTag(it.tag).language == language }
                ?: SYSTEM
        }
    }
}

/**
 * Cambiar y leer el idioma de la app, solo en el teléfono (sin Firestore). [R-30]
 *
 * - Android 13+: AppCompatDelegate.setApplicationLocales usa el idioma por app del sistema;
 *   se aplica a toda la app (también notificaciones y mensajes de los ViewModel) y las
 *   pantallas se vuelven a dibujar solas, sin reiniciar.
 * - Android 12 o menos: AppCompat lo aplica a MainActivity (AppCompatActivity) y lo guarda
 *   (autoStoreLocales). La copia en estas preferencias sirve para lo que no es una
 *   actividad: JetPackApp.getResources (ViewModels, Worker, notificaciones) y Locale.getDefault
 *   (fechas y números).
 */
object LanguageManager {
    private const val PREFS = "app_language"
    private const val KEY_TAG = "tag"

    @Volatile private var savedTagMemo: String? = null
    @Volatile private var cachedTag: String? = null
    @Volatile private var cachedResources: Resources? = null

    /** "" = según el teléfono. En memoria: getResources lo pide muchas veces. */
    fun savedTag(context: Context): String =
        savedTagMemo ?: context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_TAG, "").orEmpty()
            .also { savedTagMemo = it }

    /** El idioma elegido ahora (en Android 13+ también si se cambió desde los ajustes del sistema). */
    fun current(context: Context): AppLanguage {
        val fromAppCompat = AppCompatDelegate.getApplicationLocales().toLanguageTags()
        return AppLanguage.fromTag(fromAppCompat.ifBlank { savedTag(context) })
    }

    /**
     * Idioma de los correos de Firebase Authentication y de la página hosting/auth/action.html
     * (parámetro lang del enlace) [R-35]: el elegido en la app; con "Según el teléfono", el del
     * teléfono si es uno de los 5 y si no español.
     */
    fun emailLanguageTag(context: Context): String {
        val chosen = current(context)
        if (chosen != AppLanguage.SYSTEM) return chosen.tag
        val phone = AppLanguage.fromTag(Resources.getSystem().configuration.locales[0].toLanguageTag())
        return (if (phone == AppLanguage.SYSTEM) AppLanguage.SPANISH else phone).tag
    }

    /** Elegir idioma. Se aplica sin reiniciar la app. */
    fun set(context: Context, language: AppLanguage) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putString(KEY_TAG, language.tag) }
        savedTagMemo = language.tag
        cachedTag = null
        cachedResources = null
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) applyDefaultLocale(context)
        AppCompatDelegate.setApplicationLocales(
            if (language == AppLanguage.SYSTEM) LocaleListCompat.getEmptyLocaleList()
            else LocaleListCompat.forLanguageTags(language.tag)
        )
    }

    /** Android 12 o menos: fechas y números (Locale.getDefault) en el idioma elegido. */
    fun applyDefaultLocale(context: Context) {
        val tag = savedTag(context)
        val locale = if (tag.isBlank()) Resources.getSystem().configuration.locales[0] else Locale.forLanguageTag(tag)
        Locale.setDefault(locale)
    }

    /**
     * Android 12 o menos: recursos de la aplicación en el idioma elegido, para los textos que
     * no salen de una actividad. En Android 13+ el sistema ya lo hace: devuelve [base].
     */
    fun localizedResources(context: Context, base: Resources): Resources {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) return base
        val tag = savedTag(context)
        if (tag.isBlank()) return base
        if (tag == cachedTag) cachedResources?.let { return it }
        val config = Configuration(base.configuration).apply { setLocale(Locale.forLanguageTag(tag)) }
        return context.createConfigurationContext(config).resources.also {
            cachedTag = tag
            cachedResources = it
        }
    }
}

/**
 * Locale para fechas y números: el idioma de la app [R-30] con el país elegido [R-32]
 * ("es" + España = es-ES: 1.500 y 19:00; "es" + RD = es-DO: 1,500 y 7:00 p. m.). Sin país
 * cargado (vistas previas), el del idioma; español sin país, el de República Dominicana.
 */
fun appLocale(): Locale {
    val locale = Locale.getDefault()
    val country = RegionManager.country
        ?: locale.country.ifBlank { if (locale.language == "es") DEFAULT_COUNTRY else "" }
    if (country.isBlank() || country == locale.country) return locale
    return runCatching { Locale.Builder().setLanguage(locale.language).setRegion(country).build() }
        .getOrDefault(locale)
}
