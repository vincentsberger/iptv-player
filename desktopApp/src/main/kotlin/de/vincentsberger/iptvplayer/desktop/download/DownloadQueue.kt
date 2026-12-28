package de.vincentsberger.iptvplayer.desktop.download

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.vincentsberger.iptvplayer.shared.DownloadInfo
import de.vincentsberger.iptvplayer.shared.DownloadInfo.State
import de.vincentsberger.iptvplayer.shared.DownloadRules
import de.vincentsberger.iptvplayer.shared.data.FileKeyValueStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

/** Womit die Warteschlange lädt – in Tests Attrappen. */
internal class DownloadEngine(
    val transfer: Transfer,
    val freeSpace: (File) -> Long,
    val scope: CoroutineScope,
    val now: () -> Long,
    val retryDelaysMs: List<Long>,
)

/** Warteschlange der Downloads: Liste, die eine laufende Übertragung und ihr Zustand. Alles unter einem Schloss, Laden im Hintergrund. */
internal class DownloadQueue(private val dir: File, private val index: DownloadIndex, private val engine: DownloadEngine) {
    private val lock = Any()
    private var paused = false
    private var closed = false
    private var running: Pair<String, Job>? = null
    private var lastPublish = 0L

    var entries: List<DownloadEntry> = index.load(); private set

    /** Neueste zuerst (Compose-State). */
    var infos by mutableStateOf(currentInfos()); private set

    fun partOf(file: String) = File(dir, "$file.part")

    fun change(edit: (List<DownloadEntry>) -> List<DownloadEntry>) = synchronized(lock) {
        entries = edit(entries)
        startNext()
        index.save(entries)
        infos = currentInfos()
    }

    fun setPaused(value: Boolean) {
        synchronized(lock) {
            if (paused == value) return
            paused = value
        }
        if (value) stopIf { true }
        change { it }
    }

    fun close() = synchronized(lock) {
        closed = true
        stopIf { true }
        index.save(entries)
    }

    /** Hält die laufende Übertragung an; der Teil auf der Platte bleibt zum Fortsetzen. */
    fun stopIf(match: (String) -> Boolean) = synchronized(lock) {
        val (url, job) = running?.takeIf { match(it.first) } ?: return@synchronized
        running = null
        job.cancel()
        entries = entries.map { if (it.item.url == url && it.state == State.LOADING) it.copy(state = State.QUEUED) else it }
    }

    private fun currentInfos(): List<DownloadInfo> = entries.sortedByDescending { it.addedAt }.map { it.info(paused) }

    private fun startNext() {
        if (closed || running != null) return
        val url = DownloadRules.nextToLoad(currentInfos(), paused)?.item?.url ?: return
        entries = entries.map { if (it.item.url == url) it.copy(state = State.LOADING) else it }
        // Erst eintragen, dann starten: Ein Job, der sofort fertig wird, muss sich selbst als laufend finden.
        val job = engine.scope.launch(start = CoroutineStart.LAZY) { transferEntry(url) }
        running = url to job
        job.start()
    }

    private suspend fun CoroutineScope.transferEntry(url: String) {
        val entry = synchronized(lock) { entries.firstOrNull { it.item.url == url } } ?: return
        dir.mkdirs()
        FileKeyValueStore.restrictToOwner(dir, directory = true)
        val part = partOf(entry.file)
        val target = PartFile(part, { engine.freeSpace(dir) }) { bytes, size -> onProgress(url, bytes, size) }
        val ok = engine.transfer.loadPersistently(url, target, engine.retryDelaysMs) {
            synchronized(lock) { entries.firstOrNull { it.item.url == url }?.total ?: 0L }
        }
        // Abgebrochen (Pause, Löschen, Beenden): Den Zustand hat schon gesetzt, wer abgebrochen hat.
        if (isActive) finish(url, ok && part.renameTo(File(dir, entry.file)), part)
    }

    private fun finish(url: String, done: Boolean, part: File) = synchronized(lock) {
        if (running?.first != url) return@synchronized
        running = null
        change { list ->
            list.map {
                when {
                    it.item.url != url -> it
                    done -> File(dir, it.file).length().let { size -> it.copy(state = State.DONE, bytes = size, total = size) }
                    else -> it.copy(state = State.FAILED, bytes = part.length())
                }
            }
        }
    }

    /** Höchstens zweimal pro Sekunde zeichnen; gespeichert wird nur bei Zustandswechseln und neuer Größe. */
    private fun onProgress(url: String, bytes: Long, total: Long) = synchronized(lock) {
        if (running?.first != url) return@synchronized
        val sizeChanged = entries.firstOrNull { it.item.url == url }?.total != total
        entries = entries.map { if (it.item.url == url) it.copy(bytes = bytes, total = total) else it }
        if (sizeChanged) index.save(entries)
        if (!sizeChanged && engine.now() - lastPublish < PUBLISH_MS) return@synchronized
        lastPublish = engine.now()
        infos = currentInfos()
    }

    private companion object { const val PUBLISH_MS = 500L }
}
