package de.vincentsberger.iptvplayer.desktop.ui

import androidx.compose.foundation.DefaultContextMenuRepresentation
import androidx.compose.foundation.LocalContextMenuRepresentation
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.unit.dp

private fun archivo(w: Int, weight: FontWeight) = Font("font/Archivo-$w.ttf", weight)

internal val ArchivoFamily = FontFamily(
    archivo(400, FontWeight.Normal), archivo(500, FontWeight.Medium), archivo(600, FontWeight.SemiBold), archivo(700, FontWeight.Bold),
)
internal val MonoFamily = FontFamily(Font("font/IBMPlexMono-400.ttf", FontWeight.Normal))

/**
 * Gleichbleibender Hintergrund: Anthrazit mit leichtem Licht von oben links – bewusst ohne Bilder des Inhalts,
 * damit Text überall gleich gut lesbar ist.
 */
@Composable
fun DepthBackground(modifier: Modifier = Modifier) {
    // Eine Zeichenfläche statt drei Ebenen: weniger Überzeichnen; die Verläufe entstehen nur bei neuer Größe neu (wie TV).
    val bg = Bg
    Box(
        modifier.fillMaxSize().drawWithCache {
            val light = Brush.radialGradient(listOf(Color.White.copy(alpha = 0.07f), Color.Transparent), center = Offset.Zero, radius = 1400f)
            val fade = Brush.verticalGradient(listOf(Color.Transparent, bg.copy(alpha = 0.55f)))
            onDrawBehind {
                drawRect(bg)
                drawRect(light)
                drawRect(fade)
            }
        },
    )
}

/** Fläche für Info-Spalten, Listen und Formulare: abgesetzt durch eine feine Linie statt Schatten (Style-Lock). */
fun Modifier.panel(): Modifier = composed {
    background(Surface1.copy(alpha = 0.88f), Corner).border(1.dp, Line, Corner)
}

// Kurzzugriffe auf die aktive Palette. Bg/Surface1/Surface2 unterscheiden sich kaum –
// Auswahl deshalb nie nur über die Fläche, immer zusätzlich mit Signal-Markierung.
val BgDeep: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.bgDeep
val Bg: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.bg
val Surface1: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.surface1
val Surface2: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.surface2
val Line: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.line
val TextColor: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.text
val TextSoft: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.textSoft
val Muted: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.muted
val Signal: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.signal
val OnSignal: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.onSignal
val Danger: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.danger
/** Ziffern (Sendernummern, Uhrzeiten) in Monospace. */
val Mono: FontFamily @Composable @ReadOnlyComposable get() = LocalPalette.current.mono

/** Ecken: bewusst knapp – Kästen statt Kapseln. */
val Corner = RoundedCornerShape(4.dp)
val SmallCorner = RoundedCornerShape(2.dp)

private fun appTypography(font: FontFamily) = Typography().let { t ->
    // Tabellenziffern: Uhrzeiten und Sendernummern stehen sauber untereinander.
    fun TextStyle.f() = copy(fontFamily = font, fontFeatureSettings = "tnum")
    t.copy(
        displayLarge = t.displayLarge.f(), displayMedium = t.displayMedium.f(), displaySmall = t.displaySmall.f(),
        headlineLarge = t.headlineLarge.f(), headlineMedium = t.headlineMedium.f(), headlineSmall = t.headlineSmall.f(),
        titleLarge = t.titleLarge.f(), titleMedium = t.titleMedium.f(), titleSmall = t.titleSmall.f(),
        bodyLarge = t.bodyLarge.f(), bodyMedium = t.bodyMedium.f(), bodySmall = t.bodySmall.f(),
        labelLarge = t.labelLarge.f(), labelMedium = t.labelMedium.f(), labelSmall = t.labelSmall.f(),
    )
}

@Composable
fun AppTheme(palette: Palette = Anthrazit, content: @Composable () -> Unit) {
    val p = palette
    val scheme = darkColorScheme(
        primary = p.signal, onPrimary = p.onSignal, secondary = p.signal, onSecondary = p.onSignal,
        background = p.bg, onBackground = p.text, surface = p.surface1, onSurface = p.text,
        surfaceVariant = p.surface2, onSurfaceVariant = p.muted, outline = p.line, outlineVariant = p.line, error = p.danger,
    )
    // LocalContentColor: Material 3 färbt Text ohne Farbangabe sonst schwarz – auf dunklem Grund unsichtbar.
    // Rechtsklick-Menüs in den App-Farben statt im hellen Standard.
    val menu = remember(p) { DefaultContextMenuRepresentation(backgroundColor = p.surface2, textColor = p.text, itemHoverColor = p.surface1) }
    CompositionLocalProvider(LocalPalette provides p, LocalContentColor provides p.text, LocalContextMenuRepresentation provides menu) {
        MaterialTheme(colorScheme = scheme, typography = remember(p) { appTypography(p.font) }, content = content)
    }
}

/** Fokusrahmen: hell wie der Fokus der TV-App (Style-Lock `focus-bg` des aktiven Themas). */
val FocusRing: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.focusBg

/**
 * Rahmen um das fokussierte Element – nur nach Tastaturbedienung ([KeyboardState.keyboardMode]), nicht nach Klicks
 * (wie `:focus-visible` im Web). Vor `clickable` setzen: [onFocusChanged] beobachtet das nächste fokussierbare Element.
 */
fun Modifier.focusRing(shape: Shape = Corner): Modifier = composed {
    var focused by remember { mutableStateOf(false) }
    val visible = focused && LocalKeyboard.current.keyboardMode
    onFocusChanged { focused = it.isFocused }.then(if (visible) Modifier.border(2.dp, FocusRing, shape) else Modifier)
}

/** Hand als Mauszeiger – für alles Klickbare der PC-App (Textfelder behalten den Textcursor). */
fun Modifier.handCursor(): Modifier = pointerHoverIcon(PointerIcon.Hand)
