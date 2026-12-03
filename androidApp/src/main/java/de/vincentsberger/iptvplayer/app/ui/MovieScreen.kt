package de.vincentsberger.iptvplayer.app.ui

import de.vincentsberger.iptvplayer.shared.formatBytes
import de.vincentsberger.iptvplayer.shared.DownloadInfo
import de.vincentsberger.iptvplayer.shared.DownloadStartResult
import de.vincentsberger.iptvplayer.shared.DownloadTap
import de.vincentsberger.iptvplayer.shared.downloadTap
import de.vincentsberger.iptvplayer.shared.isOpenDownload
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.tv.material3.Text
import coil.compose.AsyncImage
import de.vincentsberger.iptvplayer.app.download.Downloads
import de.vincentsberger.iptvplayer.shared.AppState
import de.vincentsberger.iptvplayer.shared.data.Item
import de.vincentsberger.iptvplayer.shared.movieFacts
import de.vincentsberger.iptvplayer.shared.playLabel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Film-Detailseite: erst entscheiden, dann abspielen. Fokus startet auf „Abspielen“/„Weiterschauen“.
 * Passt der Text nicht auf den Bildschirm, führt ▼ von den Knöpfen in den Textblock; dort scrollen ▼/▲ die Seite.
 */
@Composable
fun MovieScreen(vm: AppState, movie: Item) {
    val info = vm.mediaInfoFor(movie)
    val resumeAt = vm.resumePositionOf(movie)
    val playFocus = remember { FocusRequester() }
    LaunchedEffect(movie.url) { delay(100); runCatching { playFocus.requestFocus() } }
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    val step = with(LocalDensity.current) { ScrollStep.toPx() }
    var textFocused by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize()) {
        KeyHintBar(Modifier.align(Alignment.BottomStart).zIndex(1f))
        Row(Modifier.fillMaxSize().padding(start = 64.dp, end = 64.dp, top = 56.dp, bottom = 72.dp)) {
            if (movie.logo != null) {
                AsyncImage(movie.logo, null, contentScale = ContentScale.Crop, modifier = Modifier.size(220.dp, 326.dp).clip(Corner))
            }
            Column(Modifier.padding(start = 40.dp).width(820.dp).fillMaxHeight().verticalScroll(scroll)) {
                Kicker("Film", Signal)
                Headline(movie.name, 40.sp, Modifier.padding(top = 6.dp), maxLines = 2)
                info?.originalTitle?.let { Text(it, color = Muted, fontSize = 17.sp, modifier = Modifier.padding(top = 2.dp)) }
                movieFacts(info).takeIf { it.isNotEmpty() }?.let { facts ->
                    Text(facts.joinToString("  ·  "), color = Muted, fontSize = 17.sp, modifier = Modifier.padding(top = 10.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 22.dp)) {
                    TvButton(playLabel(resumeAt), Modifier.focusRequester(playFocus).testTag("movie:play"), Icons.Rounded.PlayArrow, ButtonStyle.Primary) {
                        vm.play(listOf(movie), 0)
                    }
                    if (resumeAt > 0) TvButton("Von vorn", Modifier.testTag("movie:restart"), Icons.Rounded.Replay) { vm.play(listOf(movie), 0, fromStart = true) }
                    val fav = movie.favKey in vm.favorites
                    TvButton(if (fav) "Favorit" else "Merken", icon = if (fav) Icons.Rounded.Star else Icons.Rounded.StarBorder, selected = fav) { vm.toggleFavorite(movie) }
                    if (Downloads.canDownload(movie)) {
                        val dl = Downloads.infoFor(movie.url)
                        // Laufender Download: erster Druck fragt nach, zweiter bricht ab. Derselbe Button bleibt
                        // stehen, nur Beschriftung und Farbe wechseln – sonst verliert die Fernbedienung den Fokus.
                        var confirm by remember(movie.url) { mutableStateOf(false) }
                        val asking = confirm && isOpenDownload(dl?.state)
                        val label = when {
                            dl == null -> "Herunterladen"
                            dl.state == DownloadInfo.State.FAILED -> "Erneut laden"
                            dl.state == DownloadInfo.State.DONE -> "In Downloads"
                            asking -> "Wirklich abbrechen"
                            else -> "Download abbrechen"
                        }
                        TvButton(
                            label, Modifier.testTag("movie:download"), Icons.Rounded.Download,
                            style = if (asking) ButtonStyle.Danger else ButtonStyle.Secondary,
                            selected = dl?.state == DownloadInfo.State.DONE,
                        ) {
                            when (downloadTap(dl?.state, asking)) {
                                DownloadTap.START -> Feedback.show(
                                    when (Downloads.start(movie)) {
                                        DownloadStartResult.STARTED -> "Download gestartet – Fortschritt unter „Downloads“"
                                        DownloadStartResult.NO_SPACE -> "Zu wenig Speicher frei (noch ${formatBytes(Downloads.freeBytes())})"
                                        DownloadStartResult.NOT_POSSIBLE -> "Dieser Titel lässt sich nicht herunterladen"
                                        DownloadStartResult.ALREADY -> "Ist schon in den Downloads"
                                    }
                                )
                                DownloadTap.RETRY -> dl?.let(Downloads::retry)
                                DownloadTap.ASK_CANCEL -> confirm = true
                                DownloadTap.CANCEL -> { Downloads.remove(movie.url); confirm = false; Feedback.show("Download abgebrochen") }
                                DownloadTap.NONE -> Feedback.show("Ist schon in den Downloads")
                            }
                        }
                    }
                }
                // Nur fokussierbar, wenn es etwas zu scrollen gibt – sonst wäre es ein toter Halt für die Fernbedienung.
                Column(
                    Modifier.padding(top = 14.dp)
                        .focusProperties { canFocus = scroll.maxValue > 0 }
                        .onFocusChanged { textFocused = it.isFocused }
                        .onPreviewKeyEvent { e -> e.type == KeyEventType.KeyDown && scrollByKey(e.key, scroll, scope, step) }
                        .focusable()
                        .border(2.dp, if (textFocused) Signal else Color.Transparent, Corner)
                        .padding(12.dp)
                        .testTag("movie:text"),
                ) {
                    info?.plot?.let { Text(it, color = TextColor, fontSize = 18.sp, lineHeight = 27.sp) }
                    info?.director?.let { Credit("Regie", it) }
                    info?.cast?.takeIf { it.isNotEmpty() }?.let { Credit("Besetzung", it.joinToString(", ")) }
                    // Anbieter ohne Film-Infos (`"info": []`) oder Abruf gescheitert: geladen, nur leer – kein ewiges „wird geladen“.
                    if (info == null && !vm.mediaInfoLoaded(movie)) Text("Infos werden geladen …", color = Muted, fontSize = 16.sp)
                }
            }
        }
    }
}

/** So weit scrollt ein Druck auf ▼/▲ im Textblock (gut drei Zeilen). */
private val ScrollStep = 160.dp

/**
 * ▼/▲ im Textblock: scrollen, solange es in die Richtung weitergeht. Oben angekommen gibt ▲ den Fokus an die Knöpfe
 * zurück (false = Taste nicht verbraucht); unten verschluckt ▼ die Taste, damit der Fokus nicht ins Leere springt.
 */
private fun scrollByKey(key: Key, scroll: ScrollState, scope: CoroutineScope, step: Float): Boolean {
    val (delta, canMove) = when (key) {
        Key.DirectionDown -> step to scroll.canScrollForward
        Key.DirectionUp -> -step to scroll.canScrollBackward
        else -> return false
    }
    if (canMove) scope.launch { scroll.animateScrollBy(delta) }
    return canMove || key == Key.DirectionDown
}

@Composable
private fun Credit(label: String, text: String) {
    Column(Modifier.padding(top = 16.dp)) {
        Kicker(label)
        Text(text, color = TextColor, fontSize = 17.sp, modifier = Modifier.padding(top = 4.dp))
    }
}
