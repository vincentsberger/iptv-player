package de.vincentsberger.iptvplayer.desktop.download

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.io.File
import java.io.IOException
import java.net.InetSocketAddress
import java.nio.file.Files
import java.util.concurrent.Executors
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse

/** Übertragung gegen einen echten HTTP-Server: Fortsetzen, Abbrüche, Fehlerseiten. */
class HttpTransferTest {

    private val film = ByteArray(300_000) { (it % 253).toByte() }
    private val dir: File = Files.createTempDirectory("transfer").toFile()
    private val part = File(dir, "film.part")
    private val ranges = mutableListOf<String?>()
    private var handler: (HttpExchange) -> Unit = ::serveWithRange
    private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
        executor = Executors.newCachedThreadPool { r -> Thread(r).apply { isDaemon = true } }
        createContext("/") { ex -> ranges += ex.requestHeaders.getFirst("Range"); runCatching { handler(ex) }; ex.close() }
        start()
    }
    private val url = "http://127.0.0.1:${server.address.port}/film.mkv"
    private val transfer = HttpTransfer(throttle = {})

    @AfterTest
    fun stop() { server.stop(0); dir.deleteRecursively() }

    private fun load(knownTotal: Long = 0, free: Long = Long.MAX_VALUE, onProgress: (Long, Long) -> Unit = { _, _ -> }) =
        runBlocking { transfer.load(url, PartFile(part, { free }, onProgress), knownTotal) }

    private fun serveWithRange(ex: HttpExchange) {
        val from = ex.requestHeaders.getFirst("Range")?.removePrefix("bytes=")?.removeSuffix("-")?.toInt() ?: 0
        if (from > 0) ex.responseHeaders.add("Content-Range", "bytes $from-${film.size - 1}/${film.size}")
        ex.sendResponseHeaders(if (from > 0) 206 else 200, (film.size - from).toLong())
        ex.responseBody.write(film, from, film.size - from)
    }

    @Test
    fun loadsTheWholeFileAndReportsProgress() {
        var last = 0L to 0L
        load { done, total -> last = done to total }
        assertContentEquals(film, part.readBytes())
        assertEquals(film.size.toLong() to film.size.toLong(), last)
        assertEquals(listOf<String?>(null), ranges)
    }

    @Test
    fun continuesWhereItStopped() {
        part.writeBytes(film.copyOf(100_000))
        load(knownTotal = film.size.toLong())
        assertEquals(listOf<String?>("bytes=100000-"), ranges)
        assertContentEquals(film, part.readBytes())
    }

    @Test
    fun startsOverWhenTheServerIgnoresRange() {
        part.writeBytes(ByteArray(100_000) { 1 })
        handler = { ex -> ex.sendResponseHeaders(200, film.size.toLong()); ex.responseBody.write(film) }
        load()
        assertContentEquals(film, part.readBytes())
    }

    /** Der Anbieter hat die Datei ausgetauscht: nie zwei verschiedene Hälften zusammenkleben. */
    @Test
    fun discardsAPartOfAnotherFile() {
        part.writeBytes(ByteArray(100_000) { 1 })
        assertFailsWith<IOException> { load(knownTotal = 999_999) }
        assertFalse(part.exists())
        load()
        assertContentEquals(film, part.readBytes())
    }

    @Test
    fun brokenConnectionKeepsThePart() {
        handler = { ex -> ex.sendResponseHeaders(200, film.size.toLong()); ex.responseBody.write(film, 0, 120_000); ex.responseBody.flush() }
        assertFailsWith<IOException> { load() }
        handler = ::serveWithRange
        load(knownTotal = film.size.toLong())
        assertContentEquals(film, part.readBytes())
    }

    @Test
    fun errorsThatRetryingCannotFix() {
        handler = { it.sendResponseHeaders(404, -1) }
        assertFailsWith<PermanentFailure> { load() }
        handler = { ex ->
            ex.responseHeaders.add("Content-Type", "text/html")
            ex.sendResponseHeaders(200, 4)
            ex.responseBody.write("nope".encodeToByteArray())
        }
        assertFailsWith<PermanentFailure> { load() }
        handler = ::serveWithRange
        assertFailsWith<PermanentFailure>("Platte voll") { load(free = 1_000) }
    }

    @Test
    fun cancellingClosesAStalledConnection() = runBlocking {
        handler = { ex ->
            ex.sendResponseHeaders(200, film.size.toLong())
            ex.responseBody.write(film, 0, 1_000)
            ex.responseBody.flush()
            Thread.sleep(20_000)
        }
        val job = launch { transfer.load(url, PartFile(part, { Long.MAX_VALUE }) { _, _ -> }, 0) }
        while (ranges.isEmpty()) delay(20)
        withTimeout(5_000) { job.cancelAndJoin() }
    }
}
