package de.vincentsberger.iptvplayer.desktop.ui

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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.vincentsberger.iptvplayer.shared.flagOf

/** Info-Abzeichen in der Player-Leiste („FHD“, „5.1“, „DE“, „UT“) – kleine Mono-Kästchen wie das Länder-Etikett. */
@Composable
fun MediaBadges(badges: List<String>, modifier: Modifier = Modifier) {
    if (badges.isEmpty()) return
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        badges.forEach {
            Text(it, color = Color.White, fontFamily = Mono, fontSize = 12.sp,
                modifier = Modifier.border(1.dp, Color(0x80FFFFFF), SmallCorner).padding(horizontal = 6.dp, vertical = 1.dp))
        }
    }
}

/**
 * „Sendelicht“: pulsiert sanft, solange etwas live läuft. Bewusst nur an dieser einen Stelle –
 * Dauerbewegung an vielen Stellen würde bei täglicher Nutzung stören.
 */
@Composable
fun LiveDot(size: Dp = 8.dp, modifier: Modifier = Modifier) {
    val alpha by rememberInfiniteTransition(label = "live").animateFloat(
        1f, 0.3f, infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "alpha",
    )
    Box(modifier.size(size).graphicsLayer { this.alpha = alpha }.background(Signal, CircleShape))
}

/** Taste als kleine Kappe, z. B. für Tastenkürzel. */
@Composable
fun KeyCap(label: String) {
    Text(
        label, color = TextColor, fontFamily = Mono, fontSize = 13.sp,
        modifier = Modifier.background(Surface1, SmallCorner).border(1.dp, Line, SmallCorner).padding(horizontal = 8.dp, vertical = 3.dp),
    )
}

/** Anbieter-Etikett („DE“, „4K“, „24/7“) als kleines Mono-Kästchen vor Kategorie- und Sendernamen. */
@Composable
fun TagChip(tag: String, modifier: Modifier = Modifier) {
    Text(tag, modifier.border(1.dp, Line, SmallCorner).padding(horizontal = 5.dp, vertical = 1.dp), color = Muted, fontFamily = Mono, fontSize = 11.sp)
}

/**
 * Mitgelieferte Flaggen (Twemoji, nur Länderflaggen, CC-BY 4.0): Windows hat keine Flaggen-Emojis – Segoe UI Emoji
 * zeigt dort nur die Buchstaben. Mit eigenem Font sehen die Flaggen unter Windows, Linux und macOS gleich aus.
 */
private val FlagFont = FontFamily(Font("font/TwemojiCountryFlags.ttf"))

/** Landesflagge, wenn das Kürzel ein Land ist – sonst das Etikett ([TagChip]). */
@Composable
fun FlagOrTag(tag: String, modifier: Modifier = Modifier, size: TextUnit = 16.sp) {
    val flag = flagOf(tag)
    if (flag != null) Text(flag, modifier, fontFamily = FlagFont, fontSize = size) else TagChip(tag, modifier)
}

/** Live-Kennzeichen in allen Apps: roter Punkt, daneben „LIVE“ in Weiß. */
@Composable
fun LiveBadge(modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(9.dp).background(Signal, androidx.compose.foundation.shape.CircleShape))
        Text(
            "LIVE", color = androidx.compose.ui.graphics.Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold,
            letterSpacing = 1.2.sp, modifier = Modifier.padding(start = 6.dp),
        )
    }
}
