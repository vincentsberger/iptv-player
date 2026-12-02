package de.vincentsberger.iptvplayer.app.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import de.vincentsberger.iptvplayer.app.download.Downloads
import de.vincentsberger.iptvplayer.shared.DownloadInfo

@Composable
fun Shimmer(modifier: Modifier) {
    if (LocalLowEndDevice.current) return Box(modifier.background(Color.White.copy(alpha = 0.08f), Corner)) // Sparmodus: ruhig
    val t = rememberInfiniteTransition(label = "shimmer")
    // Wert erst beim Zeichnen lesen: pro Animationsbild nur neu zeichnen, kein Neuaufbau.
    val a = t.animateFloat(0.05f, 0.12f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "alpha")
    Box(modifier.drawBehind { drawOutline(Corner.createOutline(size, layoutDirection, this), Color.White.copy(alpha = a.value)) })
}

/** Kreisel mit [label] darunter (worauf gewartet wird); null nur, wenn daneben schon ein eigener Text steht. */
@Composable
fun Spinner(label: String?, size: Dp = 52.dp) {
    val t = rememberInfiniteTransition(label = "spinner")
    val angle = t.animateFloat(0f, 360f, infiniteRepeatable(tween(900, easing = LinearEasing)), label = "angle")
    val color = Signal // im Canvas-Lambda nicht lesbar (kein Composable)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(Modifier.size(size)) {
            drawArc(
                color = color,
                startAngle = angle.value, sweepAngle = 270f, useCenter = false,
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Butt),
            )
        }
        if (label != null) Text(label, color = Muted, fontSize = 18.sp, modifier = Modifier.padding(top = 14.dp))
    }
}

@Composable
fun ProgressBar(progress: Float, modifier: Modifier = Modifier, height: Dp = 4.dp, track: Color = Line) {
    Box(modifier.height(height).background(track)) {
        Box(Modifier.fillMaxWidth(progress.coerceIn(0f, 1f)).fillMaxHeight().background(Signal))
    }
}

@Composable
fun ErrorView(message: String, onDownloads: (() -> Unit)? = null, onRetry: () -> Unit) {
    val context = LocalContext.current
    val offline = remember { !Downloads.isOnline(context) }
    val hasDownloads = Downloads.all.any { it.state == DownloadInfo.State.DONE }
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(Icons.Rounded.CloudOff, Modifier.padding(bottom = 16.dp), tint = Danger, size = 48.dp)
        Headline(if (offline) "Keine Internetverbindung" else "Das hat nicht geklappt", 26.sp)
        Text(
            if (offline && hasDownloads) "Deine heruntergeladenen Filme und Folgen kannst du trotzdem ansehen." else message,
            color = Muted, fontSize = 17.sp, modifier = Modifier.padding(top = 8.dp, bottom = 24.dp),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            // Offline mit Downloads: das ist der sinnvollste nächste Schritt, also zuerst.
            if (onDownloads != null && hasDownloads) {
                TvButton("Zu den Downloads", Modifier.testTag("error:downloads"), icon = Icons.Rounded.DownloadForOffline, style = ButtonStyle.Primary, onClick = onDownloads)
            }
            TvButton("Erneut versuchen", style = if (onDownloads != null && hasDownloads) ButtonStyle.Secondary else ButtonStyle.Primary, onClick = onRetry)
        }
    }
}

@Composable
fun EmptyView(title: String, text: String, icon: ImageVector? = null) {
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        if (icon != null) Icon(icon, Modifier.padding(bottom = 16.dp), tint = Muted, size = 52.dp)
        Headline(title, 26.sp)
        Text(text, color = Muted, fontSize = 16.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp).width(460.dp))
    }
}
