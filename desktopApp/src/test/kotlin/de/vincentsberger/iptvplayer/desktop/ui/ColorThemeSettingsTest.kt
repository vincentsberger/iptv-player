package de.vincentsberger.iptvplayer.desktop.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import de.vincentsberger.iptvplayer.shared.ColorTheme
import de.vincentsberger.iptvplayer.shared.testing.testAppState
import org.junit.Rule
import kotlin.test.Test
import kotlin.test.assertEquals

/** Farbthema in den Einstellungen wählen – und die PC-Palette folgt dem gewählten Thema. */
class ColorThemeSettingsTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun choosingThemeAppliesIt() {
        val app = testAppState()
        rule.setContent { AppTheme(desktopPalette(app.colorTheme.palette)) { HomeScreen(app) } }
        rule.onNode(hasText("Einstellungen") and hasClickAction()).performClick()
        rule.waitForIdle()
        rule.onNode(hasTestTag("setting:theme:NACHTBLAU")).performScrollTo().performClick()
        rule.waitForIdle()
        assertEquals(ColorTheme.NACHTBLAU, app.colorTheme)
    }

    @Test
    fun paletteFollowsTheme() {
        val p = desktopPalette(ColorTheme.OLED.palette)
        assertEquals(Color(0xFF000000), p.bg)
        assertEquals(Color(0xFF000000), p.bgDeep)
        assertEquals(Color(ColorTheme.OLED.palette.focusBg), p.focusBg)
    }
}
