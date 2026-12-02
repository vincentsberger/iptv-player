package de.vincentsberger.iptvplayer.app

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.vincentsberger.iptvplayer.app.ui.AppTheme
import de.vincentsberger.iptvplayer.app.ui.HomeScreen
import de.vincentsberger.iptvplayer.app.ui.LocalLowEndDevice
import de.vincentsberger.iptvplayer.app.ui.TvChrome
import de.vincentsberger.iptvplayer.shared.AppState
import de.vincentsberger.iptvplayer.shared.Tab
import de.vincentsberger.iptvplayer.shared.testing.testAppState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Sparmodus (schwache Fire TV Sticks): ohne Vergrößerung und Animationen muss die Bedienung genauso funktionieren. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class LowEndModeTest {

    @get:Rule val rule = createComposeRule()

    private lateinit var vm: AppState

    private fun show(tab: Tab) {
        vm = testAppState()
        vm.selectTab(tab)
        leaveTouchMode()
        rule.setContent {
            CompositionLocalProvider(LocalLowEndDevice provides true) {
                AppTheme { TvChrome { HomeScreen(vm) } }
            }
        }
        rule.settle()
    }

    private fun press(key: Key) = rule.onNode(isFocused()).performKeyInput { pressKey(key) }.also { rule.waitForIdle() }

    @Test
    fun moviesNavigateWithRemote() {
        show(Tab.MOVIES)
        rule.onNodeWithTag("card:cat:10:0").assertIsFocused()
        press(Key.DirectionRight)
        rule.onNodeWithTag("card:cat:10:1").assertIsFocused()
    }

    @Test
    fun liveTvListsChannels() {
        show(Tab.LIVE)
        listOf(0, 1, 2).forEach { rule.onNodeWithTag("channel:$it").assertExists() }
    }
}
