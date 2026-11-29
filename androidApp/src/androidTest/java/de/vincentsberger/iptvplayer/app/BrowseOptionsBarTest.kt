package de.vincentsberger.iptvplayer.app

import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.vincentsberger.iptvplayer.app.ui.AppTheme
import de.vincentsberger.iptvplayer.app.ui.BrowseScreen
import de.vincentsberger.iptvplayer.app.ui.TvChrome
import de.vincentsberger.iptvplayer.shared.AppState
import de.vincentsberger.iptvplayer.shared.data.Section
import de.vincentsberger.iptvplayer.shared.testing.SampleData
import de.vincentsberger.iptvplayer.shared.testing.testAppState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Leiste über der Titel-Liste auf dem TV: Auswahl über das Optionsmenü. */
@RunWith(AndroidJUnit4::class)
class BrowseOptionsBarTest {

    @get:Rule val rule = createComposeRule()

    private val vod = """[
        {"num":1,"name":"Arrival (2016)","stream_id":100,"category_id":"10","container_extension":"mkv","rating":"7.9"},
        {"num":2,"name":"Dune (2021)","stream_id":101,"category_id":"10","container_extension":"mkv","rating":"8.4"},
        {"num":3,"name":"Flop (1999)","stream_id":102,"category_id":"10","container_extension":"mkv","rating":"4.1"}]"""

    private fun show(): AppState {
        val vm = testAppState(http = SampleData.http(mapOf("get_vod_streams" to vod)))
        vm.rememberBrowseCategory(Section.MOVIES, "cat:10")
        rule.setContent { AppTheme { TvChrome { BrowseScreen(vm, Section.MOVIES) } } }
        rule.settle()
        return vm
    }

    private fun count(text: String) = rule.onAllNodesWithText(text).fetchSemanticsNodes().size

    @Test fun ratingFilterThroughTheMenuAndReset() {
        show()
        assertEquals(0, count("2 Titel"))
        rule.onNode(hasText("Bewertung: alle") and hasClickAction()).select()
        rule.settle()
        rule.onNodeWithText("ab 7").select()
        rule.settle()
        assertEquals(1, count("2 Titel"))
        rule.onNode(hasText("✕ zurücksetzen") and hasClickAction()).requestFocus().select()
        rule.settle()
        assertEquals(0, count("2 Titel"))
        rule.onNode(isFocused()).assert(hasText("Sortieren: Standard")) // Fokus geht nicht verloren, wenn der Knopf verschwindet
    }

    @Test fun noGenreButtonWithoutGenres() {
        show()
        assertEquals(0, count("Genre: alle"))
        assertEquals(1, count("Sortieren: Standard"))
    }
}
