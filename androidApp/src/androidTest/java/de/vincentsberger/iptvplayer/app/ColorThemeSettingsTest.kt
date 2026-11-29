package de.vincentsberger.iptvplayer.app

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.vincentsberger.iptvplayer.app.ui.AppTheme
import de.vincentsberger.iptvplayer.app.ui.HomeScreen
import de.vincentsberger.iptvplayer.app.ui.TvChrome
import de.vincentsberger.iptvplayer.shared.AppState
import de.vincentsberger.iptvplayer.shared.ColorTheme
import de.vincentsberger.iptvplayer.shared.Tab
import de.vincentsberger.iptvplayer.shared.testing.testAppState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Farbthema in den Einstellungen wählen: wirkt sofort, der Fokus bleibt auf dem gewählten Knopf. */
@RunWith(AndroidJUnit4::class)
class ColorThemeSettingsTest {

    @get:Rule val rule = createComposeRule()

    private lateinit var vm: AppState

    private fun show() {
        vm = testAppState()
        vm.selectTab(Tab.SETTINGS)
        leaveTouchMode()
        rule.setContent { AppTheme(vm.colorTheme.palette) { TvChrome { HomeScreen(vm) } } }
        rule.settle()
    }

    @Test
    fun choosingThemeAppliesIt() {
        show()
        rule.onNodeWithTag("setting:theme:SCHIEFER").performScrollTo().select()
        rule.settle()
        assertEquals(ColorTheme.SCHIEFER, vm.colorTheme)
        rule.onNodeWithTag("setting:theme:SCHIEFER").assertTextContains("✓", substring = true)
    }

    @Test
    fun choosingThemeKeepsFocus() {
        show()
        val button = rule.onNodeWithTag("setting:theme:SCHIEFER").performScrollTo()
        button.performSemanticsAction(SemanticsActions.RequestFocus)
        rule.settle()
        button.select()
        rule.settle()
        rule.onNodeWithTag("setting:theme:SCHIEFER").assertIsFocused()
    }
}
