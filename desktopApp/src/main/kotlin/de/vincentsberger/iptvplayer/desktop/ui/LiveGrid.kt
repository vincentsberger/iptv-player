package de.vincentsberger.iptvplayer.desktop.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.ContextMenuItem
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.vincentsberger.iptvplayer.shared.AppState
import de.vincentsberger.iptvplayer.shared.Airing
import de.vincentsberger.iptvplayer.shared.EpgGrid
import de.vincentsberger.iptvplayer.shared.GridCell
import de.vincentsberger.iptvplayer.shared.channelNumberOf
import de.vincentsberger.iptvplayer.shared.data.EpgEntry
import de.vincentsberger.iptvplayer.shared.data.Item
import de.vincentsberger.iptvplayer.shared.data.hasMixedProviderTags
import de.vincentsberger.iptvplayer.shared.data.splitProviderTag
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Breite des festen Sender-Kopfs links in jeder Zeile. */
private val HeadWidth = 240.dp
private val RowHeight = 56.dp

/** Feste Breite je Minute – wie viele Stunden sichtbar sind, ergibt sich aus der Fensterbreite. */
private const val DP_PER_MIN = 6f
private const val SECONDS_PER_MIN = 60f

/** So viele Zeilen ober- und unterhalb der Auswahl laden ihr Programm schon vorab. */
private const val PREFETCH_ROWS = 5

/** Zeitverschiebung je Mausrad-Raste bzw. Touchpad-Einheit (Shift+Mausrad, seitliches Wischen). */
private const val SCROLL_S_PER_UNIT = 900f

private const val MINUTE_MS = 60_000L

/**
 * Zustand des Rasters: Auswahl als (Zeile, Zeitstelle) wie auf dem TV, dazu der frei verschiebbare Fensterbeginn.
 * Maus und Touchpad verschieben nur das Fenster, nie die Auswahl (Spec „Entscheidung beim Schreiben“). Gehalten von
 * `LiveScreen`, damit dessen Tastatur das Raster bewegen kann; neu je Kategorie und Filter.
 */
@Stable
internal class LiveGridState(now: Long) {
    var now by mutableLongStateOf(now)

    /** Fensterbeginn beim Öffnen und Ziel von „Jetzt“. */
    val opening: Long get() = EpgGrid.openingStart(now)
    var row by mutableIntStateOf(0)
    var anchor by mutableLongStateOf(now)
    var windowStart by mutableLongStateOf(EpgGrid.openingStart(now))
    var visibleS by mutableLongStateOf(EpgGrid.VISIBLE_S)

    /** Spätestes Datenende über die geladenen Zeilen; wächst beim Nachladen. */
    var right by mutableLongStateOf(EpgGrid.openingStart(now) + EpgGrid.VISIBLE_S)

    /** Sendung unter der Maus (nach kurzem Verweilen) – die Info-Leiste zeigt sie statt der Auswahl. */
    var preview by mutableStateOf<Pair<Int, GridCell>?>(null)

    /** Zuletzt mit der Tastatur bewegt: Zellen, die unter die ruhende Maus rollen, zeigen keine Vorschau. */
    var keyboardLast by mutableStateOf(false)

    /** Letzte Zeigerposition – nur echte Bewegung beendet [keyboardLast] (Compose meldet nach Layout-Wechseln Moves). */
    var pointerAt: Offset = Offset.Unspecified

    /** Zählt Tastatur-Schritte: Die Liste rollt dann die Auswahl ins Bild, auch wenn die Zeile gleich bleibt (◀▶). */
    var keyMoves by mutableIntStateOf(0)
}

@Composable
internal fun rememberLiveGridState(key: Any, now: () -> Long): LiveGridState = remember(key) { LiveGridState(now()) }

/**
 * Raster-Logik für die aktuelle Senderliste: Grenzen, Zellen je Zeile, Auswahl und die Klick-Regel. Je Komposition neu
 * gebaut (billig) – so passen Sender, Programm und Zustand immer zusammen.
 */
internal class GridContext(val app: AppState, val channels: List<Item>, val state: LiveGridState) {
    val left: Long = EpgGrid.leftLimit(state.now, state.opening, channels.maxOfOrNull { it.archiveDays } ?: 0)
    val right: Long get() = state.right

    /** Ausgewählte Zeile, begrenzt auf die Liste – sie kann kürzer werden (Favorit entfernt, Neuladen). */
    val row: Int get() = state.row.coerceIn(0, maxOf(0, channels.lastIndex))

