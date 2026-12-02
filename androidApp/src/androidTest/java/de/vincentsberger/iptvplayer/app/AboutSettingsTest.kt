package de.vincentsberger.iptvplayer.app

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.vincentsberger.iptvplayer.app.ui.AboutSettings
import de.vincentsberger.iptvplayer.app.ui.AppTheme
import de.vincentsberger.iptvplayer.app.ui.HomeScreen
import de.vincentsberger.iptvplayer.app.ui.TvChrome
import de.vincentsberger.iptvplayer.shared.Tab
import de.vincentsberger.iptvplayer.shared.state.ReleaseNotesView
import de.vincentsberger.iptvplayer.shared.testing.testAppState
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Einstellungen → App → „Über VistoPlayer“: Entwickler, Links als QR-Code (der Fernseher hat keinen Browser), Lizenzen. */
@RunWith(AndroidJUnit4::class)
class AboutSettingsTest {

    @get:Rule val rule = createComposeRule()

    private fun show() {
        val vm = testAppState()
        vm.selectTab(Tab.SETTINGS)
        leaveTouchMode()
        rule.setContent { AppTheme(vm.colorTheme.palette) { TvChrome { HomeScreen(vm) } } }
        rule.settle()
    }

    @Test
    fun aboutShowsDeveloper() {
        show()
        rule.onNodeWithText("Entwickelt von Vincent Simonsberger").performScrollTo().assertExists()
    }

    @Test
    fun linkShowsQrCode() {
        show()
        rule.onNodeWithTag("about:link:source").performScrollTo().select()
        rule.settle()
        rule.onNodeWithTag("about:qr").assertExists()
    }

    @Test
    fun licensesListMedia3() {
        show()
        rule.onNodeWithTag("about:licenses").performScrollTo().select()
        rule.settle()
        rule.onNodeWithText("Media3 ExoPlayer", substring = true).performScrollTo().assertExists()
    }

    /** Auch in Store-Fassungen (ohne Update-Bereich) erreichbar – deshalb in „Über“. */
    @Test
    fun versionHistoryInAbout() {
        val vm = testAppState()
        leaveTouchMode()
        rule.setContent { AppTheme(vm.colorTheme.palette) { TvChrome { AboutSettings(vm) } } }
        rule.settle()
        rule.onNodeWithTag("settings:versions").select()
        assertTrue(vm.releaseNotesView is ReleaseNotesView.History)
    }
}
