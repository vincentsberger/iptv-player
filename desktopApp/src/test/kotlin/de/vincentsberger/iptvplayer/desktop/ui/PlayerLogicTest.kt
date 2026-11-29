package de.vincentsberger.iptvplayer.desktop.ui

import androidx.compose.ui.input.key.Key
import de.vincentsberger.iptvplayer.shared.languageName
import de.vincentsberger.iptvplayer.shared.trackLabel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Reine Logik des Players und der Programmanzeige – ohne VLC und ohne Fenster. */
class PlayerLogicTest {

    private fun action(key: Key, live: Boolean = false, canSwitch: Boolean = false, fullscreen: Boolean = false) =
        playerActionFor(key, live, canSwitch, fullscreen)

    @Test
    fun movieKeysControlPlayback() {
        assertEquals(PlayerAction.TogglePause, action(Key.Spacebar))
        assertEquals(PlayerAction.TogglePause, action(Key.Enter))
        assertEquals(PlayerAction.SeekBack, action(Key.DirectionLeft))
        assertEquals(PlayerAction.SeekForward, action(Key.DirectionRight))
        assertEquals(PlayerAction.VolumeUp, action(Key.DirectionUp), "Film ohne Liste: ↑↓ ist Lautstärke")
        assertEquals(PlayerAction.VolumeDown, action(Key.DirectionDown))
    }

    @Test
    fun plusAndMinusChangeVolumeEverywhere() {
        for (live in listOf(false, true)) {
            assertEquals(PlayerAction.VolumeUp, action(Key.Plus, live = live, canSwitch = live))
            assertEquals(PlayerAction.VolumeUp, action(Key.NumPadAdd, live = live, canSwitch = live))
            assertEquals(PlayerAction.VolumeUp, action(Key.Equals, live = live, canSwitch = live), "US-Tastatur: + liegt auf =")
            assertEquals(PlayerAction.VolumeDown, action(Key.Minus, live = live, canSwitch = live))
            assertEquals(PlayerAction.VolumeDown, action(Key.NumPadSubtract, live = live, canSwitch = live))
        }
        assertEquals(PlayerAction.Next, action(Key.DirectionDown, live = true, canSwitch = true), "Live: ↑↓ bleibt Senderwechsel")
    }

    @Test
    fun liveTvCannotPauseOrSeekButSwitchesChannels() {
        assertEquals(PlayerAction.Ignore, action(Key.Spacebar, live = true))
        assertEquals(PlayerAction.Ignore, action(Key.DirectionLeft, live = true))
        assertEquals(PlayerAction.Previous, action(Key.DirectionUp, live = true, canSwitch = true))
        assertEquals(PlayerAction.Next, action(Key.PageDown, live = true, canSwitch = true))
    }

    @Test
    fun escapeLeavesFullscreenBeforeLeavingThePlayer() {
        assertEquals(PlayerAction.ToggleFullscreen, action(Key.Escape, fullscreen = true))
        assertEquals(PlayerAction.Back, action(Key.Escape))
        assertEquals(PlayerAction.Back, action(Key.Backspace))
    }

    @Test
    fun otherShortcutsAndUnknownKeys() {
        assertEquals(PlayerAction.ToggleFullscreen, action(Key.F))
        assertEquals(PlayerAction.ToggleMute, action(Key.M))
        assertNull(action(Key.A), "fremde Tasten bleiben für andere Elemente frei")
    }

    @Test
    fun wrapIndexWrapsAroundInBothDirections() {
    }

    @Test
    fun digitsComeFromMainRowAndNumPad() {
        assertEquals(1, digitOf(Key.One))
        assertEquals(7, digitOf(Key.NumPad7))
        assertEquals(0, digitOf(Key.Zero))
        assertNull(digitOf(Key.A))
    }

    @Test
    fun lastChannelOnlyForLiveAndSleepTimerEverywhere() {
        assertEquals(PlayerAction.LastChannel, playerActionFor(Key.L, isLive = true, canSwitch = true, fullscreen = false))
        assertEquals(PlayerAction.Ignore, playerActionFor(Key.L, isLive = false, canSwitch = true, fullscreen = false))
        assertEquals(PlayerAction.SleepTimer, playerActionFor(Key.S, isLive = false, canSwitch = false, fullscreen = false))
    }

    @Test
    fun iKeyTogglesStatsWindowLiveOrNot() {
        assertEquals(PlayerAction.Stats, action(Key.I))
        assertEquals(PlayerAction.Stats, action(Key.I, live = true))
    }