    fun cellsOf(i: Int): List<GridCell> = EpgGrid.cells(channels.getOrNull(i)?.let(app::gridProgramme).orEmpty(), left, right)

    /** Ausgewählte Zelle (Zeile + Zelle an der Zeitstelle), null ohne Sender. */
    fun selected(): GridCell? {
        if (channels.getOrNull(row) == null) return null
        val cells = cellsOf(row)
        return cells.getOrNull(EpgGrid.cellAt(cells, state.anchor))
    }

    fun select(i: Int, cell: GridCell) {
        state.row = i
        // Nicht vor dem Fenster: Eine links abgeschnittene Sendung soll das Fenster nicht zurückholen.
        state.anchor = maxOf(cell.start, minOf(state.windowStart, cell.end - 1))
    }

    /** Fensterbeginn frei verschieben (Maus, Touchpad), begrenzt auf die Grenzen. */
    fun scrollBy(seconds: Long) {
        state.windowStart = EpgGrid.clampWindow(state.windowStart + seconds, left, right, state.visibleS)
    }

    fun jumpToNow() {
        state.windowStart = EpgGrid.clampWindow(state.opening, left, right, state.visibleS)
    }

    /**
     * Tastatur: ▲▼ um [dRow] Sender (Zeitstelle bleibt, `EpgGrid.verticalAnchor`), ◀▶ um [dCell] Sendungen. Ist die
     * Auswahl aus dem Bild gerollt, holt der erste Schritt die Ansicht zu ihr zurück und geht von ihr aus. `false` nur,
     * wenn ◀ an der linken Grenze steht – der Aufrufer wechselt dann in die Kategorien.
     */
    fun move(dRow: Int, dCell: Int): Boolean {
        state.keyboardLast = true
        state.preview = null
        state.row = row
        state.keyMoves++
        val current = selected() ?: return true
        // Ansicht zurück zur Auswahl – nur so weit, dass ihre Zeitstelle sichtbar ist (nie an den Anfang langer/leerer Zellen).
        val window = showTime(state.windowStart, state.anchor)
        if (dRow != 0) moveRow(current, window, dRow) else return moveCell(window, dCell)
        return true
    }

    /** ▲▼ bewegt das Fenster nicht (wie auf dem TV) – außer die Zeitstelle läge außerhalb. */
    private fun moveRow(current: GridCell, window: Long, dRow: Int) {
        state.anchor = EpgGrid.verticalAnchor(current, window, state.now, state.anchor)
        state.row = (state.row + dRow).coerceIn(0, channels.lastIndex)
        state.windowStart = showTime(window, state.anchor)
    }

    private fun moveCell(window: Long, dCell: Int): Boolean {
        val cells = cellsOf(row)
        val next = cells.getOrNull(EpgGrid.cellAt(cells, state.anchor) + dCell)
        state.windowStart = next?.let { EpgGrid.scrollTo(window, it, left, right, state.visibleS) } ?: window
        next?.let { state.anchor = it.start }
        return next != null || dCell > 0
    }

    /** Enter: Klick-Regel auf die Auswahl. */
    fun activateSelected(onPlay: (Int) -> Unit) {
        selected()?.let { activate(row, it, onPlay) }
    }

    /**
     * Klick bzw. Enter auf [cell] in Zeile [i]: auswählen und – läuft gerade oder keine Sendung (Lücke, keine Daten) →
     * Sender abspielen; vergangen mit Archiv → nachträglich abspielen; sonst nur auswählen.
     */
    fun activate(i: Int, cell: GridCell, onPlay: (Int) -> Unit) {
        select(i, cell)
        val ch = channels.getOrNull(i) ?: return
        val entry = cell.entry
        when {
            entry == null || EpgGrid.airing(entry, state.now) == Airing.NOW -> onPlay(i)
            EpgGrid.airing(entry, state.now) == Airing.PAST && app.canCatchUp(ch, entry) -> app.playCatchup(ch, entry)
        }
    }
}

/** Fensterbeginn, bei dem [t] sichtbar ist: [window] selbst, sonst ab der halben Stunde vor [t]. */
private fun GridContext.showTime(window: Long, t: Long): Long =
    if (t >= window && t < window + state.visibleS) window else EpgGrid.clampWindow(EpgGrid.openingStart(t), left, right, state.visibleS)

