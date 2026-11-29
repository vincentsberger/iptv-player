package de.vincentsberger.iptvplayer.app

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.vincentsberger.iptvplayer.app.ui.AppTheme
import de.vincentsberger.iptvplayer.app.ui.HomeScreen
import de.vincentsberger.iptvplayer.app.ui.TvChrome
import de.vincentsberger.iptvplayer.shared.AppState
import de.vincentsberger.iptvplayer.shared.Tab
import de.vincentsberger.iptvplayer.shared.data.Storage
import de.vincentsberger.iptvplayer.shared.testing.InMemoryKeyValueStore
import de.vincentsberger.iptvplayer.shared.testing.testAppState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Profile in den Einstellungen anlegen, umbenennen, löschen – und über die Seitenleiste wechseln. */
@RunWith(AndroidJUnit4::class)
class ProfileSettingsTest {

    @get:Rule val rule = createComposeRule()

    private lateinit var vm: AppState

    private fun show(profiles: List<String> = emptyList(), tab: Tab = Tab.SETTINGS) {
        val kv = InMemoryKeyValueStore()
        Storage(kv).apply { profiles.forEach { addProfile(it) } }
        vm = testAppState(kv = kv).also { it.skipProfileChoice() }
        vm.selectTab(tab)
        leaveTouchMode()
        rule.setContent { AppTheme { TvChrome { HomeScreen(vm) } } }
        rule.settle()
    }

    @Test
    fun addProfileCreatesSecondProfile() {
        show()
        rule.onNodeWithTag("profile:add").select()
        rule.settle()
        rule.onNodeWithTag("profile:name").performTextReplacement("Anna")
        rule.onNodeWithTag("profile:save").select()
        rule.settle()
        assertEquals(listOf("Ich", "Anna"), vm.profiles.map { it.name })
    }

    @Test
    fun renameChangesTheName() {
        show()
        rule.onNodeWithTag("profile:rename:1").select()
        rule.settle()
        rule.onNodeWithTag("profile:name").performTextReplacement("Papa")
        rule.onNodeWithTag("profile:save").select()
        rule.settle()
        assertEquals("Papa", vm.activeProfile.name)
    }

    @Test
    fun removeAsksFirstAndIsHiddenForLastProfile() {
        show()
        rule.onNodeWithTag("profile:remove:1").assertDoesNotExist()
        rule.onNodeWithTag("profile:add").select()
        rule.settle()
        rule.onNodeWithTag("profile:save").select()
        rule.settle()
        assertEquals(2, vm.profiles.size)

        rule.onNodeWithTag("profile:remove:2").select()
        rule.settle()
        assertEquals(2, vm.profiles.size)
        assertTrue(rule.hasText("Wirklich löschen?"))
        rule.onNodeWithTag("profile:remove:2").select()
        rule.settle()
        assertEquals(listOf("1"), vm.profiles.map { it.id })
    }

    @Test
    fun switchFromSidebarOpensPicker() {
        show(profiles = listOf("Anna"), tab = Tab.HOME)
        rule.onNodeWithTag("nav:profile").select()
        rule.settle()
        assertTrue(vm.profileChoicePending)
    }

    @Test
    fun sidebarHasNoProfileEntryWithOneProfile() {
        show(tab = Tab.HOME)
        rule.onNodeWithTag("nav:profile").assertDoesNotExist()
    }
}
