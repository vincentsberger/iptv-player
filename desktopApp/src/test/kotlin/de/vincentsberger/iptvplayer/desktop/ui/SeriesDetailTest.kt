package de.vincentsberger.iptvplayer.desktop.ui

import kotlinx.coroutines.asCoroutineDispatcher
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.material3.Text
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import de.vincentsberger.iptvplayer.desktop.ScreenLayers
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.input.key.Key
import de.vincentsberger.iptvplayer.shared.AppState
import de.vincentsberger.iptvplayer.shared.Screen
import de.vincentsberger.iptvplayer.shared.data.Item
import de.vincentsberger.iptvplayer.shared.data.Section
import de.vincentsberger.iptvplayer.shared.testing.testAppState
import org.junit.Rule
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
/** Serie im Detail-Fenster: Staffeln, Folgen, Weiterschauen, Merken, Schließen. */
class SeriesDetailTest {

    @get:Rule
    val rule = createComposeRule()

    private val series = Item("200", "Babylon Berlin", null, "20", "", Section.SERIES)
    private fun episode(id: String, name: String) =
        Item(id, name, null, "200", "http://tv.example/series/user/pass/$id.mkv", Section.SERIES) // Endung aus `container_extension`

    /** Öffnet die Serie wie aus der Übersicht (lädt die Staffeln) und zeigt Startseite + Detail-Fenster. */
    private fun show(app: AppState = testAppState()): AppState {
        app.open(listOf(series), 0)
        rule.setContent { AppTheme { ScreenLayers(app) { Text("player") } } }
        return app
    }

    private fun button(text: String) = rule.onNode(hasText(text) and hasClickAction())
    private fun shown(text: String) = rule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun showsSeasonsAndEpisodesOfTheFirstSeason() {
        show()
        rule.onNodeWithText("2 Staffeln · 3 Folgen").assertExists()
        button("Staffel 1").assertExists()
        assertTrue(!shown("Staffel 2"), "Staffelliste ist zugeklappt")
        assertTrue(shown("Pilot"))
        assertTrue(shown("Der Zug"))
        assertTrue(!shown("Neue Spur"))
    }

    @Test
    fun switchingSeasonShowsItsEpisodes() {
        show()
        button("Staffel 1").performClick()
        assertTrue(shown("Staffel 1 · 2 Folgen"))
        button("Staffel 2 · 1 Folge").performClick()
        assertTrue(shown("Neue Spur"))
        assertTrue(!shown("Pilot"))
        assertTrue(!shown("Staffel 1 · 2 Folgen"), "Liste schließt nach der Wahl")
        button("Staffel 2").assertExists()
    }

    @Test
    fun dismissingDropdownKeepsSeason() {
        show()
        button("Staffel 1").performClick()
        rule.onNodeWithText("Staffel 2 · 1 Folge").performKeyInput { pressKey(Key.Escape) }
        rule.waitForIdle()
        assertTrue(!shown("Staffel 2 · 1 Folge"))
        assertTrue(shown("Pilot"))
    }

    @Test
    fun singleSeasonShowsPlainLabel() {
        val one = """{"episodes":{"1":[{"id":"1","episode_num":1,"title":"Pilot","container_extension":"mkv"}]}}"""
        show(testAppState(de.vincentsberger.iptvplayer.shared.testing.SampleData.http(mapOf("get_series_info" to one))))
        rule.onNodeWithText("Staffel 1").assertExists()
        rule.onAllNodes(hasText("Staffel 1") and hasClickAction()).assertCountEquals(0)
    }

    @Test
    fun playStartsWithFirstEpisode() {
        val app = show()
        button("Abspielen").performClick()
        val player = assertIs<Screen.Player>(app.screen)
        assertEquals("Pilot", player.items[player.index].name)
        assertEquals(listOf("Pilot", "Der Zug"), player.items.map { it.name }, "Player bekommt die ganze Staffel")
    }

    @Test
    fun continueWatchingJumpsToLastEpisodeAndItsSeason() {
        val app = testAppState()
        app.saveProgress(episode("2011", "Neue Spur"), 120_000, 600_000)
        show(app)

        rule.waitForIdle()
        assertTrue(shown("Neue Spur"), "Ansicht springt zur Staffel der letzten Folge")
        button("Weiterschauen").performClick()
        val player = assertIs<Screen.Player>(app.screen)
        assertEquals("Neue Spur", player.items[player.index].name)
        assertEquals(120_000, player.startPosition)
    }

    @Test
    fun rememberTogglesFavorite() {
        val app = show()
        button("Merken").performClick()
        button("Favorit").assertExists()
        assertTrue(series.favKey in app.favorites)
    }

    @Test
    fun closeReturnsToHome() {
        val app = testAppState()
        show(app)
        rule.onNodeWithContentDescription("Schließen").performClick()
        assertEquals(Screen.Home, app.screen)
    }

    @Test
    fun seriesWithoutEpisodesShowsHint() {
        val app = testAppState(de.vincentsberger.iptvplayer.shared.testing.SampleData.http(mapOf("get_series_info" to """{"episodes":{}}""")))
        show(app)
        rule.onNodeWithText("Keine Folgen").assertExists()
        rule.onNodeWithText("Für diese Serie sind keine Folgen verfügbar.").assertExists()
    }

    @Test
    fun episodesScrollWithTheModal() {
        show()
        // Ein Scrollbereich für das ganze Fenster: Bild, Titel und Folgen scrollen gemeinsam.
        rule.onAllNodes(hasScrollAction() and hasAnyAncestor(hasTestTag("detail-modal"))).assertCountEquals(1)
    }

    @Test
    fun focusMovesToPlayOnceSeasonsArrive() {
        // Staffeln laden in der App asynchron: Aufgaben bleiben in der Warteschlange, bis der Test sie ausführt.
        val queue = ArrayDeque<Runnable>()
        val app = testAppState(scope = kotlinx.coroutines.CoroutineScope(java.util.concurrent.Executor { queue.add(it) }.asCoroutineDispatcher()))
        fun drain() { while (queue.isNotEmpty()) queue.removeFirst().run() }
        drain()
        if (app.overview != null) app.continueFromOverview()
        app.open(listOf(series), 0)
        rule.setContent { AppTheme { ScreenLayers(app) { Text("player") } } }
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Schließen").assertIsFocused() // bis der Hauptknopf da ist
        drain()
        rule.waitForIdle()
        button("Abspielen").assertIsFocused()
    }

    @Test
    fun watchedEpisodeShowsGesehen() {
        val app = testAppState()
        app.setWatched(listOf(episode("2001", "Pilot")), true)
        show(app)
        rule.waitForIdle()
        assertTrue(shown("45 min · Gesehen"))
    }

    @Test
    fun continueTargetsNextUnwatchedEpisode() {
        val app = testAppState()
        app.saveProgress(episode("2001", "Pilot"), 2_650_000, 2_700_000)
        show(app)
        rule.waitForIdle()
        button("Weiterschauen").performClick()
        val player = assertIs<Screen.Player>(app.screen)
        assertEquals("Der Zug", player.items[player.index].name)
    }
}