/**
 * Programm-Raster der Live-TV-Seite (Spec `docs/superpowers/specs/2026-11-28-epg-grid-pc-design.md`): Sender untereinander,
 * Sendungen auf einer gemeinsamen, fließend scrollenden Zeitleiste, darunter die Info-Leiste. Logik aus `EpgGrid`, Laden
 * über die Warteschlange im `EpgStore` – nur sichtbare Zeilen plus Vorrat.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun LiveGrid(grid: GridContext, all: List<Item>, onPlay: (Int) -> Unit, modifier: Modifier = Modifier) {
    val app = grid.app
    val state = grid.state
    val channels = grid.channels
    // „Jetzt“ minütlich neu lesen – Jetzt-Linie und Einordnung laufen mit. Eigener Dispatcher: hält Tests (virtuelle Uhr) nicht auf.
    val localNow by produceState(app.localNow()) {
        withContext(Dispatchers.Default) {
            while (true) {
                delay(MINUTE_MS)
                value = app.localNow()
            }
        }
    }
    LaunchedEffect(localNow) { EpgGrid.seconds(localNow)?.let { state.now = it } }
    LaunchedEffect(grid.row, channels) {
        for (i in grid.row - PREFETCH_ROWS..grid.row + PREFETCH_ROWS) channels.getOrNull(i)?.let(app::requestProgramme)
    }
    // Je Kategorie/Filter neu: die Liste beginnt oben, bei der Auswahl.
    val listState = remember(state) { LazyListState() }
    // Tastatur holt die Auswahl ins Bild; Maus-Scrollen verschiebt nur die Ansicht.
    LaunchedEffect(state.keyMoves) {
        val row = grid.row
        val visible = listState.layoutInfo.visibleItemsInfo
        if (visible.isNotEmpty() && visible.none { it.index == row && it.offset >= 0 }) {
            listState.animateScrollToItem((row - 2).coerceAtLeast(0))
        }
    }
    val selected = grid.selected()
    // Länderkürzel nur, wenn die Liste Sender mehrerer Länder mischt.
    val mixedCountries = remember(channels) { hasMixedProviderTags(channels) }

    Column(modifier) {
        BoxWithConstraints(
            Modifier.weight(1f).fillMaxWidth().testTag("live-grid")
                .onPointerEvent(PointerEventType.Move) {
                    val at = it.changes.first().position
                    if (at != state.pointerAt) { state.pointerAt = at; state.keyboardLast = false }
                }
                .onPointerEvent(PointerEventType.Exit) { state.preview = null }
                // Initial-Durchgang: vor der Liste entscheiden – waagerecht schiebt die Zeit, senkrecht blättert die Liste.
                .onPointerEvent(PointerEventType.Scroll, PointerEventPass.Initial) { ev ->
                    val d = ev.changes.first().scrollDelta
                    val units = when {
                        d.x != 0f -> d.x
                        ev.keyboardModifiers.isShiftPressed -> d.y
                        else -> return@onPointerEvent
                    }
                    grid.scrollBy((units * SCROLL_S_PER_UNIT).toLong())
                    ev.changes.forEach { it.consume() }
                },
        ) {
            val trackWidth = maxWidth - HeadWidth
            val dpPerSec = (DP_PER_MIN / SECONDS_PER_MIN).dp
            val visibleS = (trackWidth.value / dpPerSec.value).toLong().coerceAtLeast(EpgGrid.SLOT_S)
            // Auch auf state gekeyt: Ein neuer Zustand (Kategorie, Filter) startet mit der Vorgabe, nicht mit der echten Breite.
            LaunchedEffect(visibleS, state) {
                state.visibleS = visibleS
                state.windowStart = EpgGrid.clampWindow(state.windowStart, grid.left, grid.right, visibleS)
            }
            Column(Modifier.fillMaxSize()) {
                TimeHeader(state.windowStart, visibleS, dpPerSec)
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    LazyColumn(Modifier.fillMaxSize(), state = listState, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        itemsIndexed(channels, key = { i, ch -> "$i:${ch.url}" }) { i, ch ->
                            DisposableEffect(ch.url) {
                                app.requestProgramme(ch)
                                onDispose { app.releaseProgramme(ch) }
                            }
                            val programme = app.gridProgramme(ch)
                            // Auch auf state gekeyt: Zeilen mit gleichem Schlüssel bleiben beim Filtern stehen, der neue Zustand braucht ihr Ende.
                            LaunchedEffect(programme, state) {
                                if (programme != null) state.right = maxOf(state.right, EpgGrid.rightLimit(listOf(programme), state.opening))
                                // Ganzes Programm leer → „Jetzt/Danach“ als Rückfall holen.
                                if (programme?.isEmpty() == true) app.requestEpg(ch)
                            }
                            val cells = remember(programme, grid.left, grid.right) { programme?.let { EpgGrid.cells(it, grid.left, grid.right) } }
                            GridRow(
                                grid, i, ch, number = remember(ch, all) { channelNumberOf(ch, all) }, cells = cells,
                                selectedCell = if (i == grid.row) selected else null,
                                dpPerSec = dpPerSec, visibleS = visibleS, showCountry = mixedCountries, onPlay = onPlay,
                            )
                        }
                    }
                    NowLine(state.now, state.windowStart, visibleS, dpPerSec)
                }
            }
        }
        val shown = state.preview?.takeIf { it.first in channels.indices } ?: selected?.let { grid.row to it }
        GridInfoBar(grid, shown, onPlay, Modifier.padding(top = 12.dp))
    }
}

/** Kopfzeile: Uhrzeiten halbstündlich, ab der ersten halben Stunde im Fenster; um Mitternacht mit Wochentag. */
@Composable
private fun TimeHeader(windowStart: Long, visibleS: Long, dpPerSec: Dp) {
    Box(Modifier.fillMaxWidth().height(28.dp).clipToBounds()) {
        var t = windowStart - windowStart.mod(EpgGrid.SLOT_S)
        if (t < windowStart) t += EpgGrid.SLOT_S
        while (t < windowStart + visibleS) {
            Text(
                EpgGrid.timeLabel(t), fontSize = 13.sp, fontFamily = Mono, color = Muted, maxLines = 1,
                modifier = Modifier.offset(x = HeadWidth + dpPerSec * (t - windowStart).toFloat()).padding(start = 6.dp).testTag("grid-time"),
            )
            t += EpgGrid.SLOT_S
        }
    }
}

