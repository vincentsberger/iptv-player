package de.vincentsberger.iptvplayer.desktop.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.vincentsberger.iptvplayer.shared.AppState
import de.vincentsberger.iptvplayer.shared.OverviewRow
import de.vincentsberger.iptvplayer.shared.SectionState
import de.vincentsberger.iptvplayer.shared.brand.LoadStep
import de.vincentsberger.iptvplayer.shared.brand.loadStep
import de.vincentsberger.iptvplayer.shared.brand.loadingHeadline
import de.vincentsberger.iptvplayer.shared.brand.overallProgress
import de.vincentsberger.iptvplayer.shared.brand.sectionStatusText
import de.vincentsberger.iptvplayer.shared.countLabel
import de.vincentsberger.iptvplayer.shared.data.Section
import de.vincentsberger.iptvplayer.shared.formatCount
import de.vincentsberger.iptvplayer.shared.overviewNote
import de.vincentsberger.iptvplayer.shared.standLabel
import kotlin.math.roundToInt

/** Ladebildschirm nach Anmeldung/Start. */
@Composable
fun PlaylistLoadingScreen(app: AppState) = PlaylistLoadingView(app.sections)

/**
 * Ladebildschirm: Logo, welcher Bereich gerade gesucht wird, Gesamtbalken und je Bereich der aktuelle Schritt mit Zähler
 * („12.400 Einträge empfangen …“) – so sieht man auch bei großen Playlists, dass sich etwas bewegt.
 */
@Composable
fun PlaylistLoadingView(sections: Map<Section, SectionState?>) {
    val progress = overallProgress(sections)
    Box(Modifier.fillMaxSize(), Alignment.Center) {
        Column(Modifier.width(420.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.testTag("loading-logo")) { LogoLoader(120.dp, label = null) }
            Headline(loadingHeadline(sections) ?: "Playlist wird geladen", 22.sp, Modifier.padding(top = 20.dp))
            Text(
                "Große Playlists brauchen beim ersten Laden etwas länger.", color = Muted, textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 6.dp, bottom = 24.dp),
            )
            Row(Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
                Text("Gesamt", color = Muted, fontSize = 13.sp, modifier = Modifier.weight(1f))
                Text("${(progress * PERCENT).roundToInt()} %", color = Muted, fontSize = 13.sp)
            }
            ProgressBar(progress, Modifier.fillMaxWidth().padding(bottom = 18.dp), height = 4.dp)
            val active = Section.entries.firstOrNull { sections[it].let { raw -> raw == null || raw.loading } }
            Section.entries.forEach { s ->
                val raw = sections[s]
                val step = loadStep(raw, s == active)
                LoadingStep(s, step, sectionStatusText(step, raw, raw?.items?.size ?: 0, s))
            }
        }
    }
}

/** Übersicht nach dem Laden: Anzahl je Bereich, Veränderung, Warnungen – wartet immer auf „Weiter“. */
@Composable
fun PlaylistOverviewScreen(app: AppState, rows: List<OverviewRow>) {
    Box(Modifier.fillMaxSize(), Alignment.Center) {
        Column(Modifier.width(560.dp)) {
            Masthead(30.sp)
            Headline("Playlist", 28.sp, Modifier.padding(top = 32.dp))
            val stand = rows.mapNotNull { it.loadedAt }.minOrNull()?.let { " · Stand: ${standLabel(it)}" }.orEmpty()
            Text(app.accountLabel + stand, color = Muted, modifier = Modifier.padding(top = 4.dp, bottom = 18.dp))
            rows.forEach { OverviewLine(it) }
            Row(Modifier.fillMaxWidth().padding(top = 26.dp), horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End)) {
                SecondaryButton("Neu laden", Icons.Rounded.Refresh) { app.reloadFromNetwork() }
                PrimaryButton("Weiter", Icons.Rounded.ChevronRight) { app.continueFromOverview() }
            }
        }
    }
}

@Composable
private fun OverviewLine(row: OverviewRow) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 9.dp)) {
        Icon(sectionIcon(row.section), null, tint = Muted, modifier = Modifier.size(20.dp))
        Text(row.section.title, modifier = Modifier.width(110.dp).padding(start = 12.dp))
        Text("${formatCount(row.count)} ${countLabel(row.section)}", fontFamily = Mono, modifier = Modifier.weight(1f))
        val warn = row.warning != null
        if (warn) Icon(Icons.Rounded.Warning, null, tint = Danger, modifier = Modifier.size(18.dp))
        else Icon(Icons.Rounded.Check, null, tint = Signal, modifier = Modifier.size(18.dp))
        Text(overviewNote(row), color = if (warn) Danger else Muted, fontSize = 14.sp, modifier = Modifier.width(250.dp).padding(start = 10.dp))
    }
}

@Composable
private fun LoadingStep(section: Section, step: LoadStep, status: String) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Icon(sectionIcon(section), null, tint = Muted, modifier = Modifier.size(20.dp))
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(section.title)
            Text(status, color = if (step == LoadStep.FAILED) Danger else Muted, fontSize = 13.sp)
        }
        LoadCheck(step)
    }
}

private const val PERCENT = 100
