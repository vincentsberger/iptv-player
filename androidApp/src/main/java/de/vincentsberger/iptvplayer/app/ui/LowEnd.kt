package de.vincentsberger.iptvplayer.app.ui

import android.provider.Settings
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.ClickableSurfaceScale

/**
 * Schwaches Gerät → Sparmodus: Fokus ohne Vergrößerung, ruhiger Hintergrund, keine Dauer-Animationen.
 * Ändert sich zur Laufzeit nie, daher `static` (kein Nachverfolgen je Leser). Standard `false` für Tests und Vorschau.
 */
val LocalLowEndDevice = staticCompositionLocalOf { false }

/** Vergrößerung beim Fokus – im Sparmodus keine (Rahmen und Farbe zeigen den Fokus weiterhin). */
@Composable
@ReadOnlyComposable
fun tvScale(focused: Float): ClickableSurfaceScale =
    ClickableSurfaceDefaults.scale(focusedScale = if (LocalLowEndDevice.current) 1f else focused)

/** Übergang für `animate*AsState`: im Sparmodus springt der Wert sofort, sonst [normal]. */
@Composable
@ReadOnlyComposable
fun <T> motionSpec(normal: FiniteAnimationSpec<T> = spring()): FiniteAnimationSpec<T> = if (LocalLowEndDevice.current) snap() else normal

/** Bewegung sparen: Sparmodus oder „Animationen aus“ (Entwickleroptionen / Barrierefreiheit). */
@Composable
fun reducedMotion(): Boolean {
    if (LocalLowEndDevice.current) return true
    val resolver = LocalContext.current.contentResolver
    return remember(resolver) { Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
}
