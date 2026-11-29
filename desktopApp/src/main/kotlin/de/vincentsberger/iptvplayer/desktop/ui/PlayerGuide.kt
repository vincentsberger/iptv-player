package de.vincentsberger.iptvplayer.desktop.ui

import androidx.compose.foundation.ContextMenuItem
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.vincentsberger.iptvplayer.shared.Airing
import de.vincentsberger.iptvplayer.shared.AppState
import de.vincentsberger.iptvplayer.shared.EpgGrid
import de.vincentsberger.iptvplayer.shared.GridCell
import de.vincentsberger.iptvplayer.shared.channelNumberOf
import de.vincentsberger.iptvplayer.shared.data.EpgEntry
import de.vincentsberger.iptvplayer.shared.data.Item
import de.vincentsberger.iptvplayer.shared.data.splitProviderTag
import kotlin.math.abs

private val CategoryWidth = 220.dp
private val HeadWidth = 220.dp
private val RowHeight = 52.dp

/**
 * Programm-Raster im PC-Player (Live TV): links Kategorien, rechts Sender × Sendungen über ein Zeitfenster
 * (Spec `2026-11-29-pc-epg-grid-design`). Tasten steuert `PlayerScreen` über [state]; die Maus wirkt hier direkt.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun PlayerGuide(state: PlayerGuideState, app: AppState, playing: Item, onEffect: (GuideEffect) -> Unit, modifier: Modifier = Modifier) {
    val cursor = state.cursor
    Box(modifier.testTag("guide")) {
        Column(Modifier.fillMaxSize().padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 12.dp)) {
            Row(Modifier.weight(1f).fillMaxWidth()) {
                GuideCategories(state)
                if (state.channels.isEmpty()) {
                    Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                        Text("Keine Sender", color = Muted, fontSize = 18.sp)
                    }
                } else {
                    // Mausrad: Sender; Shift + Rad oder waagerechtes Wischen: Zeit. Touchpads liefern kleine Schritte → sammeln.
                    val wheel = remember { floatArrayOf(0f, 0f) }
                    BoxWithConstraints(
                        Modifier.weight(1f).fillMaxHeight().onPointerEvent(PointerEventType.Scroll) { ev ->
                            val d = ev.changes.first().scrollDelta
                            val horizontal = ev.keyboardModifiers.isShiftPressed || abs(d.x) > abs(d.y)
                            val i = if (horizontal) 1 else 0
                            wheel[i] += if (horizontal) (if (abs(d.x) > abs(d.y)) d.x else d.y) else d.y
                            while (abs(wheel[i]) >= 1f) {
                                val step = if (wheel[i] > 0) 1 else -1
                                if (horizontal) state.cursor.shiftTime(step) else state.scrollRows(step)
                                wheel[i] -= step
                            }
                        },
                    ) {
                        val dpPerSec = (maxWidth - HeadWidth) / cursor.span.toFloat()
                        GuideRows(state, app, playing, dpPerSec, onEffect)
                        NowLine(cursor.now, cursor.windowStart, cursor.span, dpPerSec)
                    }
                }
            }
            Text(
                "↑↓ Sender  ·  ←→ Zeit  ·  Enter ${state.okLabel()}  ·  Shift + Mausrad Zeit  ·  Esc schließen",
                color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp),
            )
        }
        state.info?.let { (ch, entry) ->
            // Klick neben die Karte schließt nur die Karte (Spec) – die Zellen darunter bekommen ihn nicht.
            Box(Modifier.matchParentSize().clickable(remember { MutableInteractionSource() }, indication = null) { state.onKey(GuideAction.Close) })
            GuideInfoCard(state, ch, entry, app.canCatchUp(ch, entry), onEffect, Modifier.align(Alignment.Center))
        }
    }
}

@Composable
private fun GuideCategories(state: PlayerGuideState) {
    val list = rememberLazyListState()
    LaunchedEffect(state.category) {
        val i = state.categories.indexOfFirst { it.id == state.category }
        if (i >= 0 && list.layoutInfo.visibleItemsInfo.none { it.index == i }) list.scrollToItem((i - 2).coerceAtLeast(0))
    }
    LazyColumn(Modifier.width(CategoryWidth).fillMaxHeight().padding(end = 12.dp), state = list, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        items(state.categories, key = { it.id }) { cat ->
            val selected = cat.id == state.category
            Text(
                cat.name, maxLines = 1, overflow = TextOverflow.Ellipsis,
                color = if (selected) TextColor else Muted, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                modifier = Modifier.fillMaxWidth()
                    .background(if (selected) Surface2 else Surface1.copy(alpha = 0f), Corner)
                    .then(if (selected && state.inCategories) Modifier.border(2.dp, Signal, Corner) else Modifier)
                    .handCursor().clickable { state.selectCategory(cat.id) }
                    .padding(horizontal = 12.dp, vertical = 8.dp).testTag("guide:category:${cat.id}"),
            )
        }
    }
}

@Composable
private fun GuideRows(state: PlayerGuideState, app: AppState, playing: Item, dpPerSec: Dp, onEffect: (GuideEffect) -> Unit) {
    val cursor = state.cursor
    val list = rememberLazyListState(initialFirstVisibleItemIndex = (cursor.row - 2).coerceAtLeast(0))
    // Auswahl sichtbar halten.
    LaunchedEffect(cursor.row, state.channels) {
        val visible = list.layoutInfo.visibleItemsInfo
        val edge = visible.firstOrNull()?.index == cursor.row || visible.lastOrNull()?.index == cursor.row
        if (edge || visible.none { it.index == cursor.row }) {
            list.scrollToItem((cursor.row - 2).coerceAtLeast(0))
        }
    }
    Column {
        TimeHeader(cursor.windowStart, cursor.span, dpPerSec)
        // Kein eigenes Scrollen: die Auswahl führt die Liste (sonst bewegte das Mausrad Liste und Auswahl doppelt).
        LazyColumn(Modifier.testTag("guide:rows"), state = list, verticalArrangement = Arrangement.spacedBy(4.dp), userScrollEnabled = false) {
            itemsIndexed(state.channels, key = { i, ch -> "$i:${ch.url}" }) { i, ch ->
                LaunchedEffect(ch.url) { app.requestProgramme(ch) }
                DisposableEffect(ch.url) { onDispose { app.releaseProgramme(ch) } }
                val programme = app.gridProgramme(ch)
                LaunchedEffect(programme) {
                    if (programme != null) cursor.extendRight(programme)
                    // Ganzes Programm leer → „Jetzt/Danach“ als Rückfall holen (wie am TV).
                    if (programme?.isEmpty() == true) app.requestEpg(ch)
                }
                val cells = remember(programme, cursor.left, cursor.right) { programme?.let { EpgGrid.cells(it, cursor.left, cursor.right) } }
                val selectedIndex = if (i == cursor.row && !state.inCategories && cells != null) cursor.focusedIndex(cells) else -1
                val favorite = ch.favKey in app.favorites
                val menu = listOf(
                    ContextMenuItem("Umschalten") { onEffect(GuideEffect.Switch(state.channels, i)) },
                    ContextMenuItem(favoriteMenuLabel(favorite)) { app.toggleFavorite(ch) },
                )
                Row(Modifier.height(RowHeight).fillMaxWidth().testTag("guide:row:$i")) {
                    WithContextMenu(menu) {
                        ChannelHead(
                            ch, channelNumberOf(ch, state.channels), ch.url == playing.url, favorite,
                            Modifier.testTag("guide:head:$i").clickable { onEffect(GuideEffect.Switch(state.channels, i)) },
                        )
                    }
                    Box(Modifier.weight(1f).fillMaxHeight().clipToBounds()) {
                        when {
                            cells == null -> Text(
                                "Programm wird geladen …", color = Muted, fontSize = 14.sp,
                                modifier = Modifier.align(Alignment.CenterStart).padding(start = 12.dp),
                            )
                            else -> cells.forEachIndexed { ci, cell ->
                                if (cell.end <= cursor.windowStart || cell.start >= cursor.windowStart + cursor.span) return@forEachIndexed
                                WithContextMenu(menu) {
                                    GuideCell(
                                        cell, label = cell.entry?.title ?: if (programme.isNullOrEmpty()) "Keine Programmdaten" else "",
                                        selected = ci == selectedIndex,
                                        dim = cell.entry?.let { EpgGrid.airing(it, cursor.now) == Airing.PAST && !app.canCatchUp(ch, it) } == true,
                                        modifier = Modifier
                                            .offset(x = dpPerSec * (cell.start - cursor.windowStart).toFloat())
                                            .width(dpPerSec * (cell.end - cell.start).toFloat())
                                            .testTag("guide:cell:$i:$ci")
                                            .clickable { state.clickCell(i, cell)?.let(onEffect) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChannelHead(channel: Item, number: Int, playing: Boolean, favorite: Boolean, modifier: Modifier) {
    Row(
        modifier.width(HeadWidth).fillMaxHeight().padding(end = 6.dp).background(Surface1, Corner).handCursor().padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(if (playing) "▶" else "", color = Signal, fontSize = 13.sp, modifier = Modifier.width(16.dp))
        Text(number.toString().padStart(2, '0'), color = Muted, fontFamily = Mono, fontSize = 13.sp, modifier = Modifier.widthIn(min = 34.dp))
        Text(
            splitProviderTag(channel.name).name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 15.sp, color = TextColor,
            modifier = Modifier.weight(1f),
        )
        if (favorite) Text("★", color = Signal, fontSize = 13.sp)
    }
}

@Composable
private fun GuideCell(cell: GridCell, label: String, selected: Boolean, dim: Boolean, modifier: Modifier) {
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    Box(
        modifier.fillMaxHeight().padding(end = 2.dp)
            .background(if (selected || hovered) Surface2 else Surface1, SmallCorner)
            .then(if (selected) Modifier.border(2.dp, Signal, SmallCorner) else Modifier)
            .hoverable(hover).handCursor().padding(horizontal = 8.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Column {
            Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 14.sp, color = if (dim) Muted else TextColor)
            if (cell.entry != null) Text(EpgGrid.timeLabel(cell.start), maxLines = 1, fontSize = 12.sp, color = Muted)
        }
    }
}

@Composable
private fun TimeHeader(windowStart: Long, span: Long, dpPerSec: Dp) {
    Box(Modifier.fillMaxWidth().height(24.dp).padding(start = HeadWidth).clipToBounds()) {
        var t = windowStart - windowStart.mod(EpgGrid.SLOT_S)
        while (t < windowStart + span) {
            if (t >= windowStart) {
                Text(
                    EpgGrid.timeLabel(t), color = Muted, fontFamily = Mono, fontSize = 12.sp,
                    modifier = Modifier.offset(x = dpPerSec * (t - windowStart).toFloat()),
                )
            }
            t += EpgGrid.SLOT_S
        }
    }
}

@Composable
private fun NowLine(now: Long, windowStart: Long, span: Long, dpPerSec: Dp) {
    if (now < windowStart || now >= windowStart + span) return
    Box(Modifier.padding(start = HeadWidth).offset(x = dpPerSec * (now - windowStart).toFloat()).width(2.dp).fillMaxHeight().background(Signal))
}

@Composable
private fun GuideInfoCard(state: PlayerGuideState, channel: Item, entry: EpgEntry, canCatchUp: Boolean, onEffect: (GuideEffect) -> Unit, modifier: Modifier) {
    val airing = EpgGrid.airing(entry, state.cursor.now)
    Column(modifier.widthIn(max = 560.dp).background(Surface1, Corner).border(1.dp, Line, Corner).padding(24.dp).testTag("guide:info")) {
        Text(entry.title, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = TextColor)
        Text("${splitProviderTag(channel.name).name} · ${entry.start}–${entry.end}", color = Muted, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp))
        if (entry.description.isNotBlank()) Text(entry.description, color = TextSoft, fontSize = 15.sp, modifier = Modifier.padding(top = 12.dp))
        Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            when {
                airing == Airing.NOW -> PrimaryButton("Umschalten") { state.onKey(GuideAction.Ok)?.let(onEffect) }
                airing == Airing.PAST && canCatchUp -> PrimaryButton("Abspielen") { state.onKey(GuideAction.Ok)?.let(onEffect) }
            }
            SecondaryButton("Schließen") { state.onKey(GuideAction.Close) }
        }
    }
}
