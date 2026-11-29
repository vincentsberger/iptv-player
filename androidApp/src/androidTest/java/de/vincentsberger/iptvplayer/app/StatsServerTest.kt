package de.vincentsberger.iptvplayer.app

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.vincentsberger.iptvplayer.app.ui.AppTheme
import de.vincentsberger.iptvplayer.app.ui.StatsPanel
import de.vincentsberger.iptvplayer.shared.player.stats.ConnectionQuality
import de.vincentsberger.iptvplayer.shared.player.stats.EngineStats
import de.vincentsberger.iptvplayer.shared.player.stats.PlaybackStats
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Statistik auf dem TV: der liefernde Server und, nach einer Weiterleitung, woher sie kam. */
@RunWith(AndroidJUnit4::class)
class StatsServerTest {

    @get:Rule val rule = createComposeRule()

    private fun stats(server: String, from: String?) =
        PlaybackStats(ConnectionQuality.GOOD, emptyList(), 0, 0, null, EngineStats(), "MPEG-TS", "1/1", server, from)

    @Test
    fun showsDeliveringServerAndRedirectSource() {
        rule.setContent { AppTheme { StatsPanel(stats("edge7.cdn.net", "portal.tv:8080")) } }
        rule.onNodeWithText("edge7.cdn.net").assertExists()
        rule.onNodeWithText("weitergeleitet von portal.tv:8080").assertExists()
    }

    @Test
    fun noRedirectLineWithoutRedirect() {
        rule.setContent { AppTheme { StatsPanel(stats("portal.tv:8080", null)) } }
        assertEquals(0, rule.onAllNodesWithText("weitergeleitet", substring = true).fetchSemanticsNodes().size)
    }
}
