package de.vincentsberger.iptvplayer.desktop.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ContextMenuItem
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.vincentsberger.iptvplayer.shared.AppState
import de.vincentsberger.iptvplayer.shared.channelNumberOf
import de.vincentsberger.iptvplayer.shared.Tab
import de.vincentsberger.iptvplayer.shared.data.Category
import de.vincentsberger.iptvplayer.shared.data.EpgEntry
import de.vincentsberger.iptvplayer.shared.data.Item
import de.vincentsberger.iptvplayer.shared.data.Section
import de.vincentsberger.iptvplayer.shared.data.splitCategoryName
import de.vincentsberger.iptvplayer.shared.data.splitProviderTag
import de.vincentsberger.iptvplayer.shared.data.stableKeys
import de.vincentsberger.iptvplayer.shared.epgDescription
import de.vincentsberger.iptvplayer.shared.epgProgress
import de.vincentsberger.iptvplayer.shared.isOnAir
import de.vincentsberger.iptvplayer.shared.programmeDays
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** „1.223 Sender · Gefiltert: AT, DE“ – erklärt eine kurze Liste bei aktivem Länderfilter. */
private fun liveSubtitle(app: AppState, channels: Int): String =
    "$channels Sender" + app.activeLiveCountries.takeIf { it.isNotEmpty() }?.sorted()?.joinToString(", ", " · Gefiltert: ").orEmpty()

