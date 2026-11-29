package de.vincentsberger.iptvplayer.shared.data

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse

class PlatformHttpTest {

    @Test
    fun invalidAddressErrorNeverShowsTheCredentials() = runTest {
        // Port > 65535: OkHttp lehnt die URL ab. Die Meldung landet auf dem Bildschirm – ohne Passwort.
        val e = assertFailsWith<TvException> {
            PlatformHttp.getText("http://1.0.2.2:80990/player_api.php?username=demo&password=geheim")
        }
        val msg = e.message.orEmpty()
        assertFalse("geheim" in msg, msg)
        assertFalse("username" in msg, msg)
    }

    @Test
    fun readCharsStreamsBody() = runTest {
        val body = "x".repeat(2_000_000)
        val server = com.sun.net.httpserver.HttpServer.create(java.net.InetSocketAddress("127.0.0.1", 0), 0).apply {
            createContext("/ok") { ex -> ex.sendResponseHeaders(200, 0); ex.responseBody.use { it.write(body.toByteArray()) } }
            createContext("/err") { ex -> ex.sendResponseHeaders(503, -1); ex.close() }
            start()
        }
        try {
            val base = "http://127.0.0.1:${server.address.port}"
            var count = 0L
            PlatformHttp.readChars("$base/ok") { r -> val b = CharArray(8192); while (true) { val n = r.read(b); if (n < 0) break; count += n } }
            assertEquals(2_000_000L, count)
            assertFailsWith<TvException> { PlatformHttp.readChars("$base/err") { } }
        } finally {
            server.stop(0)
        }
    }
}
