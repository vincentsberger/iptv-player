package de.vincentsberger.iptvplayer.desktop.ui

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import de.vincentsberger.iptvplayer.shared.player.stats.ConnectionQuality
import de.vincentsberger.iptvplayer.shared.player.stats.EngineStats
import de.vincentsberger.iptvplayer.shared.player.stats.PlaybackStats
import org.junit.Rule
import kotlin.test.Test
import kotlin.test.assertEquals

/** Statistik-Fenster: der liefernde Server und, nach einer Weiterleitung, woher sie kam. */
class StatsServerTest {

    @get:Rule
    val rule = createComposeRule()

    private fun stats(server: String, from: String?) =
        PlaybackStats(ConnectionQuality.GOOD, emptyList(), 0, 0, null, EngineStats(), "MPEG-TS", "1/1", server, from)

    @Test
    fun showsDeliveringServerAndRedirectSource() {
        rule.setContent { AppTheme { StatsPanel(stats("edge7.cdn.net", "portal.tv:8080"), onClose = {}) } }
        rule.onNodeWithText("edge7.cdn.net").assertExists()
        rule.onNodeWithText("weitergeleitet von portal.tv:8080").assertExists()
    }

    @Test
    fun noRedirectLineWithoutRedirect() {
        rule.setContent { AppTheme { StatsPanel(stats("portal.tv:8080", null), onClose = {}) } }
        rule.onNodeWithText("portal.tv:8080").assertExists()
        assertEquals(0, rule.onAllNodesWithText("weitergeleitet", substring = true).fetchSemanticsNodes().size)
    }
}
