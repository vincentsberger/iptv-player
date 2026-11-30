package de.vincentsberger.iptvplayer.app

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.vincentsberger.iptvplayer.app.ui.AppTheme
import de.vincentsberger.iptvplayer.app.ui.HomeScreen
import de.vincentsberger.iptvplayer.app.ui.TvChrome
import de.vincentsberger.iptvplayer.shared.AppState
import de.vincentsberger.iptvplayer.shared.HomeRow
import de.vincentsberger.iptvplayer.shared.Tab
import de.vincentsberger.iptvplayer.shared.data.Section
import de.vincentsberger.iptvplayer.shared.testing.testAppState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Wohin der Fokus mit der Fernbedienung geht: nie geometrisch „irgendwohin“, sondern dorthin, wo man ihn erwartet. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class TvNavigationTest {

    @get:Rule val rule = createComposeRule()

    private lateinit var vm: AppState

    private fun show(tab: Tab, prepare: AppState.() -> Unit = {}) {
        vm = testAppState().also { it.skipProfileChoice() }
        vm.selectTab(tab)
        vm.prepare()
        leaveTouchMode()
        rule.setContent { AppTheme { TvChrome { HomeScreen(vm) } } }
        rule.settle()
    }

    private fun press(key: Key, times: Int = 1): SemanticsNodeInteraction {
        repeat(times) { rule.onNode(isFocused()).performKeyInput { pressKey(key) }; rule.waitForIdle() }
        rule.settle()
        return rule.onNode(isFocused())
    }

    private fun favoriteAll(section: Section) = vm.section(section).items.forEach(vm::toggleFavorite)

    private fun card(row: HomeRow, index: Int) = rule.onNodeWithTag("card:start:${row.title}:$index")

    @Test
    fun startScreenFocusesFirstCardOfTopRowNotTheRail() {
        show(Tab.HOME) { favoriteAll(Section.LIVE); favoriteAll(Section.MOVIES) }
        card(HomeRow.FAVORITE_LIVE, 0).assertIsFocused()
    }

    @Test
    fun rowsRememberTheirPositionAndAreEnteredAtTheFirstCard() {
        show(Tab.HOME) { favoriteAll(Section.LIVE); favoriteAll(Section.MOVIES) }
        card(HomeRow.FAVORITE_LIVE, 0).requestFocus() // unabhängig vom Startfokus (eigener Test)
        rule.settle()
        press(Key.DirectionRight, times = 2)
        card(HomeRow.FAVORITE_LIVE, 2).assertIsFocused()
        press(Key.DirectionDown) // Reihe noch nie betreten → erste Karte, nicht die geometrisch darunterliegende
        card(HomeRow.FAVORITE_MOVIES, 0).assertIsFocused()
        press(Key.DirectionRight)
        press(Key.DirectionUp) // zurück an die gemerkte Stelle
        card(HomeRow.FAVORITE_LIVE, 2).assertIsFocused()
        press(Key.DirectionDown)
        card(HomeRow.FAVORITE_MOVIES, 1).assertIsFocused()
    }

    @Test
    fun settingsShowTheirHeaderAgainAfterScrollingBackUp() {
        show(Tab.SETTINGS)
        rule.onNodeWithTag("settings:reload").requestFocus()
        rule.settle()
        press(Key.DirectionDown, times = 12)
        press(Key.DirectionUp, times = 20)
        rule.onNodeWithTag("settings:reload").assertIsFocused()
        rule.onAllNodesWithText(vm.accountLabel)[0].assertIsDisplayed()
    }

    @Test
    fun leftFromAChannelGoesToTheSelectedCategoryAndRightComesBack() {
        show(Tab.LIVE) { liveCategory = AppState.LIVE_ALL }
        rule.onNodeWithTag("channel:2").requestFocus()
        rule.settle()
        press(Key.DirectionLeft)
        rule.onNodeWithTag("category:${AppState.LIVE_ALL}").assertIsFocused()
        assertEquals(AppState.LIVE_ALL, vm.liveCategory) // ◀ darf die Kategorie nicht nebenbei wechseln
        press(Key.DirectionRight)
        rule.onNodeWithTag("channel:2").assertIsFocused()
    }
}
