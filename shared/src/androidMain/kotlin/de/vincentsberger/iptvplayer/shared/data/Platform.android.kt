package de.vincentsberger.iptvplayer.shared.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

/** Gemeinsamer HTTP-Client (auch für den Player nutzbar). */
val httpClient: OkHttpClient = OkHttpClient.Builder()
    .connectTimeout(15, TimeUnit.SECONDS)
    .readTimeout(60, TimeUnit.SECONDS)
    .followRedirects(true)
    .followSslRedirects(true)
    .addInterceptor { chain -> chain.proceed(chain.request().newBuilder().header("User-Agent", USER_AGENT).build()) }
    .build()

actual suspend fun httpGetText(url: String): String = httpReadLines(url) { it.joinToString("\n") }

actual suspend fun <T> httpReadLines(url: String, block: (Sequence<String>) -> T): T =
    httpReadBody(url) { body -> body.charStream().buffered().use { block(it.lineSequence()) } }

actual suspend fun <T> httpReadChars(url: String, block: (CharReader) -> T): T =
    httpReadBody(url) { body -> body.charStream().use { r -> block(CharReader { buf -> r.read(buf) }) } }

/** GET mit einheitlicher Fehlerbehandlung; [block] liest den Body (zeilenweise oder als Zeichenstrom). */
private suspend fun <T> httpReadBody(url: String, block: (okhttp3.ResponseBody) -> T): T = coroutineScope {
    val request = try {
        Request.Builder().url(url).build()
    } catch (e: IllegalArgumentException) {
        throw TvException(HttpErrors.INVALID_ADDRESS) // nie die URL zeigen: sie enthält Benutzername und Passwort
    }
    val call = httpClient.newCall(request)
    // execute() blockiert einen Thread und hört nicht auf Abbruch – der Wächter bricht die Anfrage selbst ab, sobald der
    // Aufrufer abbricht (z. B. 10 s bei der Anmeldung), statt bis zu 60 s Lese-Wartezeit abzuwarten.
    val watcher = launch { try { awaitCancellation() } finally { call.cancel() } }
    try {
        withContext(Dispatchers.IO) {
            // Auch beim Lesen des Inhalts: Bricht der Wächter die Verbindung, wirft OkHttp eine IOException („Socket closed“).
            try {
                call.execute().use { r ->
                    if (!r.isSuccessful) throw TvException(HttpErrors.status(r.code))
                    val body = r.body ?: throw TvException(HttpErrors.EMPTY)
                    block(body)
                }
            } catch (e: java.io.IOException) {
                // Abgebrochen: Abbruch weitergeben, keine Fehlermeldung. Den Aufruf fragen, nicht isActive: Die Zeitgrenze läuft auf
                // einem eigenen Thread, der Wächter kann die Verbindung schließen, bevor der Abbruch diesen Teil erreicht.
                if (call.isCanceled()) throw CancellationException("Anfrage abgebrochen")
                throw TvException(HttpErrors.UNREACHABLE)
            }
        }
    } finally {
        watcher.cancel()
    }
}

actual suspend fun httpPostJson(url: String, json: String): HttpReply = withContext(Dispatchers.IO) {
    val request = try {
        Request.Builder().url(url).post(json.toRequestBody("application/json; charset=utf-8".toMediaType())).build()
    } catch (e: IllegalArgumentException) {
        throw TvException(HttpErrors.INVALID_ADDRESS)
    }
    // Auch das Lesen des Bodys kann abreißen – innerhalb des try, sonst stürzt die App statt einer Meldung ab.
    try {
        httpClient.newCall(request).execute().use { r -> HttpReply(r.code, r.body?.string().orEmpty()) }
    } catch (e: java.io.IOException) {
        throw TvException(HttpErrors.UNREACHABLE)
    }
}

actual fun currentTimeMillis(): Long = System.currentTimeMillis()

actual fun localDateTime(millis: Long): String =
    java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.ROOT).format(java.util.Date(millis))

/** Speicher auf Android: SharedPreferences (Klartext – die App nutzt [secure]). */
class AndroidKeyValueStore(context: android.content.Context) : KeyValueStore {
    private val prefs = context.getSharedPreferences("iptvplayer", android.content.Context.MODE_PRIVATE)
    override fun getString(key: String): String? = prefs.getString(key, null)
    override fun putString(key: String, value: String?) {
        prefs.edit().apply { if (value == null) remove(key) else putString(key, value) }.apply()
    }
    override fun clear() = prefs.edit().clear().apply()
    fun keys(): Set<String> = prefs.all.keys.toSet()

