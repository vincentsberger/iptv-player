package de.vincentsberger.iptvplayer.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.SurfaceDefaults
import androidx.tv.material3.Text
import androidx.tv.material3.Typography
import androidx.tv.material3.darkColorScheme
import de.vincentsberger.iptvplayer.app.R
import de.vincentsberger.iptvplayer.shared.Palette

// Farben aus dem gewählten Farbthema (shared/Palette.kt, Kontraste dort per Test geprüft).
/** Aktive Palette; [AppTheme] setzt sie aus dem Farbthema des Profils. Statisch: wechselt selten, dann zeichnet alles neu. */
val LocalPalette = staticCompositionLocalOf { Palette.Anthrazit }

val BgDeep: Color @Composable @ReadOnlyComposable get() = Color(LocalPalette.current.bgDeep)
val Bg: Color @Composable @ReadOnlyComposable get() = Color(LocalPalette.current.bg)
val Surface0: Color @Composable @ReadOnlyComposable get() = Color(LocalPalette.current.surface0)
val Surface1: Color @Composable @ReadOnlyComposable get() = Color(LocalPalette.current.surface1)
val Surface2: Color @Composable @ReadOnlyComposable get() = Color(LocalPalette.current.surface2)
val Line: Color @Composable @ReadOnlyComposable get() = Color(LocalPalette.current.line)
val TextColor: Color @Composable @ReadOnlyComposable get() = Color(LocalPalette.current.text)
val TextSoft: Color @Composable @ReadOnlyComposable get() = Color(LocalPalette.current.textSoft)
val Muted: Color @Composable @ReadOnlyComposable get() = Color(LocalPalette.current.muted)
val Signal: Color @Composable @ReadOnlyComposable get() = Color(LocalPalette.current.signal)
val OnSignal: Color @Composable @ReadOnlyComposable get() = Color(LocalPalette.current.onSignal)
val Danger: Color @Composable @ReadOnlyComposable get() = Color(LocalPalette.current.danger)
val FocusBg: Color @Composable @ReadOnlyComposable get() = Color(LocalPalette.current.focusBg)
val FocusFg: Color @Composable @ReadOnlyComposable get() = Color(LocalPalette.current.focusFg)
/** Abdunkelung über Bild und Video – bleibt in jedem Thema gleich, damit das Bild keinen Farbstich bekommt. */
val Shade = Color(Palette.Anthrazit.shade)

/**
 * Gleichbleibender Hintergrund: Anthrazit mit leichtem Licht von oben links – bewusst ohne Bilder des Inhalts,
 * damit Text überall gleich gut lesbar ist.
 */
@Composable
fun DepthBackground(modifier: Modifier = Modifier) {
    // Eine Zeichenfläche statt drei Ebenen: weniger Überzeichnen auf schwachen Grafikchips; Verläufe nur bei neuer Größe.
    val bg = Bg
    if (LocalLowEndDevice.current) return Box(modifier.fillMaxSize().background(bg)) // Sparmodus: einfarbig, keine Verläufe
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

/** Fläche für Info-Spalten und Formulare: schwebt mit weichem Schatten über dem Hintergrund. */
fun Modifier.panel(): Modifier = composed {
    shadow(18.dp, Corner, ambientColor = Color.Black, spotColor = Color.Black)
        .background(Surface1.copy(alpha = 0.88f), Corner)
}

/** Ecken: knapp – Kästen statt Kapseln. */
val Corner = RoundedCornerShape(4.dp)
val SmallCorner = RoundedCornerShape(2.dp)

val Archivo = FontFamily(
    Font(R.font.archivo_400, FontWeight.Normal), Font(R.font.archivo_500, FontWeight.Medium),
    Font(R.font.archivo_600, FontWeight.SemiBold), Font(R.font.archivo_700, FontWeight.Bold),
)
/** Ziffern (Sendernummern, Uhrzeiten) in Monospace. */
val Mono = FontFamily(Font(R.font.ibmplexmono_400, FontWeight.Normal))

private val AppTypography = Typography().let { t ->
    fun TextStyle.f() = copy(fontFamily = Archivo, fontFeatureSettings = "tnum")
    t.copy(
        displayLarge = t.displayLarge.f(), displayMedium = t.displayMedium.f(), displaySmall = t.displaySmall.f(),
        headlineLarge = t.headlineLarge.f(), headlineMedium = t.headlineMedium.f(), headlineSmall = t.headlineSmall.f(),
        titleLarge = t.titleLarge.f(), titleMedium = t.titleMedium.f(), titleSmall = t.titleSmall.f(),
        bodyLarge = t.bodyLarge.f(), bodyMedium = t.bodyMedium.f(), bodySmall = t.bodySmall.f(),
        labelLarge = t.labelLarge.f(), labelMedium = t.labelMedium.f(), labelSmall = t.labelSmall.f(),
    )
}

@Composable
fun AppTheme(palette: Palette = Palette.Anthrazit, content: @Composable () -> Unit) = CompositionLocalProvider(LocalPalette provides palette) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Signal, onPrimary = OnSignal, background = Bg, surface = Bg,
            onSurface = TextColor, onBackground = TextColor, error = Danger,
        ),
        typography = AppTypography,
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            colors = SurfaceDefaults.colors(containerColor = Bg, contentColor = TextColor),
        ) { content() }
    }
}
