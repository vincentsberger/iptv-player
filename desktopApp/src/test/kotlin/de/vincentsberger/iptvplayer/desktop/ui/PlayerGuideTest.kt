package de.vincentsberger.iptvplayer.desktop.ui

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import de.vincentsberger.iptvplayer.shared.AppState
import de.vincentsberger.iptvplayer.shared.data.Section
import org.junit.Rule
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Programm-Raster im PC-Player: Mausbedienung und Platzhalter (Spec 2026-11-29-pc-epg-grid-design). */
class PlayerGuideTest {

    @get:Rule
    val rule = createComposeRule()

    private val app = guideTestApp()
    private val effects = mutableListOf<GuideEffect>()
    private lateinit var state: PlayerGuideState

    private fun show() {
        val playing = app.section(Section.LIVE).items.first { it.name == "Das Erste" }
        state = PlayerGuideState(app, playing, AppState.LIVE_ALL)
        rule.setContent { AppTheme { PlayerGuide(state, app, playing, onEffect = { effects += it }) } }
        rule.waitForIdle()
    }

    private fun hasText(text: String) = rule.onAllNodesWithText(text, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun clickOnCellOfOtherChannelSwitches() {
        show()
        rule.onNodeWithTag("guide:cell:1:0").performClick()
        assertEquals(listOf<GuideEffect>(GuideEffect.Switch(state.channels, 1)), effects)
    }

    @Test
    fun clickOnHeadSwitches() {
        show()
        rule.onNodeWithTag("guide:head:0").performClick()
        assertEquals(listOf<GuideEffect>(GuideEffect.Switch(state.channels, 0)), effects)
    }

    /** Spec: Klick neben die Infokarte schließt nur die Karte – kein Umschalten. */
    @Test
    fun clickBesideInfoCardOnlyClosesIt() {
        show()
        state.onKey(GuideAction.Right)
        state.onKey(GuideAction.Ok)
        rule.waitForIdle()
        rule.onNodeWithTag("guide:cell:1:0").performClick()
        rule.waitForIdle()
        assertTrue(effects.isEmpty())
        assertEquals(null, state.info)
    }

    /** Die Zeilen scrollt nur die Auswahl – sonst bewegte das Mausrad Liste und Auswahl doppelt. */
    @Test
    fun rowsDoNotScrollByThemselves() {
        show()
        rule.onNodeWithTag("guide:rows").assert(SemanticsMatcher.keyNotDefined(SemanticsActions.ScrollBy))
    }

    @Test
    fun noProgrammeRowShowsPlaceholder() {
        show()
        assertTrue(hasText("Keine Programmdaten"))
        assertTrue(hasText("Jetzt"))
    }

    @Test
    fun emptyCategoryShowsKeineSender() {
        show()
        rule.onNodeWithTag("guide:category:${AppState.LIVE_FAV}").performClick()
        rule.waitForIdle()
        assertTrue(hasText("Keine Sender"))
    }

    @Test
    fun clickOnCategorySelectsIt() {
        show()
        rule.onNodeWithTag("guide:category:2").performClick()
        rule.waitForIdle()
        assertEquals("2", state.category)
        assertTrue(hasText("Sport1"))
    }
}
