package de.vincentsberger.iptvplayer.desktop.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.vincentsberger.iptvplayer.shared.Airing
import de.vincentsberger.iptvplayer.shared.AppState
import de.vincentsberger.iptvplayer.shared.EpgGrid
import de.vincentsberger.iptvplayer.shared.EpgGridCursor
import de.vincentsberger.iptvplayer.shared.GridCell
import de.vincentsberger.iptvplayer.shared.data.Category
import de.vincentsberger.iptvplayer.shared.data.EpgEntry
import de.vincentsberger.iptvplayer.shared.data.Item
import de.vincentsberger.iptvplayer.shared.data.Section

/** Was das Raster vom Player will. */
internal sealed interface GuideEffect {
    /** Auf Sender [index] in [list] umschalten (andere Liste = neue Zapp-Liste). */
    data class Switch(val list: List<Item>, val index: Int) : GuideEffect

    /** Vergangene Sendung aus dem Archiv abspielen. */
    data class CatchUp(val channel: Item, val entry: EpgEntry) : GuideEffect

    data object Close : GuideEffect
}

/**
 * Zustand des Programm-Rasters im PC-Player (Spec `2026-11-29-pc-epg-grid-design`), ohne Oberfläche: Kategorie,
 * Auswahl ([cursor]), Infokarte und was Tasten oder Klicks bewirken. Die Tasten kommen aus `PlayerScreen`, weil das
 * Overlay-Fenster im nativen Videomodus keinen Tastaturfokus bekommt. Regeln für OK wie am TV (`GuideGrid.kt`).
 */
internal class PlayerGuideState(private val app: AppState, private val playing: Item, startCategory: String) {

    val categories: List<Category> = buildList {
        if (app.history.any { it.item.section == Section.LIVE }) add(Category(AppState.LIVE_RECENT, "Zuletzt gesehen"))
        add(Category(AppState.LIVE_FAV, "Favoriten"))
        add(Category(AppState.LIVE_ALL, "Alle Sender"))
        addAll(app.section(Section.LIVE).categories)
    }

    // Start in der Kategorie des laufenden Senders, sonst dort, wo man in Live TV zuletzt war.
    var category: String by mutableStateOf(
        playing.categoryId.takeIf { id -> app.section(Section.LIVE).categories.any { it.id == id } } ?: startCategory,
    )
        private set
    var channels: List<Item> by mutableStateOf(app.liveChannelsOf(category))
        private set
    var cursor: EpgGridCursor by mutableStateOf(cursorFor(app, channels, playing))
        private set
    var inCategories: Boolean by mutableStateOf(false)
        private set
    var info: Pair<Item, EpgEntry>? by mutableStateOf(null)
        private set

    init {
        prefetchAround(app, channels, cursor.row)
    }

    /** Zellen einer Zeile im ganzen Zeitraum des Rasters (Programm aus dem Zwischenspeicher, sonst eine leere Zelle). */
    fun cellsOf(row: Int): List<GridCell> =
        EpgGrid.cells(channels.getOrNull(row)?.let(app::gridProgramme).orEmpty(), cursor.left, cursor.right)

    fun selectCategory(id: String) {
        if (id == category) return
        category = id
        channels = app.liveChannelsOf(id)
        cursor = cursorFor(app, channels, playing)
        info = null
        prefetchAround(app, channels, cursor.row)
    }

    fun onKey(action: GuideAction): GuideEffect? {
        if (info != null) return infoKey(action)
        if (inCategories) return categoryKey(action)
        when (action) {
            GuideAction.Up -> moveRow(-1)
            GuideAction.Down -> moveRow(1)
            GuideAction.PageUp -> moveRow(-PAGE_ROWS)
            GuideAction.PageDown -> moveRow(PAGE_ROWS)
            GuideAction.Right -> cursor.next(cellsOf(cursor.row))
            GuideAction.Left -> if (!cursor.previous(cellsOf(cursor.row))) inCategories = true
            GuideAction.Ok -> return ok()
            GuideAction.Close -> return GuideEffect.Close
        }
        return null
    }

