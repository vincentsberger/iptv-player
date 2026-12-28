package de.vincentsberger.iptvplayer.desktop.ui

import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.vincentsberger.iptvplayer.desktop.download.DesktopDownloads
import de.vincentsberger.iptvplayer.desktop.download.LocalDownloads
import de.vincentsberger.iptvplayer.desktop.download.usedBytes
import de.vincentsberger.iptvplayer.shared.AppState
import de.vincentsberger.iptvplayer.shared.DownloadInfo
import de.vincentsberger.iptvplayer.shared.DownloadRules
import de.vincentsberger.iptvplayer.shared.DownloadTap
import de.vincentsberger.iptvplayer.shared.Tab
import de.vincentsberger.iptvplayer.shared.data.Item
import de.vincentsberger.iptvplayer.shared.data.Season
import de.vincentsberger.iptvplayer.shared.downloadStartMessage
import de.vincentsberger.iptvplayer.shared.downloadStatus
import de.vincentsberger.iptvplayer.shared.downloadTap
import de.vincentsberger.iptvplayer.shared.formatBytes
import de.vincentsberger.iptvplayer.shared.isOpenDownload

/** Fertige Downloads als abspielbare Liste, neueste zuerst. */
internal fun DesktopDownloads.doneItems(): List<Item> = all.filter { it.state == DownloadInfo.State.DONE }.map { it.item }

/** „3 Titel · 4,2 GB belegt · noch 120,0 GB frei“. */
internal fun downloadSummary(downloads: DesktopDownloads): String =
    "${downloads.all.size} Titel · ${formatBytes(downloads.usedBytes())} belegt · noch ${formatBytes(downloads.freeBytes())} frei"

