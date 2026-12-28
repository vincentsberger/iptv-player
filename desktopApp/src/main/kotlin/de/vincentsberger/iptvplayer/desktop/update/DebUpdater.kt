package de.vincentsberger.iptvplayer.desktop.update

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.vincentsberger.iptvplayer.shared.LatestRelease
import de.vincentsberger.iptvplayer.shared.data.FileKeyValueStore
import de.vincentsberger.iptvplayer.shared.data.httpClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.security.DigestOutputStream
import java.security.MessageDigest
import kotlin.coroutines.coroutineContext

/** Wo das Update gerade steht. */
internal sealed interface UpdateStep {
    data object Idle : UpdateStep
    data class Loading(val progress: Float) : UpdateStep

    /** Paketverwaltung läuft – die Passwortabfrage zeigt das System. */
    data object Installing : UpdateStep
    data class Installed(val version: String) : UpdateStep
    data class Failed(val message: String) : UpdateStep
}

/** Antwort auf eine Download-Anfrage; [length] < 0 = unbekannt. */
internal class UpdateBody(val stream: InputStream, val length: Long)

/**
 * Update aus der App heraus unter Linux: lädt das .deb des neuesten Release, prüft die SHA-256-Summe von GitHub und übergibt
 * es `apt-get` über `pkexec` – das Passwort fragt das System ab, die App sieht es nie. Nur wenn die laufende App selbst aus
 * einem .deb stammt; sonst (Entwicklung, entpackter Ordner, andere Distribution) bleibt es bei der Download-Seite.
 */
internal class DebUpdater(
    private val appPath: String?,
    private val dir: File,
    private val run: (List<String>) -> Int = ::runQuietly,
    private val open: (String) -> UpdateBody = ::openHttp,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
) {
    var step by mutableStateOf<UpdateStep>(UpdateStep.Idle); private set

    /** Installation über die Paketverwaltung möglich? Steht nach [detect] fest. */
    var available by mutableStateOf(false); private set
    private var job: Job? = null

    /** Gehört die laufende App zu einem installierten Paket, und sind die nötigen Programme da? */
    fun detect(): Job = scope.launch { available = appPath != null && exitCode("dpkg-query", "-S", appPath) == 0 && exitCode("pkexec", "--version") == 0 }

    fun canInstall(release: LatestRelease): Boolean = available && release.debUrl != null && release.debSha256 != null

    fun install(release: LatestRelease): Job? {
        val url = release.debUrl ?: return null
        val sha = release.debSha256 ?: return null
        if (job?.isActive == true) return null
        step = UpdateStep.Loading(0f)
        return scope.launch {
            step = try {
                installDeb(download(url, release.version, sha), release.version)
            } catch (e: CancellationException) {
                step = UpdateStep.Idle
                throw e
            } catch (_: WrongChecksum) {
                UpdateStep.Failed("Die geladene Datei ist beschädigt und wurde verworfen. Bitte noch einmal versuchen.")
            } catch (_: IOException) {
                UpdateStep.Failed("Download fehlgeschlagen – Internetverbindung und freien Speicher prüfen.")
            }
        }.also { job = it }
    }

    private suspend fun download(url: String, version: String, sha256: String): File {
        dir.mkdirs()
        FileKeyValueStore.restrictToOwner(dir, directory = true)
        dir.listFiles()?.forEach { it.delete() } // Reste früherer Updates
        val target = File(dir, "vistoplayer_$version.deb")
        val digest = MessageDigest.getInstance("SHA-256")
        val body = open(url)
        body.stream.use { input -> DigestOutputStream(target.outputStream(), digest).use { copy(input, it, body.length) } }
        if (!digest.digest().toHexString().equals(sha256, ignoreCase = true)) { target.delete(); throw WrongChecksum() }
        return target
    }

    private suspend fun copy(input: InputStream, out: OutputStream, total: Long) {
        val buf = ByteArray(BUFFER)
        var done = 0L
        while (true) {
            coroutineContext.ensureActive()
            val n = input.read(buf)
            if (n < 0) break
            out.write(buf, 0, n)
            done += n
            if (total > 0) step = UpdateStep.Loading((done.toFloat() / total).coerceIn(0f, 1f))
        }
    }

    private fun installDeb(deb: File, version: String): UpdateStep {
        step = UpdateStep.Installing
        val code = exitCode("pkexec", "apt-get", "install", "-y", deb.absolutePath)
        deb.delete()
        return when (code) {
            0 -> UpdateStep.Installed(version)
            PKEXEC_DISMISSED -> UpdateStep.Idle // Passwortabfrage geschlossen: bewusst abgebrochen, kein Fehler
            PKEXEC_REFUSED -> UpdateStep.Failed("Das System hat die Installation nicht erlaubt. Lade das Update über die Download-Seite.")
            else -> UpdateStep.Failed("Die Paketverwaltung konnte das Update nicht installieren – vielleicht läuft gerade eine andere Installation.")
        }
    }

    private fun exitCode(vararg command: String): Int = try { run(command.toList()) } catch (_: IOException) { NOT_FOUND }

    private class WrongChecksum : IOException()

    companion object {
        private const val BUFFER = 64 * 1024
        private const val NOT_FOUND = -1

        // Rückgabewerte aus `man pkexec`.
        private const val PKEXEC_DISMISSED = 126
        private const val PKEXEC_REFUSED = 127

        /** Startprogramm der gepackten App (setzt jpackage); beim Entwickeln leer. */
        val packagedAppPath: String? get() = System.getProperty("jpackage.app-path")?.ifBlank { null }

        /** Für die laufende App – außerhalb von Linux immer ohne Selbst-Update. */
        fun forThisApp(): DebUpdater = DebUpdater(
            appPath = packagedAppPath.takeIf { System.getProperty("os.name").orEmpty().startsWith("Linux") },
            dir = File(FileKeyValueStore.defaultDir(), "updates"),
        )

        /**
         * Startet die gerade aktualisierte App. `_JPACKAGE_LAUNCHER` gehört zum laufenden Startprogramm – geerbt hielte sich
         * das neue für dessen Kindprozess.
         */
        fun launchAgain(path: String) {
            ProcessBuilder(path).apply { environment().remove("_JPACKAGE_LAUNCHER") }
                .redirectOutput(ProcessBuilder.Redirect.DISCARD).redirectError(ProcessBuilder.Redirect.DISCARD).start()
        }
    }
}

private fun runQuietly(command: List<String>): Int =
    ProcessBuilder(command).redirectInput(File("/dev/null"))
        .redirectOutput(ProcessBuilder.Redirect.DISCARD).redirectError(ProcessBuilder.Redirect.DISCARD).start().waitFor()

private fun openHttp(url: String): UpdateBody {
    val response = httpClient.newCall(Request.Builder().url(url).build()).execute()
    val body = response.body
    if (!response.isSuccessful || body == null) { response.close(); throw IOException("HTTP ${response.code}") }
    return UpdateBody(body.byteStream(), body.contentLength())
}
