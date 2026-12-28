package de.vincentsberger.iptvplayer.desktop.download

import de.vincentsberger.iptvplayer.desktop.player.Bandwidth
import de.vincentsberger.iptvplayer.shared.data.httpClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

/** Weiterversuchen hilft nicht (Titel weg, Zugang abgelehnt, Platte voll). */
internal class PermanentFailure(message: String) : IOException(message)

/** Ziel einer Übertragung: der [file] auf der Platte, der freie Platz und wer den Stand erfährt (Bytes auf der Platte, Gesamtgröße; 0 = unbekannt). */
internal class PartFile(val file: File, val freeBytes: () -> Long, val onProgress: (Long, Long) -> Unit)

/** Lädt eine Datei und hängt dabei an einen vorhandenen Teil an. */
internal fun interface Transfer {
    /**
     * Lädt [url] nach [part], bis alles da ist; [knownTotal] = Gesamtgröße aus einem früheren Versuch (0 = unbekannt).
     * Verbindungsabbruch → [IOException], später erneut aufrufen.
     */
    suspend fun load(url: String, part: PartFile, knownTotal: Long)
}

/** Übertragung per HTTP mit Fortsetzen (`Range`), gedrosselt über [Bandwidth] (Vorrang hat die Wiedergabe). */
internal class HttpTransfer(private val client: OkHttpClient = httpClient, private val throttle: (Int) -> Unit = Bandwidth::awaitDownload) : Transfer {

    override suspend fun load(url: String, part: PartFile, knownTotal: Long) = coroutineScope {
        val have = part.file.length()
        if (knownTotal in 1..have) {
            if (have == knownTotal) return@coroutineScope
            part.file.delete() // länger als die Datei selbst: unbrauchbar
        }
        val offset = part.file.length()
        val request = try {
            Request.Builder().url(url).apply { if (offset > 0) header("Range", "bytes=$offset-") }.build()
        } catch (_: IllegalArgumentException) {
            throw PermanentFailure("Adresse ungültig") // ohne Adresse: sie enthält Zugangsdaten
        }
        val call = client.newCall(request)
        // Lesen blockiert und hört nicht auf Abbruch – der Wächter schließt die Verbindung (Pause, Löschen, Beenden).
        val watcher = launch { try { awaitCancellation() } finally { call.cancel() } }
        try {
            withContext(Dispatchers.IO) { call.execute().use { receive(it, part, offset, knownTotal) } }
        } catch (e: IOException) {
            // Hat der Wächter die Verbindung geschlossen, ist das ein Abbruch und kein Netzfehler.
            ensureActive()
            throw e
        } finally {
            watcher.cancel()
        }
    }

    /** Was die Antwort über die Datei sagt: Gesamtgröße, ob sie bei [offset] weitermacht und ob der Teil noch dazu passt. */
    private class Answer(r: Response, offset: Long, knownTotal: Long) {
        private val range = CONTENT_RANGE.find(r.header("Content-Range").orEmpty())?.groupValues?.drop(1)?.map(String::toLongOrNull)
        private val partial = r.code == HTTP_PARTIAL
        val resumed = partial && range?.first() == offset
        val total = (if (partial) range?.last() else r.body?.contentLength())?.coerceAtLeast(0) ?: 0L
        val stale = r.code == HTTP_RANGE_NOT_SATISFIABLE || (partial && (!resumed || (knownTotal > 0 && total != knownTotal)))
        val start = if (resumed) offset else 0L
    }

    private suspend fun receive(r: Response, part: PartFile, offset: Long, knownTotal: Long) {
        val answer = Answer(r, offset, knownTotal)
        // Der Teil passt nicht (mehr) zur Datei: verwerfen, der nächste Versuch beginnt von vorn.
        if (answer.stale) part.file.delete()
        problemOf(r, answer.stale, missing = answer.total - answer.start, part.freeBytes)?.let { throw it }
        part.onProgress(answer.start, answer.total)
        val end = FileOutputStream(part.file, answer.resumed).use { out ->
            r.body?.byteStream()?.use { input -> copy(input, out, answer.start) { part.onProgress(it, answer.total) } }
        }
        if (answer.total > 0 && end != answer.total) throw IOException("unvollständig")
    }

    /** Warum aus dieser Antwort kein Download wird; null = alles in Ordnung. */
    private fun problemOf(r: Response, stale: Boolean, missing: Long, freeBytes: () -> Long): IOException? = when {
        stale -> IOException("Teil passt nicht")
        r.code in PERMANENT -> PermanentFailure("HTTP ${r.code}")
        !r.isSuccessful -> IOException("HTTP ${r.code}")
        // Manche Anbieter antworten auf gesperrte Titel mit einer Hinweisseite statt eines Fehlers.
        r.body?.contentType()?.type == "text" -> PermanentFailure("kein Video")
        missing > freeBytes() -> PermanentFailure("Speicher voll")
        else -> null
    }

    /** Kopiert bis zum Ende und meldet den Stand ab [from]; Rückgabe = Bytes insgesamt. */
    private suspend fun copy(input: InputStream, out: OutputStream, from: Long, onProgress: (Long) -> Unit): Long {
        val buf = ByteArray(BUFFER)
        var done = from
        while (true) {
            currentCoroutineContext().ensureActive()
            val n = input.read(buf)
            if (n < 0) return done
            throttle(n)
            out.write(buf, 0, n)
            done += n
            onProgress(done)
        }
    }

    private companion object {
        const val BUFFER = 64 * 1024
        const val HTTP_PARTIAL = 206
        const val HTTP_RANGE_NOT_SATISFIABLE = 416
        val PERMANENT = setOf(401, 403, 404, 410)
        val CONTENT_RANGE = Regex("""bytes (\d+)-\d+/(\d+)""")
    }
}

/** Reißt die Verbindung ab, weiterladen; aufgeben erst, wenn mehrere Versuche hintereinander gar nichts brachten. false = aufgegeben. */
internal suspend fun Transfer.loadPersistently(url: String, part: PartFile, delaysMs: List<Long>, knownTotal: () -> Long): Boolean {
    var fruitless = 0
    while (fruitless <= delaysMs.size) {
        val before = part.file.length()
        try {
            load(url, part, knownTotal())
            return true
        } catch (_: PermanentFailure) {
            return false
        } catch (_: IOException) {
            fruitless = if (part.file.length() > before) 0 else fruitless + 1
            delay(delaysMs.getOrElse((fruitless - 1).coerceAtLeast(0)) { 0L })
        }
    }
    return false
}
