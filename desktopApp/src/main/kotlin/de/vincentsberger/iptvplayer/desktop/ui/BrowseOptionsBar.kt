package de.vincentsberger.iptvplayer.desktop.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import de.vincentsberger.iptvplayer.shared.BrowseOptions
import de.vincentsberger.iptvplayer.shared.BrowseSort
import de.vincentsberger.iptvplayer.shared.Decade
import de.vincentsberger.iptvplayer.shared.RATING_STEPS
import de.vincentsberger.iptvplayer.shared.decadeButtonLabel
import de.vincentsberger.iptvplayer.shared.formatCount
import de.vincentsberger.iptvplayer.shared.genreButtonLabel
import de.vincentsberger.iptvplayer.shared.ratingButtonLabel
import de.vincentsberger.iptvplayer.shared.sortButtonLabel

/**
 * Leiste über der Titel-Liste in Filmen/Serien: Sortieren, Genre (nur wenn genug Titel eins haben), Jahrzehnt,
 * Mindestbewertung, „✕ zurücksetzen“ sobald etwas abweicht.
 */
@Composable
fun BrowseOptionsBar(
    options: BrowseOptions, genres: List<Pair<String, Int>>, onChange: (BrowseOptions) -> Unit, modifier: Modifier = Modifier, showSort: Boolean = true,
) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (showSort) OptionChip(sortButtonLabel(options.sort), options.sort != BrowseSort.DEFAULT,
            BrowseSort.entries.map { Choice(it.label, it == options.sort) { onChange(options.copy(sort = it)) } })
        if (genres.isNotEmpty()) {
            OptionChip(genreButtonLabel(options.genre), options.genre != null,
                listOf(Choice("Alle", options.genre == null) { onChange(options.copy(genre = null)) }) +
                    genres.map { (g, n) -> Choice("$g (${formatCount(n)})", g == options.genre) { onChange(options.copy(genre = g)) } })
        }
        OptionChip(decadeButtonLabel(options.decade), options.decade != null,
            listOf(Choice("Alle", options.decade == null) { onChange(options.copy(decade = null)) }) +
                Decade.entries.map { d -> Choice(d.label, d == options.decade) { onChange(options.copy(decade = d)) } })
        OptionChip(ratingButtonLabel(options.minRating), options.minRating != null,
            listOf(Choice("Alle", options.minRating == null) { onChange(options.copy(minRating = null)) }) +
                RATING_STEPS.map { r -> Choice("ab $r", r == options.minRating) { onChange(options.copy(minRating = r)) } })
        if (options.active) TextButton({ onChange(BrowseOptions()) }, Modifier.handCursor()) { Text("✕ zurücksetzen", color = Muted) }
    }
}

private class Choice(val label: String, val selected: Boolean, val pick: () -> Unit)

@Composable
private fun OptionChip(label: String, highlighted: Boolean, choices: List<Choice>) {
    var open by remember { mutableStateOf(false) }
    Box {
        FilterChip(
            selected = highlighted,
            onClick = { open = true },
            label = { Text(label) },
            trailingIcon = { Icon(Icons.Rounded.ArrowDropDown, null) },
            shape = Corner,
            modifier = Modifier.handCursor(),
            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Signal, selectedLabelColor = OnSignal, labelColor = TextColor,
                selectedTrailingIconColor = OnSignal, iconColor = TextColor),
            border = FilterChipDefaults.filterChipBorder(true, highlighted, borderColor = Line, selectedBorderColor = Signal),
        )
        DropdownMenu(open, { open = false }) {
            choices.forEach { c ->
                DropdownMenuItem(
                    text = { Text(c.label) },
                    onClick = { open = false; c.pick() },
                    modifier = Modifier.handCursor(),
                    leadingIcon = { Icon(Icons.Rounded.Check, null, tint = if (c.selected) Signal else Color.Transparent) },
                )
            }
        }
    }
}