    companion object {
        /**
         * Speicher der App: ab Android 6 verschlüsselt ([AndroidKeystoreCipher]). Darunter (Fire OS 5) bleibt es beim
         * privaten App-Speicher ohne Backup – der Keystore dort verliert Schlüssel schon bei geänderter Bildschirmsperre.
         */
        fun secure(context: android.content.Context): KeyValueStore {
            val plain = AndroidKeyValueStore(context)
            val cipher = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) AndroidKeystoreCipher.create(context) else null
            if (cipher != null) return EncryptingKeyValueStore(plain, cipher, plain.keys())
            EncryptingKeyValueStore.dropUnreadable(plain, plain.keys())
            return plain
        }
    }
}

/**
 * Playlist-Zwischenspeicher auf Android: je Eintrag eine gzip-Datei im App-internen Speicher (`filesDir`, nicht
 * `cacheDir` – das System soll ihn nicht still leeren). Andere Apps können dort nicht lesen.
 */
class AndroidPlaylistCache(private val dir: java.io.File) : PlaylistCacheStore {

    override fun readText(key: String): String? = open(key) { it.readText() }

    override fun writeText(key: String, text: String) = write(key, keep = { true }) { it.write(text) }

    override fun <T> readLines(key: String, block: (Sequence<String>) -> T): T? = open(key) { it.useLines(block) }

    override fun writeLines(key: String, lines: Sequence<String>) = write(key, keep = { true }) { w -> lines.forEach { w.write(it); w.write("\n") } }

    override fun <T> teeLines(key: String, lines: Sequence<String>, parse: (Sequence<String>) -> T, keep: (T) -> Boolean): T {
        var result: Result<T>? = null
        var writeFailed = false
        // Speicherfehler (voll, gesperrt) dürfen das Parsen nicht abbrechen: dann einfach nicht speichern.
        fun safe(block: () -> Unit) { if (!writeFailed) try { block() } catch (e: java.io.IOException) { writeFailed = true } }
        runCatching {
            write(key, keep = { !writeFailed && result?.getOrNull()?.let(keep) == true }) { w ->
                result = runCatching { parse(lines.onEach { line -> safe { w.write(line); w.write("\n") } }) }
            }
        }
        return result?.getOrThrow() ?: parse(lines)
    }

    override fun <T> readChars(key: String, block: (CharReader) -> T): T? = open(key) { r -> block(CharReader { buf -> r.read(buf) }) }

    override fun <T> teeChars(key: String, reader: CharReader, parse: (CharReader) -> T, keep: (T) -> Boolean): T {
        var result: Result<T>? = null
        var writeFailed = false
        // Wie teeLines: Speicherfehler brechen das Lesen nie ab, dann wird nur nicht gespeichert.
        fun safe(block: () -> Unit) { if (!writeFailed) try { block() } catch (e: java.io.IOException) { writeFailed = true } }
        runCatching {
            write(key, keep = { !writeFailed && result?.getOrNull()?.let(keep) == true }) { w ->
                result = runCatching { parse(CharReader { buf -> reader.read(buf).also { n -> if (n > 0) safe { w.write(buf, 0, n) } } }) }
            }
        }
        return result?.getOrThrow() ?: parse(reader)
    }

    override fun clear() {
        dir.deleteRecursively()
    }

    /** Entpackt direkt in einen Reader – ohne Byte-Kopie der ganzen Datei (TV-Boxen haben wenig Speicher). */
    private fun <T> open(key: String, block: (java.io.BufferedReader) -> T): T? = try {
        val f = cacheFile(dir, key)
        if (!f.exists()) null else java.util.zip.GZIPInputStream(f.inputStream().buffered()).bufferedReader().use(block)
    } catch (e: Exception) {
        null // beschädigt oder abgeschnitten: neu laden
    }

    /** Schreibt in eine temporäre Datei und übernimmt sie nur, wenn [keep] danach zustimmt. */
    private fun write(key: String, keep: () -> Boolean, body: (java.io.Writer) -> Unit) {
        dir.mkdirs()
        val tmp = java.io.File(dir, "$key.gz.tmp")
        try {
            java.util.zip.GZIPOutputStream(tmp.outputStream().buffered()).bufferedWriter().use(body)
            if (keep()) {
                val target = cacheFile(dir, key)
                if (!tmp.renameTo(target)) { target.delete(); tmp.renameTo(target) }
            }
        } finally {
            tmp.delete()
        }
    }

    companion object {
        fun forAccount(context: android.content.Context, accountId: String): AndroidPlaylistCache =
            AndroidPlaylistCache(java.io.File(java.io.File(context.filesDir, "playlist-cache"), safePathSegment(accountId).ifEmpty { "_" }))
    }
}

private fun cacheFile(dir: java.io.File, key: String) = java.io.File(dir, "$key.gz")
