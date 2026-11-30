package de.vincentsberger.iptvplayer.ios.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import de.vincentsberger.iptvplayer.ios.ui.design.Chip
import de.vincentsberger.iptvplayer.ios.ui.design.GroupRow
import de.vincentsberger.iptvplayer.ios.ui.design.H3
import de.vincentsberger.iptvplayer.ios.ui.design.groupSegment
import de.vincentsberger.iptvplayer.shared.BrowseOptions
import de.vincentsberger.iptvplayer.shared.BrowseSort
import de.vincentsberger.iptvplayer.shared.Decade
import de.vincentsberger.iptvplayer.shared.RATING_STEPS
import de.vincentsberger.iptvplayer.shared.decadeButtonLabel
import de.vincentsberger.iptvplayer.shared.formatCount
import de.vincentsberger.iptvplayer.shared.genreButtonLabel
import de.vincentsberger.iptvplayer.shared.ratingButtonLabel
import de.vincentsberger.iptvplayer.shared.sortButtonLabel

private class Choice(val label: String, val selected: Boolean, val pick: () -> Unit)

private class OptionGroup(val title: String, val label: String, val highlighted: Boolean, val choices: List<Choice>)

/**
 * Leiste über dem Raster in Filmen/Serien (wie TV/PC): Sortieren, Genre (nur wenn genug Titel eins haben), Jahrzehnt,
 * Mindestbewertung, „✕ zurücksetzen“ sobald etwas abweicht. Auf dem Handy waagerecht wischbar; jede Wahl als Blatt von unten.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowseOptionsBar(
    options: BrowseOptions, genres: List<Pair<String, Int>>, onChange: (BrowseOptions) -> Unit, modifier: Modifier = Modifier, showSort: Boolean = true,
) {
    val groups = buildList {
        if (showSort) add(OptionGroup("Sortieren", sortButtonLabel(options.sort), options.sort != BrowseSort.DEFAULT,
            BrowseSort.entries.map { Choice(it.label, it == options.sort) { onChange(options.copy(sort = it)) } }))
        if (genres.isNotEmpty()) add(OptionGroup("Genre", genreButtonLabel(options.genre), options.genre != null,
            listOf(Choice("Alle", options.genre == null) { onChange(options.copy(genre = null)) }) +
                genres.map { (g, n) -> Choice("$g (${formatCount(n)})", g == options.genre) { onChange(options.copy(genre = g)) } }))
        add(OptionGroup("Jahr", decadeButtonLabel(options.decade), options.decade != null,
            listOf(Choice("Alle", options.decade == null) { onChange(options.copy(decade = null)) }) +
                Decade.entries.map { d -> Choice(d.label, d == options.decade) { onChange(options.copy(decade = d)) } }))
        add(OptionGroup("Bewertung", ratingButtonLabel(options.minRating), options.minRating != null,
            listOf(Choice("Alle", options.minRating == null) { onChange(options.copy(minRating = null)) }) +
                RATING_STEPS.map { r -> Choice("ab $r", r == options.minRating) { onChange(options.copy(minRating = r)) } }))
    }
    var open by remember { mutableStateOf<String?>(null) }
    LazyRow(modifier, contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        groups.forEach { g ->
            item(g.title) {
                Chip(g.label, g.highlighted, { open = g.title }, small = true,
                    leading = { Icon(Icons.Rounded.KeyboardArrowDown, null, tint = Muted, modifier = Modifier.size(16.dp)) })
            }
        }
        if (options.active) item("reset") { Chip("✕ zurücksetzen", false, { onChange(BrowseOptions()) }, small = true) }
    }
    groups.firstOrNull { it.title == open }?.let { g ->
        ModalBottomSheet({ open = null }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false), containerColor = Bg) {
            H3(g.title, Modifier.padding(start = 20.dp, bottom = 10.dp))
            LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp)) {
                itemsIndexed(g.choices) { i, c ->
                    GroupRow(
                        c.label, Modifier.groupSegment(first = i == 0, last = i == g.choices.lastIndex),
                        onClick = { open = null; c.pick() },
                        trailing = { Icon(Icons.Rounded.Check, null, tint = if (c.selected) Signal else Color.Transparent, modifier = Modifier.size(20.dp)) },
                    )
                }
            }
        }
    }
}
