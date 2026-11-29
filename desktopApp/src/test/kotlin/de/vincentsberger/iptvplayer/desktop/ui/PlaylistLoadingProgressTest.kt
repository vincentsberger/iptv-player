package de.vincentsberger.iptvplayer.desktop.ui

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import de.vincentsberger.iptvplayer.shared.SectionState
import de.vincentsberger.iptvplayer.shared.data.Item
import de.vincentsberger.iptvplayer.shared.data.LoadPhase
import de.vincentsberger.iptvplayer.shared.data.Section
import org.junit.Rule
import kotlin.test.Test

/** Ladebildschirm: je Bereich, was gerade passiert und wie weit es ist; darüber der Gesamtstand. */
class PlaylistLoadingProgressTest {

    @get:Rule
    val rule = createComposeRule()

    private val live = List(3) { Item("$it", "Sender $it", null, "1", "http://x/$it.ts", Section.LIVE) }

    @Test
    fun showsDoneReceivingAndWaitingSections() {
        val sections = mapOf(
            Section.LIVE to SectionState(items = live),
            Section.MOVIES to SectionState(loading = true, progress = LoadPhase.Receiving(12_400, wholePlaylist = false)),
            Section.SERIES to null,
        )
        rule.setContent { AppTheme { PlaylistLoadingView(sections) } }
        rule.onNodeWithText("Filme werden gesucht").assertExists()
        rule.onNodeWithText("3 Sender").assertExists()
        rule.onNodeWithText("12.400 Einträge empfangen …").assertExists()
        rule.onNodeWithText("wartet").assertExists()
        rule.onNodeWithText("Gesamt").assertExists()
        rule.onNodeWithText("33 %").assertExists()
    }
}
