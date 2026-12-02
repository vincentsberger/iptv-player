package de.vincentsberger.iptvplayer.ios.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.vincentsberger.iptvplayer.ios.ui.design.H3
import de.vincentsberger.iptvplayer.shared.AppState
import de.vincentsberger.iptvplayer.shared.Device
import de.vincentsberger.iptvplayer.shared.ReleaseNotes
import de.vincentsberger.iptvplayer.shared.Screen
import de.vincentsberger.iptvplayer.shared.state.ReleaseNotesView
import de.vincentsberger.iptvplayer.shared.state.title

/** Offene Release-Notizen als Blatt von unten – erst nach der Anmeldung, nie über dem Player. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReleaseNotesSheet(app: AppState) {
    val view = app.releaseNotesView ?: return
    // Ohne Profilwahl auf dem iPhone (profileChoicePending bliebe dort gesetzt) – nur Anmeldung und Player ausnehmen.
    if (app.screen == Screen.Login || app.screen is Screen.Player) return
    val history = view is ReleaseNotesView.History
    val entries = when (view) {
        is ReleaseNotesView.WhatsNew -> view.entries
        is ReleaseNotesView.History -> view.entries
    }
    ModalBottomSheet(app::dismissReleaseNotes, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = Bg) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            H3(view.title, Modifier.weight(1f))
            TextButton(app::dismissReleaseNotes) { Text(if (history) "Schließen" else "Verstanden", color = Signal) }
        }
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            entries.forEach { ReleaseEntry(it, showVersion = history || entries.size > 1, history = history) }
        }
    }
}

@Composable
private fun ReleaseEntry(n: ReleaseNotes, showVersion: Boolean, history: Boolean) {
    val notes = n.forDevice(Device.IPHONE)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (showVersion) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text("Version ${n.version}", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                n.displayDate?.let { Text(it, color = Muted, fontSize = 12.sp, modifier = Modifier.padding(start = 10.dp)) }
            }
        }
        if (n.summary.isNotBlank()) Text(n.summary, color = TextSoft, fontSize = 14.sp)
        if (notes.isEmpty) Text("Keine Änderungen fürs iPhone", color = Muted, fontSize = 13.sp)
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
    de.vincentsberger.iptvplayer.ios.ui.design.GroupLabel(label, start = 0.dp)
    items.forEach { Text("•  $it", fontSize = 14.sp) }
}
