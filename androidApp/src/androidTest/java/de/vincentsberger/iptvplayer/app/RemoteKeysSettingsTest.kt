package de.vincentsberger.iptvplayer.app

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.vincentsberger.iptvplayer.app.ui.AppTheme
import de.vincentsberger.iptvplayer.app.ui.HomeScreen
import de.vincentsberger.iptvplayer.app.ui.TvChrome
import de.vincentsberger.iptvplayer.shared.Tab
import de.vincentsberger.iptvplayer.shared.testing.testAppState
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Abschnitt „Fernbedienung“ in den Einstellungen: Übersicht der Tasten für Live TV, Filme/Serien und überall. */
@RunWith(AndroidJUnit4::class)
class RemoteKeysSettingsTest {

    @get:Rule val rule = createComposeRule()

    @Test
    fun showsPlayerAndBrowseKeys() {
        val vm = testAppState().also { it.skipProfileChoice() }
        vm.selectTab(Tab.SETTINGS)
        leaveTouchMode()
        rule.setContent { AppTheme { TvChrome { HomeScreen(vm) } } }
        rule.settle()
        rule.onNodeWithTag("settings:remote-keys").performScrollTo()
        rule.settle()
        listOf("FERNBEDIENUNG", "Senderliste mit Programm", "Letzter Sender", "Kontextmenü (Favorit, Kategorie ausblenden …)", "Spulen (halten = schneller)")
            .forEach { assertTrue("fehlt: $it", rule.hasText(it)) }
    }
}
