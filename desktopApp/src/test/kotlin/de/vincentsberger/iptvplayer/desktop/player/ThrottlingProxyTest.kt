package de.vincentsberger.iptvplayer.desktop.player

import com.sun.net.httpserver.HttpServer
import de.vincentsberger.iptvplayer.shared.net.TokenBucket
import java.io.IOException
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.URI
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Lokaler Zwischenserver für „Bandbreite begrenzen“ am PC: drosselt, reicht Range weiter, folgt Weiterleitungen. */
class ThrottlingProxyTest {

    private val data = ByteArray(2_000_000) { (it % 251).toByte() }
    private val aborted = CountDownLatch(1)
    @Volatile private var upgradeHeader: String? = "nicht gesehen"
    private val origin = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
        // Endloser Strom: nur so merkt der Ursprung einen Abbruch (2 MB passten ganz in die Puffer der lokalen Verbindung).
        createContext("/endless") { ex ->
            ex.sendResponseHeaders(200, 0)
            try { while (true) ex.responseBody.write(data, 0, 16_384) } catch (_: IOException) { aborted.countDown() }
            ex.close()
        }
        createContext("/headers") { ex -> upgradeHeader = ex.requestHeaders.getFirst("Upgrade"); ex.sendResponseHeaders(204, -1); ex.close() }
        createContext("/redirect") { ex -> ex.responseHeaders.add("Location", "/file"); ex.sendResponseHeaders(302, -1); ex.close() }
        createContext("/file") { ex ->
            val range = ex.requestHeaders.getFirst("Range")?.let { Regex("bytes=(\\d+)-(\\d+)").find(it) }
            val (from, to) = range?.let { it.groupValues[1].toInt() to it.groupValues[2].toInt() } ?: (0 to data.size - 1)
            if (range != null) ex.responseHeaders.add("Content-Range", "bytes $from-$to/${data.size}")
            ex.responseHeaders.add("Accept-Ranges", "bytes")
            ex.sendResponseHeaders(if (range != null) 206 else 200, (to - from + 1).toLong())
            var i = from
            while (i <= to) { val n = minOf(16_384, to - i + 1); ex.responseBody.write(data, i, n); i += n }
            ex.close()
        }
        start()
    }
    private val base = "http://127.0.0.1:${origin.address.port}"
    private var proxy: ThrottlingProxy? = null

    @AfterTest fun stop() { proxy?.stop(); origin.stop(0) }

    private fun proxied(await: (Int) -> Unit = {}): ThrottlingProxy = ThrottlingProxy("test-agent", await).also { it.start(); proxy = it }

    private fun open(url: String, range: String? = null) =
        (URI(url).toURL().openConnection() as HttpURLConnection).apply { range?.let { setRequestProperty("Range", it) } }

    @Test fun passesBytesUnchanged() {
        val p = proxied()
        assertContentEquals(data, open(p.urlFor("$base/file")).inputStream.readBytes())
    }

    @Test fun forwardsRange() {
        val p = proxied()
        val c = open(p.urlFor("$base/file"), "bytes=100-199")
        assertEquals(206, c.responseCode)
        assertEquals("bytes 100-199/${data.size}", c.getHeaderField("Content-Range"))
        assertContentEquals(data.copyOfRange(100, 200), c.inputStream.readBytes())
    }

    @Test fun followsRedirects() {
        val p = proxied()
        assertEquals(data.size, open(p.urlFor("$base/redirect")).inputStream.readBytes().size)
    }

    /** Kein HTTP/2-Upgrade-Angebot an den Anbieter – manche Panels reagieren darauf schlecht. */
    @Test fun sendsPlainHttp11() {
        val p = proxied()
        open(p.urlFor("$base/headers")).responseCode
        assertEquals(null, upgradeHeader)
    }

    /** HTTPS-Anbieter, die auf ein HTTP-CDN weiterleiten, müssen auch über den Zwischenserver laufen. */
    @Test fun followsRedirectsAcrossSchemes() = assertEquals(java.net.http.HttpClient.Redirect.ALWAYS, ThrottlingProxy.REDIRECTS)

    @Test fun throttles() {
        val bucket = TokenBucket().apply { limitBps = 8_000_000 }
        val p = proxied { n ->
            val w = synchronized(bucket) { bucket.reserve(n, TokenBucket.Priority.PLAYBACK, System.nanoTime() / 1_000_000) }.waitMs
            if (w > 0) Thread.sleep(w)
        }
        val start = System.nanoTime()
        open(p.urlFor("$base/file")).inputStream.readBytes()
        val ms = (System.nanoTime() - start) / 1_000_000
        assertTrue(ms >= 1_500, "$ms ms")
    }

    @Test fun clientAbortClosesUpstream() {
        val p = proxied { Thread.sleep(5) }
        val input = open(p.urlFor("$base/endless")).inputStream
        input.readNBytes(65_536)
        input.close()
        assertTrue(aborted.await(5, TimeUnit.SECONDS), "Ursprung hat den Abbruch nicht bemerkt")
    }
}
