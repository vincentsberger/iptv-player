package de.vincentsberger.iptvplayer.desktop.ui

import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.onNodeWithContentDescription
import de.vincentsberger.iptvplayer.desktop.ScreenLayers
import de.vincentsberger.iptvplayer.shared.data.Item
import de.vincentsberger.iptvplayer.shared.data.Section
import de.vincentsberger.iptvplayer.shared.testing.SampleData
import de.vincentsberger.iptvplayer.shared.testing.testAppState
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import org.junit.Rule
import kotlin.test.Test
import kotlin.test.assertEquals

/** Anfangsfokus: kommt tatsächlich an (Tastatur sofort nutzbar) und ohne Compose-Warnung. */
class InitialFocusTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun loginFocusesServerFieldWithoutWarning() {
        val warnings = focusWarnings {
            rule.setContent { AppTheme { LoginScreen({}) } }
            rule.waitForIdle()
        }
        assertEquals(0, warnings, "FocusRequester-Warnungen")
        rule.onNodeWithTag("field:Server").assertIsFocused()
    }

    /** Serie ohne Folgen: Es gibt keinen Hauptknopf – ✕ bekommt den Fokus, ohne Warnung für den fehlenden Knopf. */
    @Test
    fun seriesWithoutEpisodesFocusesCloseWithoutWarning() {
        val app = testAppState(SampleData.http(mapOf("get_series_info" to """{"episodes":{}}""")))
        val warnings = focusWarnings {
            app.open(listOf(Item("200", "Babylon Berlin", null, "20", "", Section.SERIES)), 0)
            rule.setContent { AppTheme { ScreenLayers(app) { Text("player") } } }
            rule.waitForIdle()
        }
        assertEquals(0, warnings, "FocusRequester-Warnungen")
        rule.onNodeWithContentDescription("Schließen").assertIsFocused()
    }
}
