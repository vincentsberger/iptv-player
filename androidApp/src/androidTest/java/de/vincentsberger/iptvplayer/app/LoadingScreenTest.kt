package de.vincentsberger.iptvplayer.app

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.vincentsberger.iptvplayer.app.ui.AppTheme
import de.vincentsberger.iptvplayer.app.ui.PlaylistLoadingScreen
import de.vincentsberger.iptvplayer.shared.data.LoadPhase
import de.vincentsberger.iptvplayer.app.ui.Spinner
import de.vincentsberger.iptvplayer.app.ui.PlayerLoadingIndicator
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import de.vincentsberger.iptvplayer.shared.SectionState
import de.vincentsberger.iptvplayer.shared.data.Section
import de.vincentsberger.iptvplayer.shared.testing.testAppState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class LoadingScreenTest {
    @get:Rule val rule = createComposeRule()

    private fun count(desc: String) = rule.onAllNodesWithContentDescription(desc, useUnmergedTree = true).fetchSemanticsNodes().size

    @Test fun loadingScreenChecksFinishedSections() {
        val vm = testAppState()
        vm.sections[Section.LIVE] = SectionState()
        vm.sections[Section.MOVIES] = SectionState(loading = true, progress = LoadPhase.Receiving(12_400, wholePlaylist = false))
        vm.sections.remove(Section.SERIES) // testAppState lädt alles schon – Serien sollen hier noch warten
        rule.setContent { AppTheme { PlaylistLoadingScreen(vm) } }
        // Überschrift nach dem ersten offenen Bereich, Gesamtstand, je Zeile Schritt und Zähler
        rule.onAllNodesWithText("Filme werden gesucht").assertCountEquals(1)
        rule.onAllNodesWithText("IPTV Player").assertCountEquals(0)
        rule.onAllNodesWithText("12.400 Einträge empfangen …").assertCountEquals(1)
        rule.onAllNodesWithText("0 Sender").assertCountEquals(1)
        rule.onAllNodesWithText("33 %").assertCountEquals(1)
        assertEquals(1, count("geladen"))
        assertEquals(1, count("lädt"))
        assertEquals(1, count("wartet"))
        assertEquals(1, count("Wird geladen"))
    }

    @Test fun failedSectionShowsErrorBox() {
        val vm = testAppState()
        vm.sections[Section.LIVE] = SectionState(error = "x")
        rule.setContent { AppTheme { PlaylistLoadingScreen(vm) } }
        assertEquals(1, count("Fehler"))
    }

    @Test fun playerLoadingSaysWhatItWaitsFor() {
        var firstFrame by mutableStateOf(false)
        rule.setContent { AppTheme { PlayerLoadingIndicator(firstFrameSeen = firstFrame, reconnecting = false) } }
        rule.onAllNodesWithText("Stream wird geladen …").assertCountEquals(1)
        firstFrame = true
        rule.waitForIdle()
        rule.onAllNodesWithText("Puffert …").assertCountEquals(1)
    }

    @Test fun spinnerShowsItsLabel() {
        rule.setContent { AppTheme { Spinner("Folgen werden geladen …") } }
        rule.onAllNodesWithText("Folgen werden geladen …").assertCountEquals(1)
    }
}
