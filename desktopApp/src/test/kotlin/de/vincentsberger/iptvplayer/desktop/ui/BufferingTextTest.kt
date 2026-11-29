package de.vincentsberger.iptvplayer.desktop.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import org.junit.Rule
import kotlin.test.Test

/** Unter jedem Lade-Kreisel im Player steht, worauf er wartet. */
class BufferingTextTest {

    @get:Rule
    val rule = createComposeRule()

    @Test
    fun firstPictureAndRebufferingAreLabelled() {
        var picture by mutableStateOf(true) // altes Bild steht noch
        rule.setContent { AppTheme { BufferingOverlay(titleKey = 1, hasPicture = picture, visible = true, reconnecting = false) } }
        rule.onNodeWithText("Stream wird geladen …").assertExists()
        picture = false; rule.waitForIdle()
        picture = true; rule.waitForIdle() // erstes Bild des neuen Titels
        rule.onNodeWithText("Puffert …").assertExists()
    }

    @Test
    fun searchSpinnerIsLabelled() {
        rule.setContent { AppTheme { Spinner("Suche läuft …") } }
        rule.onNodeWithText("Suche läuft …").assertExists()
    }
}
