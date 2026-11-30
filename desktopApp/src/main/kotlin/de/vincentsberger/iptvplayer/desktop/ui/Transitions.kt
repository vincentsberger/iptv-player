package de.vincentsberger.iptvplayer.desktop.ui

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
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

/**
 * Bildschirmwechsel: vorwärts leicht von rechts, zurück von links; zum Player nur Überblenden.
 * Alt und neu blenden gleichzeitig (ohne Verzögerung) – eine Lücke, in der beide fast durchsichtig sind, wirkt wie
 * ein Flackern. Der feste Anthrazit-Grund in Main.kt sorgt dafür, dass dabei nichts Helles durchscheint.
 */
fun AnimatedContentTransitionScope<Screen>.screenTransition(): ContentTransform {
    if (targetState is Screen.Player || initialState is Screen.Player) {
        return fadeIn(tween(280, easing = Smooth)) togetherWith fadeOut(tween(280, easing = Smooth))
    }
    val dir = if (targetState.depth >= initialState.depth) 1 else -1
    return (fadeIn(tween(280, easing = Smooth)) + slideInHorizontally(tween(320, easing = Smooth)) { dir * it / 24 }) togetherWith
        (fadeOut(tween(220, easing = Smooth)) + slideOutHorizontally(tween(320, easing = Smooth)) { -dir * it / 32 })
}

/** Tabwechsel: weiches Überblenden mit kleinem Versatz von unten, alt und neu gleichzeitig. */
fun <T> AnimatedContentTransitionScope<T>.tabTransition(): ContentTransform =
    (fadeIn(tween(240, easing = Smooth)) + slideInVertically(tween(280, easing = Smooth)) { 14 }) togetherWith
        fadeOut(tween(180, easing = Smooth))

/** Dauer für alltägliche Zustandswechsel (Hover, Auswahl, Farbe) – kurz, ohne Federn. */
const val STATE_MS = 160

/** Überblenden vom Platzhalter zum Inhalt. */
internal const val LOAD_FADE_MS = 200
