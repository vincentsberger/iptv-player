package de.vincentsberger.iptvplayer.desktop.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.vincentsberger.iptvplayer.shared.brand.APP_NAME_LEAD
import de.vincentsberger.iptvplayer.shared.brand.APP_NAME_TAIL
import de.vincentsberger.iptvplayer.shared.data.Section

/** Überschrift: Archivo SemiBold, leicht enger gesetzt. */
@Composable
fun Headline(text: String, size: TextUnit = 28.sp, modifier: Modifier = Modifier, maxLines: Int = 1, color: Color = TextColor) {
    Text(
        text, modifier, color = color, fontWeight = FontWeight.SemiBold, fontSize = size, lineHeight = size * 1.12f,
        letterSpacing = (-0.02f * size.value).sp, maxLines = maxLines, overflow = TextOverflow.Ellipsis,
    )
}

/** Kleine Rubrik-Zeile („Jetzt“, „Danach“) – Kapitälchen-Ersatz mit Sperrung. */
@Composable
fun Kicker(text: String, color: Color = Muted, modifier: Modifier = Modifier) {
    Text(text.uppercase(), modifier, color = color, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.6.sp)
}

/** Feine Trennlinie wie im gedruckten Programm. */
@Composable
fun Rule(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(Line))
}

/** Einheitliche Farben für Eingabefelder: Signal nur im Fokus, sonst feine Linie. */
@Composable
fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Signal, unfocusedBorderColor = Line,
    focusedLabelColor = Signal, unfocusedLabelColor = Muted, cursorColor = Signal,
    focusedLeadingIconColor = Signal, unfocusedLeadingIconColor = Muted,
)

/** Signal-Markierung links an ausgewählten Zeilen (die Fläche allein reicht als Hinweis nicht). */
@Composable
fun SelectionMark(visible: Boolean, modifier: Modifier = Modifier, height: Dp = 20.dp) {
    // Wächst aus der Mitte auf, statt hart zu erscheinen – zeigt, wohin die Auswahl gesprungen ist.
    val h by animateDpAsState(if (visible) height else 0.dp, tween(220, easing = Smooth), label = "mark")
    Box(modifier.width(3.dp).height(height), Alignment.Center) { Box(Modifier.fillMaxWidth().height(h).background(Signal)) }
}

/** Schriftzug der App: [APP_NAME_LEAD] in Textfarbe, [APP_NAME_TAIL] in der Akzentfarbe des Themas – wie das Banner aus `tools/brand/make_icons.py`. */
@Composable
fun Wordmark(size: TextUnit = 28.sp, modifier: Modifier = Modifier) {
    val accent = Signal
    Text(
        buildAnnotatedString {
            append(APP_NAME_LEAD)
            withStyle(SpanStyle(color = accent)) { append(APP_NAME_TAIL) }
        },
        modifier, color = TextColor, fontWeight = FontWeight.SemiBold, fontSize = size, lineHeight = size * 1.12f,
        letterSpacing = (-0.02f * size.value).sp, maxLines = 1,
    )
}

/** Wortmarke: Logo plus Titel. */
@Composable
fun Masthead(size: TextUnit = 21.sp, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        LogoMark(maxOf(size.value * 1.6f, 30f).dp) // mind. 30 dp: sonst Strich < 1,5 dp
        Wordmark(size, Modifier.padding(start = (size.value * 0.45f).dp))
    }
}

@Composable
fun PageHeader(title: String, subtitle: String? = null, icon: ImageVector? = null, trailing: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(start = 40.dp, end = 40.dp, top = 32.dp, bottom = 24.dp), verticalAlignment = Alignment.Bottom) {
        Column(Modifier.weight(1f)) {
            TitleWithIcon(title, icon, 38.sp)
            if (subtitle != null) Text(subtitle, color = Muted, modifier = Modifier.padding(top = 6.dp))
        }
        trailing()
    }
}

/** Seitentitel mit rotem Symbol davor. */
@Composable
fun TitleWithIcon(title: String, icon: ImageVector?, size: TextUnit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) Icon(icon, null, tint = Muted, modifier = Modifier.padding(end = 12.dp).size((size.value * 0.8f).dp))
        Headline(title, size)
    }
}

/** Symbol je Inhaltsart – dieselben wie in der Seitenleiste. */
fun sectionIcon(section: Section): ImageVector = when (section) {
    Section.LIVE -> Icons.Rounded.LiveTv
    Section.MOVIES -> Icons.Rounded.Movie
    Section.SERIES -> Icons.Rounded.VideoLibrary
}
