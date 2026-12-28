package de.vincentsberger.iptvplayer.desktop.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.TooltipArea
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.vincentsberger.iptvplayer.shared.AppState
import de.vincentsberger.iptvplayer.shared.Tab
import de.vincentsberger.iptvplayer.shared.data.Account
import de.vincentsberger.iptvplayer.shared.data.hostOf
import de.vincentsberger.iptvplayer.shared.initialsOf
import de.vincentsberger.iptvplayer.shared.subscriptionLabel
import java.time.LocalTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Seitenleiste (Entwurf „Seitenleiste“): Bereiche mit Tastenkürzel „Strg 1–7“, unten der Anbieter mit Abo. Schmales
 * Fenster: nur Symbole (64 dp) statt umbrechender Beschriftungen.
 */
@Composable
internal fun Sidebar(app: AppState) {
    val compact = LocalCompact.current
    Row(Modifier.fillMaxHeight()) {
        Column(
            Modifier.width(if (compact) 64.dp else 220.dp).fillMaxHeight().background(BgDeep)
                .padding(horizontal = if (compact) 8.dp else 10.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            SidebarHeader(compact)
            // Downloads gibt es nur in der TV-App (am PC streamt man ohnehin).
            desktopTabs.forEachIndexed { i, t ->
                if (t == Tab.SETTINGS) Spacer(Modifier.weight(1f))
                SidebarItem(t.title, t.icon(), "Strg ${i + 1}", t == app.tab, compact) { app.selectTab(t) }
            }
            if (app.profiles.size >= 2) ProfileItem(app.activeProfile.name, compact, app::chooseProfile)
            AccountBlock(app, compact)
        }
        Box(Modifier.width(1.dp).fillMaxHeight().background(Surface2))
    }
}

/** Uhrzeit im Kopf der Seitenleiste („07:05“). */
internal fun clockText(now: LocalTime): String = "%02d:%02d".format(now.hour, now.minute)

/** Kopf wie in der TV-App: Logo, Name und Uhr; schmal nur das Logo. */
@Composable
private fun SidebarHeader(compact: Boolean) {
    Row(
        Modifier.fillMaxWidth().padding(start = if (compact) 0.dp else 6.dp, top = 4.dp, bottom = 14.dp),
        horizontalArrangement = if (compact) Arrangement.Center else Arrangement.Start,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LogoMark(36.dp, Modifier.testTag("sidebar-logo"))
        if (!compact) {
            Column(Modifier.padding(start = 10.dp)) {
                Wordmark(17.sp)
                // Eigener Dispatcher: Die Minuten-Schleife hält sonst Tests (virtuelle Uhr) auf.
                val now by produceState(LocalTime.now()) {
                    withContext(Dispatchers.Default) {
                        while (true) {
                            delay(MINUTE_MS - System.currentTimeMillis() % MINUTE_MS)
                            value = LocalTime.now()
                        }
                    }
                }
                Text(clockText(now), color = Muted, fontFamily = Mono, fontSize = 13.sp, maxLines = 1)
            }
        }
    }
}

private const val MINUTE_MS = 60_000L

/** Fläche und Linie der Seitenleiste: eine Spur dunkler als der Inhalt (Entwurf `#131518`/`#26292D`). */

@Composable
private fun SidebarItem(label: String, icon: ImageVector, shortcut: String, selected: Boolean, compact: Boolean, onClick: () -> Unit) {
    // Schmal steht nur das Symbol da → Name und Kürzel; breit steht der Name schon da → nur das Kürzel.
    SidebarEntry(label, icon, tip = if (compact) "$label · $shortcut" else shortcut, selected, compact, shortcut = shortcut, onClick = onClick)
}

/** Aktives Profil (ab zwei Profilen); ein Klick öffnet „Wer schaut?“. */
@Composable
private fun ProfileItem(name: String, compact: Boolean, onClick: () -> Unit) =
    SidebarEntry(
        name, Icons.Rounded.Person, tip = if (compact) "$name · Profil wechseln" else "Profil wechseln", selected = false, compact,
        Modifier.testTag("sidebar-profile"), onClick = onClick,
    )

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SidebarEntry(
    label: String, icon: ImageVector, tip: String, selected: Boolean, compact: Boolean,
    modifier: Modifier = Modifier, shortcut: String? = null, onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    // Kürzel-Kappen nur, solange Strg gedrückt ist (sonst sieben Kappen Dauerrauschen); der Tooltip verrät sie immer.
    val showCap = LocalKeyboard.current.ctrlHeld
    val item: @Composable () -> Unit = {
        val bg by animateColorAsState(if (selected || hovered) Surface1 else Surface1.copy(alpha = 0f), tween(STATE_MS), label = "sidebar-bg")
        val color by animateColorAsState(if (selected || hovered) TextColor else Muted, tween(STATE_MS), label = "sidebar-fg")
        val iconColor by animateColorAsState(if (selected) Signal else color, tween(STATE_MS), label = "sidebar-icon")
        Box { Row(
            modifier.fillMaxWidth().height(40.dp).clip(Corner)
                .background(bg)
                .hoverable(interaction).handCursor().focusRing().clickable(interaction, indication = null, onClick = onClick)
                // Schmal ohne sichtbare Beschriftung: Name trotzdem als Text für Bedienungshilfen (und Tests).
                .semantics { this.selected = selected; if (compact) text = androidx.compose.ui.text.AnnotatedString(label) }
                .padding(start = if (compact) 0.dp else 10.dp, end = if (compact) 0.dp else 6.dp),
            horizontalArrangement = if (compact) Arrangement.Center else Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, null, tint = iconColor, modifier = Modifier.size(20.dp))
            if (!compact) {
                Text(label, Modifier.weight(1f), color = color, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (showCap && shortcut != null) ShortcutCap(shortcut)
            }
        }
        // Auswahlstrich wächst weich auf (wie TV), statt hart zu erscheinen.
        SelectionMark(selected, Modifier.align(Alignment.CenterStart), height = 22.dp) }
    }
    TooltipArea(
        tooltip = {
            Text(tip, color = TextColor, fontSize = 12.sp, modifier = Modifier.background(Surface2, Corner).padding(horizontal = 8.dp, vertical = 4.dp))
        },
    ) { item() }
}

/** Tastenkappe klein (Entwurf `.k`): Mono 10,5, Rand. [onPrimary] = auf dem roten Hauptknopf (dunkel, durchscheinend). */
@Composable
fun ShortcutCap(text: String, modifier: Modifier = Modifier, onPrimary: Boolean = false) {
    val border = if (onPrimary) OnSignal.copy(alpha = 0.35f) else Line
    val bg = if (onPrimary) OnSignal.copy(alpha = 0.12f) else Bg.copy(alpha = 0.55f)
    Text(
        text, modifier.height(18.dp).border(1.dp, border, SmallCorner).background(bg, SmallCorner).padding(horizontal = 3.dp, vertical = 2.dp),
        color = if (onPrimary) OnSignal else Muted, fontFamily = Mono, fontSize = 10.5.sp, lineHeight = 12.sp, maxLines = 1,
    )
}

/** Unten in der Seitenleiste: Kürzel des Anbieters, Name und Abo („Abo bis 14.03.2027 · 1/2“). */
@Composable
private fun AccountBlock(app: AppState, compact: Boolean) {
    val label = app.accountLabel
    if (label.isEmpty()) return
    // Kurz: eigener Name oder der Server („tv.example“) – „Xtream Codes · user …“ wurde abgeschnitten und hieß bei allen gleich.
    val title = app.accounts.firstOrNull { it.id == app.activeAccountId }?.let { it.name ?: accountHostOf(it.account) } ?: label
    Column {
        Box(Modifier.fillMaxWidth().height(1.dp).background(Line))
        Row(
            Modifier.fillMaxWidth().padding(start = if (compact) 0.dp else 4.dp, end = 4.dp, top = 12.dp),
            horizontalArrangement = if (compact) Arrangement.Center else Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(32.dp).background(Surface2, Corner), contentAlignment = Alignment.Center) {
                Text(initialsOf(title).take(2), color = TextColor, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
            if (!compact) Column(Modifier.weight(1f)) {
                Text(title, color = TextColor, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                app.accountStatus?.info?.let { info ->
                    val cons = info.maxConnections?.let { " · ${info.activeConnections ?: 0}/$it" }.orEmpty()
                    Text(subscriptionLabel(info) + cons, color = Muted, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/** Server eines Anbieters („tv.example“) – kurzer Name für die Seitenleiste. */
internal fun accountHostOf(account: Account): String = when (account) {
    is Account.Xtream -> hostOf(account.server)
    is Account.M3u -> hostOf(account.url)
}
