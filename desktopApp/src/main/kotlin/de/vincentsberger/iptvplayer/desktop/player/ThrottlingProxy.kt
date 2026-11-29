package de.vincentsberger.iptvplayer.desktop.player

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import de.vincentsberger.iptvplayer.shared.data.Section
import java.io.IOException
import java.io.InputStream
import java.net.InetSocketAddress
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.util.concurrent.Executors

/**
 * Lokaler Zwischenserver für „Bandbreite begrenzen“ am PC (Spec `2026-11-29-bandwidth-design`): VLC kennt keine
 * Obergrenze, also liest es Filme und Serien bei aktiver Grenze über `127.0.0.1`. Der Server reicht GET samt `Range`
 * an den Anbieter weiter (Weiterleitungen folgt er), kopiert den Body in Stücken und ruft nach jedem Stück [await].
 * Schließt VLC die Verbindung (Spulen, Stopp), endet auch der Abruf beim Anbieter.
 */
class ThrottlingProxy(private val userAgent: String, private val await: (Int) -> Unit) {
    // HTTP/1.1: kein „Upgrade: h2c“-Angebot an den Anbieter – manche IPTV-Panels reagieren darauf schlecht.
    private val client = HttpClient.newBuilder().followRedirects(REDIRECTS).version(HttpClient.Version.HTTP_1_1)
        .connectTimeout(CONNECT_TIMEOUT).build()
    private var server: HttpServer? = null

    /** Startet auf einem freien Port und gibt ihn zurück. */
    fun start(): Int {
        val s = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        s.executor = Executors.newCachedThreadPool { r -> Thread(r, "throttling-proxy").apply { isDaemon = true } }
        s.createContext("/s") { ex -> ex.use(::handle) }
        s.start()
        server = s
        return s.address.port
    }

    fun urlFor(original: String): String {
        val port = checkNotNull(server) { "Zwischenserver nicht gestartet" }.address.port
        return "http://127.0.0.1:$port/s?u=${URLEncoder.encode(original, Charsets.UTF_8)}"
    }

    fun stop() {
        server?.stop(0)
        server = null
    }

    private fun handle(ex: HttpExchange) {
        val target = ex.requestURI.rawQuery?.removePrefix("u=")?.let { URLDecoder.decode(it, Charsets.UTF_8) }
        if (ex.requestMethod != "GET" || target == null) { ex.sendResponseHeaders(HTTP_BAD_REQUEST, -1); return }
        val request = HttpRequest.newBuilder(URI(target)).GET().header("User-Agent", userAgent)
            .apply { ex.requestHeaders.getFirst("Range")?.let { header("Range", it) } }.build()
        val response = try {
            client.send(request, HttpResponse.BodyHandlers.ofInputStream())
        } catch (_: IOException) {
            ex.sendResponseHeaders(HTTP_BAD_GATEWAY, -1); return
        }
        response.body().use { body ->
            for (name in PASSED_HEADERS) response.headers().firstValue(name).ifPresent { ex.responseHeaders.add(name, it) }
            val length = response.headers().firstValueAsLong("Content-Length").orElse(0L)
            ex.sendResponseHeaders(response.statusCode(), if (length > 0) length else 0L)
            copyThrottled(body, ex)
        }
    }

    private fun copyThrottled(body: InputStream, ex: HttpExchange) {
        val buf = ByteArray(CHUNK)
        try {
            while (true) {
                val n = body.read(buf)
                if (n < 0) break
                await(n)
                ex.responseBody.write(buf, 0, n)
            }
        } catch (_: IOException) {
            // VLC hat die Verbindung geschlossen (Spulen/Stopp) – body.close() beendet den Abruf beim Anbieter.
        }
    }

    internal companion object {
        /** Weiterleitungen immer folgen – auch HTTPS-Anbieter, die auf ein HTTP-CDN weiterleiten (VLC direkt täte das auch). */
        val REDIRECTS: HttpClient.Redirect = HttpClient.Redirect.ALWAYS
        val CONNECT_TIMEOUT: java.time.Duration = java.time.Duration.ofSeconds(10)
        const val CHUNK = 16 * 1024
        const val HTTP_BAD_REQUEST = 400
        const val HTTP_BAD_GATEWAY = 502
        val PASSED_HEADERS = listOf("Content-Type", "Content-Range", "Accept-Ranges")
    }
}

/**
 * Was VLC bekommt: URL (direkt oder über den Zwischenserver) und Medien-Optionen. Filme und Serien lesen mit kleinerem
 * Vorlesepuffer (4 MB statt 16 MB); bei aktiver Grenze laufen sie über [viaProxy]. Live bleibt immer direkt.
 */
private const val NETWORK_CACHING_MS = 1500
private const val VOD_PREFETCH_KIB = 4096
private const val MS_PER_S = 1000

/** Quelle für VLC: [url] (direkt oder über den Zwischenserver), Optionen und ob der Zwischenserver drosselt. */
internal data class VlcSource(val url: String, val options: List<String>, val viaProxy: Boolean)

internal fun vlcSource(url: String, section: Section, limitMbps: Int, startMs: Long, viaProxy: (String) -> String): VlcSource {
    val vod = section != Section.LIVE
    val options = buildList {
        add(":http-user-agent=${de.vincentsberger.iptvplayer.shared.data.USER_AGENT}")
        add(":network-caching=$NETWORK_CACHING_MS")
        // VLC selbst bei abgerissener HTTP-Verbindung neu verbinden lassen (häufig bei IPTV-Anbietern).
        add(":http-reconnect")
        if (vod) add(":prefetch-buffer-size=$VOD_PREFETCH_KIB")
        if (startMs > 0) add(":start-time=${startMs / MS_PER_S}")
    }
    val throttled = vod && limitMbps > 0
    return VlcSource(if (throttled) viaProxy(url) else url, options, throttled)
}
