package de.vincentsberger.iptvplayer.desktop.download

import de.vincentsberger.iptvplayer.shared.DownloadInfo
import de.vincentsberger.iptvplayer.shared.DownloadInfo.State
import de.vincentsberger.iptvplayer.shared.data.Item
import de.vincentsberger.iptvplayer.shared.data.KeyValueStore
import java.io.File

/** Ein Download in der Liste; [file] ist der Dateiname im Download-Ordner. */
internal data class DownloadEntry(val item: Item, val file: String, val state: State, val bytes: Long, val total: Long, val addedAt: Long) {
    fun info(paused: Boolean): DownloadInfo {
        val progress = when { state == State.DONE -> 1f; total > 0 -> (bytes.toFloat() / total).coerceIn(0f, 1f); else -> null }
        return DownloadInfo(item, if (paused && state == State.QUEUED) State.PAUSED else state, progress, bytes)
    }
}

/**
 * Gespeicherte Download-Liste: je Download eine Zeile (wie auf dem iPhone) mit Zustand, Bytes, Größe, hinzugefügt, Datei, Titel als JSON.
 * Sie liegt im geschützten Speicher der App ([kv]), weil die Adressen Zugangsdaten enthalten.
 */
internal class DownloadIndex(private val kv: KeyValueStore) {

    fun save(entries: List<DownloadEntry>) = kv.putString(
        KEY, entries.joinToString("\n") { e -> listOf(e.state.name, e.bytes, e.total, e.addedAt, e.file, e.item.toJson()).joinToString("\t") },
    )

    fun load(): List<DownloadEntry> = kv.getString(KEY).orEmpty().lines().mapNotNull(::entryOf)

    private fun entryOf(line: String): DownloadEntry? {
        val p = line.split('\t', limit = COLUMNS)
        if (p.size < COLUMNS) return null
        val state = State.entries.firstOrNull { it.name == p[0] }
        val item = Item.fromJson(p.last())
        // Nur ein einfacher Dateiname: Die Liste darf nie auf Dateien außerhalb des Ordners zeigen (Löschen!).
        val file = p[COLUMNS - 2].takeIf { it.isNotEmpty() && File(it).name == it && it != ".." && it != "." }
        if (state == null || item == null || file == null) return null
        val (bytes, total, added) = p.subList(1, COLUMNS - 2).map { it.toLongOrNull() ?: 0L }
        val open = state == State.LOADING || state == State.PAUSED
        return DownloadEntry(item, file, if (open) State.QUEUED else state, bytes, total, added)
    }

    companion object {
        private const val KEY = "downloads"
        private const val COLUMNS = 6
        private const val HEX = 16
        private val EXTENSION = Regex("[a-z0-9]{2,4}")

        /** „movies-1a2b3c4d-18c….mkv“: eindeutig und ohne Adresse (die enthält Benutzername und Passwort). */
        fun fileName(item: Item, now: Long): String {
            val ext = item.url.substringBefore('?').substringAfterLast('/').substringAfterLast('.', "").lowercase()
            val safe = ext.takeIf(EXTENSION::matches) ?: "mp4"
            return "${item.section.name.lowercase()}-${item.url.hashCode().toUInt().toString(HEX)}-${now.toString(HEX)}.$safe"
        }
    }
}
