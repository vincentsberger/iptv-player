package de.vincentsberger.iptvplayer.app

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.requestFocus
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.vincentsberger.iptvplayer.app.ui.AppTheme
import de.vincentsberger.iptvplayer.app.ui.HomeScreen
import de.vincentsberger.iptvplayer.app.ui.TvChrome
import de.vincentsberger.iptvplayer.shared.AppState
import de.vincentsberger.iptvplayer.shared.Tab
import de.vincentsberger.iptvplayer.shared.UpdatePlatform
import de.vincentsberger.iptvplayer.shared.testing.FakeHttp
import de.vincentsberger.iptvplayer.shared.testing.SampleData
import de.vincentsberger.iptvplayer.shared.testing.testAppState
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Knöpfe, die nach dem Drücken ihren Text wechseln, behalten den Fokus. Wird stattdessen ein anderer Knopf
 * eingesetzt, fällt der Fokus auf die Seitenleiste und man muss erst wieder nach rechts.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class FocusAfterActionTest {

    @get:Rule val rule = createComposeRule()

    private lateinit var vm: AppState

    private val newerRelease = """{"tag_name":"v99.0.0","html_url":"https://example.org/v99.0.0","assets":[
        {"name":"IPTV-Player-99.0.0.apk","browser_download_url":"https://example.org/99.apk"}]}"""

    private fun showSettings() {
        vm = testAppState().also { it.skipProfileChoice() }
        vm.selectTab(Tab.SETTINGS)
        leaveTouchMode()
        rule.setContent { AppTheme { TvChrome { HomeScreen(vm) } } }
        rule.settle()
    }

    @Test
    fun removeProviderAsksWithoutLosingFocus() {
        showSettings()
        rule.onNodeWithTag("settings:logout").requestFocus().select()
        rule.settle()
        rule.onNodeWithTag("settings:logout").assertIsFocused().assertTextContains("Wirklich entfernen?", substring = true)
    }

    /** Der Knopf fragt GitHub direkt; der Test liefert das Ergebnis über eine Attrappe – der Knopf wechselt genauso. */
    @Test
    fun foundUpdateKeepsFocusOnButton() {
        showSettings()
        rule.onNodeWithTag("update:check").requestFocus()
        rule.settle()
        val newer = FakeHttp { url -> if ("releases/latest" in url) newerRelease else SampleData.respond(url) }
        runBlocking { vm.checkForUpdate("0.0.1", UpdatePlatform.ANDROID, force = true, http = newer) }
        rule.settle()
        rule.onNode(isFocused()).assertTextContains("Auf Version 99.0.0 aktualisieren", substring = true)
    }
}
