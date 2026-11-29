package de.vincentsberger.iptvplayer.app

import androidx.activity.ComponentActivity
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.vincentsberger.iptvplayer.app.ui.AppTheme
import de.vincentsberger.iptvplayer.app.ui.ProfilePickerScreen
import de.vincentsberger.iptvplayer.app.ui.TvChrome
import de.vincentsberger.iptvplayer.shared.AppState
import de.vincentsberger.iptvplayer.shared.data.Storage
import de.vincentsberger.iptvplayer.shared.testing.InMemoryKeyValueStore
import de.vincentsberger.iptvplayer.shared.testing.testAppState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** „Wer schaut?“: eine Kachel je Profil, OK wechselt, Zurück lässt das Profil, wie es ist. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class ProfilePickerTest {

    // Android-Regel: Zurück muss über den Back-Dispatcher der Activity laufen, ein Tastendruck erreicht BackHandler nicht.
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var vm: AppState

    private fun show(active: String = "1") {
        val kv = InMemoryKeyValueStore()
        Storage(kv).apply { addProfile("Anna"); activeProfileId = active }
        vm = testAppState(kv = kv)
        leaveTouchMode()
        rule.setContent { AppTheme { TvChrome { if (vm.profileChoicePending) ProfilePickerScreen(vm) } } }
        rule.settle()
    }

    private fun press(key: Key) = rule.onNode(isFocused()).performKeyInput { pressKey(key) }.also { rule.waitForIdle() }

    @Test
    fun showsOneTilePerProfileWithInitialAndName() {
        show()
        rule.onNodeWithTag("profile:tile:1").assertExists()
        rule.onNodeWithTag("profile:tile:2").assertExists()
        assertTrue(rule.hasText("Ich") && rule.hasText("I"))
        assertTrue(rule.hasText("Anna") && rule.hasText("A"))
    }

    @Test
    fun initialFocusIsOnActiveProfile() {
        show(active = "2")
        rule.onNodeWithTag("profile:tile:2").assertIsFocused()
    }

    @Test
    fun okSwitchesProfileAndClosesPicker() {
        show()
        press(Key.DirectionRight)
        press(Key.DirectionCenter)
        assertEquals("2", vm.activeProfile.id)
        assertFalse(vm.profileChoicePending)
    }

    @Test
    fun backKeepsProfileAndClosesPicker() {
        show()
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.waitForIdle()
        assertEquals("1", vm.activeProfile.id)
        assertFalse(vm.profileChoicePending)
    }
}
