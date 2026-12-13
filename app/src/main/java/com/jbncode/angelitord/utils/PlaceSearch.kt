package com.jbncode.angelitord.utils

import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.os.Build
import androidx.annotation.RequiresApi
import com.jbncode.angelitord.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlin.coroutines.resume

/** Un lugar encontrado: nombre corto, dirección completa y coordenadas. */
data class PlaceResult(
    val name: String,
    val address: String,
    val latitude: Double,
    val longitude: Double
)

/**
 * Buscar una dirección sin costo [R-25]:
 * 1. `android.location.Geocoder` del teléfono (sin clave, sin red propia).
 * 2. Si no encuentra nada, Nominatim (OpenStreetMap), solo cuando la persona toca Buscar
 *    (nunca al escribir), máximo 1 consulta por segundo y con User-Agent propio, como pide su
 *    política: https://operations.osmfoundation.org/policies/nominatim/
 * Los resultados se guardan en memoria para no repetir la misma búsqueda.
 * La dirección del punto elegido (búsqueda inversa) usa solo el Geocoder: Nominatim nunca se
 * llama al mover el mapa.
 */
object PlaceSearch {

    private const val NOMINATIM_URL = "https://nominatim.openstreetmap.org/search"
    private const val MIN_INTERVAL_MS = 1_000L
    private const val MAX_RESULTS = 5

    /** Preferir resultados de República Dominicana sin excluir el resto (viewbox sin bounded). */
    private const val DR_VIEWBOX = "-72.01,19.93,-68.32,17.47"

    private val USER_AGENT = "AngelitoKLK/${BuildConfig.VERSION_NAME} (Android; ${BuildConfig.APPLICATION_ID})"
    private val locale: Locale = Locale.Builder().setLanguage("es").setRegion("DO").build()

    private val cache = object : LinkedHashMap<String, List<PlaceResult>>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, List<PlaceResult>>?) = size > 40
    }
    private val onlineLock = Mutex()
    private var lastOnlineAt = 0L

    /**
     * Resultados de la búsqueda (vacío si no se encontró nada). Falla solo si el teléfono no
     * encontró nada y además no se pudo consultar Nominatim (sin conexión, etc.).
     */
    suspend fun search(context: Context, query: String): Result<List<PlaceResult>> = withContext(Dispatchers.IO) {
        val key = query.trim().lowercase(locale)
        if (key.length < 3) return@withContext Result.success(emptyList())
        synchronized(cache) { cache[key] }?.let { return@withContext Result.success(it) }

        val local = runCatching { geocoderSearch(context, query.trim()) }.getOrDefault(emptyList())
        val result = if (local.isNotEmpty()) Result.success(local) else runCatching { nominatimSearch(query.trim()) }
        result.onSuccess { found -> if (found.isNotEmpty()) synchronized(cache) { cache[key] = found } }
    }

    /** Dirección legible del punto elegido, solo con el Geocoder del teléfono. Null si no hay. */
    suspend fun addressAt(context: Context, latitude: Double, longitude: Double): String? = withContext(Dispatchers.IO) {
        if (!Geocoder.isPresent()) return@withContext null
        runCatching {
            val geocoder = Geocoder(context, locale)
            val list = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                suspendCancellableCoroutine { cont ->
                    geocoder.getFromLocation(latitude, longitude, 1, listener { cont.resume(it) })
                }
            } else {
                @Suppress("DEPRECATION")
                geocoder.getFromLocation(latitude, longitude, 1).orEmpty()
            }
            list.firstOrNull()?.getAddressLine(0)?.takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    private suspend fun geocoderSearch(context: Context, query: String): List<PlaceResult> {
        if (!Geocoder.isPresent()) return emptyList()
        val geocoder = Geocoder(context, locale)
        val list = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            suspendCancellableCoroutine { cont ->
                geocoder.getFromLocationName(query, MAX_RESULTS, listener { cont.resume(it) })
            }
        } else {
            @Suppress("DEPRECATION")
            geocoder.getFromLocationName(query, MAX_RESULTS).orEmpty()
        }
        return list.filter { it.hasLatitude() && it.hasLongitude() }.map { it.toPlace(query) }
    }

    /** El Geocoder de Android 13+ avisa por callback; un error cuenta como "sin resultados". */
    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun listener(onDone: (List<Address>) -> Unit) = object : Geocoder.GeocodeListener {
        override fun onGeocode(addresses: MutableList<Address>) = onDone(addresses)
        override fun onError(errorMessage: String?) = onDone(emptyList())
    }

    private fun Address.toPlace(query: String): PlaceResult {
        val line = getAddressLine(0).orEmpty()
        val name = featureName?.takeIf { it.isNotBlank() && it.any(Char::isLetter) }
            ?: thoroughfare ?: line.substringBefore(',').ifBlank { query }
        return PlaceResult(name = name, address = line.ifBlank { name }, latitude = latitude, longitude = longitude)
    }

    private suspend fun nominatimSearch(query: String): List<PlaceResult> = onlineLock.withLock {
        // Máximo 1 consulta por segundo desde este teléfono
        val wait = MIN_INTERVAL_MS - (System.currentTimeMillis() - lastOnlineAt)
        if (wait > 0) delay(wait)
        try {
            val url = URL(
                "$NOMINATIM_URL?format=jsonv2&limit=$MAX_RESULTS&accept-language=es" +
                    "&viewbox=$DR_VIEWBOX&q=" + URLEncoder.encode(query, "UTF-8")
            )
            val connection = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 10_000
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Accept", "application/json")
            }
            try {
                if (connection.responseCode !in 200..299) error("HTTP ${connection.responseCode}")
                val body = connection.inputStream.bufferedReader().use { it.readText() }
                parseNominatim(body)
            } finally {
                connection.disconnect()
            }
        } finally {
            lastOnlineAt = System.currentTimeMillis()
        }
    }

    private fun parseNominatim(body: String): List<PlaceResult> {
        val array = JSONArray(body)
        return (0 until array.length()).mapNotNull { i ->
            val item = array.optJSONObject(i) ?: return@mapNotNull null
            val lat = item.optString("lat").toDoubleOrNull() ?: return@mapNotNull null
            val lon = item.optString("lon").toDoubleOrNull() ?: return@mapNotNull null
            val address = item.optString("display_name")
            val name = item.optString("name").ifBlank { address.substringBefore(',') }
            PlaceResult(name = name, address = address.ifBlank { name }, latitude = lat, longitude = lon)
        }
    }
}
