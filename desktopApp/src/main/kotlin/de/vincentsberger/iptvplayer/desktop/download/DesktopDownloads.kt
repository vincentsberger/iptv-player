package de.vincentsberger.iptvplayer.desktop.download

import androidx.compose.runtime.staticCompositionLocalOf
import de.vincentsberger.iptvplayer.shared.DownloadInfo
import de.vincentsberger.iptvplayer.shared.DownloadInfo.State
import de.vincentsberger.iptvplayer.shared.DownloadRules
import de.vincentsberger.iptvplayer.shared.DownloadStartResult
import de.vincentsberger.iptvplayer.shared.data.FileKeyValueStore
import de.vincentsberger.iptvplayer.shared.data.Item
import de.vincentsberger.iptvplayer.shared.data.KeyValueStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.io.File

/**
 * Downloads am PC (Regeln in `shared`: [DownloadRules]): Filme und Folgen liegen vollständig im Datenordner der App und laufen
 * von dort – auch ohne Internet. Einer nach dem anderen ([DownloadQueue]). Bricht die Verbindung ab, pausiert die Wiedergabe das
 * Laden oder wird die App beendet, geht es später an derselben Stelle weiter (HTTP `Range`), sofern der Anbieter das erlaubt.
 */
internal class DesktopDownloads(
    private val dir: File,
    kv: KeyValueStore,
    transfer: Transfer = HttpTransfer(),
    private val freeSpace: (File) -> Long = File::getUsableSpace,
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
    private val now: () -> Long = System::currentTimeMillis,
    retryDelaysMs: List<Long> = RETRY_DELAYS_MS,
) {
    private val queue = DownloadQueue(dir, DownloadIndex(kv), DownloadEngine(transfer, freeSpace, scope, now, retryDelaysMs))

    /** Alle Downloads, neueste zuerst (Compose-State). */
    val all: List<DownloadInfo> get() = queue.infos

    /** Nach einem Neustart offene Downloads weiterladen. */
    fun resumeOpen() = queue.change { it }

    fun infoFor(url: String): DownloadInfo? = all.firstOrNull { it.item.url == url }

    /** Datei eines fertigen Downloads – der Player spielt dann ohne Netz. Von Hand gelöschte Dateien zählen nicht. */
    fun localFile(url: String): File? =
        queue.entries.firstOrNull { it.item.url == url && it.state == State.DONE }?.let { File(dir, it.file) }?.takeIf { it.exists() }

    fun freeBytes(): Long { dir.mkdirs(); return freeSpace(dir) }

    fun start(item: Item): DownloadStartResult {
        val result = DownloadRules.check(item, infoFor(item.url), freeBytes())
        val time = now()
        if (result == DownloadStartResult.STARTED) {
            queue.change { it + DownloadEntry(item, DownloadIndex.fileName(item, time), State.QUEUED, 0, 0, time) }
        }
        return result
    }

    /** Abbrechen bzw. löschen – Datei und Eintrag. */
    fun remove(url: String) {
        val file = queue.entries.firstOrNull { it.item.url == url }?.file ?: return
        queue.stopIf { it == url }
        queue.change { list -> list.filterNot { it.item.url == url } }
        File(dir, file).delete()
        queue.partOf(file).delete()
    }

    fun retry(url: String) =
        queue.change { list -> list.map { if (it.item.url == url && it.state == State.FAILED) it.copy(state = State.QUEUED) else it } }

    /** Während der Wiedergabe aus dem Netz anhalten: Viele Anbieter erlauben nur eine Verbindung. */
    fun setPaused(value: Boolean) = queue.setPaused(value)

    /** Beim Beenden der App: anhalten und Stand merken. */
    fun close() = queue.close()

    companion object {
        private val RETRY_DELAYS_MS = listOf(2_000L, 5_000L, 15_000L)

        /** Windows: %LOCALAPPDATA% statt %APPDATA% – das wandert in Firmennetzen mit dem Benutzer, Filme sollen das nicht. */
        fun defaultDir(): File = System.getenv("LOCALAPPDATA")?.let { File(it, "FreeIPTVPlayer/downloads") }
            ?: File(FileKeyValueStore.defaultDir(), "downloads")

        /** Ohne Speicher und Netz – Standard in Vorschauen und Tests. */
        fun none(): DesktopDownloads = DesktopDownloads(File(""), NoStore, freeSpace = { 0 })
    }
}

internal fun DesktopDownloads.isDone(url: String): Boolean = localFile(url) != null

internal fun DesktopDownloads.usedBytes(): Long = all.sumOf { it.bytes }

private object NoStore : KeyValueStore {
    override fun getString(key: String): String? = null
    override fun putString(key: String, value: String?) = Unit
    override fun clear() = Unit
}

/** Downloads der laufenden App (Main.kt). */
internal val LocalDownloads = staticCompositionLocalOf { DesktopDownloads.none() }
