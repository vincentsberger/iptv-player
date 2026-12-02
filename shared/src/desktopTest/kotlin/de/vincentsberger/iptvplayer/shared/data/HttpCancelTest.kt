package de.vincentsberger.iptvplayer.shared.data

import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import java.net.ServerSocket
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Ein Abbruch (z. B. die 10 s der Anmeldung) muss die laufende Anfrage beenden – nicht erst nach 60 s Lese-Wartezeit. */
class HttpCancelTest {

    @Test
    fun cancelledRequestStopsWaitingForSilentServer() {
        ServerSocket(0).use { server ->
            // Nimmt die Verbindung an und schweigt – wie ein überlasteter Anbieter.
            val accepted = mutableListOf<java.net.Socket>()
            thread(isDaemon = true) { runCatching { while (true) accepted += server.accept() } }
            val started = System.nanoTime()
            val result = runBlocking { withTimeoutOrNull(500) { httpGetText("http://127.0.0.1:${server.localPort}/player_api.php") } }
            val seconds = (System.nanoTime() - started) / 1e9
            assertNull(result)
            assertTrue(seconds < 5, "Abbruch dauerte $seconds s")
            accepted.forEach { it.close() }
        }
    }

    @Test
    fun cancelledRequestStopsWhileReadingBody() {
        // Kopf kommt, dann stockt der Inhalt: Abbruch muss als Abbruch enden (null), nicht als rohe IOException („Socket closed“).
        ServerSocket(0).use { server ->
            val accepted = mutableListOf<java.net.Socket>()
            thread(isDaemon = true) {
                runCatching {
                    while (true) {
                        val s = server.accept().also { accepted += it }
                        s.getOutputStream().apply { write("HTTP/1.1 200 OK\r\nContent-Length: 100000\r\n\r\n[{\"a\":1},".toByteArray()); flush() }
                    }
                }
            }
            // Wettlauf zwischen Abbruch und abreißendem Lesen – mehrfach, sonst fällt der Fehler nur gelegentlich auf.
            repeat(10) {
                val result = runBlocking { withTimeoutOrNull(200) { httpGetText("http://127.0.0.1:${server.localPort}/player_api.php") } }
                assertNull(result)
            }
            accepted.forEach { it.close() }
        }
    }
}
