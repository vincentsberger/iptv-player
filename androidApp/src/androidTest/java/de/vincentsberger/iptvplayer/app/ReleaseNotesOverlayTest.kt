package de.vincentsberger.iptvplayer.app

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.vincentsberger.iptvplayer.app.ui.AppTheme
import de.vincentsberger.iptvplayer.app.ui.ReleaseNotesOverlay
import de.vincentsberger.iptvplayer.app.ui.TvChrome
import de.vincentsberger.iptvplayer.shared.Changelog
import de.vincentsberger.iptvplayer.shared.Device
import de.vincentsberger.iptvplayer.shared.Palette
import de.vincentsberger.iptvplayer.shared.state.ReleaseNotesView
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** „Was ist neu“ nach dem Update und Versionsverlauf: Inhalt fürs eigene Gerät, OK und Zurück schließen. */
@RunWith(AndroidJUnit4::class)
class ReleaseNotesOverlayTest {

    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val entries = Changelog.parse(
        """
        ## 2.7.0 – 2026-12-10
        Kurzfassung der Version.
        ### Fire TV / Android TV
        #### Neu
        - Was ist neu nach dem Update
        ## 2.6.0 – 2026-11-01
        ### PC (Windows/Linux)
        #### Neu
        - Nur am PC
        """.trimIndent(),
    )
    private var closed = 0

    private fun show(view: ReleaseNotesView) {
        leaveTouchMode()
        rule.setContent { AppTheme(Palette.Brand) { TvChrome { ReleaseNotesOverlay(view, Device.TV) { closed++ } } } }
        rule.settle()
    }

    @Test
    fun whatsNewShowsTitleAndFocusesOk() {
        show(ReleaseNotesView.WhatsNew(listOf(entries[0]), since = "2.6.0"))
        rule.onNodeWithText("Neu in VistoPlayer 2.7.0").assertExists()
        rule.onNodeWithText("Kurzfassung der Version.").assertExists()
        rule.onNodeWithText("Was ist neu nach dem Update", substring = true).assertExists()
        rule.onNodeWithTag("whatsnew:ok").assertIsFocused()
    }

    @Test
    fun okCloses() {
        show(ReleaseNotesView.WhatsNew(listOf(entries[0]), since = "2.6.0"))
        rule.onNodeWithTag("whatsnew:ok").select()
        assertEquals(1, closed)
    }

    @Test
    fun backCloses() {
        show(ReleaseNotesView.WhatsNew(listOf(entries[0]), since = "2.6.0"))
        rule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        rule.settle()
        assertEquals(1, closed)
    }

    @Test
    fun historyShowsAllVersions() {
        show(ReleaseNotesView.History(entries))
        rule.onNodeWithText("Versionsverlauf").assertExists()
        rule.onNodeWithText("2.6.0", substring = true).assertExists()
        rule.onNodeWithText("Keine Änderungen für dieses Gerät").assertExists()
    }
}
