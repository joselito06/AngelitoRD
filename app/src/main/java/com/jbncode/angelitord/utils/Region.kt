package com.jbncode.angelitord.utils

import android.content.Context
import android.content.res.Resources
import android.telephony.TelephonyManager
import androidx.core.content.edit
import com.jbncode.angelitord.models.AngelitoGroup
import java.text.Collator
import java.text.Normalizer
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.TextStyle
import java.util.Currency
import java.util.Locale
import kotlin.math.abs
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * País actual para las pantallas [R-45]. Es *static* a propósito: cuando cambia, Compose vuelve a
 * dibujar todo lo que está debajo (sin perder el estado ni la navegación), así cada
 * formateador que llama a [appLocale] usa el país nuevo. Reemplaza al `recreate()` de antes,
 * que cerraba la app.
 */
val LocalCountry = staticCompositionLocalOf<String?> { null }

/**
 * País elegido en la bienvenida o en Configuración [R-32]. Se guarda solo en el teléfono
 * (cero lecturas y escrituras en Firestore). Sirve para:
 * - la moneda por defecto al crear un grupo ([defaultCurrencyFor]);
 * - el formato de fechas y números, junto con el idioma ([appLocale]).
 *
 * Va en SharedPreferences, como el idioma (LanguageManager): [appLocale] lo necesita al
 * instante y sin corrutinas en cualquier formateador, también en los Worker.
 */
object RegionManager {
    private const val PREFS = "app_region"
    private const val KEY_COUNTRY = "country"
    private const val KEY_WELCOME_SEEN = "welcome_seen"

    private val _countryFlow = MutableStateFlow<String?>(null)

    /**
     * El país en vivo [R-45]. MainActivity lo pone en [LocalCountry]: al cambiarlo, todas las
     * pantallas se vuelven a dibujar con el formato nuevo, sin recrear la Activity.
     */
    val countryFlow: StateFlow<String?> = _countryFlow.asStateFlow()

    /** País de [appLocale]; null = todavía no se cargó (vistas previas, pruebas). */
    @Volatile var country: String? = null
        private set(value) {
            field = value
            _countryFlow.value = value
        }

    /** Cargar el país al iniciar la app (JetPackApp): guardado o, si no hay, el del teléfono. */
    fun init(context: Context) {
        country = savedCountry(context) ?: detectCountry(context)
    }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun savedCountry(context: Context): String? =
        prefs(context).getString(KEY_COUNTRY, null)?.takeIf { isValidCountry(it) }

    /** El país elegido, o el que se detecta en el teléfono si todavía no eligió. */
    fun current(context: Context): String =
        country ?: (savedCountry(context) ?: detectCountry(context)).also { country = it }

    fun setCountry(context: Context, code: String) {
        if (!isValidCountry(code)) return
        prefs(context).edit { putString(KEY_COUNTRY, code) }
        country = code
    }

    /** La bienvenida (idioma y país) ya se vio. Sale una sola vez, antes de la Introducción. */
    fun welcomeSeen(context: Context): Boolean = prefs(context).getBoolean(KEY_WELCOME_SEEN, false)

    fun markWelcomeSeen(context: Context) = prefs(context).edit { putBoolean(KEY_WELCOME_SEEN, true) }

    /**
     * País del teléfono sin pedir permisos: la SIM, luego la red móvil y, si no hay (tablet
     * sin SIM, modo avión), el del idioma del sistema. República Dominicana si nada sirve.
     */
    fun detectCountry(context: Context): String {
        val telephony = context.getSystemService(TelephonyManager::class.java)
        val fromPhone = listOfNotNull(
            runCatching { telephony?.simCountryIso }.getOrNull(),
            runCatching { telephony?.networkCountryIso }.getOrNull(),
            Resources.getSystem().configuration.locales[0].country
        )
        return fromPhone.map { it.uppercase(Locale.ROOT) }.firstOrNull { isValidCountry(it) } ?: DEFAULT_COUNTRY
    }
}

const val DEFAULT_COUNTRY = "DO"

/** Moneda de los grupos viejos, que no tienen el campo `currency`. [R-32] */
const val DEFAULT_CURRENCY = "DOP"

private val isoCountries: Set<String> by lazy { Locale.getISOCountries().toSet() }

fun isValidCountry(code: String): Boolean = code.length == 2 && code in isoCountries

/** Código ISO 4217: 3 letras mayúsculas. Igual que isCurrencyOk en firestore.rules. [R-32] */
fun isValidCurrency(code: String?): Boolean = code != null && code.matches(Regex("[A-Z]{3}"))

/** La moneda del grupo; los grupos viejos sin el campo, en RD$. Todos los miembros ven esta. */
fun AngelitoGroup.currencyCode(): String = currency?.takeIf { isValidCurrency(it) } ?: DEFAULT_CURRENCY

/** Moneda por defecto al crear un grupo, según el país elegido. */
fun defaultCurrencyFor(country: String): String =
    runCatching { Currency.getInstance(regionLocale(country))?.currencyCode }.getOrNull()
        ?.takeIf { isValidCurrency(it) } ?: DEFAULT_CURRENCY

/** Símbolos que se distinguen entre sí ("$" solo sería ambiguo). El resto, el de Java. */
private val knownSymbols = mapOf(
    "DOP" to "RD$",
    "USD" to "US$",
    "EUR" to "€",
    "BRL" to "R$",
    "MXN" to "MX$"
)

