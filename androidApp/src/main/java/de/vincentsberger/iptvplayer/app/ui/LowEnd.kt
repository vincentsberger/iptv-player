package de.vincentsberger.iptvplayer.app.ui

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Schwaches Gerät → Sparmodus: Fokus ohne Vergrößerung, ruhiger Hintergrund, keine Dauer-Animationen.
 * Ändert sich zur Laufzeit nie, daher `static` (kein Nachverfolgen je Leser). Standard `false` für Tests und Vorschau.
 */
val LocalLowEndDevice = staticCompositionLocalOf { false }
