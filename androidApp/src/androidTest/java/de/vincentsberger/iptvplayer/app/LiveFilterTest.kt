package de.vincentsberger.iptvplayer.app

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.vincentsberger.iptvplayer.app.ui.AppTheme
import de.vincentsberger.iptvplayer.app.ui.HomeScreen
import de.vincentsberger.iptvplayer.app.ui.TvChrome
import de.vincentsberger.iptvplayer.shared.AppState
import de.vincentsberger.iptvplayer.shared.Screen
import de.vincentsberger.iptvplayer.shared.Tab
import de.vincentsberger.iptvplayer.shared.testing.SampleData
import de.vincentsberger.iptvplayer.shared.testing.testAppState
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Filterfeld über der Senderliste in Live TV: sucht in der gewählten Kategorie, wie am PC. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class LiveFilterTest {

    @get:Rule val rule = createComposeRule()

    private lateinit var vm: AppState

    // Ohne "num": Nummern ergeben sich aus der Position in der ungefilterten Liste.
    private val streams = """[
        {"stream_id":1,"name":"Das Erste","category_id":"1"},
        {"stream_id":2,"name":"ZDF","category_id":"1"},
        {"stream_id":3,"name":"Sport1","category_id":"2"}
    ]"""

    private fun show() {
        vm = testAppState(http = SampleData.http(mapOf("get_live_streams" to streams))).also { it.skipProfileChoice() }
        vm.selectTab(Tab.LIVE)
        vm.liveCategory = AppState.LIVE_ALL
        leaveTouchMode()
        rule.setContent { AppTheme { TvChrome { HomeScreen(vm) } } }
        rule.settle()
    }

    private fun filter(text: String) {
        rule.onNodeWithTag("live-filter").performTextReplacement(text)
        rule.settle()
    }

    @Test
    fun filterNarrowsChannelsInCategory() {
        show()
        filter("zdf")
        rule.onNodeWithTag("channel:0").assertTextContains("ZDF", substring = true)
        assertTrue(rule.onAllNodesWithTag("channel:1").fetchSemanticsNodes().isEmpty())
        assertTrue(rule.hasText("1 Sender"))
    }

    @Test
    fun filteredRowKeepsRealNumber() {
        show()
        filter("sport")
        assertTrue(rule.hasText("03"))
        assertFalse(rule.hasText("01"))
    }

    @Test
    fun categoryChangeClearsFilter() {
        show()
        filter("zdf")
        vm.liveCategory = AppState.LIVE_FAV
        rule.settle()
        vm.liveCategory = AppState.LIVE_ALL
        rule.settle()
        rule.onNodeWithTag("channel:2").assertTextContains("Sport1", substring = true)
    }

    @Test
    fun leftFromFilterKeepsCategory() {
        show()
        filter("zdf")
        rule.onNodeWithTag("live-filter").requestFocus()
        rule.settle()
        rule.onNodeWithTag("live-filter").performKeyInput { pressKey(Key.DirectionLeft) }
        rule.settle()
        assertTrue(vm.liveCategory == AppState.LIVE_ALL)
        rule.onNodeWithTag("channel:0").assertTextContains("ZDF", substring = true)
    }

    @Test
    fun noMatchShowsEmptyView() {
        show()
        filter("xyz")
        assertTrue(rule.hasText("Keine Treffer"))
    }

    @Test
    fun digitsInFilterDoNotZap() {
        show()
        rule.onNodeWithTag("live-filter").requestFocus()
        rule.settle()
        rule.onNodeWithTag("live-filter").performKeyInput { pressKey(Key.One) }
        rule.mainClock.advanceTimeBy(2000)
        rule.waitForIdle()
        assertFalse(vm.screen is Screen.Player)
    }
}
