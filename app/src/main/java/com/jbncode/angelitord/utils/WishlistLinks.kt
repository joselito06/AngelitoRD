package com.jbncode.angelitord.utils

import android.net.Uri
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import org.json.JSONArray

/**
 * Enlaces en la lista de deseos [R-29]: solo de tiendas conocidas y abiertos con seguridad.
 *
 * La lista sigue siendo texto libre en wishlists.{uid}; las reglas no pueden revisar los
 * enlaces, así que la app los valida **dos veces**: al guardar (para dar el error) y al
 * dibujar la lista (por si alguien se saltó la app). Solo los válidos se pueden tocar.
 */
object WishlistLinks {
    /** Parámetro de Remote Config: arreglo JSON de dominios, para agregar tiendas sin publicar. */
    const val KEY_DOMAINS = "wishlist_allowed_domains"

    const val MAX_LINKS = 3
    const val MAX_URL_LENGTH = 300

    val DEFAULT_DOMAINS = listOf(
        "amazon.com", "amazon.es", "amzn.to", "a.co", "temu.com", "shein.com", "aliexpress.com",
        "walmart.com", "ebay.com", "target.com", "bestbuy.com", "etsy.com", "mercadolibre.com",
        "sephora.com", "nike.com", "adidas.com"
    )

    /** Valor por defecto del parámetro de Remote Config (el mismo JSON que se pone en la consola). */
    val DEFAULT_DOMAINS_JSON: String = JSONArray(DEFAULT_DOMAINS).toString()

    /** Nombre de la tienda para el chip ("Ver en Amazon"). Las que no están aquí usan su dominio. */
    private val STORE_NAMES = mapOf(
        "amazon.com" to "Amazon", "amazon.es" to "Amazon", "amzn.to" to "Amazon", "a.co" to "Amazon",
        "temu.com" to "Temu", "shein.com" to "Shein", "aliexpress.com" to "AliExpress",
        "walmart.com" to "Walmart", "ebay.com" to "eBay", "target.com" to "Target",
        "bestbuy.com" to "Best Buy", "etsy.com" to "Etsy", "mercadolibre.com" to "Mercado Libre",
        "sephora.com" to "Sephora", "nike.com" to "Nike", "adidas.com" to "adidas"
    )

    /** Un dominio de la lista: solo letras, números, guiones y puntos (nada de xn--). */
    private val DOMAIN_SHAPE = Regex("^[a-z0-9-]+(\\.[a-z0-9-]+)+$")

    /** Un host válido: lo mismo, en ASCII. Se aplica al host que da Uri, no al texto entero. */
    private val HOST_SHAPE = DOMAIN_SHAPE

    /** Lo que parece un enlace dentro del texto: se valida; si no pasa, queda como texto. */
    private val LINK_MARKERS = listOf("://", "www.", "javascript:", "data:", "intent:", "file:")

    /** Signos que suelen quedar pegados al final de un enlace en una frase. */
    private const val TRAILING_PUNCTUATION = ".,;:!?)]}\"'»”"

    /** Dominios permitidos: los de Remote Config o, si faltan o están mal, los de por defecto. */
    fun allowedDomains(): List<String> {
        val json = runCatching { FirebaseRemoteConfig.getInstance().getString(KEY_DOMAINS) }.getOrDefault("")
        return parseDomains(json)
    }

    fun parseDomains(json: String): List<String> {
        val parsed = runCatching {
            val array = JSONArray(json)
            (0 until array.length()).mapNotNull { array.optString(it, null) }
        }.getOrDefault(emptyList())
            .map { it.trim().lowercase() }
            .filter { DOMAIN_SHAPE.matches(it) && !it.split('.').any { label -> label.startsWith("xn--") } }
            .distinct()
        return parsed.ifEmpty { DEFAULT_DOMAINS }
    }