/** Senkrechte Linie bei „jetzt“, nur wenn „jetzt“ im Fenster liegt. */
@Composable
private fun NowLine(now: Long, windowStart: Long, visibleS: Long, dpPerSec: Dp) {
    if (now < windowStart || now >= windowStart + visibleS) return
    Box(Modifier.offset(x = HeadWidth + dpPerSec * (now - windowStart).toFloat()).width(2.dp).fillMaxHeight().background(Signal).testTag("grid-now"))
}

@Composable
private fun GridRow(
    grid: GridContext, index: Int, channel: Item, number: Int,
    /** null = Programm wird noch geladen. */
    cells: List<GridCell>?,
    selectedCell: GridCell?, dpPerSec: Dp, visibleS: Long, showCountry: Boolean, onPlay: (Int) -> Unit,
) {
    val state = grid.state
    Row(Modifier.fillMaxWidth().height(RowHeight), verticalAlignment = Alignment.CenterVertically) {
        ChannelHead(grid.app, channel, number, showCountry) { onPlay(index) }
        Box(Modifier.weight(1f).fillMaxHeight().clipToBounds()) {
            if (cells == null) {
                Text("Programm wird geladen …", color = Muted, fontSize = 14.sp, modifier = Modifier.align(Alignment.CenterStart).padding(start = 12.dp))
                return@Box
            }
            val windowStart = state.windowStart
            val windowEnd = windowStart + visibleS
            cells.filter { it.end > windowStart && it.start < windowEnd }.forEach { cell ->
                val from = maxOf(cell.start, windowStart)
                val to = minOf(cell.end, windowEnd)
                val dim = cell.entry?.let { EpgGrid.airing(it, state.now) == Airing.PAST && !grid.app.canCatchUp(channel, it) } ?: false
                GridCellView(
                    cell, selected = cell == selectedCell, dim = dim,
                    tag = "grid-cell:${splitProviderTag(channel.name).name}:${cell.entry?.title ?: NO_DATA}",
                    onHover = { if (!state.keyboardLast) state.preview = index to cell },
                    onClick = { grid.activate(index, cell, onPlay) },
                    modifier = Modifier.offset(x = dpPerSec * (from - windowStart).toFloat()).width(dpPerSec * (to - from).toFloat())
                        .fillMaxHeight().padding(end = 3.dp),
                )
            }
        }
    }
}

private const val NO_DATA = "Keine Programmdaten"

