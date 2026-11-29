package de.vincentsberger.iptvplayer.desktop.ui

import de.vincentsberger.iptvplayer.shared.AppState
import de.vincentsberger.iptvplayer.shared.data.Item
import de.vincentsberger.iptvplayer.shared.data.Section
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Zustand des Programm-Rasters im PC-Player – ohne Oberfläche (Spec 2026-11-29-pc-epg-grid-design). */
class PlayerGuideStateTest {

    private val app = guideTestApp()
    private fun channel(name: String): Item = app.section(Section.LIVE).items.first { it.name == name }
    private fun guide(playing: String = "Das Erste", start: String = AppState.LIVE_ALL) = PlayerGuideState(app, channel(playing), start)

    @Test
    fun startsInPlayingChannelsCategory() {
        val g = guide(playing = "Sport1")
        assertEquals("2", g.category)
        assertEquals(0, g.cursor.row)
        assertEquals("Sport1", g.channels[g.cursor.row].name)
    }

    @Test
    fun playingOutsideCategoryStartsAtRowZero() {
        val g = guide()
        g.selectCategory("2")
        assertEquals(0, g.cursor.row)
    }

    @Test
    fun okOnNowCellSwitches() {
        val g = guide()
        assertEquals(GuideEffect.Switch(g.channels, 0), g.onKey(GuideAction.Ok))
    }

    @Test
    fun okOnFutureCellOpensInfoAndCloseClosesOnlyInfo() {
        val g = guide()
        g.onKey(GuideAction.Right)
        assertNull(g.onKey(GuideAction.Ok))
        assertEquals("Später", g.info?.second?.title)
        assertNull(g.onKey(GuideAction.Close))
        assertNull(g.info)
        assertEquals(GuideEffect.Close, g.onKey(GuideAction.Close))
    }

    @Test
    fun okOnRowWithoutProgrammeSwitches() {
        val g = guide()
        g.onKey(GuideAction.Down)
        assertEquals("ZDF", g.channels[g.cursor.row].name)
        assertEquals(GuideEffect.Switch(g.channels, 1), g.onKey(GuideAction.Ok))
    }

    @Test
    fun leftAtLimitEntersCategoriesAndDownChangesCategory() {
        val g = guide()
        g.onKey(GuideAction.Left)
        assertTrue(g.inCategories)
        val before = g.category
        g.onKey(GuideAction.Down)
        assertTrue(g.category != before)
        g.onKey(GuideAction.Right)
        assertTrue(!g.inCategories)
    }

    @Test
    fun emptyCategoryDoesNotCrash() {
        val g = guide()
        g.selectCategory(AppState.LIVE_FAV)
        assertTrue(g.channels.isEmpty())
        assertNull(g.onKey(GuideAction.Ok))
        assertNull(g.onKey(GuideAction.Down))
    }

    @Test
    fun okLabelFollowsTheSelectedCell() {
        val g = guide()
        assertEquals("Umschalten", g.okLabel())
        g.onKey(GuideAction.Right)
        assertEquals("Infos", g.okLabel())
        assertNotNull(g.cellsOf(0).firstOrNull { it.entry?.title == "Später" })
    }
}
