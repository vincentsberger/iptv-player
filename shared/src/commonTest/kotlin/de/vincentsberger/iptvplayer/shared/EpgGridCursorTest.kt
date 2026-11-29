package de.vincentsberger.iptvplayer.shared

import de.vincentsberger.iptvplayer.shared.data.EpgEntry
import de.vincentsberger.iptvplayer.shared.data.epgSeconds
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/** Navigationszustand des Rasters (Spec 2026-11-29-pc-epg-grid-design): Auswahl, Zeitstelle, Fenster, Grenzen. */
class EpgGridCursorTest {

    private fun s(hhmm: String): Long = epgSeconds("2026-11-28 $hhmm:00")!!
    private fun e(title: String, from: String, to: String) =
        EpgEntry(title, from, to, startAt = "2026-11-28 $from:00", endAt = "2026-11-28 $to:00")

    private fun cursor(rows: Int = 3, start: Int = 0, now: String = "20:10", archive: Int = 0) =
        EpgGridCursor(now = s(now), rowCount = rows, startRow = start, maxArchiveDays = archive)

    private fun cells(c: EpgGridCursor, vararg entries: EpgEntry) = EpgGrid.cells(entries.toList(), c.left, c.right)

    @Test fun startsAtPlayingRowAndNow() {
        val c = cursor(start = 2)
        assertEquals(2, c.row)
        assertEquals(s("20:10"), c.anchor)
        assertEquals(EpgGrid.openingStart(s("20:10")), c.windowStart)
    }

    @Test fun negativeStartRowStartsAtZero() = assertEquals(0, cursor(start = -1).row)

    @Test fun emptyGridIgnoresMoves() {
        val c = cursor(rows = 0)
        c.moveRow(1, emptyList())
        assertEquals(0, c.row)
        assertFalse(c.next(emptyList()))
        assertFalse(c.previous(emptyList()))
    }

    @Test fun moveRowKeepsTimeAnchor() {
        val c = cursor(now = "19:40")
        val row0 = cells(c, e("A", "19:00", "20:00"), e("B", "20:00", "21:00"))
        c.next(row0) // auf B, Anker 20:00
        c.moveRow(1, row0)
        val row1 = cells(c, e("C", "19:30", "20:30"), e("D", "20:30", "21:30"))
        assertEquals(1, c.row)
        assertEquals("C", row1[c.focusedIndex(row1)].entry?.title)
    }

    @Test fun nextScrollsWindowAtRightEdge() {
        val c = cursor(now = "20:10")
        c.extendRight(listOf(e("Z", "21:00", "23:30")))
        val row = cells(c, e("A", "20:00", "21:00"), e("Z", "21:00", "23:30"))
        val before = c.windowStart
        c.next(row)
        assertEquals(s("21:00"), c.anchor)
        assertEquals(true, c.windowStart > before)
    }

    @Test fun previousAtLeftLimitReturnsFalse() {
        val c = cursor(now = "20:10")
        val row = cells(c, e("A", "20:00", "21:00"))
        val anchor = c.anchor
        assertFalse(c.previous(row))
        assertEquals(anchor, c.anchor)
    }

    @Test fun pageMoveClamps() {
        val c = cursor(rows = 5)
        c.moveRow(10, emptyList())
        assertEquals(4, c.row)
        c.moveRow(-10, emptyList())
        assertEquals(0, c.row)
    }

    @Test fun shiftTimeClampsToLimits() {
        val c = cursor(now = "20:10")
        c.extendRight(listOf(e("Z", "21:00", "23:30")))
        c.shiftTime(-5)
        assertEquals(c.left, c.windowStart)
        c.shiftTime(100)
        assertEquals(c.right - c.span, c.windowStart)
        assertEquals(true, c.anchor >= c.windowStart && c.anchor < c.windowStart + c.span)
    }

    @Test fun anchorSurvivesLateProgramme() {
        val c = cursor(now = "20:15")
        val loading = cells(c)
        assertEquals(0, c.focusedIndex(loading))
        val loaded = cells(c, e("A", "20:00", "20:10"), e("B", "20:10", "20:40"))
        assertEquals("B", loaded[c.focusedIndex(loaded)].entry?.title)
    }

    @Test fun selectSetsRowAndAnchor() {
        val c = cursor()
        val row = cells(c, e("A", "20:00", "20:30"), e("B", "20:30", "21:00"))
        c.select(2, row[1])
        assertEquals(2, c.row)
        assertEquals(s("20:30"), c.anchor)
    }
}
