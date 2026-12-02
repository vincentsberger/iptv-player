package de.vincentsberger.iptvplayer.desktop.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.vincentsberger.iptvplayer.shared.AppState
import de.vincentsberger.iptvplayer.shared.Device
import de.vincentsberger.iptvplayer.shared.ReleaseNotes
import de.vincentsberger.iptvplayer.shared.Screen
import de.vincentsberger.iptvplayer.shared.state.ReleaseNotesView
import de.vincentsberger.iptvplayer.shared.state.title
import kotlinx.coroutines.delay

/**
 * Nach einem Update einmal „Was ist neu“ oder, bei reinen Fehlerbehebungen, ein kurzer Hinweis unten im Fenster. Einmal beim
 * Öffnen des Fensters geprüft; ohne Version (Entwicklung aus der IDE) nie – sonst gälte „“ als gesehene Version.
 */
@Composable
internal fun BoxScope.ReleaseNotesHost(app: AppState) {
    var hint by remember { mutableStateOf(appVersion.takeIf { it.isNotEmpty() }?.let { app.checkWhatsNew(it, Device.PC) }) }
    hint?.let { ReleaseHint(it, Modifier.align(Alignment.BottomCenter)) { hint = null } }
    ReleaseNotesLayer(app)
}

/** Offene Release-Notizen – erst nach Anmeldung und Profilwahl, nie über dem Player. */
@Composable
internal fun ReleaseNotesLayer(app: AppState) {
    val notes = app.releaseNotesView ?: return
    val hidden = app.profileChoicePending || app.screen == Screen.Login || app.screen is Screen.Player
    if (!hidden) ReleaseNotesDialog(notes, Device.PC, onClose = app::dismissReleaseNotes)
}

/** „Was ist neu“ nach dem Update oder Versionsverlauf, als Ebene über dem Fenster. Esc, Klick daneben oder der Knopf schließen. */
@Composable
internal fun ReleaseNotesDialog(view: ReleaseNotesView, device: Device, onClose: () -> Unit) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    val history = view is ReleaseNotesView.History
    val entries = when (view) {
        is ReleaseNotesView.WhatsNew -> view.entries
        is ReleaseNotesView.History -> view.entries
    }
    Box(
        Modifier.fillMaxSize().background(BgDeep.copy(alpha = 0.85f))
            .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onClose)
            .onPreviewKeyEvent { e -> (e.type == KeyEventType.KeyDown && e.key == Key.Escape).also { if (it) onClose() } },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.widthIn(max = 640.dp).padding(24.dp).panel()
                .clickable(remember { MutableInteractionSource() }, indication = null) {} // Klick im Kasten schließt nicht
                .padding(28.dp),
        ) {
            Kicker(if (history) "Einstellungen · App" else "Was ist neu")
            Text(view.title, fontSize = 24.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 4.dp, bottom = 14.dp))
            // weight: In kleinen Fenstern bekommt die Liste nur den Rest – der Knopf darunter bleibt sichtbar.
            Column(
                Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(max = 480.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                entries.forEach { ReleaseEntry(it, device, showVersion = history || entries.size > 1, history = history) }
            }
            PrimaryButton(
                if (history) "Schließen" else "Verstanden",
                modifier = Modifier.padding(top = 20.dp).focusRequester(focus).focusRing().testTag("whatsnew:ok"),
                onClick = onClose,
            )
        }
    }
}

@Composable
private fun ReleaseEntry(n: ReleaseNotes, device: Device, showVersion: Boolean, history: Boolean) {
    val notes = n.forDevice(device)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (showVersion) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text("Version ${n.version}", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                n.displayDate?.let { Text(it, color = Muted, fontSize = 13.sp, fontFamily = Mono, modifier = Modifier.padding(start = 12.dp)) }
            }
        }
        if (n.summary.isNotBlank()) Text(n.summary, color = TextSoft, fontSize = 15.sp)
        if (notes.isEmpty) Text("Keine Änderungen für dieses Gerät", color = Muted, fontSize = 14.sp)
        Points("Neu", notes.new)
        Points("Verbessert", notes.improved)
        Points("Behoben", notes.fixed)
        Points("Bekannte Probleme", n.knownIssues)
        if (history) Points("Danke", n.thanks)
    }
}

@Composable
private fun Points(label: String, items: List<String>) {
    if (items.isEmpty()) return
    Kicker(label, modifier = Modifier.padding(top = 6.dp))
    items.forEach { Text("•  $it", color = TextColor, fontSize = 15.sp) }
}

/** So lange steht der kurze Hinweis „Aktualisiert auf …“, bevor er von selbst verschwindet. */
private const val HINT_MS = 10_000L

/** Kurzer Hinweis nach einem Update mit reinen Fehlerbehebungen (Muster [UpdateHint]); verschwindet nach [HINT_MS] von selbst. */
@Composable
internal fun ReleaseHint(text: String, modifier: Modifier = Modifier, onClose: () -> Unit) {
    LaunchedEffect(text) { delay(HINT_MS); onClose() }
    Row(
        modifier.padding(horizontal = 40.dp, vertical = 14.dp).panel().padding(start = 22.dp, end = 8.dp, top = 8.dp, bottom = 8.dp)
            .testTag("release-hint"),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(Icons.Rounded.NewReleases, null, tint = Signal, modifier = Modifier.size(22.dp))
        Text(text, fontSize = 15.sp, modifier = Modifier.weight(1f, fill = false))
        IconButton(onClose, Modifier.handCursor().testTag("release-hint:close")) { Icon(Icons.Rounded.Close, "Schließen", tint = Muted) }
    }
}
