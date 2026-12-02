package de.vincentsberger.iptvplayer.app.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import de.vincentsberger.iptvplayer.shared.flagOf
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Info-Abzeichen in der Player-Leiste („FHD“, „5.1“, „DE“, „UT“) – kleine Mono-Kästchen wie das Länder-Etikett. */
@Composable
fun MediaBadges(badges: List<String>, modifier: Modifier = Modifier) {
    if (badges.isEmpty()) return
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        badges.forEach {
            Text(it, color = Color.White, fontFamily = Mono, fontSize = 15.sp,
                modifier = Modifier.border(1.dp, Color(0x80FFFFFF), SmallCorner).padding(horizontal = 7.dp, vertical = 1.dp))
        }
    }
}

/** Pulsiert sanft, solange etwas live läuft – bewusst nur an dieser Stelle. Im Sparmodus ruhig (kein Dauer-Zeichnen). */
@Composable
fun LiveDot(size: Dp = 9.dp, modifier: Modifier = Modifier) {
    if (LocalLowEndDevice.current) return Box(modifier.size(size).background(Signal, CircleShape))
    val alpha by rememberInfiniteTransition(label = "live").animateFloat(
        1f, 0.3f, infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "alpha",
    )
    Box(modifier.size(size).graphicsLayer { this.alpha = alpha }.background(Signal, CircleShape))
}

/**
 * Laufende Uhr („Mo., 16. Nov. · 14:52“). Takt auf Dispatchers.Default (echte Zeit): ein delay-Loop
 * im Compose-Takt hielte UI-Tests endlos „beschäftigt“.
 */
@Composable
fun Clock(modifier: Modifier = Modifier, pattern: String = "EE, d. MMM · HH:mm") {
    val fmt = remember(pattern) { SimpleDateFormat(pattern, Locale.GERMAN) }
    val now by produceState(Date()) {
        withContext(Dispatchers.Default) {
            while (true) {
                delay(60_000L - System.currentTimeMillis() % 60_000L)
                value = Date()
            }
        }
    }
    Text(fmt.format(now), modifier, color = Muted, fontFamily = Mono, fontSize = 15.sp, maxLines = 1, softWrap = false)
}

/** Bei Kategorien: Landesflagge, wenn das Kürzel ein Land ist – sonst das Etikett („4K“, „24/7“). */
@Composable
fun FlagOrTag(tag: String, modifier: Modifier = Modifier) {
    val flag = flagOf(tag)
    if (flag != null) Text(flag, modifier, fontSize = 20.sp) else TagChip(tag, modifier)
}

/** Anbieter-Etikett („DE“, „4K“, „24/7“) als kleines Mono-Kästchen vor Kategorie- und Sendernamen. */
@Composable
fun TagChip(tag: String, modifier: Modifier = Modifier) {
    Text(tag, modifier.border(1.dp, Line, SmallCorner).padding(horizontal = 5.dp, vertical = 1.dp), color = Muted, fontFamily = Mono, fontSize = 13.sp)
}

/** Live-Kennzeichen in allen Apps: roter Punkt, daneben „LIVE“ in Weiß. */
@Composable
fun LiveBadge(modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).background(Signal, androidx.compose.foundation.shape.CircleShape))
        Text(
            "LIVE", color = androidx.compose.ui.graphics.Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold,
            letterSpacing = 1.2.sp, modifier = Modifier.padding(start = 6.dp),
        )
    }
}