/** "RD$", "US$", "€"… Si Java no tiene un símbolo, el código ("COP"). */
fun currencySymbol(code: String, locale: Locale = appLocale()): String =
    knownSymbols[code] ?: runCatching { Currency.getInstance(code).getSymbol(locale) }.getOrNull() ?: code

/** Nombre de la moneda en el idioma de la app ("peso dominicano", "euro"). */
fun currencyName(code: String, locale: Locale = appLocale()): String =
    runCatching { Currency.getInstance(code).getDisplayName(locale) }.getOrNull()
        ?.replaceFirstChar { it.titlecase(locale) } ?: code

/** Bandera con los dos indicadores regionales del código ("DO" → 🇩🇴). */
fun flagEmoji(country: String): String =
    country.uppercase(Locale.ROOT).map { Character.toChars(0x1F1E6 + (it - 'A')).concatToString() }.joinToString("")

/** Nombre del país en el idioma de la app ("República Dominicana", "Dominican Republic"). */
fun countryName(code: String, locale: Locale = appLocale()): String =
    regionLocale(code).getDisplayCountry(locale).ifBlank { code }

private fun regionLocale(country: String): Locale = Locale.Builder().setRegion(country).build()

/** Primero en las listas, en este orden; el resto, por orden alfabético. [R-32] */
private val firstCountries = listOf("DO", "US", "ES", "PR")
private val firstCurrencies = listOf("DOP", "USD", "EUR", "BRL", "MXN")

data class PickerOption(val code: String, val leading: String, val title: String, val subtitle: String? = null)

/** Países con bandera y nombre, RD primero, luego EE. UU., España y Puerto Rico. */
fun countryOptions(locale: Locale = appLocale()): List<PickerOption> {
    val collator = Collator.getInstance(locale)
    val all = isoCountries.map { PickerOption(it, flagEmoji(it), countryName(it, locale)) }
    val (first, rest) = all.partition { it.code in firstCountries }
    return first.sortedBy { firstCountries.indexOf(it.code) } + rest.sortedWith(compareBy(collator) { it.title })
}

/** Monedas con símbolo y nombre: RD$, US$, €, R$ y MX$ primero; el resto, por nombre. */
fun currencyOptions(locale: Locale = appLocale()): List<PickerOption> {
    val collator = Collator.getInstance(locale)
    val all = Currency.getAvailableCurrencies()
        .map { it.currencyCode }
        .filter { isValidCurrency(it) }
        .map { PickerOption(it, currencySymbol(it, locale), currencyName(it, locale), it) }
    val (first, rest) = all.partition { it.code in firstCurrencies }
    return first.sortedBy { firstCurrencies.indexOf(it.code) } + rest.sortedWith(compareBy(collator) { it.title })
}

/** Zonas de ciudades reales ("America/Santo_Domingo"), sin las técnicas ("Etc/GMT+4", "SystemV/…"). */
private val zoneRegions = setOf("Africa", "America", "Antarctica", "Asia", "Atlantic", "Australia", "Europe", "Indian", "Pacific")

/** "−4", "+1", "+5:30", "0": diferencia con UTC, corta para la columna de la izquierda. */
fun shortOffset(offset: ZoneOffset): String {
    val total = offset.totalSeconds / 60
    if (total == 0) return "0"
    val sign = if (total < 0) "−" else "+"
    val hours = abs(total) / 60
    val minutes = abs(total) % 60
    return if (minutes == 0) "$sign$hours" else "$sign$hours:%02d".format(Locale.ROOT, minutes)
}

/**
 * Zonas horarias para "Cambiar" en el formulario del grupo [R-33]: la del teléfono primero y
 * el resto de oeste a este (por diferencia con UTC hoy) y por ciudad. Todo sale del teléfono
 * (java.time): cero lecturas.
 */
fun timeZoneOptions(
    locale: Locale = appLocale(),
    phoneZone: String = ZoneId.systemDefault().id,
    now: Instant = Instant.now()
): List<PickerOption> {
    val collator = Collator.getInstance(locale)
    val all = ZoneId.getAvailableZoneIds()
        .filter { '/' in it && it.substringBefore('/') in zoneRegions }
        .map { id ->
            val zone = ZoneId.of(id)
            val offset = zone.rules.getOffset(now)
            Triple(id, offset, zone.getDisplayName(TextStyle.FULL, locale))
        }
    val sorted = all.sortedWith(
        compareBy<Triple<String, ZoneOffset, String>> { it.second.totalSeconds }
            .thenComparing({ zoneCity(it.first) }, collator)
    )
    val options = sorted.map { (id, offset, name) ->
        PickerOption(id, shortOffset(offset), zoneCity(id), "UTC${shortOffset(offset).takeIf { it != "0" }.orEmpty()} · $name")
    }
    val (first, rest) = options.partition { it.code == phoneZone }
    return first + rest
}

/** Buscar sin tildes ni mayúsculas ("republica" encuentra "República Dominicana"). */
fun PickerOption.matches(query: String): Boolean {
    val q = query.normalizedForSearch()
    if (q.isEmpty()) return true
    return title.normalizedForSearch().contains(q) || code.lowercase(Locale.ROOT).contains(q) ||
        subtitle?.normalizedForSearch()?.contains(q) == true
}

private fun String.normalizedForSearch(): String =
    Normalizer.normalize(trim(), Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").lowercase(Locale.ROOT)
