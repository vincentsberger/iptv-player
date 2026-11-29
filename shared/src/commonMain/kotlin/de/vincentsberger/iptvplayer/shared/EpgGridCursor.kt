package de.vincentsberger.iptvplayer.shared

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.vincentsberger.iptvplayer.shared.data.EpgEntry

/**
 * Navigationszustand des Programmführer-Rasters ohne Oberfläche (Spec `2026-11-29-pc-epg-grid-design`): welche Zeile
 * ausgewählt ist, an welcher Zeitstelle ([anchor]) und welches Fenster sichtbar ist. Die Zelle der Auswahl wird jedes
 * Mal aus [anchor] neu bestimmt ([focusedIndex]) – robust gegen nachladende Programme. Regeln aus [EpgGrid].
 *
 * Zustand als Compose-State, damit die Oberfläche neu zeichnet. Der TV nutzt noch seine eigene Fassung in `GuideGrid.kt`.
 */
class EpgGridCursor(
    /** Ortszeit beim Öffnen in Sekunden ([EpgGrid.seconds]). */
    val now: Long,
    private val rowCount: Int,
    startRow: Int,
    maxArchiveDays: Int,
    /** Sichtbare Breite in Sekunden. */
    val span: Long = EpgGrid.VISIBLE_S,
) {
    val opening: Long = EpgGrid.openingStart(now)
    val left: Long = EpgGrid.leftLimit(now, opening, maxArchiveDays)

    var right: Long by mutableLongStateOf(opening + span)
        private set
    var row: Int by mutableStateOf(startRow.coerceIn(0, (rowCount - 1).coerceAtLeast(0)))
        private set
    var anchor: Long by mutableLongStateOf(now)
        private set
    var windowStart: Long by mutableLongStateOf(opening)
        private set

    /** Nachgeladenes Programm einer Zeile kann die rechte Grenze hinausschieben. */
    fun extendRight(programme: List<EpgEntry>) {
        right = maxOf(right, EpgGrid.rightLimit(listOf(programme), opening))
    }

    fun focusedIndex(cells: List<GridCell>): Int = EpgGrid.cellAt(cells, anchor)

    /** ▲▼ und Seite blättern: Zeile wechseln, Zeitstelle der bisher ausgewählten Zelle ([currentCells]) behalten. */
    fun moveRow(delta: Int, currentCells: List<GridCell>) {
        if (rowCount == 0) return
        val target = (row + delta).coerceIn(0, rowCount - 1)
        if (target == row) return
        currentCells.getOrNull(focusedIndex(currentCells))?.let { anchor = EpgGrid.verticalAnchor(it, windowStart, now, anchor) }
        row = target
    }

    /** ▶: nächste Sendung der Zeile; false, wenn es keine weitere gibt. */
    fun next(cells: List<GridCell>): Boolean = step(cells, 1)

    /** ◀: vorige Sendung; false an der linken Grenze (dann geht es in die Kategorien). */
    fun previous(cells: List<GridCell>): Boolean = step(cells, -1)

    /** Mausrad: Fenster um [slots] halbe Stunden verschieben, Zeitstelle ins Fenster ziehen. */
    fun shiftTime(slots: Int) {
        windowStart = (windowStart + slots * EpgGrid.SLOT_S).coerceIn(left, maxOf(left, right - span))
        anchor = anchor.coerceIn(windowStart, windowStart + span - 1)
    }

    /** Mausklick auf eine Zelle. */
    fun select(row: Int, cell: GridCell) {
        if (rowCount == 0) return
        this.row = row.coerceIn(0, rowCount - 1)
        moveTo(cell)
    }

    private fun step(cells: List<GridCell>, delta: Int): Boolean {
        if (rowCount == 0) return false
        val target = cells.getOrNull(focusedIndex(cells) + delta) ?: return false
        moveTo(target)
        return true
    }

    private fun moveTo(cell: GridCell) {
        anchor = cell.start
        windowStart = EpgGrid.scrollTo(windowStart, cell, left, right, span)
    }
}
