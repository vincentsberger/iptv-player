package de.vincentsberger.iptvplayer.app.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.tv.material3.Text
import de.vincentsberger.iptvplayer.shared.AppState
import de.vincentsberger.iptvplayer.shared.Device
import de.vincentsberger.iptvplayer.shared.ReleaseNotes
import de.vincentsberger.iptvplayer.shared.Screen
import de.vincentsberger.iptvplayer.shared.state.ReleaseNotesView
import de.vincentsberger.iptvplayer.shared.state.title
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Offene Release-Notizen der App – über der Startseite: nach Anmeldung, Profilwahl und Laden, nie über dem Player. */
@Composable
fun ReleaseNotesLayer(vm: AppState) {
    val notes = vm.releaseNotesView ?: return
    if (vm.readyForReleaseNotes()) ReleaseNotesOverlay(notes, Device.TV, onClose = vm::dismissReleaseNotes)
}

private fun AppState.readyForReleaseNotes(): Boolean = when {
    profileChoicePending || screen == Screen.Login || screen is Screen.Player -> false
    else -> startupDone && overview == null // Ladebildschirm und Playlist-Übersicht zuerst
}

/** So weit scrollt ein Druck auf ▼/▲ (gut drei Zeilen). */
internal val DialogScrollStep = 160.dp

/**
 * „Was ist neu“ nach dem Update oder der Versionsverlauf, als Dialog über allem. Der Fokus bleibt auf „Verstanden“/„Schließen“,
 * ▲▼ scrollen den Text – so braucht die Fernbedienung keine fokussierbaren Zeilen. OK oder Zurück schließt.
 *
 * Eigenes Fenster statt Ebene im Baum: Startseite und Ladebildschirm holen sich den Fokus nach dem Erscheinen selbst
 * (`requestFocus` nach kurzer Verzögerung) – in einer Ebene landete OK dann auf einer Karte hinter dem Dialog.
 */
@Composable
fun ReleaseNotesOverlay(view: ReleaseNotesView, device: Device, onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) { ReleaseNotesContent(view, device, onClose) }
}

@Composable
private fun ReleaseNotesContent(view: ReleaseNotesView, device: Device, onClose: () -> Unit) {
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    val step = with(LocalDensity.current) { DialogScrollStep.toPx() }
    val focus = remember { FocusRequester() }
    // Erst anfordern, wenn das Dialogfenster fokussiert ist (wie OptionsDialog) – sonst vergibt Android den Fokus danach neu.
    val windowFocused = LocalWindowInfo.current.isWindowFocused
    LaunchedEffect(windowFocused) { if (windowFocused) runCatching { focus.requestFocus() } }
    val history = view is ReleaseNotesView.History
    val entries = when (view) {
        is ReleaseNotesView.WhatsNew -> view.entries
        is ReleaseNotesView.History -> view.entries
    }
    Box(
        Modifier.fillMaxSize().background(BgDeep.copy(alpha = 0.92f))
            .onPreviewKeyEvent { e -> e.type == KeyEventType.KeyDown && scrollDialogByKey(e.key, scroll, scope, step) },
        contentAlignment = Alignment.Center,
    ) {
        Column(Modifier.width(820.dp).panel().padding(36.dp)) {
            Kicker(if (history) "Einstellungen · App" else "Was ist neu")
            Text(view.title, fontSize = 30.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp, bottom = 18.dp))
            // weight: Bei langem Text bekommt die Liste nur den Rest – der Knopf darunter bleibt immer sichtbar.
            Column(
                Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(max = 520.dp).verticalScroll(scroll),
                verticalArrangement = Arrangement.spacedBy(22.dp),
            ) {
                entries.forEach { ReleaseEntry(it, device, showVersion = history || entries.size > 1, history = history) }
            }
            Row(Modifier.padding(top = 24.dp), verticalAlignment = Alignment.CenterVertically) {
                TvButton(
                    if (history) "Schließen" else "Verstanden",
                    Modifier.focusRequester(focus).testTag("whatsnew:ok"),
                    style = ButtonStyle.Primary,
                    onClick = onClose,
                )
                if (scroll.maxValue > 0) Text("▲▼ blättern", color = Muted, fontSize = 15.sp, modifier = Modifier.padding(start = 20.dp))
            }
        }
    }
}

/** ▼/▲ scrollen den Text; ◀▶ und alle Richtungstasten werden verbraucht, damit der Fokus auf dem Knopf bleibt. */
internal fun scrollDialogByKey(key: Key, scroll: ScrollState, scope: CoroutineScope, step: Float): Boolean {
    val delta = when (key) {
        Key.DirectionDown -> step
        Key.DirectionUp -> -step
        Key.DirectionLeft, Key.DirectionRight -> return true
        else -> return false
    }
    scope.launch { scroll.animateScrollBy(delta) }
    return true
}

@Composable
private fun ReleaseEntry(n: ReleaseNotes, device: Device, showVersion: Boolean, history: Boolean) {
    val notes = n.forDevice(device)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (showVersion) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text("Version ${n.version}", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                n.displayDate?.let { Text(it, color = Muted, fontSize = 15.sp, fontFamily = Mono, modifier = Modifier.padding(start = 14.dp)) }
            }
        }
        if (n.summary.isNotBlank()) Text(n.summary, color = TextSoft, fontSize = 17.sp)
        if (notes.isEmpty) Text("Keine Änderungen für dieses Gerät", color = Muted, fontSize = 16.sp)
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
    Kicker(label, modifier = Modifier.padding(top = 8.dp))
    items.forEach { Text("•  $it", color = TextColor, fontSize = 17.sp) }
}