@Composable
private fun ChannelHead(app: AppState, channel: Item, number: Int, showCountry: Boolean, onPlay: () -> Unit) {
    val favorite = channel.favKey in app.favorites
    WithContextMenu(listOf(ContextMenuItem("Ansehen", onPlay), ContextMenuItem(favoriteMenuLabel(favorite)) { app.toggleFavorite(channel) })) {
        Row(
            Modifier.width(HeadWidth).fillMaxHeight().padding(end = 6.dp).clip(Corner).background(Surface1)
                .handCursor().clickable(onClick = onPlay).padding(start = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(number.toString().padStart(2, '0'), fontSize = 13.sp, fontFamily = Mono, color = Muted, maxLines = 1, modifier = Modifier.widthIn(min = 30.dp))
            ChannelLogo(channel, 30.dp)
            val tagged = splitProviderTag(channel.name)
            tagged.tag?.takeIf { showCountry }?.let { FlagOrTag(it, Modifier.padding(start = 8.dp)) }
            Text(
                tagged.name, color = TextColor, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(start = 8.dp),
            )
            Icon(
                if (favorite) Icons.Rounded.Star else Icons.Rounded.StarBorder, "Favorit", tint = if (favorite) Signal else Muted,
                modifier = Modifier.padding(end = 6.dp).size(18.dp).handCursor().clickable { app.toggleFavorite(channel) },
            )
        }
    }
}

@Composable
private fun GridCellView(
    cell: GridCell, selected: Boolean, dim: Boolean, tag: String,
    onHover: () -> Unit, onClick: () -> Unit, modifier: Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    // Erst nach kurzem Verweilen – wie in der Liste: Wer quer übers Raster fährt, streift Sendungen nur.
    LaunchedEffect(hovered) { if (hovered) { delay(LIVE_PREVIEW_DELAY_MS); onHover() } }
    val entry = cell.entry
    Box(
        modifier.alpha(if (dim && !selected) 0.45f else 1f).clip(Corner).background(if (selected || hovered) Surface2 else Surface1)
            .then(if (selected) Modifier.border(2.dp, Signal, Corner) else Modifier)
            .hoverable(interaction).handCursor().clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .semantics(mergeDescendants = true) { this.selected = selected }.testTag(tag)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Column {
            Text(entry?.title ?: NO_DATA, color = if (entry == null) Muted else TextColor, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (entry != null) Text(entry.start, color = Muted, fontSize = 12.sp, fontFamily = Mono, maxLines = 1)
        }
    }
}

/** Info-Leiste unter dem Raster: Sendung unter der Maus, sonst die Auswahl; Knopf je nach Sendung. */
@Composable
private fun GridInfoBar(grid: GridContext, shown: Pair<Int, GridCell>?, onPlay: (Int) -> Unit, modifier: Modifier) {
    val ch = shown?.let { grid.channels.getOrNull(it.first) }
    val entry = shown?.second?.entry
    Column(modifier.fillMaxWidth().heightIn(min = 112.dp).panel().padding(16.dp).semantics(mergeDescendants = true) {}.testTag("grid-info")) {
        if (ch == null || entry == null) {
            Kicker(ch?.let { splitProviderTag(it.name).name } ?: "Programm")
            Text(
                "Zeig mit der Maus auf eine Sendung, um mehr zu sehen. Ein Klick auf eine laufende Sendung startet den Sender, " +
                    "Shift+Mausrad verschiebt die Zeit.",
                color = Muted, modifier = Modifier.padding(top = 6.dp),
            )
            return@Column
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Kicker(splitProviderTag(ch.name).name)
                Text(entry.title, color = TextColor, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(timeText(entry), color = Muted, fontFamily = Mono, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
                if (entry.description.isNotBlank()) {
                    Text(
                        entry.description, color = TextColor, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
            InfoAction(grid, shown.first, ch, entry, onPlay)
        }
    }
}

@Composable
private fun InfoAction(grid: GridContext, index: Int, channel: Item, entry: EpgEntry, onPlay: (Int) -> Unit) {
    val airing = EpgGrid.airing(entry, grid.state.now)
    Box(Modifier.padding(start = 16.dp)) {
        when {
            airing == Airing.NOW -> PrimaryButton("Ansehen", Icons.Rounded.PlayArrow) { onPlay(index) }
            airing == Airing.PAST && grid.app.canCatchUp(channel, entry) ->
                SecondaryButton("Nachträglich ansehen", Icons.Rounded.History) { grid.app.playCatchup(channel, entry) }
            // Künftig: hier entsteht später „Erinnern“.
        }
    }
}

/** „28.11. · 20:15–21:45“. */
private fun timeText(entry: EpgEntry): String {
    val day = entry.startAt.take(10).split('-').let { if (it.size == 3) "${it[2]}.${it[1]}. · " else "" }
    return "$day${entry.start}–${entry.end}"
}
