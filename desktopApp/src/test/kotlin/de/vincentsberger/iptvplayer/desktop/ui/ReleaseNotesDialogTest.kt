package de.vincentsberger.iptvplayer.desktop.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.pressKey
import de.vincentsberger.iptvplayer.shared.Changelog
import de.vincentsberger.iptvplayer.shared.ColorTheme
import de.vincentsberger.iptvplayer.shared.Device
import de.vincentsberger.iptvplayer.shared.state.ReleaseNotesView
import de.vincentsberger.iptvplayer.shared.testing.testAppState
import org.junit.Rule
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/** PC: „Was ist neu“, Versionsverlauf, kurzer Hinweis und „Über VistoPlayer“ in Einstellungen → App. */
class ReleaseNotesDialogTest {
    @get:Rule
    val rule = createComposeRule()

    private val entries = Changelog.parse(
        """
        ## 2.7.0 – 2026-12-10
        Kurzfassung der Version.
        ### PC (Windows/Linux)
        #### Neu
        - Nur am PC
        ### Fire TV / Android TV
        #### Neu
        - Nur am TV
        """.trimIndent(),
    )
    private var closed = 0

    private fun show(view: ReleaseNotesView) {
        rule.setContent { AppTheme(desktopPalette(ColorTheme.DEFAULT.palette)) { ReleaseNotesDialog(view, Device.PC) { closed++ } } }
        rule.waitForIdle()
    }

    @Test
    fun dialogShowsTitleAndOwnDevice() {
        show(ReleaseNotesView.WhatsNew(entries, since = "2.6.0"))
        rule.onNodeWithText("Neu in VistoPlayer 2.7.0").assertExists()
        rule.onNodeWithText("Nur am PC", substring = true).assertExists()
        rule.onNodeWithText("Nur am TV", substring = true).assertDoesNotExist()
        rule.onNodeWithTag("whatsnew:ok").performClick()
        assertEquals(1, closed)
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun escCloses() {
        show(ReleaseNotesView.History(entries))
        rule.onNodeWithTag("whatsnew:ok").performKeyInput { pressKey(Key.Escape) }
        assertEquals(1, closed)
    }

    @Test
    fun longHistoryKeepsButtonInSmallWindow() {
        val markdown = (30 downTo 1).joinToString("\n") { "## 2.$it.0 – 2026-11-01\n### PC (Windows/Linux)\n#### Neu\n- Punkt A\n- Punkt B" }
        rule.setContent {
            AppTheme(desktopPalette(ColorTheme.DEFAULT.palette)) {
                Box(Modifier.size(800.dp, 420.dp)) { ReleaseNotesDialog(ReleaseNotesView.History(Changelog.parse(markdown)), Device.PC) {} }
            }
        }
        rule.onNodeWithTag("whatsnew:ok").assertIsDisplayed()
    }

    @Test
    fun hintShowsText() {
        val text = "Aktualisiert auf 2.7.1 – Details unter Einstellungen → App"
        rule.setContent { AppTheme(desktopPalette(ColorTheme.DEFAULT.palette)) { ReleaseHint(text) { closed++ } } }
        rule.onNodeWithText("Aktualisiert auf 2.7.1", substring = true).assertExists()
        rule.onNodeWithTag("release-hint:close").performClick()
        assertEquals(1, closed)
    }

    @Test
    fun appSettingsShowAboutAndHistory() {
        val app = testAppState()
        rule.setContent {
            AppTheme(desktopPalette(app.colorTheme.palette)) { Column(Modifier.verticalScroll(rememberScrollState())) { AppSettings(app) } }
        }
        rule.onNodeWithText("Entwickelt von Vincent Simonsberger").performScrollTo().assertExists()
        rule.onNodeWithText("Media3", substring = true).assertDoesNotExist()
        rule.onNodeWithTag("settings:versions").performScrollTo().performClick()
        assertIs<ReleaseNotesView.History>(app.releaseNotesView)
    }
}
