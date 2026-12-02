package de.vincentsberger.iptvplayer.app.ui

import androidx.compose.ui.zIndex

import de.vincentsberger.iptvplayer.app.download.Downloads
import androidx.compose.material.icons.Icons
import de.vincentsberger.iptvplayer.shared.seasonLabel
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Download

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Row
import de.vincentsberger.iptvplayer.shared.isOpenDownload
import de.vincentsberger.iptvplayer.shared.episodeMeta
import de.vincentsberger.iptvplayer.shared.nextUpPosition
import de.vincentsberger.iptvplayer.shared.data.EpisodeDetail
import de.vincentsberger.iptvplayer.shared.data.MediaInfo
import de.vincentsberger.iptvplayer.shared.data.Season
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import de.vincentsberger.iptvplayer.shared.AppState
import de.vincentsberger.iptvplayer.shared.data.Item
import kotlinx.coroutines.delay

/** Serienansicht: großes Titelbild, Staffelwahl per Menü, Folgen als Liste mit Fortschritt und Handlung. */
@Composable
fun SeriesScreen(vm: AppState, series: Item) {
    val menu = LocalMenu.current
    val seasons = vm.seasons
    var seasonIndex by rememberSaveable(series.id) { mutableIntStateOf(0) }
    var focusEpisode by rememberSaveable(series.id) { mutableIntStateOf(0) }
    var jumped by rememberSaveable(series.id) { mutableStateOf(false) }
    val episodeFocus = remember { FocusRequester() }
    val episodeState = rememberLazyListState()
    val season = seasons.getOrNull(seasonIndex)
    // ▼ aus der Beschreibung landet auf dem ersten Knopf der Staffel-Reihe – sonst wählte die Fokussuche den Knopf nahe der Textmitte.
    val seasonRowFocus = remember { FocusRequester() }
    val canDownloadSeason = season != null && season.episodes.any(Downloads::canDownload)
    val seasonRowHasButton = seasons.size > 1 || canDownloadSeason

    // Beim ersten Öffnen zur zuletzt gesehenen Folge springen.
    LaunchedEffect(seasons) {
        if (seasons.isEmpty()) return@LaunchedEffect
        if (!jumped) {
            jumped = true
            // Zuletzt gesehene Folge – ist sie fertig, die nächste ungesehene.
            nextUpPosition(seasons, vm.lastEpisodeOf(series)?.item?.url, vm::isWatched)?.let {
                seasonIndex = it.season; focusEpisode = it.episode
            }
        }
        delay(100)
        runCatching { episodeState.scrollToItem(focusEpisode) }
        delay(50)
        runCatching { episodeFocus.requestFocus() }
    }

    val plot = vm.seriesInfoFor(series)?.plot?.takeIf { it.isNotBlank() }
    val count = seasons.takeIf { it.isNotEmpty() }?.let(::seasonCountLabel)
    // Groß nur, solange die Beschreibung den Fokus hat – beim Blättern durch die Folgen bleibt der Kopf kompakt.
    var plotFocused by remember { mutableStateOf(false) }
    var infoOpen by rememberSaveable(series.id) { mutableStateOf(false) }
    val lowEnd = LocalLowEndDevice.current
    // Abstände wandern mit dem Kopf mit – sonst sprängen Titel und Staffel-Reihe, bevor der Inhalt animiert wächst.
    val spacing = if (lowEnd) snap<Dp>() else spring(stiffness = Spring.StiffnessMediumLow)
    val topPadding by animateDpAsState(if (plotFocused) 56.dp else 34.dp, spacing, label = "headerTop")
    val belowHeader by animateDpAsState(if (plotFocused) 20.dp else 14.dp, spacing, label = "headerBottom")

    Box(Modifier.fillMaxSize()) {
        KeyHintBar(Modifier.align(Alignment.BottomStart).zIndex(1f))
        if (infoOpen) vm.seriesInfoFor(series)?.let { SeriesInfoOverlay(series.name, seriesFacts(seasons, it), it) { infoOpen = false } }
        Column(Modifier.fillMaxSize().padding(top = topPadding)) {
            // Sparmodus: Kopf wechselt die Größe ohne Animation.
            Column(Modifier.padding(horizontal = 64.dp).then(if (lowEnd) Modifier else Modifier.animateContentSize())) {
                Kicker("Serie", Signal)
                Headline(
                    series.name, if (plotFocused) 42.sp else 28.sp, Modifier.width(760.dp).padding(top = 6.dp),
                    maxLines = if (plotFocused) 2 else 1,
                )
                if (plot == null) {
                    count?.let { Text(it, color = Muted, fontSize = 17.sp, modifier = Modifier.padding(top = 10.dp)) }
                } else {
                    // Fokussierbar (▲ aus der Staffel-Reihe), OK öffnet die ganze Beschreibung. Rahmen ragt links über den Text hinaus.
                    Column(
                        Modifier.padding(top = 6.dp).offset(x = (-8).dp).width(776.dp)
                            .onFocusChanged { plotFocused = it.isFocused }
                            .focusProperties { if (seasonRowHasButton) down = seasonRowFocus }
                            .keyHints(KeyHint(RemoteKey.OK, "Ganze Beschreibung"))
                            .clickable(remember { MutableInteractionSource() }, indication = null) { infoOpen = true }
                            .border(2.dp, if (plotFocused) Signal else Color.Transparent, Corner)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .testTag("series:plot"),
                    ) {
                        if (plotFocused) {
                            count?.let { Text(it, color = Muted, fontSize = 17.sp) }
                            Text(plot, color = TextColor, fontSize = 17.sp, lineHeight = 25.sp, maxLines = 3, overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 8.dp))
                            Text("Mehr", color = Signal, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 4.dp))
                        } else {
                            Text(
                                listOfNotNull(count, plot).joinToString(" · "),
                                color = Muted, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(belowHeader))

            when {
                vm.seasonsLoading -> Box(Modifier.padding(64.dp)) { Spinner("Folgen werden geladen …") }
                vm.seasonsError != null -> Text(vm.seasonsError.orEmpty(), color = Danger, fontSize = 18.sp, modifier = Modifier.padding(64.dp))
                else -> {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 60.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        // Staffelwahl als Knopf mit Liste im Optionsmenü – die Staffel wechselt erst nach der Auswahl.
                        if (season != null) item {
                            if (seasons.size == 1) {
                                Text(seasonLabel(season, withCount = false), fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 9.dp))
                            } else {
                                TvButton(
                                    seasonLabel(season, withCount = false),
                                    Modifier.focusRequester(seasonRowFocus).testTag("season:picker"),
                                    icon = Icons.Rounded.ArrowDropDown,
                                    style = ButtonStyle.Secondary,
                                ) {
                                    menu.current = OptionsMenu(
                                        "Staffel wählen", series.name,
                                        seasons.mapIndexed { i, s ->
                                            MenuAction(seasonLabel(s, withCount = true), if (i == seasonIndex) Icons.Rounded.Check else null) {
                                                if (seasonIndex != i) { seasonIndex = i; focusEpisode = 0 }
                                            }
                                        },
                                        focus = seasonIndex,
                                    )
                                }
                            }
                        }
                        // Ganze Staffel für unterwegs laden (lädt nacheinander, eine Folge nach der anderen).
                        if (season != null && canDownloadSeason) item {
                            val eps = season.episodes.filter(Downloads::canDownload)
                            val loaded = eps.count { Downloads.infoFor(it.url) != null }
                            // Laufen Folgen dieser Staffel noch, bricht der Button sie ab – erst nach Rückfrage; fertige bleiben.
                            val open = eps.filter { isOpenDownload(Downloads.infoFor(it.url)?.state) }
                            var confirm by remember(season) { mutableStateOf(false) }
                            val asking = confirm && open.isNotEmpty()
                            TvButton(
                                when {
                                    asking -> "Wirklich abbrechen (${open.size})"
                                    open.isNotEmpty() -> "Staffel-Download abbrechen"
                                    loaded == eps.size -> "Staffel heruntergeladen"
                                    else -> "Staffel herunterladen"
                                },
                                (if (seasons.size > 1) Modifier else Modifier.focusRequester(seasonRowFocus)).testTag("season:download"),
                                icon = Icons.Rounded.Download,
                                style = if (asking) ButtonStyle.Danger else ButtonStyle.Secondary,
                                selected = loaded == eps.size && open.isEmpty(),
                            ) {
                                when {
                                    open.isEmpty() -> eps.forEach { Downloads.start(it) }
                                    !asking -> confirm = true
                                    else -> {
                                        open.forEach { Downloads.remove(it.url) }
                                        confirm = false
                                        Feedback.show(if (open.size == 1) "1 Download abgebrochen" else "${open.size} Downloads abgebrochen")
                                    }
                                }
                            }
                        }
                    }
                    if (season != null) {
                        // Folgenliste wie bei Streamingdiensten: ▲▼ durch die Folgen, Bild + Titel + Dauer + Handlung.
                        LazyColumn(
                            state = episodeState,
                            contentPadding = PaddingValues(start = 64.dp, end = 64.dp, top = 12.dp, bottom = 96.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            itemsIndexed(season.episodes) { i, ep ->
                                EpisodeRow(
                                    number = i + 1,
                                    episode = ep,
                                    detail = vm.episodeDetail(ep),
                                    progress = vm.progressOf(ep),
                                    watched = vm.isWatched(ep),
                                    modifier = (if (i == focusEpisode) Modifier.focusRequester(episodeFocus) else Modifier).testTag("episode:$i"),
                                    onFocus = { focusEpisode = i },
                                    onClick = { vm.open(season.episodes, i) },
                                    onOptions = { menu.current = itemMenu(vm, ep) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Vorschaubild einer Folge – klein genug, dass auf 960 × 540 dp knapp drei Folgen untereinander passen. */
private val EpisodeThumb = DpSize(180.dp, 101.dp)

/** Zusatzzeile der Ebene „ganze Beschreibung“: „2 Staffeln · 7 Folgen · 2017 · Krimi · ★ 8,4“ – nur, was vorhanden ist. */
internal fun seriesFacts(seasons: List<Season>, info: MediaInfo?): String =
    listOfNotNull(seasons.takeIf { it.isNotEmpty() }?.let(::seasonCountLabel), info?.year, info?.genresLabel, info?.ratingLabel?.let { "★ $it" })
        .joinToString(" · ")

/** „2 Staffeln · 7 Folgen“ */
private fun seasonCountLabel(seasons: List<Season>): String =
    "${seasons.size} ${if (seasons.size == 1) "Staffel" else "Staffeln"} · ${seasons.sumOf { it.episodes.size }} Folgen"

@Composable
private fun EpisodeRow(
    number: Int, episode: Item, detail: EpisodeDetail?, progress: Float, watched: Boolean, modifier: Modifier,
    onFocus: () -> Unit, onClick: () -> Unit, onOptions: () -> Unit,
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        PosterCard(
            item = episode, favorite = false, progress = progress, onFocus = onFocus,
            onClick = onClick, onLongClick = onOptions, modifier = modifier, wide = true, watched = watched, size = EpisodeThumb,
        )
        Column(Modifier.padding(start = 24.dp).weight(1f)) {
            Text("Folge ${number.toString().padStart(2, '0')}", color = Muted, fontFamily = Mono, fontSize = 15.sp)
            Text(episode.name, fontSize = 19.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
            episodeMeta(detail?.durationSecs, progress, watched)?.let {
                Text(it, color = if (progress > 0f) Signal else Muted, fontSize = 15.sp, modifier = Modifier.padding(top = 4.dp))
            } ?: run { if (progress > 0f) Text("Weiterschauen", color = Signal, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 4.dp)) }
            detail?.plot?.let {
                Text(
                    it, color = Muted, fontSize = 16.sp, lineHeight = 23.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
    }
}
