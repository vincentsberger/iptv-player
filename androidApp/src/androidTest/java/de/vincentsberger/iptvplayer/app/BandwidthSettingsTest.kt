package de.vincentsberger.iptvplayer.app

import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.vincentsberger.iptvplayer.app.ui.AppTheme
import de.vincentsberger.iptvplayer.app.ui.HomeScreen
import de.vincentsberger.iptvplayer.app.ui.TvChrome
import de.vincentsberger.iptvplayer.shared.AppState
import de.vincentsberger.iptvplayer.shared.Tab
import de.vincentsberger.iptvplayer.shared.testing.testAppState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Einstellung „Bandbreite begrenzen“ (Spec 2026-11-29-bandwidth-design): OK schaltet Aus → 10 → 20 → 30 → Aus. */
@RunWith(AndroidJUnit4::class)
class BandwidthSettingsTest {

    @get:Rule val rule = createComposeRule()
    private lateinit var vm: AppState

    private fun show() {
        vm = testAppState().also { it.skipProfileChoice() }
        vm.selectTab(Tab.SETTINGS)
        leaveTouchMode()
        rule.setContent { AppTheme { TvChrome { HomeScreen(vm) } } }
        rule.settle()
        rule.onNodeWithTag("setting:bandwidth").performScrollTo()
    }

    @Test
    fun cyclesThroughLimits() {
        show()
        rule.onNodeWithTag("setting:bandwidth").assertTextContains("Aus", substring = true)
        listOf(10, 20, 30, 0).forEach { expected ->
            rule.onNodeWithTag("setting:bandwidth").select()
            rule.settle()
            assertEquals(expected, vm.bandwidthLimitMbps)
        }
        vm.bandwidthLimitMbps = 10
        rule.settle()
        rule.onNodeWithTag("setting:bandwidth").assertTextContains("10 Mbit/s", substring = true)
    }

    @Test
    fun showsHint() {
        show()
        assertTrue(rule.hasText("Gilt für Filme, Serien und Downloads. Liegt die Grenze unter der Bitrate eines Films, ruckelt er."))
    }
}