/** Downloads: alles, was offline auf dem Rechner liegt oder gerade lädt. */
@Composable
internal fun DownloadsScreen(app: AppState) {
    val downloads = LocalDownloads.current
    val all = downloads.all
    // Freien Platz nicht bei jedem Fortschritt neu abfragen – nur, wenn sich die Liste oder ein Zustand ändert.
    val summary = remember(all.map { it.item.url to it.state }) { downloadSummary(downloads) }
    Column(Modifier.fillMaxSize()) {
        PageHeader("Downloads", summary, Icons.Rounded.DownloadForOffline)
        if (all.isEmpty()) {
            EmptyView(
                "Noch nichts heruntergeladen",
                "Filme lädst du auf ihrer Seite herunter, ganze Staffeln in der Serie, einzelne Folgen per Rechtsklick. " +
                    "So laufen sie auch ohne Internet.",
                Icons.Rounded.Download,
            )
            return@Column
        }
        if (DownloadRules.hasOpen(all)) {
            Text(
                "Schließt du die App, geht es beim nächsten Start weiter.", color = Muted, fontSize = 14.sp,
                modifier = Modifier.padding(start = 40.dp, bottom = 14.dp),
            )
        }
        val state = rememberLazyListState()
        Box {
            LazyColumn(
                state = state, contentPadding = PaddingValues(start = 40.dp, end = 40.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(all, key = { it.item.url }) { info ->
                    DownloadRow(info, onPlay = { downloads.doneItems().let { app.play(it, it.indexOf(info.item)) } })
                }
            }
            VerticalScrollbar(rememberScrollbarAdapter(state), Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(end = 8.dp))
        }
    }
}

@Composable
private fun DownloadRow(info: DownloadInfo, onPlay: () -> Unit) {
    val downloads = LocalDownloads.current
    val done = info.state == DownloadInfo.State.DONE
    var confirm by remember { mutableStateOf(false) }
    Row(
        Modifier.widthIn(max = 900.dp).fillMaxWidth().panel().padding(horizontal = 20.dp, vertical = 14.dp).testTag("download:${info.item.name}"),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(sectionIcon(info.item.section), null, tint = Muted, modifier = Modifier.size(22.dp))
        Column(Modifier.weight(1f)) {
            Text(info.item.name, color = TextColor, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(downloadStatus(info), color = if (info.state == DownloadInfo.State.FAILED) Danger else Muted, fontSize = 14.sp)
            if (isOpenDownload(info.state)) ProgressBar(info.progress ?: 0f, Modifier.fillMaxWidth().padding(top = 8.dp))
        }
        if (done) PrimaryButton("Abspielen", Icons.Rounded.PlayArrow, onClick = onPlay)
        if (info.state == DownloadInfo.State.FAILED) SecondaryButton("Erneut laden", Icons.Rounded.Refresh) { downloads.retry(info.item.url) }
        // Fehlgeschlagenes ohne Rückfrage: Da geht nichts verloren, was man ansehen könnte.
        val label = when (info.state) {
            DownloadInfo.State.DONE -> "Löschen"
            DownloadInfo.State.FAILED -> "Entfernen"
            else -> "Abbrechen"
        }
        SecondaryButton(label, if (done) Icons.Rounded.DeleteOutline else Icons.Rounded.Close) {
            if (info.state == DownloadInfo.State.FAILED) downloads.remove(info.item.url) else confirm = true
        }
    }
    if (confirm) {
        RemoveDownloadDialog(info.item.name, done, onConfirm = { confirm = false; downloads.remove(info.item.url) }, onDismiss = { confirm = false })
    }
}

@Composable
private fun RemoveDownloadDialog(name: String, done: Boolean, onConfirm: () -> Unit, onDismiss: () -> Unit) = ConfirmDialog(
    title = if (done) "Download löschen?" else "Download abbrechen?",
    text = if (done) "„$name“ wird von diesem Rechner gelöscht. Beim Anbieter bleibt der Titel verfügbar."
    else "Der bisher geladene Teil von $name wird verworfen.",
    confirmLabel = if (done) "Löschen" else "Abbrechen und verwerfen",
    onConfirm = onConfirm,
    onDismiss = onDismiss,
)

/** Download-Knopf auf der Filmseite: laden, nach Fehler erneut, laufend abbrechen (mit Rückfrage), fertig → „Downloads“. */
@Composable
internal fun MovieDownloadButton(app: AppState, movie: Item, onMessage: (String?) -> Unit) {
    if (!DownloadRules.canDownload(movie)) return
    val downloads = LocalDownloads.current
    val info = downloads.infoFor(movie.url)
    var confirm by remember(movie.url) { mutableStateOf(false) }
    val label = when {
        info == null -> "Herunterladen"
        info.state == DownloadInfo.State.FAILED -> "Erneut laden"
        info.state == DownloadInfo.State.DONE -> "In Downloads"
        else -> info.progress?.let { "Lädt · ${(it * PERCENT).toInt()} %" } ?: "Wartet"
    }
    val icon = if (info?.state == DownloadInfo.State.DONE) Icons.Rounded.DownloadForOffline else Icons.Rounded.Download
    SecondaryButton(label, icon, modifier = Modifier.testTag("movie:download")) {
        when (downloadTap(info?.state, confirming = false)) {
            DownloadTap.START -> onMessage(downloadStartMessage(downloads.start(movie), downloads.freeBytes()))
            DownloadTap.RETRY -> downloads.retry(movie.url)
            DownloadTap.ASK_CANCEL, DownloadTap.CANCEL -> confirm = true
            DownloadTap.NONE -> { app.closeDetailTo(Tab.DOWNLOADS) }
        }
    }
    if (confirm) {
        RemoveDownloadDialog(
            "„${movie.name}“", done = false,
            onConfirm = { confirm = false; onMessage(null); downloads.remove(movie.url) }, onDismiss = { confirm = false },
        )
    }
}

/** Ganze Staffel laden; laufende Folgen dieser Staffel abbrechen (mit Rückfrage) – fertige bleiben. */
@Composable
internal fun SeasonDownloadButton(season: Season, onMessage: (String?) -> Unit) {
    val downloads = LocalDownloads.current
    val episodes = season.episodes.filter(DownloadRules::canDownload)
    if (episodes.isEmpty()) return
    val open = episodes.filter { isOpenDownload(downloads.infoFor(it.url)?.state) }
    val known = episodes.count { downloads.infoFor(it.url) != null }
    var confirm by remember(season) { mutableStateOf(false) }
    val label = when {
        open.isNotEmpty() -> "Staffel-Download abbrechen"
        known == episodes.size -> "Staffel heruntergeladen"
        else -> "Staffel herunterladen"
    }
    SecondaryButton(label, Icons.Rounded.Download, modifier = Modifier.testTag("season:download")) {
        if (open.isNotEmpty()) {
            confirm = true
        } else {
            val free = downloads.freeBytes()
            onMessage(episodes.map(downloads::start).firstNotNullOfOrNull { downloadStartMessage(it, free) })
        }
    }
    if (confirm) {
        RemoveDownloadDialog(
            if (open.size == 1) "1 Folge" else "${open.size} Folgen", done = false,
            onConfirm = { confirm = false; onMessage(null); open.forEach { downloads.remove(it.url) } }, onDismiss = { confirm = false },
        )
    }
}

/** Menüeintrag einer Folge (Rechtsklick); null = lässt sich nicht laden. */
internal fun episodeDownloadAction(downloads: DesktopDownloads, episode: Item): Pair<String, () -> Unit>? {
    if (!DownloadRules.canDownload(episode)) return null
    val state = downloads.infoFor(episode.url)?.state
    return when {
        state == null -> "Herunterladen" to { downloads.start(episode); Unit }
        state == DownloadInfo.State.FAILED -> "Erneut laden" to { downloads.retry(episode.url) }
        state == DownloadInfo.State.DONE -> "Download löschen" to { downloads.remove(episode.url) }
        else -> "Download abbrechen" to { downloads.remove(episode.url) }
    }
}

/** Detail-Fenster schließen und Bereich wechseln – sonst wechselte er unsichtbar darunter. */
private fun AppState.closeDetailTo(tab: Tab) {
    while (detailItemOf(screen) != null) back()
    selectTab(tab)
}

private const val PERCENT = 100
