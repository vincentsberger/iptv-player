package de.vincentsberger.iptvplayer.desktop.ui

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import de.vincentsberger.iptvplayer.shared.Tab
import de.vincentsberger.iptvplayer.shared.testing.SampleData
import de.vincentsberger.iptvplayer.shared.testing.testAppState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Leiste über der Titel-Liste: sortieren, filtern, zurücksetzen. */
@OptIn(ExperimentalTestApi::class)
class BrowseOptionsBarTest {

    private val vod = """[
        {"num":1,"name":"Arrival (2016)","stream_id":100,"category_id":"10","container_extension":"mkv","rating":"7.9"},
        {"num":2,"name":"Dune (2021)","stream_id":101,"category_id":"10","container_extension":"mkv","rating":"8.4"},
        {"num":3,"name":"Flop (1999)","stream_id":102,"category_id":"10","container_extension":"mkv","rating":"4.1"}]"""

    private fun app() = testAppState(http = SampleData.http(mapOf("get_vod_streams" to vod))).also {
        it.rememberBrowseCategory(de.vincentsberger.iptvplayer.shared.data.Section.MOVIES, "10")
        it.selectTab(Tab.MOVIES)
    }

    @Test
    fun ratingFilterNarrowsTheListAndResetBringsItBack() = runDesktopComposeUiTest(1440, 900) {
        setContent { AppTheme { HomeScreen(app()) } }
        waitForIdle()
        assertEquals(0, onAllNodesWithText("2 Titel").fetchSemanticsNodes().size)
        onNode(hasText("Bewertung: alle") and hasClickAction()).performClick()
        onNodeWithText("ab 7").performClick()
        waitForIdle()
        onNode(hasText("2 Titel")).assertExists()
        onNode(hasText("✕ zurücksetzen") and hasClickAction()).performClick()
        waitForIdle()
        assertEquals(0, onAllNodesWithText("2 Titel").fetchSemanticsNodes().size, "wieder alle Titel")
        assertEquals(0, onAllNodesWithText("✕ zurücksetzen").fetchSemanticsNodes().size)
    }

    @Test
    fun sortByRatingPutsTheBestFirst() = runDesktopComposeUiTest(1440, 900) {
        setContent { AppTheme { HomeScreen(app()) } }
        waitForIdle()
        onNode(hasText("Sortieren: Standard") and hasClickAction()).performClick()
        onNodeWithText("Bewertung").performClick()
        waitForIdle()
        val dune = onNodeWithText("Dune", substring = true).fetchSemanticsNode().boundsInRoot.left
        val arrival = onNodeWithText("Arrival", substring = true).fetchSemanticsNode().boundsInRoot.left
        assertTrue(dune < arrival, "Dune (8,4) vor Arrival (7,9)")
    }

    @Test
    fun noGenreButtonWithoutGenres() = runDesktopComposeUiTest(1440, 900) {
        setContent { AppTheme { HomeScreen(app()) } }
        waitForIdle()
        assertEquals(0, onAllNodesWithText("Genre: alle").fetchSemanticsNodes().size)
    }
}
