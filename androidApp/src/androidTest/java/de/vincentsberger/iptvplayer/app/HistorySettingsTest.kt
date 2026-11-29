package de.vincentsberger.iptvplayer.app

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.requestFocus
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.vincentsberger.iptvplayer.app.ui.AppTheme
import de.vincentsberger.iptvplayer.app.ui.HomeScreen
import de.vincentsberger.iptvplayer.app.ui.TvChrome
import de.vincentsberger.iptvplayer.shared.AppState
import de.vincentsberger.iptvplayer.shared.Tab
import de.vincentsberger.iptvplayer.shared.data.Section
import de.vincentsberger.iptvplayer.shared.testing.testAppState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** „Verlauf löschen“ in den Einstellungen: erst Rückfrage per zweitem Druck, danach „Rückgängig“. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class HistorySettingsTest {

    @get:Rule val rule = createComposeRule()

    private lateinit var vm: AppState

    private fun show(withHistory: Boolean = true) {
        vm = testAppState().also { it.skipProfileChoice() }
        if (withHistory) vm.saveProgress(vm.section(Section.MOVIES).items.first(), 60_000, 600_000)
        vm.selectTab(Tab.SETTINGS)
        leaveTouchMode()
        rule.setContent { AppTheme { TvChrome { HomeScreen(vm) } } }
        rule.settle()
    }

    private fun press() {
        rule.onNodeWithTag("settings:history").select()
        rule.settle()
    }

    @Test
    fun firstPressOnlyAsks() {
        show()
        val before = vm.history
        press()
        assertEquals(before, vm.history)
        rule.onNodeWithTag("settings:history").assertTextContains("Wirklich löschen?", substring = true)
    }

    @Test
    fun secondPressClearsAndOffersUndo() {
        show()
        press(); press()
        assertTrue(vm.history.isEmpty())
        rule.onNodeWithTag("settings:history").assertTextContains("Rückgängig", substring = true)
    }

    @Test
    fun undoRestoresHistory() {
        show()
        val before = vm.history
        press(); press(); press()
        assertEquals(before, vm.history)
        rule.onNodeWithTag("settings:history").assertTextContains("Verlauf löschen", substring = true)
    }

    @Test
    fun leavingFocusCancelsQuestion() {
        show()
        val before = vm.history
        rule.onNodeWithTag("settings:history").requestFocus()
        press()
        rule.onNodeWithTag("settings:reload").requestFocus()
        rule.settle()
        press()
        assertEquals(before, vm.history)
        rule.onNodeWithTag("settings:history").assertTextContains("Wirklich löschen?", substring = true)
    }

    @Test
    fun undoDoesNotCrossProfiles() {
        show()
        press(); press()
        val other = vm.addProfile("Anna")!!
        vm.switchProfile(other.id)
        rule.settle()
        rule.onNodeWithTag("settings:history").assertTextContains("Verlauf löschen", substring = true)
        press(); press(); press()
        assertTrue(vm.history.isEmpty())
    }

    @Test
    fun undoOnEmptyHistoryIsHarmless() {
        show(withHistory = false)
        press(); press(); press()
        assertTrue(vm.history.isEmpty())
        rule.onNodeWithTag("settings:history").assertTextContains("Verlauf löschen", substring = true)
    }
}
