package de.vincentsberger.iptvplayer.app.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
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
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.Text
import de.vincentsberger.iptvplayer.shared.brand.APP_NAME_LEAD
import de.vincentsberger.iptvplayer.shared.brand.APP_NAME_TAIL
import de.vincentsberger.iptvplayer.shared.data.Section

@Composable
fun Icon(vector: ImageVector, modifier: Modifier = Modifier, tint: Color = LocalContentColor.current, size: Dp = 24.dp) {
    Image(vector, contentDescription = null, colorFilter = ColorFilter.tint(tint), modifier = modifier.size(size))
}

/** Überschrift: Archivo SemiBold, leicht enger gesetzt. */
@Composable
fun Headline(text: String, size: TextUnit = 28.sp, modifier: Modifier = Modifier, maxLines: Int = 1, color: Color = TextColor) {
    Text(
        text, modifier, color = color, fontWeight = FontWeight.SemiBold, fontSize = size, lineHeight = size * 1.12f,
        letterSpacing = (-0.02f * size.value).sp, maxLines = maxLines, overflow = TextOverflow.Ellipsis,
    )
}

/** Seitentitel mit rotem Symbol davor. */
@Composable
fun TitleWithIcon(title: String, icon: ImageVector?, size: TextUnit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) Icon(icon, Modifier.padding(end = 12.dp), tint = Signal, size = (size.value * 0.8f).dp)
        Headline(title, size)
    }
}

/** Kleine Rubrik-Zeile („Jetzt live“, „Danach“) in Versalien mit Sperrung. */
@Composable
fun Kicker(text: String, color: Color = Muted, modifier: Modifier = Modifier) {
    Text(text.uppercase(), modifier, color = color, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.6.sp)
}

/** Feine Trennlinie. */
@Composable
fun Rule(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(Line))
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
fun Masthead(size: TextUnit = 22.sp, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        LogoMark((size.value * 1.6f).dp)
        Wordmark(size, Modifier.padding(start = (size.value * 0.45f).dp))
    }
}

/** Symbol je Inhaltsart – dieselben wie in der Navigation. */
fun sectionIcon(section: Section): ImageVector = when (section) {
    Section.LIVE -> Icons.Rounded.LiveTv
    Section.MOVIES -> Icons.Rounded.Movie
    Section.SERIES -> Icons.Rounded.VideoLibrary
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Headline(text, 20.sp, modifier)
}

/** Roter Auswahlstrich, der aus der Mitte aufwächst, statt hart zu erscheinen. */
@Composable
fun SelectionMark(visible: Boolean, modifier: Modifier = Modifier, height: Dp = 20.dp) {
    val h by animateDpAsState(if (visible) height else 0.dp, motionSpec(tween(220, easing = Smooth)), label = "mark")
    Box(modifier.width(3.dp).height(height), Alignment.Center) { Box(Modifier.fillMaxWidth().height(h).background(Signal)) }
}
