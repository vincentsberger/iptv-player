package de.vincentsberger.iptvplayer.app.ui

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import de.vincentsberger.iptvplayer.shared.Screen
import de.vincentsberger.iptvplayer.shared.depth

// Kurz und zielgerichtet: Bewegung zeigt Richtung und Zusammenhang, nie Selbstzweck. UI-Übergänge ≤ 320 ms.
internal val Smooth = CubicBezierEasing(0.2f, 0f, 0f, 1f)

/** Bildschirmwechsel: vorwärts leicht von rechts, zurück von links; zum Player nur Überblenden. [reduced]: sofort (Sparmodus). */
fun AnimatedContentTransitionScope<Screen>.screenTransition(reduced: Boolean = false): ContentTransform {
    if (reduced) return EnterTransition.None togetherWith ExitTransition.None
    if (targetState is Screen.Player || initialState is Screen.Player) {
        return fadeIn(tween(220)) togetherWith fadeOut(tween(160))
    }
    val dir = if (targetState.depth >= initialState.depth) 1 else -1
    return (fadeIn(tween(240, delayMillis = 60)) + slideInHorizontally(tween(320, easing = Smooth)) { dir * it / 14 }) togetherWith
        (fadeOut(tween(140)) + slideOutHorizontally(tween(320, easing = Smooth)) { -dir * it / 20 })
}

/** Tabwechsel: kurzes Überblenden mit kleinem Versatz von unten. [reduced]: sofort (Sparmodus). */
fun <T> AnimatedContentTransitionScope<T>.tabTransition(reduced: Boolean = false): ContentTransform =
    if (reduced) EnterTransition.None togetherWith ExitTransition.None
    else (fadeIn(tween(220, delayMillis = 40)) + slideInVertically(tween(280, easing = Smooth)) { 18 }) togetherWith fadeOut(tween(120))
