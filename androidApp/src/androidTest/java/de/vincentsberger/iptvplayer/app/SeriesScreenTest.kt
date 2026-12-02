package de.vincentsberger.iptvplayer.app

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import android.view.KeyEvent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import de.vincentsberger.iptvplayer.app.ui.AppTheme
import de.vincentsberger.iptvplayer.app.ui.SeriesScreen
import de.vincentsberger.iptvplayer.app.ui.TvChrome
import de.vincentsberger.iptvplayer.shared.AppState
import de.vincentsberger.iptvplayer.shared.Screen
import de.vincentsberger.iptvplayer.shared.data.Item
import de.vincentsberger.iptvplayer.shared.data.Section
import de.vincentsberger.iptvplayer.shared.testing.SampleData
import de.vincentsberger.iptvplayer.shared.testing.testAppState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class SeriesScreenTest {

    @get:Rule val rule = createComposeRule()

    private val series = Item("200", "Babylon Berlin", null, "20", "", Section.SERIES)
    private lateinit var vm: AppState

    /** Öffnet die Serie wie aus der Liste heraus (lädt die Staffeln) und zeigt die Serienansicht. */
    private fun show(state: AppState = testAppState(), before: (AppState) -> Unit = {}) {
        vm = state
        before(vm)
        vm.open(listOf(series), 0)
        leaveTouchMode()
        rule.setContent { AppTheme { TvChrome { SeriesScreen(vm, series) } } }
        rule.settle()
    }

    private fun press(key: Key) {
        rule.onNode(isFocused()).performKeyInput { pressKey(key) }
        rule.waitForIdle()
    }

    @Test
    fun showsSeasonsAndEpisodesOfTheFirstSeason() {
        show()
        rule.onNodeWithText("2 Staffeln · 3 Folgen").assertExists()
        assertTrue(rule.hasText("Pilot"))
        assertTrue(rule.hasText("Der Zug"))
        assertFalse(rule.hasText("Neue Spur"))
    }

    @Test
    fun choosingAnotherSeasonSwitchesEpisodes() {
        show()
        openSeasonMenu()
        rule.onNodeWithText("Staffel 2 · 1 Folge").select()
        rule.waitForIdle()
        assertTrue(rule.hasText("Neue Spur"))
        assertFalse(rule.hasText("Pilot"))
        rule.onNodeWithTag("season:picker").assert(hasText("Staffel 2"))
    }

    @Test
    fun focusOnSeasonButtonDoesNotSwitch() {
        show()
        press(Key.DirectionUp)
        rule.onNodeWithTag("season:picker").assertIsFocused()
        assertTrue(rule.hasText("Pilot"))
        assertFalse(rule.hasText("Staffel 2 · 1 Folge"))
    }

    @Test
    fun backClosesSeasonMenuWithoutSwitching() {
        show()
        press(Key.DirectionUp)
        press(Key.DirectionCenter)
        assertTrue(rule.hasText("Staffel 2 · 1 Folge"))
        rule.onNodeWithTag("menu:0").assertIsFocused()
        // Zurück schließt den Dialog über sein Fenster (onBackPressed) – Compose-Tasteneingaben kommen dort nicht an,
        // also wie die Fernbedienung eine echte Systemtaste schicken.
        InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        rule.waitForIdle()
        rule.onAllNodesWithTag("menu:0").assertCountEquals(0)
        assertTrue(rule.hasText("Pilot"))
        rule.onNodeWithTag("season:picker").assertIsFocused()
    }

    @Test
    fun reopeningFocusesCurrentSeason() {
        show()
        openSeasonMenu()
        rule.onNodeWithText("Staffel 2 · 1 Folge").select()
        rule.settle()
        openSeasonMenu()
        rule.onNodeWithTag("menu:1").assertIsFocused().assert(hasText("Staffel 2 · 1 Folge"))
    }

    @Test
    fun longSeasonListScrollsToCurrent() {
        val seasons = (1..15).joinToString(",") { n ->
            "\"$n\":[{\"id\":\"S$n\",\"episode_num\":1,\"title\":\"Folge aus $n\",\"container_extension\":\"mkv\"}]"
        }
        val last = Item("S15", "Folge aus 15", null, "200", "http://tv.example/series/user/pass/S15.mkv", Section.SERIES)
        show(testAppState(http = SampleData.http(mapOf("get_series_info" to "{\"episodes\":{$seasons}}")))) {
            it.saveProgress(last, 120_000, 600_000)
        }
        assertTrue(rule.hasText("Folge aus 15"))
        openSeasonMenu()
        rule.onNodeWithTag("menu:14").assertIsFocused().assertIsDisplayed()
        rule.onNodeWithText("Schließen").assertIsDisplayed() // Fußzeile bleibt sichtbar, die Liste nimmt nur den Rest
    }

    @Test
    fun singleSeasonShowsPlainLabel() {
        val one = """{"episodes":{"1":[{"id":"1","episode_num":1,"title":"Pilot","container_extension":"mkv"}]}}"""
        show(testAppState(http = SampleData.http(mapOf("get_series_info" to one))))
        assertTrue(rule.hasText("Staffel 1"))
        rule.onAllNodes(hasText("Staffel 1") and hasClickAction()).assertCountEquals(0)
    }

    private fun openSeasonMenu() {
        rule.onNodeWithTag("season:picker").select()
        rule.settle()
    }

    @Test
    fun clickingAnEpisodeStartsItWithTheSeasonAsPlaylist() {
        show()
        rule.onNodeWithTag("episode:1").select()
        val player = vm.screen as Screen.Player
        assertEquals(listOf("Pilot", "Der Zug"), player.items.map { it.name })
        assertEquals(1, player.index)
        assertEquals(0L, player.startPosition)
    }

    @Test
    fun remoteStartsOnFirstEpisodeAndMovesDown() {
        show()
        rule.onNodeWithTag("episode:0").assertIsFocused()
        press(Key.DirectionDown) // Folgen stehen untereinander (Liste wie bei Streamingdiensten)
        rule.onNodeWithTag("episode:1").assertIsFocused()
        press(Key.DirectionCenter)
        assertEquals(1, (vm.screen as Screen.Player).index)
    }

    @Test
    fun jumpsToLastWatchedEpisodeAndResumesThere() {
        // „Neue Spur“ (Staffel 2) wurde schon angeschaut
        val episode = Item("2011", "Neue Spur", null, "200", "http://tv.example/series/user/pass/2011.mkv", Section.SERIES)
        show { it.saveProgress(episode, 120_000, 600_000) }
        assertTrue(rule.hasText("Neue Spur"))
        assertFalse(rule.hasText("Pilot"))
        // Mit bekannter Dauer steht die Restzeit statt „Weiterschauen“ an der Folge (2700 s, 20 % gesehen).
        assertTrue(rule.hasText("45 min · noch 36 min"))
        rule.onNodeWithTag("episode:0").assertIsFocused()

        press(Key.Enter)
        val player = vm.screen as Screen.Player
        assertEquals("Neue Spur", player.items[player.index].name)
        assertEquals(120_000L, player.startPosition)
    }

    @Test
    fun seriesWithoutEpisodesShowsMessage() {
        show(testAppState(http = SampleData.http(mapOf("get_series_info" to """{"episodes":{}}"""))))
        rule.onNodeWithText("Für diese Serie sind keine Folgen verfügbar.").assertExists()
    }

    @Test
    fun episodeCardsAreCompact() {
        show()
        // Kleinere Vorschaubilder, damit auf 960 × 540 dp mehrere Folgen zu sehen sind.
        rule.onNodeWithTag("episode:0").assertWidthIsEqualTo(180.dp).assertHeightIsEqualTo(101.dp)
    }

    /**
     * Serie mit Beschreibung und [episodes] Folgen in Staffel 1; jede weitere der [seasons] Staffeln hat eine Folge.
     * [downloadable] = false: Folgen als .m3u8 – nicht ladbar, die Staffel-Reihe hat dann keinen Knopf.
     */
    private fun seriesState(plot: String, episodes: Int = 6, seasons: Int = 2, downloadable: Boolean = true): AppState {
        val ext = if (downloadable) "mkv" else "m3u8"
        fun ep(id: Int, n: Int, season: Int) =
            """{"id":"$id","episode_num":$n,"title":"Folge $n","container_extension":"$ext","info":{"duration_secs":2700,"duration":"00:45:00"},""" +
                """"custom_sid":null,"added":"1700000000","season":$season,"direct_source":""}"""
        val first = (1..episodes).joinToString(",") { ep(3000 + it, it, 1) }
        val second = (2..seasons).joinToString("") { n -> ""","$n":[${ep(3000 + n * 100 + 1, 1, n)}]""" }
        val json = """{"seasons":[],"info":{"name":"Babylon Berlin","cover":"","plot":"$plot","cast":"","director":"","genre":"Krimi",""" +
            """"releaseDate":"2017-10-13","rating":"","backdrop_path":[],"tmdb":"70593","category_id":"20"},""" +
            """"episodes":{"1":[$first]$second}}"""
        return testAppState(http = SampleData.http(mapOf("get_series_info" to json)))
    }

    @Test
    fun compactHeaderShowsThreeEpisodes() {
        show(seriesState(LONG_PLOT))
        rule.onNodeWithTag("episode:0").assertIsFocused()
        rule.onNodeWithTag("episode:2").assertIsDisplayed()
        assertFalse(rule.hasText("Mehr"))
    }

    @Test
    fun upFromSeasonRowFocusesPlotAndExpandsHeader() {
        show(seriesState(LONG_PLOT))
        press(Key.DirectionUp)
        rule.onNodeWithTag("season:picker").assertIsFocused()
        press(Key.DirectionUp)
        rule.onNodeWithTag("series:plot").assertIsFocused()
        assertTrue(rule.hasText("Mehr"))
        press(Key.DirectionDown)
        rule.onNodeWithTag("season:picker").assertIsFocused()
        assertFalse(rule.hasText("Mehr"))
    }

    @Test
    fun singleSeasonWithoutDownloadsReachesPlotFromFirstEpisode() {
        show(seriesState(LONG_PLOT, seasons = 1, downloadable = false))
        press(Key.DirectionUp)
        rule.onNodeWithTag("series:plot").assertIsFocused()
    }

    @Test
    fun withoutPlotNothingAboveSeasonRow() {
        show(seriesState(plot = ""))
        press(Key.DirectionUp)
        press(Key.DirectionUp)
        rule.onNodeWithTag("season:picker").assertIsFocused()
        rule.onAllNodesWithTag("series:plot").assertCountEquals(0)
    }

    @Test
    fun jumpToLastWatchedEpisodeKeepsHeaderCompact() {
        val ep5 = Item("3005", "Folge 5", null, "200", "http://tv.example/series/user/pass/3005.mkv", Section.SERIES)
        show(seriesState(LONG_PLOT)) { it.saveProgress(ep5, 120_000, 600_000) }
        rule.onNodeWithTag("episode:4").assertIsFocused().assertIsDisplayed()
        assertFalse(rule.hasText("Mehr"))
    }

    /** Von der ersten Folge über die Staffelwahl zur Beschreibung und OK. */
    private fun openFullDescription() {
        press(Key.DirectionUp)
        press(Key.DirectionUp)
        press(Key.DirectionCenter)
    }

    @Test
    fun okOnPlotOpensFullDescription() {
        show(seriesState(LONG_PLOT))
        openFullDescription()
        rule.onNodeWithTag("seriesinfo:close").assertIsFocused()
        rule.onNode(hasText(LONG_PLOT) and hasAnyAncestor(hasTestTag("seriesinfo:text"))).assertExists()
        assertTrue(rule.hasText("2 Staffeln · 7 Folgen · 2017 · Krimi"))
    }

    @Test
    fun backClosesOnlyTheLayer() {
        show(seriesState(LONG_PLOT))
        openFullDescription()
        InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        rule.waitForIdle()
        rule.onAllNodesWithTag("seriesinfo:close").assertCountEquals(0)
        rule.onNodeWithTag("series:plot").assertIsFocused()
    }

    @Test
    fun longTextKeepsCloseVisible() {
        show(seriesState(LONG_PLOT.repeat(4)))
        openFullDescription()
        rule.onNodeWithTag("seriesinfo:close").assertIsDisplayed()
        assertTrue(rule.hasText("▲▼ blättern"))
    }

    @Test
    fun downFromPlotDoesNotCrashWhenRestoredSeasonIsGone() {
        // Gespeicherte Staffel 3, nach Neustart liefert der Anbieter nur noch zwei Staffeln: Staffel-Reihe bleibt leer.
        val three = seriesState(LONG_PLOT, seasons = 3).also { it.open(listOf(series), 0) }
        val two = seriesState(LONG_PLOT, seasons = 2).also { it.open(listOf(series), 0) }
        var current = three
        leaveTouchMode()
        val restore = StateRestorationTester(rule)
        restore.setContent { AppTheme { TvChrome { SeriesScreen(current, series) } } }
        rule.settle()
        openSeasonMenu()
        rule.onNodeWithText("Staffel 3 · 1 Folge").select()
        rule.settle()
        current = two
        restore.emulateSavedInstanceStateRestore()
        rule.settle()
        rule.onNodeWithTag("series:plot").requestFocus()
        rule.waitForIdle()
        press(Key.DirectionDown) // darf nicht abstürzen
        rule.onAllNodesWithTag("season:picker").assertCountEquals(0)
    }

    @Test
    fun headerGrowsAnimatedInsteadOfJumping() {
        show(seriesState(LONG_PLOT))
        press(Key.DirectionUp) // Staffelwahl, Kopf noch kompakt
        fun kickerTop() = rule.onNodeWithText("Serie", ignoreCase = true, useUnmergedTree = true).getBoundsInRoot().top
        val compact = kickerTop()
        rule.mainClock.autoAdvance = false
        rule.onNode(isFocused()).performKeyInput { pressKey(Key.DirectionUp) }
        rule.mainClock.advanceTimeByFrame()
        rule.mainClock.advanceTimeByFrame()
        // Zwei Bilder nach dem Tastendruck ist der Titel unterwegs – weder noch oben (34 dp) noch schon unten (56 dp).
        val moving = kickerTop()
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        val expanded = kickerTop()
        assertTrue("kompakt $compact, unterwegs $moving, groß $expanded", moving > compact && moving < expanded)
    }

    private companion object {
        const val LONG_PLOT = "Berlin 1929: Kommissar Gereon Rath kommt aus Köln in die Hauptstadt, um einem Erpressungsring auf die Spur zu " +
            "kommen, der einen Kölner Politiker mit einem Film unter Druck setzt. Mit der Stenotypistin Charlotte Ritter, die nachts in den " +
            "Clubs der Stadt ihr Geld verdient, gerät er in ein Geflecht aus Schmuggel, Kunst und Politik. Ein Zug mit Gold aus Russland, " +
            "eine Gruppe Trotzkisten und die Schwarze Reichswehr verfolgen jeweils eigene Ziele, und Rath muss entscheiden, wem er trauen " +
            "kann, während er selbst ein Geheimnis aus dem Krieg mit sich trägt, das ihn jede Nacht einholt und seine Ermittlungen gefährdet."
    }
}
