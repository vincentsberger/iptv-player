package de.vincentsberger.iptvplayer.desktop.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals

/** Tooltips der Player-Knöpfe: erst nach einer Sekunde Verweilen, nie solange ein Menü offen ist. */
@OptIn(ExperimentalTestApi::class)
class CtrlButtonTooltipTest {

    private fun tooltipCountAfterHover(tooltips: Boolean, waitMs: Long): Int {
        var count = -1
        runDesktopComposeUiTest {
            setContent {
                AppTheme {
                    CompositionLocalProvider(LocalCtrlTooltips provides tooltips) {
                        Box(Modifier.padding(80.dp)) { CtrlButton(Icons.Rounded.Subtitles, "Ton & Untertitel", "T") {} }
                    }
                }
            }
            mainClock.autoAdvance = false
            onNodeWithContentDescription("Ton & Untertitel").performMouseInput { moveTo(center) }
            mainClock.advanceTimeBy(waitMs)
            waitForIdle()
            count = onAllNodesWithText("Ton & Untertitel (T)").fetchSemanticsNodes().size
        }
        return count
    }

    @Test
    fun tooltipWaitsAboutOneSecond() {
        assertEquals(0, tooltipCountAfterHover(tooltips = true, waitMs = 600), "nach 0,6 s noch kein Tooltip")
        assertEquals(1, tooltipCountAfterHover(tooltips = true, waitMs = 1_200), "nach 1,2 s steht er da")
    }

    @Test
    fun noTooltipWhileAMenuIsOpen() {
        assertEquals(0, tooltipCountAfterHover(tooltips = false, waitMs = 2_000))
    }
}
