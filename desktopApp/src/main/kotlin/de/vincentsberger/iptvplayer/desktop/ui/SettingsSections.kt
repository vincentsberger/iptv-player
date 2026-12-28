package de.vincentsberger.iptvplayer.desktop.ui

import de.vincentsberger.iptvplayer.shared.data.Account
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.vincentsberger.iptvplayer.shared.AppState
import de.vincentsberger.iptvplayer.shared.brand.APP_NAME
import de.vincentsberger.iptvplayer.shared.ColorTheme
import de.vincentsberger.iptvplayer.shared.data.HistoryEntry
import de.vincentsberger.iptvplayer.shared.data.Section
import de.vincentsberger.iptvplayer.shared.data.splitCategoryName
import de.vincentsberger.iptvplayer.shared.labelOf
import de.vincentsberger.iptvplayer.shared.net.BANDWIDTH_LIMITS_MBPS
import kotlinx.coroutines.delay

@Composable
internal fun AccountSettings(app: AppState) {
    var confirm by remember { mutableStateOf(false) }
    Headline(app.accountLabel, 22.sp)
    Text(
        "${app.section(Section.LIVE).items.size} Sender · ${app.section(Section.MOVIES).items.size} Filme · ${app.section(Section.SERIES).items.size} Serien",
        color = Muted,
    )
    Spacer(Modifier.height(10.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        SecondaryButton("Listen neu laden", Icons.Rounded.Refresh) { app.reloadAll() }
        SecondaryButton("Anbieter entfernen", Icons.Rounded.PowerSettingsNew, danger = true) { confirm = true }
    }
    // Weitere Anbieter: Favoriten und Verlauf bleiben je Anbieter getrennt.
    Rule(Modifier.padding(vertical = 6.dp))
    app.accounts.filter { it.id != app.activeAccountId }.forEach { saved ->
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(labelOf(saved.account), maxLines = 1, modifier = Modifier.weight(1f))
            SecondaryButton("Wechseln", Icons.Rounded.SwapHoriz) { app.switchAccount(saved.id) }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        // Passwort geändert, Server umgezogen: korrigieren, ohne Favoriten und Verlauf zu verlieren (gekoppelte Geräte: Manager).
        val active = app.accounts.firstOrNull { it.id == app.activeAccountId }
        if (active != null && (active.account as? Account.Xtream)?.paired != true) {
            SecondaryButton("Zugangsdaten ändern", Icons.Rounded.Edit) { app.editAccount(active.id) }
        }
        SecondaryButton("Anbieter hinzufügen", Icons.Rounded.Add) { app.addAccount() }
    }
    if (confirm) ConfirmDialog(
        title = "Anbieter entfernen?",
        text = "„${app.accountLabel}“ wird von diesem Gerät entfernt – mit Favoriten, Verlauf und gespeicherten Listen. " +
            "Das lässt sich nicht rückgängig machen.",
        confirmLabel = "Entfernen",
        onConfirm = { confirm = false; app.logout() },
        onDismiss = { confirm = false },
    )
}

/** Wie lange „Rückgängig“ nach dem Löschen des Verlaufs angeboten wird. */
private const val UNDO_MS = 10_000L

@Composable
internal fun PlaybackSettings(app: AppState) {
    SettingSwitch("Beim Start den letzten Sender abspielen", "Die App öffnet direkt den zuletzt gesehenen Live-Sender.", app.startWithLastChannel) { app.startWithLastChannel = it }
    SettingSwitch("Nächste Folge automatisch abspielen", "Mit 10 Sekunden Countdown, jederzeit abbrechbar.", app.autoNextEpisode) { app.autoNextEpisode = it }
    SettingSwitch("Verbindungsanzeige im Player", "Klein oben rechts; Klick oder Taste I öffnet die Statistik.", app.showConnectionIndicator) {
        app.showConnectionIndicator = it
    }
    SettingSwitch(
        "Kompatibler Videomodus",
        "Nur einschalten, wenn das Video ruckelt oder die Bedienelemente falsch liegen. Braucht deutlich mehr Rechenleistung; gilt ab der nächsten Wiedergabe.",
        app.compatibleVideo,
    ) { app.compatibleVideo = it }
    BandwidthChoice(app)
    SettingSwitch(
        "Downloads pausieren, während du schaust", "Nötig, wenn dein Anbieter nur eine Verbindung gleichzeitig erlaubt.", app.pauseDownloadsWhilePlaying,
    ) { app.pauseDownloadsWhilePlaying = it }
    Rule(Modifier.padding(vertical = 10.dp))
    // Löschen ohne Rückfrage, dafür eine Weile „Rückgängig“ – der alte Stand bleibt so lange im Speicher.
    var undo by remember { mutableStateOf<List<HistoryEntry>?>(null) }
    LaunchedEffect(undo) { if (undo != null) { delay(UNDO_MS); undo = null } }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.weight(1f)) {
            Text("Verlauf", fontWeight = FontWeight.Medium)
            Text(if (undo != null) "Verlauf gelöscht." else "Weiterschauen und zuletzt gesehene Sender.", color = Muted, fontSize = 13.sp)
        }
        val saved = undo
        if (saved != null) SecondaryButton("Rückgängig", Icons.AutoMirrored.Rounded.Undo) { app.restoreHistory(saved); undo = null }
        else SecondaryButton("Verlauf löschen", Icons.Rounded.DeleteOutline) { undo = app.history; app.clearHistory() }
    }
}

