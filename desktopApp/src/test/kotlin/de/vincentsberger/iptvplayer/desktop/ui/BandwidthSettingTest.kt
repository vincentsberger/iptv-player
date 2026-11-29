package de.vincentsberger.iptvplayer.desktop.ui

import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import de.vincentsberger.iptvplayer.shared.testing.testAppState
import org.junit.Rule
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** „Bandbreite begrenzen“ in den PC-Einstellungen (Spec 2026-11-29-bandwidth-design). */
class BandwidthSettingTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun choosingLimitStoresItAndShowsHint() {
        val app = testAppState()
        rule.setContent { AppTheme(desktopPalette(app.colorTheme.palette)) { HomeScreen(app) } }
        rule.onNode(hasText("Einstellungen") and hasClickAction()).performClick()
        rule.waitForIdle()
        rule.onNode(hasTestTag("setting:bandwidth:20")).performScrollTo().performClick()
        rule.waitForIdle()
        assertEquals(20, app.bandwidthLimitMbps)
        val hint = "Gilt für Filme, Serien und Downloads. Liegt die Grenze unter der Bitrate eines Films, ruckelt er."
        assertTrue(rule.onAllNodesWithText(hint).fetchSemanticsNodes().isNotEmpty())
    }
}
