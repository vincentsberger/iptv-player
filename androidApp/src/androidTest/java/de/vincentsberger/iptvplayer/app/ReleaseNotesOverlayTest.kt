package de.vincentsberger.iptvplayer.app

import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import de.vincentsberger.iptvplayer.app.ui.AppTheme
import de.vincentsberger.iptvplayer.app.ui.ReleaseNotesOverlay
import de.vincentsberger.iptvplayer.app.ui.TvButton
import de.vincentsberger.iptvplayer.app.ui.TvChrome
import de.vincentsberger.iptvplayer.shared.Changelog
import de.vincentsberger.iptvplayer.shared.Device
import de.vincentsberger.iptvplayer.shared.Palette
import de.vincentsberger.iptvplayer.shared.state.ReleaseNotesView
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlinx.coroutines.delay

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
        press(KeyEvent.KEYCODE_BACK)
        assertEquals(1, closed)
    }

    /** Taste wie von der Fernbedienung: geht an das Fenster mit dem Fokus, nicht an einen bestimmten Knoten. */
    private fun press(code: Int) {
        InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(code)
        rule.settle()
    }

    @Test
    fun screenBelowCannotTakeFocus() {
        // Wie Startseite/Ladebildschirm: holt sich den Fokus kurz nach dem Erscheinen. OK muss trotzdem den Dialog schließen.
        var below = 0
        leaveTouchMode()
        rule.setContent {
            AppTheme(Palette.Brand) {
                TvChrome {
                    Box {
                        val grab = remember { FocusRequester() }
                        LaunchedEffect(Unit) { delay(300); runCatching { grab.requestFocus() } }
                        TvButton("Darunter", Modifier.focusRequester(grab).testTag("below")) { below++ }
                        ReleaseNotesOverlay(ReleaseNotesView.WhatsNew(listOf(entries[0]), since = "2.6.0"), Device.TV) { closed++ }
                    }
                }
            }
        }
        rule.settle()
        rule.mainClock.advanceTimeBy(500)
        rule.settle()
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(0, below)
        assertEquals(1, closed)
    }

    @Test
    fun longHistoryKeepsCloseButtonOnScreen() {
        val markdown = (30 downTo 1).joinToString("\n") { "## 2.$it.0 – 2026-11-01\n### Fire TV / Android TV\n#### Neu\n- Punkt A\n- Punkt B\n- Punkt C" }
        show(ReleaseNotesView.History(Changelog.parse(markdown)))
        rule.onNodeWithTag("whatsnew:ok").assertIsDisplayed()
    }

    @Test
    fun historyShowsAllVersions() {
        show(ReleaseNotesView.History(entries))
        rule.onNodeWithText("Versionsverlauf").assertExists()
        rule.onNodeWithText("2.6.0", substring = true).assertExists()
        rule.onNodeWithText("Keine Änderungen für dieses Gerät").assertExists()
    }
}