@OptIn(ExperimentalFoundationApi::class, ExperimentalComposeUiApi::class)
@Composable
internal fun LiveScreen(app: AppState) {
    val state = app.section(Section.LIVE)
    // Laden → Inhalt blendet weich über; der Platzhalter hat schon die Form der Senderliste.
    Crossfade(state.loading, animationSpec = tween(LOAD_FADE_MS), label = "live-loading") { loading -> when {
        loading -> LiveSkeleton()
        state.error != null -> ErrorView(state.error.orEmpty(), onDownloads = { app.selectTab(Tab.DOWNLOADS) }) { app.reloadAll() }
        else -> {
            val all = app.liveChannels
            var filter by rememberSaveable { mutableStateOf("") }
            val channels = remember(all, filter) { if (filter.isBlank()) all else all.filter { it.name.contains(filter.trim(), ignoreCase = true) } }
            // Auswahl (Klick, Tastatur) und Vorschau (Maus verweilt) getrennt: Überfahren verschiebt nie die Auswahl.
            var selected by rememberSaveable { mutableStateOf<Item?>(null) }
            var preview by remember { mutableStateOf<Item?>(null) }
            val shown = preview ?: selected
            /** Zuletzt mit der Tastatur geblättert: Zeilen, die unter die ruhende Maus rollen, zeigen keine Vorschau. */
            var keyboardLast by remember { mutableStateOf(false) }
            var pointerAt by remember { mutableStateOf(Offset.Unspecified) }
            var filterFocused by remember { mutableStateOf(false) }
            /** Tastatur: 0 = Kategorien, 1 = Sender. */
            var column by remember { mutableStateOf(1) }
            val keyFocus = remember { FocusRequester() }
            val scope = rememberCoroutineScope()
            val listState = rememberLazyListState()
            LaunchedEffect(Unit) { runCatching { keyFocus.requestFocus() } }
            // Sender und Programm wechseln in der Info-Spalte gemeinsam (eine Überblendung): erst kurz abwarten (schnelles
            // Blättern lädt nichts), dann Sender samt Programm auf einmal setzen.
            var info by remember { mutableStateOf<Pair<Item?, List<EpgEntry>>>(null to emptyList()) }
            LaunchedEffect(shown) {
                val s = shown ?: run { info = null to emptyList(); return@LaunchedEffect }
                delay(INFO_SETTLE_MS)
                awaitWithFallback(EPG_WAIT_MS, emptyList(), { app.nowPlaying(s) }) { info = s to it }
            }
            val cats = remember(state.categories, app.history.isNotEmpty()) {
                buildList {
                    if (app.history.any { it.item.section == Section.LIVE }) add(Category(AppState.LIVE_RECENT, "Zuletzt gesehen"))
                    add(Category(AppState.LIVE_FAV, "Favoriten"))
                    add(Category(AppState.LIVE_ALL, "Alle Sender"))
                    addAll(state.categories)
                }
            }
            fun moveChannel(delta: Int) {
                if (channels.isEmpty()) return
                val i = (channels.indexOf(selected).takeIf { it >= 0 }?.plus(delta) ?: 0).coerceIn(0, channels.lastIndex)
                selected = channels[i]
                preview = null
                keyboardLast = true
                scope.launch { listState.animateScrollToItem((i - 3).coerceAtLeast(0)) }
            }
            fun moveCategory(delta: Int) {
                val i = (cats.indexOfFirst { it.id == app.liveCategory } + delta).coerceIn(0, cats.lastIndex)
                app.liveCategory = cats[i].id
                selected = null
                preview = null
            }
            fun play(item: Item?) {
                val i = item?.let(channels::indexOf)?.takeIf { it >= 0 } ?: return
                app.open(channels, i)
            }
            // Tastatur: ↑↓ blättern (Bild ↑↓ zehn auf einmal), ← → Kategorien/Sender, Enter abspielen, F Favorit.
            Row(Modifier.fillMaxSize().padding(start = 32.dp, top = 28.dp, end = 32.dp, bottom = 24.dp)
                .focusRequester(keyFocus).focusable()
                .onPointerEvent(PointerEventType.Move) {
                    // Nur echte Mausbewegung zählt – beim Blättern rollen Zeilen unter den ruhenden Zeiger.
                    val at = it.changes.first().position
                    if (at != pointerAt) { pointerAt = at; keyboardLast = false }
                }
                .onPreviewKeyEvent { ev ->
                    if (ev.type != KeyEventType.KeyDown || ev.isCtrlPressed) return@onPreviewKeyEvent false
                    // Im Filterfeld sind Buchstaben Text; ↓ und Enter springen in die Liste.
                    if (filterFocused) {
                        if (ev.key !in setOf(Key.DirectionDown, Key.Enter, Key.NumPadEnter)) return@onPreviewKeyEvent false
                        runCatching { keyFocus.requestFocus() }
                        column = 1
                        selected = null
                        moveChannel(0)
                        return@onPreviewKeyEvent true
                    }
                    when (ev.key) {
                        Key.DirectionDown -> if (column == 1) moveChannel(1) else moveCategory(1)
                        Key.DirectionUp -> if (column == 1) moveChannel(-1) else moveCategory(-1)
                        Key.PageDown -> if (column == 1) moveChannel(10) else moveCategory(5)
                        Key.PageUp -> if (column == 1) moveChannel(-10) else moveCategory(-5)
                        Key.DirectionLeft -> column = 0
                        Key.DirectionRight -> column = 1
                        Key.Enter, Key.NumPadEnter -> if (column == 1) play(selected) else column = 1
                        Key.F -> selected?.let(app::toggleFavorite)
                        else -> return@onPreviewKeyEvent false
                    }
                    true
                }) {
                CategoryList("Live TV", Icons.Rounded.LiveTv, liveSubtitle(app, state.items.size), cats, app.liveCategory, onHide = { app.toggleHidden(Section.LIVE, it) }) { app.liveCategory = it }
                Spacer(Modifier.width(28.dp))
                Column(Modifier.weight(1f).fillMaxHeight()) {
                    Row(Modifier.fillMaxWidth().padding(end = 14.dp, bottom = 14.dp), verticalAlignment = Alignment.Top) {
                        Column(Modifier.weight(1f).padding(top = 14.dp)) {
                            CategoryHeading(splitCategoryName(cats.firstOrNull { it.id == app.liveCategory }?.name ?: "").name)
                            // Gedämpft, solange die Tastatur in den Kategorien steht. Bedienhinweise stehen in der leeren Info-Spalte.
                            Text(
                                "${channels.size} Sender",
                                color = if (column == 1) Muted else Muted.copy(alpha = 0.6f), modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                        // Wie in Filme und Serien: sucht nur in der gewählten Kategorie.
                        OutlinedTextField(
                            filter, { filter = it }, singleLine = true,
                            placeholder = { Text("Sender suchen", color = Muted, maxLines = 1) },
                            leadingIcon = { Icon(Icons.Rounded.Search, null) },
                            shape = Corner,
                            colors = fieldColors(),
                            modifier = Modifier.padding(start = 16.dp).width(if (LocalCompact.current) 200.dp else 260.dp)
                                .onFocusChanged { filterFocused = it.isFocused }.testTag("live-filter"),
                        )
                    }
                    Rule(Modifier.padding(end = 14.dp))
                    if (channels.isEmpty()) {
                        EmptyView("Keine Sender", icon = Icons.Rounded.LiveTv, text = if (app.liveCategory == AppState.LIVE_FAV) "Klicke auf den Stern bei einem Sender, um ihn hier zu speichern." else "In dieser Kategorie gibt es keine Sender.")
                    } else {
                        Box(Modifier.padding(top = 12.dp)) {
                            val keys = remember(channels) { stableKeys(channels) }
                            // Sender als eigene Karten wie in der TV-App; die Liste wächst nur so weit, wie sie Sender hat.
                            LazyColumn(
                                state = listState, contentPadding = PaddingValues(end = 14.dp, bottom = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                itemsIndexed(channels, key = { i, _ -> keys[i] }) { i, ch ->
                                    // Lazy-Liste: nur sichtbare Zeilen existieren → Programm nur für sie laden.
                                    LaunchedEffect(ch.url) { app.requestEpg(ch) }
                                    // animateItem: beim Sortieren/Ausblenden gleiten Zeilen an ihren neuen Platz.
                                    Column(Modifier.animateItem()) {
                                    ChannelRow(
                                        channelNumberOf(ch, all), ch, ch == selected, ch.favKey in app.favorites, app.nowFor(ch),
                                        onSelect = { selected = ch; preview = null },
                                        onPreview = { if (!keyboardLast) preview = ch },
                                        onPlay = { app.open(channels, i) },
                                        active = column == 1,
                                        onToggleFavorite = { app.toggleFavorite(ch) },
                                    )
                                    }
                                }
                            }
                            VerticalScrollbar(rememberScrollbarAdapter(listState), Modifier.align(Alignment.CenterEnd).fillMaxHeight())
                        }
                    }
                }
                Spacer(Modifier.width(28.dp))
                val infoItem = info.first
                LiveInfo(app, info, infoItem?.let { it.favKey in app.favorites } == true,
                    onPlay = { infoItem?.let { s -> app.open(channels, channels.indexOf(s).coerceAtLeast(0)) } },
                    onToggleFavorite = { infoItem?.let(app::toggleFavorite) })
            }
        }
    } }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChannelRow(
    number: Int, item: Item, selected: Boolean, favorite: Boolean, now: EpgEntry?,
    onSelect: () -> Unit, onPlay: () -> Unit, onToggleFavorite: () -> Unit,
    /** Maus verweilt kurz: Info-Spalte zeigt dieses Programm, ohne die Auswahl zu ändern. */
    onPreview: () -> Unit = {},
    /** Senderspalte hat die Tastatur – sonst Auswahl gedämpft zeigen. */
    active: Boolean = true,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    // Erst nach kurzem Verweilen: Wer schräg zum „Ansehen“-Knopf fährt, streift andere Sender nur.
    LaunchedEffect(hovered) { if (hovered) { delay(LIVE_PREVIEW_DELAY_MS); onPreview() } }
    val bg by animateColorAsState(if ((selected && active) || hovered) Surface2 else Surface1, tween(STATE_MS), label = "channel-bg")
    val numberColor by animateColorAsState(if (selected) TextColor else Muted, tween(STATE_MS), label = "channel-number")
    WithContextMenu(listOf(ContextMenuItem("Ansehen", onPlay), ContextMenuItem(favoriteMenuLabel(favorite), onToggleFavorite))) {
    Box(Modifier.fillMaxWidth().height(64.dp).clip(Corner).background(bg).testTag("channel-card:${item.name}")) {
    Row(
        Modifier
            .fillMaxSize()
            .hoverable(interaction)
            // Ein Klick spielt ab – kein Doppelklick und kein kleiner Play-Knopf nötig.
            .handCursor().focusRing().clickable(interactionSource = interaction, indication = null) { onSelect(); onPlay() }
            .semantics { this.selected = selected }
            .padding(end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SelectionMark(selected)
        Text(
            number.toString().padStart(2, '0'), color = numberColor, fontSize = 14.sp, fontFamily = Mono, maxLines = 1,
            modifier = Modifier.padding(start = 14.dp).width(52.dp),
        )
        Box(Modifier.width(60.dp).height(36.dp), Alignment.Center) { ChannelLogo(item, 34.dp) }
        val tagged = splitProviderTag(item.name)
        tagged.tag?.let { FlagOrTag(it, Modifier.padding(start = 12.dp)) }
        Column(Modifier.weight(1f).padding(start = if (tagged.tag != null) 10.dp else 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(tagged.name, color = TextColor, fontSize = 16.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                // Qualität aus dem Anbieternamen („ᴿᴬᵂ“, „ᴴᴰ“) als kleine Kennzeichen statt im Namen.
                tagged.badges.forEach { TagChip(it, Modifier.padding(start = 6.dp)) }
            }
            // „Jetzt läuft“ – der Fortschritt steht als Balken am unteren Rand der Karte.
            if (now != null) {
                Text(now.title, color = Muted, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
            }
        }
        AnimatedVisibility(hovered || selected, enter = fadeIn(tween(STATE_MS)), exit = fadeOut(tween(STATE_MS))) {
            IconButton(onPlay, Modifier.handCursor()) { Icon(Icons.Rounded.PlayArrow, "Ansehen", tint = TextColor) }
        }
        AnimatedVisibility(favorite || hovered, enter = fadeIn(tween(STATE_MS)), exit = fadeOut(tween(STATE_MS))) {
            IconButton(onToggleFavorite, Modifier.handCursor()) {
                Icon(if (favorite) Icons.Rounded.Star else Icons.Rounded.StarBorder, "Favorit", tint = if (favorite) Signal else Muted)
            }
        }
    }
    if (now != null) ProgressBar(epgProgress(now), Modifier.align(Alignment.BottomStart).fillMaxWidth())
    }
    }
}

/** Verweildauer, bevor die Info-Spalte einem überfahrenen Sender folgt. */
private const val LIVE_PREVIEW_DELAY_MS = 250L

/** Kurz warten, bevor die Info-Spalte wechselt – beim schnellen Blättern lädt nicht jeder Zwischensender sein Programm. */
private const val INFO_SETTLE_MS = 120L

/** Länger wartet die Info-Spalte nicht aufs Programm, dann zeigt sie den Sender schon ohne (das Programm folgt). */
private const val EPG_WAIT_MS = 1_500L

@Composable
private fun LiveInfo(app: AppState, info: Pair<Item?, List<EpgEntry>>, favorite: Boolean, onPlay: () -> Unit, onToggleFavorite: () -> Unit) {
    val item = info.first
    Row(Modifier.width(if (LocalCompact.current) 290.dp else 360.dp).fillMaxHeight()) {
        Column(Modifier.fillMaxHeight().panel().padding(24.dp)) {
            // Einmal überblenden je Senderwechsel; ein späteres Programm-Update desselben Senders ändert nur den Inhalt.
            AnimatedContent(
                info, Modifier.weight(1f),
                transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(120)) }, contentKey = { it.first?.favKey }, label = "info",
            ) { (shown, shownEpg) -> Box(Modifier.testTag("live-info")) { LiveInfoContent(app, shown, shownEpg) } }
            if (item != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    PrimaryButton("Ansehen", Icons.Rounded.PlayArrow, onClick = onPlay)
                    SecondaryButton(if (favorite) "Favorit" else "Merken", if (favorite) Icons.Rounded.Star else Icons.Rounded.StarBorder, onClick = onToggleFavorite)
                }
            }
        }
    }
}

@Composable
private fun LiveInfoContent(app: AppState, item: Item?, epg: List<EpgEntry>) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(Bg.copy(alpha = 0.6f), Corner), Alignment.Center) {
            if (item != null) ChannelLogo(item, 96.dp) else Masthead(18.sp)
        }
        Spacer(Modifier.height(22.dp))
        if (item == null) {
            Headline("Wähle einen Sender", 24.sp, maxLines = 2)
            Text(
                "Zeig mit der Maus auf einen Sender, um sein Programm zu sehen. Ein Klick oder Enter startet ihn.",
                color = Muted, modifier = Modifier.padding(top = 8.dp),
            )
            return@Column
        }
        Headline(splitProviderTag(item.name).name, 30.sp, maxLines = 2)
        Spacer(Modifier.height(18.dp))
        Rule()
        val now = epg.getOrNull(0)
        if (now == null) {
            Text("Keine Programminformationen", color = Muted, modifier = Modifier.padding(top = 14.dp))
            return@Column
        }
        LiveBadge(Modifier.padding(top = 14.dp, bottom = 6.dp))
        Headline(now.title, 21.sp, maxLines = 2)
        // Vorschau: die ganze Beschreibung (im Player nur ein Auszug); der Bereich scrollt bei langen Texten.
        epgDescription(now)?.let {
            Text(it, color = Muted, fontSize = 14.sp, lineHeight = 20.sp, modifier = Modifier.padding(top = 6.dp))
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 10.dp)) {
            Text(now.start, color = Muted, fontSize = 13.sp, fontFamily = Mono)
            ProgressBar(epgProgress(now), Modifier.weight(1f).padding(horizontal = 10.dp))
            Text(now.end, color = Muted, fontSize = 13.sp, fontFamily = Mono)
        }
        epg.getOrNull(1)?.let {
            Kicker("Danach", modifier = Modifier.padding(top = 20.dp, bottom = 4.dp))
            Row {
                Text(it.start, color = Muted, fontFamily = Mono, modifier = Modifier.width(56.dp))
                Text(it.title, color = TextColor, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            epgDescription(it)?.let { d ->
                Text(d, color = Muted, fontSize = 14.sp, lineHeight = 20.sp, modifier = Modifier.padding(start = 56.dp, top = 4.dp))
            }
        }
        if (item != null) ProgrammeList(app, item)
    }
}

/**
 * Weiteres Programm unter „Jetzt“/„Danach“, nach Tagen gruppiert. Vergangene Sendungen im Archiv des Anbieters
 * („Sendung verpasst“) haben ↺ und spielen per Klick.
 */
@Composable
private fun ProgrammeList(app: AppState, channel: Item) {
    LaunchedEffect(channel.url) { app.requestProgramme(channel) }
    val programme = app.programmes[channel.url].orEmpty()
    if (programme.isEmpty()) return
    val now = app.localNow()
    // Vergangenes nur, wenn es nachträglich abspielbar ist; Laufendes und Nächstes stehen schon oben.
    val shown = programme.filter { e -> if (e.endAt <= now) app.canCatchUp(channel, e) else !isOnAir(e, now) }
    if (shown.isEmpty()) return
    Kicker(if (channel.archiveDays > 0) "Programm · Sendung verpasst" else "Programm", modifier = Modifier.padding(top = 24.dp, bottom = 4.dp))
    programmeDays(shown, now).forEach { day ->
        Text(day.label, color = Muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 10.dp, bottom = 2.dp))
        day.entries.forEach { e ->
            val catchup = e.endAt <= now
            Row(
                Modifier.fillMaxWidth().clip(Corner).then(if (catchup) Modifier.handCursor() else Modifier)
                    .clickable(enabled = catchup) { app.playCatchup(channel, e) }.padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(e.start, color = Muted, fontFamily = Mono, fontSize = 13.sp, modifier = Modifier.width(56.dp))
                Text(e.title, color = TextColor, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                if (catchup) Icon(Icons.Rounded.History, "Nachträglich ansehen", tint = Signal, modifier = Modifier.padding(start = 6.dp).size(18.dp))
            }
        }
    }
}

/**
 * Ergebnis von [load] an [emit] geben. Dauert es länger als [timeoutMs], erst [fallback] und danach das späte
 * Ergebnis – ein langsamer Anbieter verliert so sein Programm nicht.
 */
internal suspend fun <T> awaitWithFallback(timeoutMs: Long, fallback: T, load: suspend () -> T, emit: (T) -> Unit) = coroutineScope {
    val result = async { load() }
    val early = withTimeoutOrNull(timeoutMs) { result.await() }
    if (early != null) {
        emit(early)
    } else {
        emit(fallback)
        emit(result.await())
    }
}
