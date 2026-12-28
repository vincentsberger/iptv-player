package de.vincentsberger.iptvplayer.desktop.ui

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import de.vincentsberger.iptvplayer.desktop.ScreenLayers
import de.vincentsberger.iptvplayer.shared.AppState
import de.vincentsberger.iptvplayer.shared.Screen
import de.vincentsberger.iptvplayer.shared.Tab
import de.vincentsberger.iptvplayer.shared.data.Section
import de.vincentsberger.iptvplayer.shared.data.Storage
import de.vincentsberger.iptvplayer.shared.testing.InMemoryKeyValueStore
import de.vincentsberger.iptvplayer.shared.testing.testAppState
import org.junit.Rule
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Profile am PC: „Wer schaut?“, Eintrag in der Seitenleiste und Verwaltung in den Einstellungen. */
@OptIn(ExperimentalTestApi::class)
class ProfilesTest {

    @get:Rule
    val rule = createComposeRule()

    private fun app(vararg more: String, active: String = "1", loggedIn: Boolean = true): AppState {
        val kv = InMemoryKeyValueStore()
        Storage(kv).apply { more.forEach { addProfile(it) }; activeProfileId = active }
        return testAppState(kv = kv, loggedIn = loggedIn)
    }

    private fun show(app: AppState): AppState {
        rule.setContent { AppTheme { ScreenLayers(app) {} } }
        rule.waitForIdle()
        return app
    }

    private fun showSettings(app: AppState): AppState {
        app.skipProfileChoice()
        app.selectTab(Tab.SETTINGS)
        return show(app)
    }

    private fun click(tag: String) = rule.onNodeWithTag(tag).performScrollTo().performClick().also { rule.waitForIdle() }

    // ---------- „Wer schaut?“ ----------

    @Test
    fun singleProfileIsNeverAsked() {
        show(app())
        rule.onAllNodesWithTag("profile-picker").assertCountEquals(0)
        rule.onAllNodesWithTag("sidebar-profile").assertCountEquals(0)
    }

    @Test
    fun startAsksAndFocusesTheActiveProfile() {
        show(app("Anna", active = "2"))
        rule.onNodeWithTag("profile:tile:1").assertExists()
        rule.onNodeWithTag("profile:tile:2").assertIsFocused()
        rule.onAllNodesWithTag("sidebar-logo").assertCountEquals(0) // dahinter nichts vom vorigen Profil
    }

    @Test
    fun clickPicksTheProfile() {
        val app = show(app("Anna"))
        rule.onNodeWithTag("profile:tile:2").performClick()
        rule.waitForIdle()
        assertEquals("Anna", app.activeProfile.name)
        rule.onAllNodesWithTag("profile-picker").assertCountEquals(0)
        rule.onNodeWithTag("sidebar-profile").assertExists()
    }

    @Test
    fun arrowKeysAndEnterPickTheProfile() {
        val app = show(app("Anna"))
        rule.onNode(isFocused()).performKeyInput { pressKey(Key.DirectionRight) }
        rule.onNodeWithTag("profile:tile:2").assertIsFocused()
        rule.onNode(isFocused()).performKeyInput { pressKey(Key.Enter) }
        rule.waitForIdle()
        assertEquals("Anna", app.activeProfile.name)
        assertFalse(app.profileChoicePending)
    }

    @Test
    fun loginComesBeforeTheChoice() {
        val app = show(app("Anna", loggedIn = false))
        assertTrue(app.profileChoicePending)
        rule.onAllNodesWithTag("profile-picker").assertCountEquals(0)
    }

    @Test
    fun escapeKeepsTheProfileAndShortcutsWait() {
        fun action(key: Key, ctrl: Boolean = false) = globalActionFor(Screen.Home, key, ctrl, alt = false, fullscreen = false, profileChoice = true)
        assertEquals(GlobalAction.SkipProfileChoice, action(Key.Escape))
        assertNull(action(Key.Two, ctrl = true))
        assertNull(action(Key.F, ctrl = true))
    }

    @Test
    fun sidebarEntryOpensTheChoice() {
        val app = app("Anna").also { it.skipProfileChoice() }
        show(app)
        rule.onNodeWithTag("sidebar-profile").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("profile-picker").assertExists()
    }

    // ---------- Einstellungen ----------

    @Test
    fun addProfile() {
        val app = showSettings(app())
        rule.onAllNodesWithTag("profile:remove:1").assertCountEquals(0) // das letzte Profil bleibt
        click("profile:add")
        rule.onNodeWithTag("profile:name").performTextReplacement("Anna")
        click("profile:save")
        assertEquals(listOf("Ich", "Anna"), app.profiles.map { it.name })
        rule.onAllNodesWithTag("profile:name").assertCountEquals(0)
    }

    @Test
    fun emptyNameIsRejectedWithAHint() {
        val app = showSettings(app())
        click("profile:rename:1")
        rule.onNodeWithTag("profile:name").performTextReplacement("  ")
        click("profile:save")
        rule.onNodeWithText("Bitte einen Namen eingeben.").assertExists()
        rule.onNodeWithTag("profile:name").performTextReplacement("Papa")
        rule.onAllNodesWithText("Bitte einen Namen eingeben.").assertCountEquals(0)
        click("profile:save")
        assertEquals("Papa", app.activeProfile.name)
    }

    @Test
    fun removeAsksFirst() {
        val app = showSettings(app("Anna"))
        click("profile:remove:2")
        assertEquals(2, app.profiles.size)
        rule.onNodeWithText("Profil löschen?").assertExists()
        rule.onNode(hasText("Löschen") and hasClickAction() and hasAnyAncestor(isDialog())).performClick()
        rule.waitForIdle()
        assertEquals(listOf("Ich"), app.profiles.map { it.name })
    }

    /** „Rückgängig“ nach „Verlauf löschen“ darf nach einem Wechsel nicht den Verlauf des anderen Profils überschreiben. */
    @Test
    fun undoOfHistoryDoesNotCrossProfiles() {
        val app = app("Anna").also { it.skipProfileChoice() }
        app.saveProgress(app.section(Section.LIVE).items[0], 0, 0)
        assertTrue(app.history.isNotEmpty(), "Voraussetzung: Profil 1 hat einen Verlauf")
        showSettings(app)
        rule.onNode(hasText("Verlauf löschen") and hasClickAction()).performScrollTo().performClick()
        rule.waitForIdle()
        rule.onNode(hasText("Rückgängig") and hasClickAction()).assertExists()
        click("profile:switch:2")
        rule.onAllNodes(hasText("Rückgängig") and hasClickAction()).assertCountEquals(0)
        assertTrue(app.history.isEmpty())
    }
}
