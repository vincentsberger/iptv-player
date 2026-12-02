package de.vincentsberger.iptvplayer.app.ui

import de.vincentsberger.iptvplayer.shared.data.splitCategoryName
import de.vincentsberger.iptvplayer.shared.epgDescription
import de.vincentsberger.iptvplayer.shared.channelNumberOf
import de.vincentsberger.iptvplayer.shared.Tab


import androidx.compose.foundation.lazy.items

import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Star
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import de.vincentsberger.iptvplayer.shared.data.stableKeys
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.zIndex
import de.vincentsberger.iptvplayer.shared.ChannelNumberInput
import kotlinx.coroutines.delay
import de.vincentsberger.iptvplayer.shared.SearchIndex
import de.vincentsberger.iptvplayer.shared.data.splitProviderTag
import de.vincentsberger.iptvplayer.shared.data.hasMixedProviderTags
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.tv.material3.LocalContentColor
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.foundation.border
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import de.vincentsberger.iptvplayer.shared.AppState
import de.vincentsberger.iptvplayer.shared.data.Category
import de.vincentsberger.iptvplayer.shared.data.EpgEntry
import de.vincentsberger.iptvplayer.shared.data.Item
import de.vincentsberger.iptvplayer.shared.data.Section
import de.vincentsberger.iptvplayer.shared.epgProgress

/** Live TV in drei Spalten: Kategorien · Senderliste · Info mit „Jetzt/Danach“. */
@Composable
fun LiveTvScreen(vm: AppState) {
    val state = vm.section(Section.LIVE)
    when {
        state.loading -> LiveSkeleton()
        state.error != null -> ErrorView(state.error.orEmpty(), onDownloads = { vm.selectTab(Tab.DOWNLOADS) }) { vm.reloadAll() }
        else -> LiveContent(vm, state.categories)
    }
}

