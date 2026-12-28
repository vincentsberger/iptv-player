package de.vincentsberger.iptvplayer.desktop.update

import de.vincentsberger.iptvplayer.shared.LatestRelease
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.security.MessageDigest
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Selbst-Update unter Linux: Erkennung, Prüfsumme, Übergabe an die Paketverwaltung. */
class DebUpdaterTest {

    private val dir: File = Files.createTempDirectory("deb-updater").toFile()
    private val deb = ByteArray(200_000) { (it % 251).toByte() }
    private val sha = MessageDigest.getInstance("SHA-256").digest(deb).toHexString()
    private val commands = mutableListOf<List<String>>()

    @AfterTest
    fun cleanUp() { dir.deleteRecursively() }

    private fun release(sha256: String? = sha, url: String? = "https://example.org/a.deb") =
        LatestRelease("9.9.0", "https://example.org", null, url, debSha256 = sha256)

    private fun updater(
        appPath: String? = "/opt/vistoplayer/bin/VistoPlayer",
        codes: Map<String, Int> = emptyMap(),
        open: (String) -> UpdateBody = { UpdateBody(deb.inputStream(), deb.size.toLong()) },
    ) =
        DebUpdater(
            appPath, File(dir, "updates"),
            run = { cmd ->
                // Beim Installieren muss die vollständige Datei daliegen.
                if ("install" in cmd) assertTrue(File(cmd.last()).readBytes().contentEquals(deb))
                commands += cmd
                codes[if ("install" in cmd) "install" else cmd.first()] ?: 0
            },
            open = open, scope = CoroutineScope(Dispatchers.Unconfined),
        ).also { it.detect() }

    @Test
    fun onlyAppsFromAPackageInstallThemselves() {
        assertTrue(updater().canInstall(release()))
        assertFalse(updater(appPath = null).canInstall(release()), "Entwicklung")
        assertFalse(updater(codes = mapOf("dpkg-query" to 1)).canInstall(release()), "entpackter Ordner")
        assertFalse(updater(codes = mapOf("pkexec" to 127)).canInstall(release()), "ohne pkexec")
        assertFalse(updater().canInstall(release(sha256 = null)), "ohne Prüfsumme")
        assertFalse(updater().canInstall(release(url = null)), "ohne .deb")
    }

    @Test
    fun missingProgramsMeanNoSelfUpdate() {
        val u = DebUpdater("/opt/x", dir, run = { throw IOException("nicht gefunden") }, scope = CoroutineScope(Dispatchers.Unconfined)).also { it.detect() }
        assertFalse(u.available)
    }

    @Test
    fun installsTheVerifiedFileAndCleansUp() {
        val u = updater()
        u.install(release())
        assertEquals(UpdateStep.Installed("9.9.0"), u.step)
        assertEquals(listOf("pkexec", "apt-get", "install", "-y"), commands.last().dropLast(1))
        assertEquals(emptyList(), File(dir, "updates").list().orEmpty().toList())
    }

    @Test
    fun wrongChecksumIsNeverInstalled() {
        val u = updater()
        u.install(release(sha256 = "0".repeat(64)))
        assertTrue("beschädigt" in assertIs<UpdateStep.Failed>(u.step).message)
        assertTrue(commands.none { "install" in it })
        assertEquals(emptyList(), File(dir, "updates").list().orEmpty().toList())
    }

    @Test
    fun closedPasswordDialogIsNoError() {
        val u = updater(codes = mapOf("install" to 126))
        u.install(release())
        assertEquals(UpdateStep.Idle, u.step)
    }

    @Test
    fun failuresAreExplained() {
        val refused = updater(codes = mapOf("install" to 127)).also { it.install(release()) }
        assertTrue("nicht erlaubt" in assertIs<UpdateStep.Failed>(refused.step).message)
        val locked = updater(codes = mapOf("install" to 100)).also { it.install(release()) }
        assertTrue("Paketverwaltung" in assertIs<UpdateStep.Failed>(locked.step).message)
        val offline = updater(open = { throw IOException("offline") }).also { it.install(release()) }
        assertTrue("Download fehlgeschlagen" in assertIs<UpdateStep.Failed>(offline.step).message)
    }

    @Test
    fun withoutChecksumNothingIsLoaded() {
        assertNull(updater(open = { error("darf nicht laden") }).install(release(sha256 = null)))
    }
}
