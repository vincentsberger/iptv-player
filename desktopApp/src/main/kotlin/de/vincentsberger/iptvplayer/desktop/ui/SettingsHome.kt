package de.vincentsberger.iptvplayer.desktop.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.vincentsberger.iptvplayer.shared.AppState
import de.vincentsberger.iptvplayer.shared.HomeRow
import de.vincentsberger.iptvplayer.shared.dashboardNeedsToggle
import de.vincentsberger.iptvplayer.shared.dashboardOptionsShown
import de.vincentsberger.iptvplayer.shared.data.CountryOption
import de.vincentsberger.iptvplayer.shared.data.Section
import de.vincentsberger.iptvplayer.shared.flagOf

/** Kategorien für die Neu-Reihen der Startseite (nur Xtream; ohne Erwachsenen-Kategorien). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DashboardSettings(app: AppState) {
    if (!app.supportsDashboard) return
    SettingsSubheading("Neues aus diesen Kategorien", "dashboard")
    Text("Neue Filme und Folgen der letzten 7 Tage erscheinen auf der Startseite. Neue Kategorien deines Anbieters sind nicht automatisch dabei.", color = Muted, fontSize = 14.sp)
    listOf(Section.MOVIES, Section.SERIES).forEach { s ->
        val options = app.dashboardCategoryOptions(s)
        if (options.isEmpty()) return@forEach
        Text(s.title, color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 10.dp))
        // Anbieter haben oft Hunderte Kategorien: zugeklappt 8 (gewählte zuerst), „Alle anzeigen“ klappt auf.
        var expanded by remember(s) { mutableStateOf(false) }
        val chosenIds = app.dashboardCategories.filter { it.startsWith("${s.name}:") }.map { it.substringAfter(':') }.toSet()
        // Auf- und Zuklappen ändert die Höhe weich statt sprunghaft.
        FlowRow(
            Modifier.padding(top = 6.dp).animateContentSize(tween(LOAD_FADE_MS)),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            dashboardOptionsShown(options, chosenIds, expanded).forEach { c ->
                val on = "${s.name}:${c.id}" in app.dashboardCategories
                val chip by animateColorAsState(if (on) Signal else Surface2, tween(STATE_MS), label = "dash-chip")
                Row(
                    Modifier.clip(Corner).background(chip).handCursor().clickable { app.toggleDashboardCategory(s, c.id) }
                        .testTag("dashcat:${s.name}:${c.id}").padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Text(c.name, fontSize = 13.sp, color = if (on) OnSignal else TextColor)
                }
            }
            if (dashboardNeedsToggle(options)) Row(
                Modifier.clip(Corner).border(1.dp, Line, Corner).handCursor().clickable { expanded = !expanded }
                    .testTag("dashmore:${s.name}").padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
                Text(if (expanded) "Weniger anzeigen" else "Alle anzeigen (${options.size})", fontSize = 13.sp, color = Signal)
            }
        }
    }
}

/** Länderfilter je Bereich: Kürzel des Anbieters zum An- und Abwählen. Ohne Kürzel (z. B. M3U) kein Abschnitt. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CountrySettings(app: AppState, s: Section) {
    val options = app.availableCountries(s)
    val chosen = app.countries(s)
    if (options.isEmpty()) return
    Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Länder in ${s.title}", color = Muted, modifier = Modifier.weight(1f))
        if (chosen.isNotEmpty()) SecondaryButton("Alle zeigen") { app.clearCountries(s) }
    }
    Text("Nur Kategorien dieser Länder werden angezeigt. Kategorien ohne Kürzel bleiben sichtbar.", color = Muted, fontSize = 14.sp)
    FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { CountryChip(it, it.tag in chosen, s) { app.toggleCountry(s, it.tag) } }
    }
}

@Composable
private fun CountryChip(option: CountryOption, selected: Boolean, s: Section, onClick: () -> Unit) {
    val chip by animateColorAsState(if (selected) Signal else Surface2, tween(STATE_MS), label = "country-chip")
    Row(
        Modifier.clip(Corner).background(chip).handCursor().clickable(onClick = onClick)
            .testTag(if (s == Section.LIVE) "country:${option.tag}" else "country:${s.name}:${option.tag}").padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (flagOf(option.tag) != null) FlagOrTag(option.tag, Modifier.padding(end = 6.dp))
        Text(option.tag, fontFamily = Mono, fontWeight = FontWeight.SemiBold, color = if (selected) OnSignal else TextColor)
        Text(" ${option.count}", fontSize = 12.sp, color = if (selected) OnSignal else Muted)
    }
}

/** Startseite: Reihen ein-/ausblenden und mit den Pfeilen verschieben. */
@Composable
internal fun HomeRowSettings(app: AppState) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Reihen", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        SecondaryButton("Zurücksetzen") { app.resetHomeRows() }
    }
    Text("Leere Reihen erscheinen nicht.", color = Muted, fontSize = 14.sp)
    val rows = app.homeRowOrder.filterNot { it == HomeRow.OFFLINE }
    rows.forEachIndexed { i, row ->
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Checkbox(row !in app.hiddenHomeRows, { app.toggleHomeRow(row) }, colors = CheckboxDefaults.colors(checkedColor = Signal, checkmarkColor = OnSignal))
            Text(row.title, Modifier.weight(1f))
            IconButton({ app.moveHomeRow(row, up = true) }, Modifier.handCursor(), enabled = i > 0) {
                Icon(Icons.Rounded.KeyboardArrowUp, "Nach oben", tint = Muted)
            }
            IconButton({ app.moveHomeRow(row, up = false) }, Modifier.handCursor(), enabled = i < rows.lastIndex) {
                Icon(Icons.Rounded.KeyboardArrowDown, "Nach unten", tint = Muted)
            }
        }
    }
}