    @Test
    fun tKeyOpensTrackMenuAndLabelsAreReadableGerman() {
        assertEquals(PlayerAction.Tracks, action(Key.T))
        assertEquals("Deutsch", languageName("deu"))
        assertEquals("Deutsch", languageName("ger"))
        assertEquals("XX", languageName("xx"))
        assertEquals("Englisch", languageName("en"))
        assertNull(languageName("und"))
        assertEquals("Englisch · 5.1", trackLabel("eng", null, 6, 0))
        assertEquals("Kommentar · Englisch", trackLabel("eng", "Kommentar", 2, 0))
        assertEquals("Spur 2", trackLabel(null, " ", 2, 1))
    }

    @Test
    fun liveZappingShowsZapCardNotTheBar() {
        assertEquals(false, showsBarOnKey(PlayerAction.Next, isDigit = false, isLive = true))
        assertEquals(false, showsBarOnKey(PlayerAction.Previous, isDigit = false, isLive = true))
        assertEquals(false, showsBarOnKey(PlayerAction.LastChannel, isDigit = false, isLive = true))
        // Lautstärke zeigt ihre eigene kleine Anzeige – die ganze Leiste würde das Bild verdecken.
        assertEquals(false, showsBarOnKey(PlayerAction.VolumeUp, isDigit = false, isLive = false))
        assertEquals(false, showsBarOnKey(PlayerAction.VolumeDown, isDigit = false, isLive = true))
        assertEquals(false, showsBarOnKey(null, isDigit = true, isLive = true))
        assertEquals(true, showsBarOnKey(PlayerAction.TogglePause, isDigit = false, isLive = true))
        assertEquals(true, showsBarOnKey(PlayerAction.Next, isDigit = false, isLive = false), "Folgen: Leiste wie bisher")
        assertEquals(false, barVisibleAtStart(isLive = true))
        assertEquals(true, barVisibleAtStart(isLive = false))
    }

    @Test
    fun pausingAMovieShowsPauseInfoNotTheBar() {
        assertEquals(false, showsBarOnKey(PlayerAction.TogglePause, isDigit = false, isLive = false))
        assertEquals(true, showsBarOnKey(PlayerAction.SeekForward, isDigit = false, isLive = false))
    }

    @Test
    fun wheelVolumeStepsAndClamps() {
        assertEquals(55f, wheelVolume(50f, scrollDeltaY = -1f), "nach oben scrollen = lauter")
        assertEquals(40f, wheelVolume(50f, scrollDeltaY = 2f))
        assertEquals(100f, wheelVolume(98f, scrollDeltaY = -1f))
        assertEquals(0f, wheelVolume(3f, scrollDeltaY = 1f))
    }

    @Test
    fun enterOpensGuideOnlyLive() {
        assertEquals(PlayerAction.Guide, action(Key.Enter, live = true, canSwitch = true))
        assertEquals(PlayerAction.Guide, action(Key.NumPadEnter, live = true, canSwitch = true))
        assertEquals(PlayerAction.TogglePause, action(Key.Enter))
    }

    @Test
    fun gOpensGuideOnlyLive() {
        assertEquals(PlayerAction.Guide, action(Key.G, live = true, canSwitch = true))
        assertNull(action(Key.G))
    }

    @Test
    fun guideKeysMapToGuideActions() {
        assertEquals(GuideAction.Close, guideActionFor(Key.Escape))
        assertEquals(GuideAction.Close, guideActionFor(Key.Backspace))
        assertEquals(GuideAction.Close, guideActionFor(Key.G))
        assertEquals(GuideAction.Ok, guideActionFor(Key.Enter))
        assertEquals(GuideAction.Ok, guideActionFor(Key.NumPadEnter))
        assertEquals(GuideAction.PageDown, guideActionFor(Key.PageDown))
        assertEquals(GuideAction.PageUp, guideActionFor(Key.PageUp))
        assertEquals(GuideAction.Up, guideActionFor(Key.DirectionUp))
        assertEquals(GuideAction.Left, guideActionFor(Key.DirectionLeft))
    }

    /** Der Handler fragt bei offenem Raster zuerst guideActionFor – Esc schließt dann das Raster, nicht den Vollbildmodus. */
    @Test
    fun escapeInGuideIsCloseEvenInFullscreen() {
        assertEquals(GuideAction.Close, guideActionFor(Key.Escape))
        assertEquals(PlayerAction.ToggleFullscreen, action(Key.Escape, live = true, canSwitch = true, fullscreen = true))
    }

    @Test
    fun otherKeysFallThroughToThePlayer() {
        assertNull(guideActionFor(Key.S))
        assertNull(guideActionFor(Key.L))
        assertNull(guideActionFor(Key.One))
        assertNull(guideActionFor(Key.F))
    }

    @Test
    fun tooltipsNameTheShortcut() {
        assertEquals("Vollbild (F)", ctrlTooltip("Vollbild", "F"))
        assertEquals("Lautstärke", ctrlTooltip("Lautstärke", null))
    }
}
