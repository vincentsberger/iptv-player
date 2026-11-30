package de.vincentsberger.iptvplayer.app.ui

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import de.vincentsberger.iptvplayer.shared.AppState
import de.vincentsberger.iptvplayer.shared.OverviewRow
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

/** Übersicht nach dem Laden: Anzahl je Bereich, Veränderung, Warnungen – wartet immer auf „Weiter“ (hat den Fokus). */
@Composable
fun PlaylistOverviewScreen(vm: AppState, rows: List<OverviewRow>) {
    val continueFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { continueFocus.requestFocus() } }
    Box(Modifier.fillMaxSize(), Alignment.Center) {
        Column(Modifier.width(620.dp)) {
            Masthead(30.sp)
            Headline("Playlist", 28.sp, Modifier.padding(top = 32.dp))
            val stand = rows.mapNotNull { it.loadedAt }.minOrNull()?.let { " · Stand: ${standLabel(it)}" }.orEmpty()
            Text(vm.accountLabel + stand, color = Muted, fontSize = 15.sp, modifier = Modifier.padding(top = 4.dp, bottom = 18.dp))
            rows.forEach { row ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 9.dp)) {
                    Icon(sectionIcon(row.section), tint = Muted, size = 22.dp)
                    Text(row.section.title, fontSize = 17.sp, modifier = Modifier.width(120.dp).padding(start = 12.dp))
                    Text("${formatCount(row.count)} ${countLabel(row.section)}", fontFamily = Mono, fontSize = 17.sp, modifier = Modifier.weight(1f))
                    val warn = row.warning != null
                    Icon(if (warn) Icons.Rounded.Warning else Icons.Rounded.Check, tint = if (warn) Danger else Signal, size = 20.dp)
                    Text(overviewNote(row), color = if (warn) Danger else Muted, fontSize = 15.sp, modifier = Modifier.width(270.dp).padding(start = 10.dp))
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 26.dp), horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End)) {
                TvButton("Neu laden", Modifier.testTag("overview:reload"), icon = Icons.Rounded.Refresh) { vm.reloadFromNetwork() }
                TvButton("Weiter", Modifier.focusRequester(continueFocus).testTag("overview:continue"), style = ButtonStyle.Primary) { vm.continueFromOverview() }
            }
        }
    }
}

/**
 * Ladebildschirm nach Anmeldung/Start: Logo, welcher Bereich gerade gesucht wird, Gesamtbalken und je Bereich der aktuelle
 * Schritt mit Zähler („12.400 Einträge empfangen …“) – so sieht man auch bei großen Playlists, dass sich etwas bewegt.
 */
@Composable
fun PlaylistLoadingScreen(vm: AppState) {
    val sections = vm.sections
    val progress = overallProgress(sections)
    val firstOpen = Section.entries.firstOrNull { s -> sections[s].let { it == null || it.loading } }
    Box(Modifier.fillMaxSize(), Alignment.Center) {
        Column(Modifier.width(560.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            LogoLoader(110.dp, label = null)
            Headline(loadingHeadline(sections) ?: "Playlist wird geladen", 28.sp, Modifier.padding(top = 20.dp))
            Text(
                "Große Playlists brauchen beim ersten Laden etwas länger.", color = Muted, textAlign = TextAlign.Center, fontSize = 17.sp,
                modifier = Modifier.padding(top = 6.dp, bottom = 26.dp),
            )
            Row(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                Text("Gesamt", color = Muted, fontSize = 16.sp, modifier = Modifier.weight(1f))
                Text("${(progress * PERCENT).roundToInt()} %", color = Muted, fontSize = 16.sp)
            }
            ProgressBar(progress, Modifier.fillMaxWidth().padding(bottom = 20.dp), height = 6.dp)
            Section.entries.forEach { s ->
                val raw = sections[s]
                val step = loadStep(raw, s == firstOpen)
                LoadingStep(s, step, sectionStatusText(step, raw, raw?.items?.size ?: 0, s))
            }
        }
    }
}

@Composable
private fun LoadingStep(section: Section, step: LoadStep, status: String) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Icon(sectionIcon(section), tint = Muted, size = 24.dp)
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Text(section.title, fontSize = 19.sp)
            Text(status, color = if (step == LoadStep.FAILED) Danger else Muted, fontSize = 16.sp)
        }
        LoadCheck(step)
    }
}

private const val PERCENT = 100