@Composable
private fun LiveContent(vm: AppState, categories: List<Category>) {
    val menu = LocalMenu.current
    val channels = vm.liveChannels
    var focused by remember { mutableStateOf<Item?>(null) }
    var epg by remember { mutableStateOf<List<EpgEntry>>(emptyList()) }
    val restoreKey = remember { vm.focusKey }
    val restore = remember { FocusRequester() }
    val categoryFocus = remember { FocusRequester() }
    val channelState = rememberLazyListState()
    // Filter wie am PC: nur in der gewählten Kategorie. Saveable, damit er den Ausflug in den Player übersteht
    // (der Fokus-Schlüssel live:<Kategorie>:<Index> zählt in der gefilterten Liste); Kategoriewechsel leert ihn.
    var filter by rememberSaveable(vm.liveCategory) { mutableStateOf("") }
    var filterFocused by remember { mutableStateOf(false) }
    // Gefiltert wird erst nach einer Tipp-Pause (jeder Buchstabe einzeln wäre auf alten Sticks spürbar), über vorab
    // kleingeschriebene Namen. Startwert = aktueller Filter, damit die Liste nach dem Player sofort gefiltert dasteht
    // (Fokus-Schlüssel zählt in der gefilterten Liste). Leeren wirkt sofort.
    val index = remember(channels) { SearchIndex(channels) }
    var settledFilter by remember(vm.liveCategory) { mutableStateOf(filter) }
    LaunchedEffect(filter) {
        if (filter.isNotBlank()) delay(AppState.SEARCH_DELAY_MS)
        settledFilter = filter
    }
    val shown = remember(index, settledFilter) { if (settledFilter.isBlank()) channels else index.find(settledFilter.trim()) }
    // ▶ aus den Kategorien: zum zuletzt gewählten Sender dieser Kategorie, sonst zum obersten sichtbaren – nicht
    // geometrisch zu dem Sender, der zufällig auf gleicher Höhe steht.
    val channelEntry = remember { FocusRequester() }
    val entryIndex by remember {
        derivedStateOf {
            val visible = channelState.layoutInfo.visibleItemsInfo.map { it.index }
            val last = vm.focusKey?.removePrefix("live:${vm.liveCategory}:")?.toIntOrNull()
            last?.takeIf { it in visible } ?: channelState.firstVisibleItemIndex
        }
    }

    val specials = remember(vm.history.isNotEmpty()) {
        buildList {
            if (vm.history.any { it.item.section == Section.LIVE }) add(Category(AppState.LIVE_RECENT, "Zuletzt gesehen"))
            add(Category(AppState.LIVE_FAV, "Favoriten"))
            add(Category(AppState.LIVE_ALL, "Alle Sender"))
        }
    }
    val allCategories = specials + categories
    val categoryName = allCategories.firstOrNull { it.id == vm.liveCategory }?.name ?: ""

    LaunchedEffect(Unit) {
        delay(120)
        val ok = restoreKey != null && runCatching { restore.requestFocus() }.isSuccess
        if (!ok) runCatching { categoryFocus.requestFocus() }
    }

    LaunchedEffect(focused) {
        epg = emptyList()
        val item = focused ?: return@LaunchedEffect
        delay(350)
        epg = vm.nowPlaying(item)
    }

    // Spalten als Verhältnis (Kategorien : Sender : Info = 0,8 : 1,5 : 1,1) mit Obergrenzen –
    // auf 1080p-Fernsehern stehen nur 960 dp Breite zur Verfügung.
    // Sendernummer direkt in der Liste eintippen: nach kurzer Pause startet der Sender.
    val numberInput = remember { ChannelNumberInput() }
    LaunchedEffect(numberInput.digits) {
        if (numberInput.digits.isEmpty()) return@LaunchedEffect
        delay(1500)
        numberInput.take()?.let { n ->
            val pick = ChannelNumberInput.find(n, channels, vm.section(Section.LIVE).items)
            if (pick != null) vm.open(pick.list, pick.index) else Feedback.show("Sender $n nicht gefunden")
        }
    }
    Box(Modifier.fillMaxSize().onPreviewKeyEvent { ev ->
        // Im Filterfeld sind Ziffern Text („Sport 1“), keine Senderwahl.
        val d = if (ev.type == KeyEventType.KeyDown && !filterFocused) digitOf(ev.key) else null
        if (d != null) numberInput.type(d)
        d != null
    }) {
    if (numberInput.digits.isNotEmpty()) {
        Text(
            numberInput.digits + "_", color = Color.White, fontFamily = Mono, fontSize = 44.sp,
            modifier = Modifier.align(Alignment.TopEnd).padding(top = 24.dp, end = 64.dp).zIndex(1f).panel().padding(horizontal = 18.dp, vertical = 4.dp),
        )
    }
    Row(Modifier.fillMaxSize().padding(start = 24.dp, top = 27.dp, end = 48.dp, bottom = 24.dp)) {
        // Spalte 1: Kategorien – feste Breite, damit lange Namen nicht mitten im Wort umbrechen.
        Column(Modifier.width(CategoryColumn).fillMaxHeight()) {
            TitleWithIcon("Live TV", Icons.Rounded.LiveTv, 30.sp)
            val filtered = vm.activeLiveCountries.takeIf { it.isNotEmpty() }?.sorted()?.joinToString(", ", " · Gefiltert: ").orEmpty()
            Text("${vm.section(Section.LIVE).items.size} Sender$filtered", color = Muted, fontSize = 15.sp)
            Spacer(Modifier.height(14.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp), contentPadding = PaddingValues(top = 4.dp, bottom = HintBarClearance)) {
                @Composable
                fun Entry(cat: Category) = CategoryItem(
                    name = cat.name,
                    selected = cat.id == vm.liveCategory,
                    modifier = (if (cat.id == vm.liveCategory) Modifier.focusRequester(categoryFocus) else Modifier)
                        .focusProperties { if (shown.isNotEmpty()) right = channelEntry }
                        .testTag("category:${cat.id}"),
                    onOptions = if (cat.id.startsWith("__")) null else ({ menu.current = categoryMenu(vm, Section.LIVE, cat) { vm.liveCategory = AppState.LIVE_ALL } }),
                    onFocus = { vm.liveCategory = cat.id },
                )
                items(allCategories, key = { it.id }) { Entry(it) }
            }
        }

        Spacer(Modifier.width(16.dp))

        // Spalte 2: Sender
        Column(Modifier.weight(1f).fillMaxHeight()) {
            Headline(splitCategoryName(categoryName).name, 22.sp)
            Text("${shown.size} Sender", color = Muted, fontSize = 15.sp, modifier = Modifier.padding(bottom = 12.dp))
            if (channels.isNotEmpty()) {
                TvTextField(
                    filter, { filter = it }, "Sender suchen",
                    Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, bottom = 12.dp)
                        // ◀ führt zur gewählten Kategorie, nicht geometrisch zur obersten (Fokus wählt dort die Kategorie).
                        .focusProperties { left = categoryFocus }
                        .onFocusChanged { filterFocused = it.isFocused }.testTag("live-filter"),
                    leading = Icons.Rounded.Search, keyboardType = KeyboardType.Text, imeAction = ImeAction.Done,
                )
            }
            if (channels.isEmpty()) {
                EmptyView(
                    if (vm.liveCategory == AppState.LIVE_FAV) "Noch keine Favoriten" else "Keine Sender",
                    if (vm.liveCategory == AppState.LIVE_FAV) "Halte OK auf einem Sender und wähle „Zu Favoriten hinzufügen“." else "In dieser Kategorie gibt es keine Sender.",
                    if (vm.liveCategory == AppState.LIVE_FAV) Icons.Rounded.StarBorder else Icons.Rounded.LiveTv,
                )
            } else if (shown.isEmpty()) {
                EmptyView("Keine Treffer", "Kein Sender in dieser Kategorie enthält „${filter.trim()}“.", Icons.Rounded.SearchOff)
            } else {
                val channelKeys = remember(shown) { stableKeys(shown) }
                // Nur das Kürzel prüfen und beim zweiten verschiedenen aufhören – „Alle Sender“ kann 50 000 Einträge haben.
                val mixedCountries = remember(shown) { hasMixedProviderTags(shown) }
                LazyColumn(state = channelState, verticalArrangement = Arrangement.spacedBy(6.dp), contentPadding = PaddingValues(start = 4.dp, end = 4.dp, top = 4.dp, bottom = HintBarClearance)) {
                    itemsIndexed(shown, key = { i, _ -> channelKeys[i] }) { i, ch ->
                        val key = "live:${vm.liveCategory}:$i"
                        // Lazy-Liste: nur sichtbare Zeilen existieren → Programm nur für sie laden.
                        LaunchedEffect(ch.url) { vm.requestEpg(ch) }
                        ChannelRow(
                            number = channelNumberOf(ch, channels),
                            item = ch,
                            now = vm.nowFor(ch),
                            favorite = ch.favKey in vm.favorites,
                            // animateItem: beim Sortieren/Ausblenden gleiten Zeilen an ihren neuen Platz.
                            modifier = Modifier.animateItem()
                                .then(if (key == restoreKey) Modifier.focusRequester(restore) else Modifier)
                                .then(if (i == entryIndex) Modifier.focusRequester(channelEntry) else Modifier)
                                // ◀ zur gewählten Kategorie: geometrisch läge dort eine andere, und Fokus wählt sie aus.
                                .focusProperties { left = categoryFocus }
                                .testTag("channel:$i"),
                            onFocus = { focused = ch; vm.focusKey = key },
                            onClick = { vm.open(shown, i) },
                            onLongClick = { menu.current = itemMenu(vm, ch) },
                            showCountry = mixedCountries,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.width(20.dp))

        // Spalte 3: Info
        InfoPanel(focused, epg, focused?.let { it.favKey in vm.favorites } == true, Modifier.width(InfoColumn).fillMaxHeight().padding(bottom = 40.dp))
    }
    }
}

/** Kategorie-Eintrag (auch für Filme/Serien): Fokus wählt die Kategorie aus. */
@Composable
internal fun CategoryItem(
    name: String, selected: Boolean, modifier: Modifier, icon: ImageVector? = null,
    /** OK halten: Optionen der Kategorie (nur Anbieter-Kategorien, sonst null). */
    onOptions: (() -> Unit)? = null,
    onFocus: () -> Unit,
) {
    Surface(
        onClick = onFocus,
        onLongClick = onOptions,
        modifier = modifier.fillMaxWidth().onFocusChanged { if (it.isFocused) onFocus() }.then(
            if (onOptions != null) Modifier.keyHints(KeyHint(RemoteKey.UP_DOWN, "Kategorie wählen"), KeyHint(RemoteKey.OK_HOLD, "Optionen"))
            else Modifier.keyHints(KeyHint(RemoteKey.UP_DOWN, "Kategorie wählen"), KeyHint(RemoteKey.LEFT_RIGHT, "zur Liste")),
        ),
        shape = ClickableSurfaceDefaults.shape(Corner),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (selected) Surface1 else Color.Transparent,
            contentColor = if (selected) TextColor else Muted,
            focusedContainerColor = FocusBg,
            focusedContentColor = FocusFg,
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.02f),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Auswahl nie nur über die Fläche: roter Strich links.
            SelectionMark(selected)
            if (icon != null) Icon(icon, Modifier.padding(start = 12.dp), size = 18.dp)
            val tagged = splitCategoryName(name)
            tagged.tag?.let { FlagOrTag(it, Modifier.padding(start = 12.dp)) }
            Text(
                // Anbieter-Kategorien sind oft lang („DE | SPORT ▸ FUSSBALL & LIVE-EVENTS“) → zwei Zeilen.
                tagged.name, fontSize = 15.sp, lineHeight = 18.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                modifier = Modifier.padding(start = 10.dp, end = 8.dp, top = 11.dp, bottom = 11.dp),
            )
        }
    }
}

@Composable
internal fun ChannelRow(
    number: Int,
    item: Item,
    now: EpgEntry?,
    favorite: Boolean,
    modifier: Modifier,
    onFocus: () -> Unit,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    /** Länderkürzel zeigen – nur nötig, wenn die Liste Sender mehrerer Länder mischt (sonst kostet es Platz für den Namen). */
    showCountry: Boolean = true,
) {
    Surface(
        onClick = onClick,
        onLongClick = onLongClick,
        modifier = modifier.fillMaxWidth().height(64.dp).onFocusChanged { if (it.isFocused) onFocus() }
            .keyHints(KeyHint(RemoteKey.OK, "Ansehen"), KeyHint(RemoteKey.OK_HOLD, "Optionen"), KeyHint(RemoteKey.DIGITS, "Sender wählen")),
        shape = ClickableSurfaceDefaults.shape(Corner),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = Surface1, contentColor = TextColor,
            focusedContainerColor = FocusBg, focusedContentColor = FocusFg,
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.03f),
    ) {
        Row(Modifier.fillMaxSize().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(number.toString().padStart(2, '0'), fontSize = 15.sp, fontFamily = Mono, maxLines = 1, color = LocalContentColor.current.copy(alpha = 0.7f), softWrap = false, modifier = Modifier.widthIn(min = 44.dp))
            Box(Modifier.width(60.dp).height(44.dp), Alignment.Center) {
                ChannelLogo(item, 40.dp)
            }
            val tagged = splitProviderTag(item.name)
            val tag = tagged.tag?.takeIf { showCountry }
            tag?.let { TagChip(it, Modifier.padding(start = 12.dp)) }
            Column(Modifier.weight(1f).padding(start = if (tag != null) 10.dp else 16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        tagged.name, fontSize = 16.sp, lineHeight = 19.sp, fontWeight = FontWeight.Medium,
                        maxLines = if (now != null) 1 else 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
                    )
                    // Qualität aus dem Anbieternamen („ᴿᴬᵂ“, „ᴴᴰ“) als kleine Kennzeichen statt im Namen.
                    tagged.badges.forEach { TagChip(it, Modifier.padding(start = 6.dp)) }
                }
                // „Jetzt läuft“: die Sendung bekommt die volle Breite, der Fortschritt steht am unteren Kartenrand.
                if (now != null) Text(
                    now.title, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    color = LocalContentColor.current.copy(alpha = 0.7f), modifier = Modifier.padding(top = 2.dp),
                )
            }
            if (favorite) Icon(Icons.Rounded.Star, tint = Signal, size = 20.dp)
        }
        // Spur sichtbar (auch auf der hellen Fokusfläche), damit man den Fortschritt ablesen kann, nicht nur einen Strich sieht.
        if (now != null) ProgressBar(
            epgProgress(now), Modifier.align(Alignment.BottomStart).fillMaxWidth(), height = 3.dp,
            track = LocalContentColor.current.copy(alpha = 0.15f),
        )
    }
}

