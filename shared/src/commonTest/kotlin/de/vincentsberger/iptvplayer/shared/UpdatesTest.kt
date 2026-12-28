package de.vincentsberger.iptvplayer.shared

import de.vincentsberger.iptvplayer.shared.testing.FakeHttp
import de.vincentsberger.iptvplayer.shared.testing.InMemoryKeyValueStore
import de.vincentsberger.iptvplayer.shared.testing.testAppState
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class UpdatesTest {

    private val release = """{"tag_name":"v1.4.0","html_url":"https://example.org/releases/tag/v1.4.0","assets":[
        {"name":"freeiptvplayer_1.4.0-1_amd64.deb","browser_download_url":"https://example.org/a.deb"},
        {"name":"IPTV-Player-1.4.0.apk","browser_download_url":"https://example.org/a.apk"}]}"""

    @Test
    fun releaseIsParsedWithDownloadsPerPlatform() {
        assertEquals(
            LatestRelease("1.4.0", "https://example.org/releases/tag/v1.4.0", "https://example.org/a.apk", "https://example.org/a.deb"),
            Updates.parse(release),
        )
        assertNull(Updates.parse("""{"message":"Not Found"}"""))
        assertNull(Updates.parse("kein json"))
    }

    /** Die PC-App installiert nur mit Prüfsumme selbst – unbrauchbare Angaben zählen als „keine“. */
    @Test
    fun debChecksumComesFromTheAsset() {
        fun sha(digest: String) = Updates.parse("""{"tag_name":"v1.4.0","assets":[
            {"name":"vistoplayer_1.4.0-1_amd64.deb","browser_download_url":"https://example.org/a.deb","digest":"$digest"}]}""")?.debSha256
        assertEquals("ab".repeat(32), sha("sha256:" + "AB".repeat(32)))
        assertNull(sha("sha256:kurz"))
        assertNull(sha("md5:" + "ab".repeat(32)))
        assertNull(Updates.parse(release)?.debSha256)
    }

    /** Release 1.8.0 hat nur das iPhone neu gebaut – APK, .deb und .msi stammen unverändert aus 1.7.0. */
    private val iosOnlyRelease = """{"tag_name":"v1.8.0","html_url":"https://example.org/v1.8.0","assets":[
        {"name":"IPTV-Player.apk","browser_download_url":"https://example.org/fixed.apk"},
        {"name":"IPTV-Player-1.7.0.apk","browser_download_url":"https://example.org/1.7.0.apk"},
        {"name":"freeiptvplayer_1.7.0-1_amd64.deb","browser_download_url":"https://example.org/1.7.0.deb"},
        {"name":"FreeIPTVPlayer-1.7.1.msi","browser_download_url":"https://example.org/1.7.1.msi"},
        {"name":"IPTV-Player-1.8.0.ipa","browser_download_url":"https://example.org/1.8.0.ipa"}]}"""

    @Test
    fun ownPlatformFileDecidesTheVersion() {
        val android = Updates.parse(iosOnlyRelease, UpdatePlatform.ANDROID)
        assertEquals("1.7.0", android?.version)
        assertEquals("https://example.org/1.7.0.apk", android?.apkUrl, "versionierte Datei statt der Kopie mit festem Namen")
        assertEquals("1.7.0", Updates.parse(iosOnlyRelease, UpdatePlatform.LINUX)?.version)
        assertEquals("1.7.1", Updates.parse(iosOnlyRelease, UpdatePlatform.WINDOWS)?.version)
        assertEquals("1.8.0", Updates.parse(iosOnlyRelease)?.version, "ohne Plattform zählt der Tag")
        assertEquals("1.4.0", Updates.parse("""{"tag_name":"v1.4.0","assets":[]}""", UpdatePlatform.ANDROID)?.version, "ohne eigene Datei: Tag")
    }

    /** Seit der Umbenennung heißt der Installer „IPTVPlayer-…msi“; daneben liegt die portable Version als .zip. */
    @Test
    fun renamedWindowsInstallerIsFoundNextToPortableZip() {
        val release = """{"tag_name":"v2.2.0","assets":[
            {"name":"IPTVPlayer-2.2.0-windows-portable.zip","browser_download_url":"https://example.org/2.2.0.zip"},
            {"name":"IPTVPlayer-2.2.0.msi","browser_download_url":"https://example.org/2.2.0.msi"},
            {"name":"freeiptvplayer_2.2.0-1_amd64.deb","browser_download_url":"https://example.org/2.2.0.deb"}]}"""
        assertEquals("2.2.0", Updates.parse(release, UpdatePlatform.WINDOWS)?.version)
        assertEquals("https://example.org/2.2.0.deb", Updates.parse(release, UpdatePlatform.LINUX)?.debUrl)
    }

    /**
     * Erstes Release nach der Umbenennung in VistoPlayer: neue APK, zwei Kopien unter festem Namen (neu und alt), der
     * Windows-Installer unverändert mit altem Namen aus 2.6.0. Installierte Versionen (noch „IPTV Player“) finden das Update.
     */
    @Test
    fun releaseAfterRebrandIsFoundByOldVersions() = runTest {
        val release = """{"tag_name":"v2.7.0","assets":[
            {"name":"VistoPlayer.apk","browser_download_url":"https://example.org/fixed-new.apk"},
            {"name":"IPTV-Player.apk","browser_download_url":"https://example.org/fixed-old.apk"},
            {"name":"VistoPlayer-2.7.0.apk","browser_download_url":"https://example.org/2.7.0.apk"},
            {"name":"vistoplayer_2.7.0-1_amd64.deb","browser_download_url":"https://example.org/2.7.0.deb"},
            {"name":"IPTVPlayer-2.6.0.msi","browser_download_url":"https://example.org/2.6.0.msi"}]}"""
        val android = Updates.newerThan("2.6.0", UpdatePlatform.ANDROID, FakeHttp { release })
        assertEquals("2.7.0", android?.version)
        assertEquals("https://example.org/2.7.0.apk", android?.apkUrl, "versionierte Datei statt einer Kopie mit festem Namen")
        assertEquals("2.7.0", Updates.newerThan("2.6.0", UpdatePlatform.LINUX, FakeHttp { release })?.version)
        assertNull(Updates.newerThan("2.6.0", UpdatePlatform.WINDOWS, FakeHttp { release }), "Installer unverändert übernommen")
    }

    @Test
    fun iosOnlyReleaseOffersNoUpdateToTvAndPc() = runTest {
        val http = FakeHttp { iosOnlyRelease }
        assertNull(Updates.newerThan("1.7.0", UpdatePlatform.ANDROID, http))
        assertNull(Updates.newerThan("1.7.0", UpdatePlatform.LINUX, http))
        assertEquals("1.7.1", Updates.newerThan("1.7.0", UpdatePlatform.WINDOWS, http)?.version)
        assertEquals("1.7.0", Updates.newerThan("1.6.2", UpdatePlatform.ANDROID, http)?.version)
    }

    @Test
    fun desktopPlatformFromOsName() {
        assertEquals(UpdatePlatform.WINDOWS, UpdatePlatform.desktop("Windows 11"))
        assertEquals(UpdatePlatform.LINUX, UpdatePlatform.desktop("Linux"))
    }

    @Test
    fun versionsAreComparedNumerically() {
        assertTrue(Updates.isNewer("1.4.0", "1.3.1"))
        assertTrue(Updates.isNewer("1.10.0", "1.9.2"))
        assertTrue(Updates.isNewer("v2.0", "1.99.99"))
        assertFalse(Updates.isNewer("1.3.1", "1.3.1"))
        assertFalse(Updates.isNewer("1.3.0", "1.3.1"))
        assertFalse(Updates.isNewer("1.4.0-beta", "1.4.0"))
    }

    @Test
    fun checkRunsAtMostDailyUnlessForcedAndCanBeSwitchedOff() = runTest {
        var now = 1_000L
        val http = FakeHttp { release }
        val app = testAppState(kv = InMemoryKeyValueStore(), now = { now })

        assertEquals("1.4.0", app.checkForUpdate("1.3.1", http = http)?.version)
        assertEquals(1, http.requests.size)

        now += 60_000
        app.checkForUpdate("1.3.1", http = http)
        assertEquals(1, http.requests.size, "innerhalb eines Tages nicht erneut")

        app.checkForUpdate("1.3.1", force = true, http = http)
        assertEquals(2, http.requests.size, "„Jetzt prüfen“ fragt immer")

        app.updateCheck = false
        now += Updates.CHECK_INTERVAL_MS
        app.checkForUpdate("1.3.1", http = http)
        assertEquals(2, http.requests.size, "ausgeschaltet: keine Anfrage")

        assertNull(app.checkForUpdate("1.4.0", force = true, http = http), "schon aktuell")
    }

    @Test
    fun networkErrorsMeanNoUpdate() = runTest {
        assertNull(Updates.newerThan("1.0.0", http = FakeHttp { error("offline") }))
    }

    // ---------- Vorschau: was bringt das angebotene Update? ----------

    private fun releaseJson(tag: String, apk: String, body: String) = """{"tag_name":"v$tag","html_url":"https://example.org/v$tag","body":"$body",
        "assets":[{"name":"VistoPlayer-$apk.apk","browser_download_url":"https://example.org/$apk.apk"}]}"""

    private val tvBody = """Kurzfassung.\n\n### Fire TV / Android TV\n#### Neu\n- Vorschau im Update-Hinweis\n\n### PC (Windows/Linux)\nKeine Änderungen."""

    @Test
    fun notesFromBodyWhenOwnFileIsCurrent() = runTest {
        val http = FakeHttp { releaseJson("2.7.0", "2.7.0", tvBody) }
        val update = Updates.newerThan("2.6.0", UpdatePlatform.ANDROID, http)
        assertEquals(listOf("Vorschau im Update-Hinweis"), update?.notes?.new)
        assertEquals(1, http.requests.size)
    }

    @Test
    fun notesFromTagReleaseWhenOwnFileIsKept() = runTest {
        val http = FakeHttp { url ->
            if (url.endsWith("/releases/tags/v2.7.0")) releaseJson("2.7.0", "2.7.0", tvBody)
            else releaseJson("2.8.0", "2.7.0", """### Fire TV / Android TV\nKeine Änderungen – es bleibt bei Version 2.7.0.""")
        }
        val update = Updates.newerThan("2.6.0", UpdatePlatform.ANDROID, http)
        assertEquals("2.7.0", update?.version)
        assertEquals(listOf("Vorschau im Update-Hinweis"), update?.notes?.new)
    }

    @Test
    fun secondCallFailsKeepsUpdate() = runTest {
        val http = FakeHttp { url ->
            if (url.contains("/tags/")) error("offline") else releaseJson("2.8.0", "2.7.0", "")
        }
        val update = Updates.newerThan("2.6.0", UpdatePlatform.ANDROID, http)
        assertEquals("2.7.0", update?.version)
        assertNull(update?.notes)
    }

    @Test
    fun oldBodyWithoutSectionsGivesNull() = runTest {
        val old = """## Installieren\n\n**Fire TV / Android TV:** In der App „Downloader“ diese Adresse eingeben"""
        val update = Updates.newerThan("2.6.0", UpdatePlatform.ANDROID, FakeHttp { releaseJson("2.7.0", "2.7.0", old) })
        assertEquals("2.7.0", update?.version)
        assertNull(update?.notes)
    }
}