@Composable
internal fun FilterSettings(app: AppState) {
    SettingSwitch("Listen alphabetisch sortieren", "Sonst gilt die Reihenfolge deines Anbieters.", app.sortAz) { app.sortAz = it }
    val hidden = Section.entries.flatMap { s -> app.hiddenCategories(s).map { s to it } }
    Rule(Modifier.padding(vertical = 10.dp))
    Text("Ausgeblendete Kategorien", fontWeight = FontWeight.SemiBold)
    if (hidden.isEmpty()) {
        Text("Keine. Zum Ausblenden in einer Kategorienliste auf das Augen-Symbol klicken oder rechts klicken.", color = Muted, fontSize = 14.sp)
    } else {
        hidden.forEach { (section, cat) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(sectionIcon(section), null, tint = Muted, modifier = Modifier.size(18.dp))
                val tagged = splitCategoryName(cat.name)
                tagged.tag?.let { FlagOrTag(it, Modifier.padding(start = 10.dp)) }
                Text(tagged.name, modifier = Modifier.weight(1f).padding(start = 10.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                SecondaryButton("Einblenden", Icons.Rounded.Visibility) { app.toggleHidden(section, cat.id) }
            }
        }
    }
    if (Section.entries.any { app.availableCountries(it).isNotEmpty() }) SettingsSubheading("Länderfilter", "countries")
    Section.entries.forEach { CountrySettings(app, it) }
}

@Composable
internal fun AppSettings(app: AppState) {
    SettingsSubheading("Farben", "theme", first = true)
    ColorThemeChoice(app)
    SettingsSubheading("Updates", "updates")
    UpdateSettings(app)
    SettingsSubheading("Neuigkeiten", "news")
    NewsSettings(app)
    SettingsSubheading("Tastenkürzel", "shortcuts")
    ShortcutList()
    SettingsSubheading("Über $APP_NAME", "about")
    AboutSettings()
}

/** „Bandbreite begrenzen“ als Chips (Aus / 10 / 20 / 30 Mbit/s), je Gerät; wirkt sofort. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BandwidthChoice(app: AppState) {
    Text("Bandbreite begrenzen", color = TextColor, modifier = Modifier.padding(top = 12.dp))
    FlowRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        BANDWIDTH_LIMITS_MBPS.forEach { mbps ->
            val on = mbps == app.bandwidthLimitMbps
            val chip by animateColorAsState(if (on) Signal else Surface2, tween(STATE_MS), label = "bandwidth-chip")
            Text(
                if (mbps == 0) "Aus" else "$mbps Mbit/s", color = if (on) OnSignal else TextColor,
                modifier = Modifier.clip(Corner).background(chip).focusRing().handCursor().clickable { app.bandwidthLimitMbps = mbps }
                    .testTag("setting:bandwidth:$mbps").padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
    }
    Text(
        "Gilt für Filme, Serien und Downloads. Liegt die Grenze unter der Bitrate eines Films, ruckelt er.",
        color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp),
    )
}

/** Farbthema des aktiven Profils als Chips mit Farbprobe (Grund + Akzent des Themas); wirkt sofort. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColorThemeChoice(app: AppState) {
    FlowRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ColorTheme.entries.forEach { theme ->
            val on = theme == app.colorTheme
            val chip by animateColorAsState(if (on) Signal else Surface2, tween(STATE_MS), label = "theme-chip")
            Row(
                Modifier.clip(Corner).background(chip).focusRing().handCursor().clickable { app.colorTheme = theme }
                    .testTag("setting:theme:${theme.name}").padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(Modifier.size(width = 26.dp, height = 16.dp).clip(SmallCorner).border(1.dp, Line, SmallCorner)) {
                    Box(Modifier.weight(2f).fillMaxHeight().background(Color(theme.palette.bg)))
                    Box(Modifier.weight(1f).fillMaxHeight().background(Color(theme.palette.signal)))
                }
                Text(theme.label, fontSize = 13.sp, color = if (on) OnSignal else TextColor)
            }
        }
    }
}

/** Tastenkürzel nach Ort gruppiert (überall, Listen, Player) – Daten in `shortcutHelp`. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ShortcutList() {
    shortcutHelp.forEach { group ->
        Text(group.title, color = Muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 4.dp)) {
            group.keys.forEach { (key, action) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    KeyCap(key)
                    Text(action, color = Muted, modifier = Modifier.padding(start = 8.dp))
                }
            }
        }
    }
}
