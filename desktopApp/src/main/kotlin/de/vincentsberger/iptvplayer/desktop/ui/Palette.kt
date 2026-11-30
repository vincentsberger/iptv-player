package de.vincentsberger.iptvplayer.desktop.ui

import androidx.compose.material3.Text
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import de.vincentsberger.iptvplayer.shared.Palette as Tokens

/**
 * Gestaltung „Anthrazit & Bernstein“: warmes Anthrazit wie ein abgedunkelter Kinosaal, warmweißer Text,
 * Bernstein nur als Signal (Auswahl, Live, Hauptaktion). Schrift Archivo, Ziffern in IBM Plex Mono.
 * Farbwerte und Kontrastprüfung (WCAG ≥ 4,5:1 auf allen Flächen): shared/Palette.kt und PaletteTest.
 */
data class Palette(
    val bgDeep: Color, val bg: Color, val surface1: Color, val surface2: Color, val line: Color,
    val text: Color, val textSoft: Color, val muted: Color, val signal: Color, val onSignal: Color, val danger: Color, val focusBg: Color,
    val font: FontFamily, val mono: FontFamily,
)

/** PC-Palette aus einem Farbthema (shared/Palette.kt, Kontraste dort per Test geprüft) – wie am TV; Schrift in jedem Thema gleich. */
fun desktopPalette(p: Tokens): Palette = Palette(
    bgDeep = Color(p.bgDeep), bg = Color(p.bg), surface1 = Color(p.surface1), surface2 = Color(p.surface2), line = Color(p.line),
    text = Color(p.text), textSoft = Color(p.textSoft), muted = Color(p.muted), signal = Color(p.signal), onSignal = Color(p.onSignal),
    danger = Color(p.danger), focusBg = Color(p.focusBg), font = ArchivoFamily, mono = MonoFamily,
)

val Anthrazit = desktopPalette(Tokens.Anthrazit)

val LocalPalette = staticCompositionLocalOf { Anthrazit }

/** Schmales Fenster (< 1280 dp): Seitenleiste, Kategorien und Info-Spalte rücken zusammen, damit die Senderliste lesbar bleibt. */
val LocalCompact = staticCompositionLocalOf { false }
