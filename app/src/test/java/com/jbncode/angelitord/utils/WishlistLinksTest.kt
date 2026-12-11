package com.jbncode.angelitord.utils

import com.jbncode.angelitord.utils.WishlistLinks.SaveError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Enlaces de la lista de deseos [R-29]. Robolectric: android.net.Uri de verdad. */
@RunWith(RobolectricTestRunner::class)
class WishlistLinksTest {
    private val domains = WishlistLinks.DEFAULT_DOMAINS
    private fun ok(url: String) = assertNotNull(url, WishlistLinks.validate(url, domains))
    private fun no(url: String) = assertNull(url, WishlistLinks.validate(url, domains))

    // ---- Buenos ----

    @Test
    fun `enlaces de tiendas conocidas`() {
        ok("https://amazon.com/dp/B0ABC")
        ok("https://www.amazon.com/dp/B0ABC?th=1")
        ok("https://smile.amazon.es/algo")
        ok("https://amzn.to/3xYz")
        ok("https://a.co/d/abc")
        ok("https://www.temu.com/goods.html?id=1")
        ok("https://es.shein.com/p-123.html")
        ok("https://listado.mercadolibre.com/regalo#frag")
    }

    @Test
    fun `nombre de la tienda y host para el dialogo`() {
        val link = WishlistLinks.validate("https://www.amazon.com/dp/1", domains)!!
        assertEquals("Amazon", link.storeName)
        assertEquals("amazon.com", link.displayHost)
        assertEquals("Mercado Libre", WishlistLinks.validate("https://mercadolibre.com/x", domains)!!.storeName)
        // Una tienda nueva de Remote Config, sin nombre en el código
        assertEquals("Zara", WishlistLinks.validate("https://zara.com/x", listOf("zara.com"))!!.storeName)
    }

    @Test
    fun `mayusculas en el host se aceptan y se guardan en minusculas`() {
        val link = WishlistLinks.validate("https://WWW.AMAZON.COM/dp/1", domains)
        assertEquals("www.amazon.com", link!!.host)
    }

    // ---- Trampas ----

    @Test
    fun `solo https`() {
        no("http://amazon.com/dp/1")
        no("HTTPS://amazon.com/dp/1")
        no("ftp://amazon.com/x")
        no("javascript:alert(1)//amazon.com")
        no("data:text/html,amazon.com")
        no("amazon.com/dp/1")
        no("www.amazon.com/dp/1")
    }

    @Test
    fun `dominios falsos y subdominios enganosos`() {
        no("https://falso-amazon.com/dp/1")
        no("https://amazon.com.otro.com/dp/1")
        no("https://amazoncom.net/x")
        no("https://notamazon.com/x")
        no("https://amazon.co/x")
        no("https://evil.com/https://amazon.com")
        no("https://evil.com?u=amazon.com")
        no("https://evil.com#amazon.com")
    }

    @Test
    fun `usuario y contrasena antes del host`() {
        no("https://amazon.com@evil.com/x")
        no("https://user:pass@amazon.com/x")
        no("https://amazon.com:pass@evil.com")
        no("https://amazon.com%40evil.com/x")
        no("https://amazon.com\\@evil.com/x")
    }

    @Test
    fun `espacios, controles y puertos`() {
        no("https://amazon.com/dp 1")
        no(" https://amazon.com/dp/1")
        no("https://amazon.com/\tx")
        no("https://amazon.com:8080/x")
    }

    @Test
    fun `IDN y punycode`() {
        no("https://xn--amazon-9ta.com/x")
        no("https://www.xn--mazon-wqa.com/x")
        no("https://xn--80ak6aa92e.amazon.com/x") // subdominio punycode de una tienda real
        no("https://аmazon.com/x") // "а" cirílica
        no("https://amazón.com/x")
    }

    @Test
    fun `largo maximo de 300`() {
        val base = "https://amazon.com/"
        ok(base + "a".repeat(300 - base.length))
        no(base + "a".repeat(301 - base.length))
    }

    // ---- Al guardar ----

    @Test
    fun `guardar texto sin enlaces o con enlaces buenos`() {
        assertNull(WishlistLinks.checkForSave("• Perfume\nTalla de ropa: M", domains))
        assertNull(WishlistLinks.checkForSave("Este: https://amzn.to/abc.", domains))
    }

    @Test
    fun `guardar con un enlace que no cumple`() {
        assertEquals(SaveError.INVALID_LINK, WishlistLinks.checkForSave("Mira http://amazon.com/x", domains))
        assertEquals(SaveError.INVALID_LINK, WishlistLinks.checkForSave("www.evil.com", domains))
        assertEquals(SaveError.INVALID_LINK, WishlistLinks.checkForSave("javascript:alert(1)", domains))
        assertEquals(SaveError.INVALID_LINK, WishlistLinks.checkForSave("https://evil.com/x", domains))
    }

    @Test
    fun `maximo 3 enlaces`() {
        val three = "https://amzn.to/1 https://amzn.to/2\nhttps://temu.com/3"
        assertNull(WishlistLinks.checkForSave(three, domains))
        assertEquals(SaveError.TOO_MANY_LINKS, WishlistLinks.checkForSave("$three https://shein.com/4", domains))
    }

    // ---- Al mostrar ----

    @Test
    fun `al mostrar, los validos salen como chips y los invalidos como texto`() {
        val text = "• Perfume\n• https://www.amazon.com/dp/1\nAlgo así http://evil.com/x\nhttps://temu.com/a."
        val display = WishlistLinks.forDisplay(text, domains)
        assertEquals("• Perfume\nAlgo así http://evil.com/x", display.text)
        assertEquals(listOf("Amazon", "Temu"), display.links.map { it.storeName })
        assertEquals("https://temu.com/a", display.links[1].url)
    }

    @Test
    fun `al mostrar, mas de 3 (alguien se salto la app) solo 3 chips`() {
        val text = (1..5).joinToString(" ") { "https://amzn.to/$it" }
        val display = WishlistLinks.forDisplay(text, domains)
        assertEquals(3, display.links.size)
        assertEquals("https://amzn.to/4 https://amzn.to/5", display.text)
    }

    // ---- Remote Config ----

    @Test
    fun `dominios de Remote Config`() {
        assertEquals(listOf("zara.com", "amazon.com"), WishlistLinks.parseDomains("[\" Zara.com \", \"amazon.com\"]"))
        // Vacío, mal escrito o con dominios raros: los de por defecto
        assertEquals(domains, WishlistLinks.parseDomains(""))
        assertEquals(domains, WishlistLinks.parseDomains("no es json"))
        assertEquals(domains, WishlistLinks.parseDomains("[\"com\", \"xn--abc.com\", \"evil.com/x\"]"))
        assertEquals(domains, WishlistLinks.parseDomains(WishlistLinks.DEFAULT_DOMAINS_JSON))
    }
}