    /** Enlace válido, ya leído: [domain] es el dominio de la lista con el que coincide. */
    data class StoreLink(val url: String, val host: String, val domain: String) {
        val storeName: String get() = STORE_NAMES[domain] ?: domain.substringBefore('.').replaceFirstChar { it.uppercase() }

        /** Para el diálogo "Vas a abrir amazon.com fuera de la app". */
        val displayHost: String get() = host.removePrefix("www.")
    }

    /**
     * Valida un enlace. null si no cumple:
     * - empieza con https:// y mide hasta [MAX_URL_LENGTH];
     * - sin espacios, controles ni barras invertidas;
     * - sin usuario ni contraseña (nada de "@" en la autoridad) y sin puerto;
     * - el host (leído con [Uri]) es exactamente el dominio o termina en ".dominio";
     * - host en ASCII y sin punycode (xn--), para que no se haga pasar por otra tienda.
     */
    fun validate(raw: String, domains: List<String>): StoreLink? {
        if (raw.length > MAX_URL_LENGTH) return null
        if (!raw.startsWith("https://")) return null
        if (raw.any { it.isWhitespace() || it.isISOControl() || it == '\\' }) return null

        val uri = runCatching { Uri.parse(raw) }.getOrNull() ?: return null
        if (uri.scheme != "https") return null
        val authority = uri.encodedAuthority ?: return null
        if ('@' in authority || uri.userInfo != null) return null
        if (uri.port != -1) return null

        val host = uri.host ?: return null
        // El host debe estar escrito tal cual (en minúsculas no cambia nada raro)
        if (host != authority) return null
        val lowerHost = host.lowercase()
        if (!HOST_SHAPE.matches(lowerHost)) return null
        if (lowerHost.split('.').any { it.startsWith("xn--") }) return null

        val domain = domains.firstOrNull { lowerHost == it || lowerHost.endsWith(".$it") } ?: return null
        return StoreLink(url = raw, host = lowerHost, domain = domain)
    }

    /** Lo que parece un enlace dentro del texto, sin los signos pegados al final. */
    fun linkCandidates(text: String): List<String> =
        text.split(Regex("\\s+"))
            .map { it.trimEnd { c -> c in TRAILING_PUNCTUATION } }
            .filter { token -> token.isNotEmpty() && LINK_MARKERS.any { token.contains(it, ignoreCase = true) } }

    enum class SaveError { INVALID_LINK, TOO_MANY_LINKS }

    /** Revisión al guardar: null si se puede guardar. */
    fun checkForSave(text: String, domains: List<String>): SaveError? {
        val candidates = linkCandidates(text)
        if (candidates.any { validate(it, domains) == null }) return SaveError.INVALID_LINK
        if (candidates.size > MAX_LINKS) return SaveError.TOO_MANY_LINKS
        return null
    }

    /**
     * Para dibujar la lista: el texto sin los enlaces válidos (que van como chips, máximo
     * [MAX_LINKS]) y con los inválidos como texto normal, que no se puede tocar.
     */
    data class Display(val text: String, val links: List<StoreLink>)

    fun forDisplay(text: String, domains: List<String>): Display {
        val links = mutableListOf<StoreLink>()
        val lines = text.lines().mapNotNull { line ->
            var removedLink = false
            val kept = line.split(' ').filter { word ->
                val token = word.trimEnd { it in TRAILING_PUNCTUATION }
                val link = if (links.size < MAX_LINKS) validate(token, domains) else null
                if (link != null) {
                    removedLink = true
                    if (links.none { it.url == link.url }) links += link
                }
                link == null
            }
            val rebuilt = kept.joinToString(" ").trimEnd()
            // Una línea que solo tenía el enlace ("• https://…") desaparece
            val onlyBullet = rebuilt.isBlank() || rebuilt.trim() in setOf("•", "-")
            if (removedLink && onlyBullet) null else rebuilt
        }
        return Display(lines.joinToString("\n").trim(), links)
    }
}
