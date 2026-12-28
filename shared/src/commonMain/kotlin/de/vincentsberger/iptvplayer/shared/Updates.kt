package de.vincentsberger.iptvplayer.shared

import de.vincentsberger.iptvplayer.shared.data.HttpSource
import de.vincentsberger.iptvplayer.shared.data.PlatformHttp
import de.vincentsberger.iptvplayer.shared.data.objects
import de.vincentsberger.iptvplayer.shared.data.parseJson
import de.vincentsberger.iptvplayer.shared.data.str
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonObject

/**
 * Neueste veröffentlichte Version (GitHub-Release) mit den Downloads je Plattform. [version] ist die Version der Datei
 * für die eigene Plattform – siehe [Updates.parse]. [notes]: was diese Version fürs eigene Gerät bringt (Vorschau im
 * Update-Hinweis), null bei alten Release-Texten ohne Geräteabschnitte oder wenn der Text nicht zu laden war.
 * [debSha256]: Prüfsumme des .deb laut GitHub (hexadezimal) – ohne sie installiert die PC-App nichts selbst.
 */
data class LatestRelease(
    val version: String, val pageUrl: String, val apkUrl: String?, val debUrl: String?, val notes: DeviceNotes? = null, val debSha256: String? = null,
)

/** Plattform mit Selbst-Update-Hinweis und ihrer Release-Datei. Das iPhone fehlt: dort wird per Sideloading aktualisiert. */
enum class UpdatePlatform(val suffix: String) {
    ANDROID(".apk"), LINUX(".deb"), WINDOWS(".msi");

    companion object {
        /** PC-App: Windows-Installer oder Linux-Paket – nach `System.getProperty("os.name")`. */
        fun desktop(osName: String): UpdatePlatform = if (osName.startsWith("Windows", ignoreCase = true)) WINDOWS else LINUX
    }
}

/**
 * Nach Updates suchen: fragt die öffentlichen GitHub-Releases ab (kein Konto, keine Daten außer der Anfrage selbst).
 * Die App vergleicht die Version und bietet das Update an; installieren muss man selbst bestätigen.
 */
object Updates {
    const val RELEASES_PAGE = "https://github.com/vincentsberger/iptv-player/releases"
    private const val LATEST_API = "https://api.github.com/repos/vincentsberger/iptv-player/releases/latest"
    private const val TAG_API = "https://api.github.com/repos/vincentsberger/iptv-player/releases/tags/v"

    /** Höchstens einmal am Tag von selbst nachsehen. */
    const val CHECK_INTERVAL_MS = 24 * 60 * 60_000L

    /**
     * Antwort der GitHub-API → Release; unbrauchbare Antworten → null.
     *
     * Releases bauen nur die Plattformen neu, die sich geändert haben – unveränderte Dateien werden aus dem vorigen
     * Release übernommen und behalten ihre Version im Namen (`VistoPlayer-2.7.0.apk` in Release 2.8.0). Mit [platform]
     * zählt deshalb die Version im Namen der eigenen Datei, nicht der Tag: Ein reines iPhone-Release meldet der TV-App
     * kein Update. Ohne eigene Datei (ältere Releases) gilt der Tag.
     */
    fun parse(json: String, platform: UpdatePlatform? = null): LatestRelease? {
        val o = parseJson(json) as? JsonObject ?: return null
        val tag = o.str("tag_name").removePrefix("v").ifBlank { return null }
        // Nur Dateien mit Version im Namen – „VistoPlayer.apk“/„IPTV-Player.apk“ (feste Namen für den Downloader) sind Kopien.
        // Der Name davor zählt nicht: So finden auch Versionen vor der Umbenennung die neuen „VistoPlayer-…“-Dateien.
        val assets = o["assets"].objects().filter { VERSION_IN_NAME.containsMatchIn(it.str("name")) }
        fun asset(suffix: String) = assets.firstOrNull { it.str("name").endsWith(suffix) }
        fun url(suffix: String) = asset(suffix)?.str("browser_download_url")?.ifBlank { null }
        val own = platform?.let { asset(it.suffix) }?.let { VERSION_IN_NAME.find(it.str("name"))?.value }
        val version = own ?: tag
        // Der Text beschreibt den Tag – nur passend, wenn die eigene Datei zu genau dieser Version gehört.
        val notes = platform?.takeIf { version == tag }?.let { notesOf(o, tag, it) }
        return LatestRelease(version, o.str("html_url").ifBlank { RELEASES_PAGE }, url(".apk"), url(".deb"), notes, asset(".deb")?.let { sha256Of(it) })
    }

    /** „sha256:…“ aus der GitHub-API → nur die Summe; andere Verfahren oder kaputte Angaben → null. */
    private fun sha256Of(asset: JsonObject): String? =
        asset.str("digest").takeIf { it.startsWith("sha256:") }?.removePrefix("sha256:")?.lowercase()?.takeIf { SHA256.matches(it) }

    private val SHA256 = Regex("[0-9a-f]{64}")

    /** Geräteabschnitt aus dem Release-Text; leer (alte Texte, „Keine Änderungen“) → null. */
    private fun notesOf(o: JsonObject, tag: String, platform: UpdatePlatform): DeviceNotes? =
        Changelog.parseRelease(o.str("body"), tag).forDevice(platform.device()).takeIf { !it.isEmpty }

    /** „2.7.0“ in „VistoPlayer-2.7.0.apk“, „vistoplayer_2.7.0-1_amd64.deb“, „VistoPlayer-2.7.0.msi“ (früher „IPTV-Player-…“, „IPTVPlayer-…“, „FreeIPTVPlayer-…“). */
    private val VERSION_IN_NAME = Regex("""\d+\.\d+\.\d+""")

    /** Ist [remote] neuer als [current]? Vergleicht Zahlenteile („1.10.0“ > „1.9.2“), Zusätze wie „-beta“ zählen nicht. */
    fun isNewer(remote: String, current: String): Boolean {
        fun parts(v: String) = v.removePrefix("v").split('.', '-').map { it.toIntOrNull() ?: 0 }
        val a = parts(remote); val b = parts(current)
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }; val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    /**
     * Neueste Version, wenn sie neuer ist als [current] – sonst null (auch bei Netzfehlern). Stammt die eigene Datei aus
     * einem früheren Release (übernommen, z. B. TV-APK 2.7.0 in Release 2.8.0), beschreibt der Text von „latest“ die falsche
     * Version: Dann holt ein zweiter Abruf den Text des passenden Release für die Vorschau. Scheitert er, bleibt das Update.
     */
    suspend fun newerThan(current: String, platform: UpdatePlatform? = null, http: HttpSource = PlatformHttp): LatestRelease? = try {
        val json = http.getText(LATEST_API)
        parse(json, platform)?.takeIf { isNewer(it.version, current) }?.let { found ->
            val kept = found.version != parse(json)?.version // eigene Datei aus einem früheren Release übernommen
            if (platform != null && found.notes == null && kept) found.copy(notes = notesOfTag(found.version, platform, http)) else found
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }

    private suspend fun notesOfTag(version: String, platform: UpdatePlatform, http: HttpSource): DeviceNotes? = try {
        (parseJson(http.getText(TAG_API + version)) as? JsonObject)?.let { notesOf(it, version, platform) }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }
}