@Composable
private fun InfoPanel(item: Item?, epg: List<EpgEntry>, favorite: Boolean, modifier: Modifier) {
    // Inhalt blendet beim Senderwechsel (und wenn das Programm eintrifft) weich über.
    AnimatedContent(
        Triple(item, epg, favorite), modifier.panel(),
        transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(120)) }, label = "info",
    ) { (item, epg, favorite) ->
    Column(Modifier.fillMaxSize().padding(24.dp)) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(Bg.copy(alpha = 0.6f), Corner),
            Alignment.Center,
        ) {
            if (item != null) ChannelLogo(item, 110.dp) else Masthead(20.sp)
        }
        Spacer(Modifier.height(20.dp))
        if (item == null) {
            Headline("Wähle einen Sender", 22.sp, maxLines = 2)
            Text("Mit ▲ ▼ durch die Liste, OK zum Ansehen.", color = Muted, fontSize = 15.sp, modifier = Modifier.padding(top = 6.dp))
        } else {
            InfoDetails(item, epg, favorite)
        }
    }
    }
}

@Composable
private fun ColumnScope.InfoDetails(item: Item, epg: List<EpgEntry>, favorite: Boolean) {
        Headline(splitProviderTag(item.name).name, 24.sp, maxLines = 2)
        if (favorite) Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
            Icon(Icons.Rounded.Star, tint = Signal, size = 16.dp)
            Text("Favorit", color = Muted, fontSize = 16.sp, modifier = Modifier.padding(start = 4.dp))
        }
        Spacer(Modifier.height(18.dp))
        val now = epg.getOrNull(0)
        if (now != null) {
            LiveBadge()
            Text(now.title, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
            // Vorschau: die ganze Beschreibung (im Player nur ein Auszug). Ohne Fokus scrollt der Bereich auf dem
            // Fernseher nicht – darum höchstens acht Zeilen, für „Danach“ vier.
            epgDescription(now)?.let {
                Text(it, color = Muted, fontSize = 15.sp, lineHeight = 20.sp, maxLines = 8, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                Text(now.start, color = Muted, fontSize = 15.sp, fontFamily = Mono)
                ProgressBar(epgProgress(now), Modifier.weight(1f).padding(horizontal = 10.dp))
                Text(now.end, color = Muted, fontSize = 15.sp, fontFamily = Mono)
            }
            epg.getOrNull(1)?.let { next ->
                Kicker("Danach", modifier = Modifier.padding(top = 18.dp))
                Text("${next.start}  ${next.title}", fontSize = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
                epgDescription(next)?.let {
                    Text(it, color = Muted, fontSize = 15.sp, lineHeight = 20.sp, maxLines = 4, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
                }
            }
        } else {
            Text("Keine Programminformationen", color = Muted, fontSize = 15.sp)
        }
        Spacer(Modifier.weight(1f))
}

@Composable
private fun LiveSkeleton() {
    Row(Modifier.fillMaxSize().padding(start = 28.dp, top = 32.dp, end = 40.dp, bottom = 24.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
        Column(Modifier.width(CategoryColumn), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Shimmer(Modifier.width(160.dp).height(40.dp))
            repeat(9) { Shimmer(Modifier.fillMaxWidth().height(42.dp)) }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Shimmer(Modifier.width(220.dp).height(40.dp))
            repeat(8) { Shimmer(Modifier.fillMaxWidth().height(64.dp)) }
        }
        Shimmer(Modifier.width(InfoColumn).fillMaxHeight())
    }
}

/** Breite der Kategorienspalte (Live TV, Filme, Serien): lange Anbieter-Namen brechen sonst mitten im Wort um. */
internal val CategoryColumn = 200.dp

/** Breite der Info-Spalte rechts in Live TV. */
private val InfoColumn = 230.dp

/** Platz unter Listen, damit die letzten Einträge über die Tastenleiste unten scrollen können. */
internal val HintBarClearance = 64.dp