    /** Mausklick auf eine Zelle: auswählen und wie Enter. */
    fun clickCell(row: Int, cell: GridCell): GuideEffect? {
        inCategories = false
        info = null
        cursor.select(row, cell)
        return ok()
    }

    /** Mausrad über dem Raster. */
    fun scrollRows(delta: Int) = moveRow(delta)

    /** Beschriftung für Enter: „Umschalten“, „Abspielen“ oder „Infos“. */
    fun okLabel(): String {
        val ch = channels.getOrNull(cursor.row) ?: return "Umschalten"
        val entry = selectedCell(cellsOf(cursor.row), cursor)?.entry ?: return "Umschalten"
        return when (EpgGrid.airing(entry, cursor.now)) {
            Airing.NOW -> "Umschalten"
            Airing.PAST -> if (app.canCatchUp(ch, entry)) "Abspielen" else "Infos"
            Airing.FUTURE -> "Infos"
        }
    }

    private fun ok(): GuideEffect? {
        val ch = channels.getOrNull(cursor.row) ?: return null
        val entry = selectedCell(cellsOf(cursor.row), cursor)?.entry
        return when {
            entry == null || EpgGrid.airing(entry, cursor.now) == Airing.NOW -> GuideEffect.Switch(channels, cursor.row)
            EpgGrid.airing(entry, cursor.now) == Airing.PAST && app.canCatchUp(ch, entry) -> GuideEffect.CatchUp(ch, entry)
            else -> { info = ch to entry; null }
        }
    }

    private fun infoKey(action: GuideAction): GuideEffect? {
        val (ch, entry) = info ?: return null
        return when (action) {
            GuideAction.Close -> { info = null; null }
            GuideAction.Ok -> {
                info = null
                when {
                    EpgGrid.airing(entry, cursor.now) == Airing.NOW ->
                        channels.indexOfFirst { it.url == ch.url }.takeIf { it >= 0 }?.let { GuideEffect.Switch(channels, it) }
                    EpgGrid.airing(entry, cursor.now) == Airing.PAST && app.canCatchUp(ch, entry) -> GuideEffect.CatchUp(ch, entry)
                    else -> null
                }
            }
            else -> null // Pfeile ruhen, solange die Karte offen ist.
        }
    }

    private fun categoryKey(action: GuideAction): GuideEffect? {
        val i = categories.indexOfFirst { it.id == category }
        when (action) {
            GuideAction.Up -> categories.getOrNull(i - 1)?.let { selectCategory(it.id); inCategories = true }
            GuideAction.Down -> categories.getOrNull(i + 1)?.let { selectCategory(it.id); inCategories = true }
            GuideAction.Right, GuideAction.Ok -> inCategories = false
            GuideAction.Close -> return GuideEffect.Close
            else -> Unit
        }
        return null
    }

    private fun moveRow(delta: Int) {
        cursor.moveRow(delta, cellsOf(cursor.row))
        prefetchAround(app, channels, cursor.row)
    }

    private companion object {
        const val PAGE_ROWS = 8
    }
}

private const val PREFETCH_ROWS = 5

private fun cursorFor(app: AppState, channels: List<Item>, playing: Item) = EpgGridCursor(
    now = EpgGrid.seconds(app.localNow()) ?: 0L,
    rowCount = channels.size,
    startRow = channels.indexOfFirst { it.url == playing.url },
    maxArchiveDays = channels.maxOfOrNull { it.archiveDays } ?: 0,
)

/** Zeilen rund um die Auswahl vorab laden (wie am TV); sichtbare Zeilen fordern im Raster selbst an. */
private fun prefetchAround(app: AppState, channels: List<Item>, row: Int) {
    for (i in row - PREFETCH_ROWS..row + PREFETCH_ROWS) channels.getOrNull(i)?.let(app::requestProgramme)
}

private fun selectedCell(cells: List<GridCell>, cursor: EpgGridCursor): GridCell? = cells.getOrNull(cursor.focusedIndex(cells))
