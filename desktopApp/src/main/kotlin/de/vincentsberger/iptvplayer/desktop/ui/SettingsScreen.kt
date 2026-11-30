package de.vincentsberger.iptvplayer.desktop.ui

import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.vincentsberger.iptvplayer.shared.AppState
import kotlinx.coroutines.launch

/** Abschnitte der Einstellungen in Lesereihenfolge – links als Inhaltsverzeichnis. */
internal enum class SettingsPart(val title: String) {
    ACCOUNT("Anbieter"), PLAYBACK("Wiedergabe"), HOME("Startseite"), FILTER("Listen & Filter"), APP("App"),
}

/** Abschnitt, in dem man gerade liest: der letzte, dessen Anfang schon (fast) oben angekommen ist. */
internal fun currentSettingsPart(tops: Map<SettingsPart, Int>, scrolled: Int, slack: Int = 48): SettingsPart =
    SettingsPart.entries.lastOrNull { p -> tops[p]?.let { it <= scrolled + slack } == true } ?: SettingsPart.ACCOUNT

/** Platz für Inhaltsverzeichnis plus Spalte; darunter (schmales Fenster) nur die Spalte. */
private val SettingsTocMinWidth = 980.dp

@Composable
internal fun SettingsScreen(app: AppState) {
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    val tops = remember { mutableStateMapOf<SettingsPart, Int>() }
    Column(Modifier.fillMaxSize()) {
        PageHeader("Einstellungen", icon = Icons.Rounded.Settings)
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val withToc = maxWidth >= SettingsTocMinWidth
            Row(Modifier.fillMaxSize()) {
                if (withToc) SettingsToc(currentSettingsPart(tops, scroll.value)) { part -> scope.launch { scroll.animateScrollTo(tops[part] ?: 0) } }
                Box(Modifier.weight(1f)) {
                    Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(start = if (withToc) 8.dp else 40.dp, bottom = 32.dp)) {
                        SettingsPart.entries.forEach { part ->
                            SettingsPanel(part, Modifier.onGloballyPositioned { tops[part] = it.positionInParent().y.toInt() }) {
                                when (part) {
                                    SettingsPart.ACCOUNT -> AccountSettings(app)
                                    SettingsPart.PLAYBACK -> PlaybackSettings(app)
                                    SettingsPart.HOME -> { HomeRowSettings(app); DashboardSettings(app) }
                                    SettingsPart.FILTER -> FilterSettings(app)
                                    SettingsPart.APP -> AppSettings(app)
                                }
                            }
                        }
                    }
                    VerticalScrollbar(rememberScrollbarAdapter(scroll), Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(end = 8.dp))
                }
            }
        }
    }
}

@Composable
private fun SettingsToc(current: SettingsPart, onPick: (SettingsPart) -> Unit) {
    Column(Modifier.padding(start = 40.dp, end = 24.dp, top = 4.dp).width(160.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        SettingsPart.entries.forEach { part ->
            val on = part == current
            Row(
                Modifier.fillMaxWidth().clip(Corner).handCursor().clickable { onPick(part) }.testTag("settings-toc:${part.name}")
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SelectionMark(on)
                Text(
                    part.title, color = if (on) TextColor else Muted, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                    modifier = Modifier.padding(start = 10.dp),
                )
            }
        }
    }
}

@Composable
private fun SettingsPanel(part: SettingsPart, modifier: Modifier, content: @Composable () -> Unit) {
    Column(
        modifier.padding(top = 20.dp).width(680.dp).panel().padding(28.dp).testTag("settings:${part.name}"),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Kicker(part.title)
        content()
    }
}

/** Sicherheitsabfrage für Endgültiges: Abbrechen ist der sichere Ausweg (Esc, Klick daneben), Bestätigen ist rot. */
/** Zwischenüberschrift in einem Einstellungs-Abschnitt; [first] = direkt unter dem Abschnittstitel, ohne Linie. */
@Composable
internal fun SettingsSubheading(title: String, tag: String, first: Boolean = false) {
    if (!first) Rule(Modifier.padding(top = 18.dp, bottom = 12.dp))
    Text(title, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, modifier = Modifier.padding(bottom = 4.dp).testTag("settings-sub:$tag"))
}

@Composable
internal fun ConfirmDialog(title: String, text: String, confirmLabel: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.SemiBold) },
        text = { Text(text, color = Muted) },
        confirmButton = { DangerButton(confirmLabel, onConfirm) },
        dismissButton = { SecondaryButton("Abbrechen", onClick = onDismiss) },
        shape = Corner,
        containerColor = Surface1,
        titleContentColor = TextColor,
        textContentColor = Muted,
    )
}

/** Ein-/Aus-Einstellung: ganze Zeile klickbar, Kästchen statt Kapsel-Schalter (Style-Lock: keine Kapseln). */
@Composable
internal fun SettingSwitch(title: String, hint: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clip(Corner).toggleable(checked, role = Role.Checkbox, onValueChange = onChange).handCursor()
            .padding(vertical = 4.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Medium)
            Text(hint, color = Muted, fontSize = 13.sp)
        }
        Checkbox(checked, null, colors = CheckboxDefaults.colors(checkedColor = Signal, checkmarkColor = OnSignal, uncheckedColor = Muted))
    }
}
