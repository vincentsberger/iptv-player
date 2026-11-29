package de.vincentsberger.iptvplayer.shared.data

/** Gemeinsamer User-Agent für alle Anfragen und Streams. */
const val USER_AGENT = "FreeIPTVPlayer/1.2"

/** Lädt eine Adresse als Text. */
expect suspend fun httpGetText(url: String): String

/** Lädt eine Adresse als Zeichenstrom (große JSON-Listen, ohne den ganzen Text im Speicher). */
expect suspend fun <T> httpReadChars(url: String, block: (CharReader) -> T): T

/** Lädt eine Adresse zeilenweise (für sehr große M3U-Listen). */
expect suspend fun <T> httpReadLines(url: String, block: (Sequence<String>) -> T): T

/** Antwort eines POST: Status und Text – Fehlerstatus werfen hier bewusst nicht (APIs melden Fehler im Body). */
data class HttpReply(val status: Int, val body: String)

/** Schickt [json] per POST (`application/json`). Nur Netzfehler und ungültige Adressen werfen [TvException]. */
expect suspend fun httpPostJson(url: String, json: String): HttpReply

/**
 * HTTP-Zugriff als austauschbare Abhängigkeit: In der App [PlatformHttp], in Tests eine Attrappe
 * mit festen Antworten – so laufen Tests ohne Netzwerk.
 */
interface HttpSource {
    suspend fun getText(url: String): String
    suspend fun <T> readLines(url: String, block: (Sequence<String>) -> T): T

    /** Antwort als Zeichenstrom (große JSON-Listen). Standard: über den ganzen Text – für Attrappen und iOS. */
    suspend fun <T> readChars(url: String, block: (CharReader) -> T): T = block(StringCharReader(getText(url)))

    /** JSON-POST (z. B. Kopplung mit dem IPTV Manager). Attrappen ohne POST brauchen das nicht zu kennen. */
    suspend fun postJson(url: String, json: String): HttpReply = throw UnsupportedOperationException("POST nicht unterstützt")
}

/** Echtes HTTP über die Plattform-Implementierung (OkHttp). */
object PlatformHttp : HttpSource {
    override suspend fun getText(url: String): String = httpGetText(url)
    override suspend fun <T> readLines(url: String, block: (Sequence<String>) -> T): T = httpReadLines(url, block)
    override suspend fun <T> readChars(url: String, block: (CharReader) -> T): T = httpReadChars(url, block)
    override suspend fun postJson(url: String, json: String): HttpReply = httpPostJson(url, json)
}

/** Aktuelle Zeit in Millisekunden. */
expect fun currentTimeMillis(): Long

/** [millis] als Ortszeit des Geräts im Format „yyyy-MM-dd HH:mm:ss“ (zum Vergleich mit EPG-Zeiten). */
expect fun localDateTime(millis: Long): String

/** Einfacher Schlüssel-Wert-Speicher, auf jeder Plattform anders umgesetzt. */
interface KeyValueStore {
    fun getString(key: String): String?
    fun putString(key: String, value: String?)
    fun clear()
}

/** Prozent-Kodierung für URL-Bestandteile (RFC 3986, UTF-8). */
fun urlEncode(s: String): String = buildString {
    for (b in s.encodeToByteArray()) {
        val c = b.toInt() and 0xFF
        val ch = c.toChar()
        if (ch in 'A'..'Z' || ch in 'a'..'z' || ch in '0'..'9' || ch == '-' || ch == '_' || ch == '.' || ch == '~') append(ch)
        else { append('%'); append("0123456789ABCDEF"[c shr 4]); append("0123456789ABCDEF"[c and 0xF]) }
    }
}

/** Host-Teil einer Adresse, z. B. für die Kontoanzeige. */
fun hostOf(url: String): String =
    url.substringAfter("://").substringBefore('/').substringBefore('?').substringBefore(':').ifBlank { url }

/** Protokolle, die an den Player gehen dürfen. Alles andere (file:, smb:, …) wird verworfen. */
private val streamSchemes = setOf("http", "https", "rtmp", "rtsp")

/** true, wenn [url] ein erlaubtes Stream-Protokoll hat (Schutz vor manipulierten Playlists). */
fun isAllowedStreamUrl(url: String): Boolean =
    url.substringBefore("://", "").lowercase() in streamSchemes

private fun Char.isAsciiAlnum() = this in 'a'..'z' || this in 'A'..'Z' || this in '0'..'9'

/** Nur ASCII-Buchstaben, Ziffern, `_` und `-` – für IDs, die in einen URL-Pfad eingesetzt werden. */
internal fun safePathSegment(s: String): String = s.filter { it.isAsciiAlnum() || it == '_' || it == '-' }

/** Dateiendung vom Server: nur 1–5 ASCII-Buchstaben/Ziffern, sonst [fallback]. */
internal fun safeExtension(s: String, fallback: String): String =
    s.takeIf { it.length in 1..5 && it.all { c -> c.isAsciiAlnum() } } ?: fallback

/** Hinweis für das Login-Formular, wenn Zugangsdaten unverschlüsselt (http://) übertragen würden. */
fun insecureServerHint(server: String): String? =
    if (server.trim().startsWith("http://", ignoreCase = true))
        "Mit http:// gehen Benutzername und Passwort unverschlüsselt durchs Netz. Nutze https://, wenn dein Anbieter es unterstützt."
    else null
