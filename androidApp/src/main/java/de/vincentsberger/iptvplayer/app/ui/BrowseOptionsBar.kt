package de.vincentsberger.iptvplayer.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Check
import androidx.compose.runtime.Composable
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState

/**
 * Leiste über der Titel-Liste in Filmen/Serien: Sortieren, Genre (nur wenn genug Titel eins haben), Jahrzehnt,
 * Mindestbewertung; jeder Knopf öffnet das Optionsmenü mit dem Fokus auf der aktuellen Wahl.
 */
@Composable
fun BrowseOptionsBar(
    options: BrowseOptions, genres: List<Pair<String, Int>>, onChange: (BrowseOptions) -> Unit, modifier: Modifier = Modifier, showSort: Boolean = true,
) {
    val menu = LocalMenu.current
    // „✕ zurücksetzen“ verschwindet nach OK – vorher den Fokus auf den ersten Knopf legen, sonst ginge er verloren.
    val first = remember { FocusRequester() }
    fun open(title: String, choices: List<Pair<String, () -> Unit>>, current: Int) {
        val actions = choices.mapIndexed { i, (label, pick) -> MenuAction(label, if (i == current) Icons.Rounded.Check else null, onClick = pick) }
        menu.current = OptionsMenu(title, null, actions, focus = current)
    }
        // Waagerecht scrollbar: Passen nicht alle Knöpfe, rutschen sie nach rechts weg, statt sich hochkant zu quetschen.
    Row(modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (showSort) BarButton(sortButtonLabel(options.sort), "browse:sort", Modifier.focusRequester(first)) {
            open("Sortieren", BrowseSort.entries.map { it.label to { onChange(options.copy(sort = it)) } }, options.sort.ordinal)
        }
        if (genres.isNotEmpty()) BarButton(genreButtonLabel(options.genre), "browse:genre") {
            val list = listOf<Pair<String, () -> Unit>>("Alle" to { onChange(options.copy(genre = null)) }) +
                genres.map { (g, n) -> "$g (${formatCount(n)})" to { onChange(options.copy(genre = g)) } }
            open("Genre", list, genres.indexOfFirst { it.first == options.genre } + 1)
        }
        BarButton(decadeButtonLabel(options.decade), "browse:decade", if (showSort) Modifier else Modifier.focusRequester(first)) {
            val list = listOf<Pair<String, () -> Unit>>("Alle" to { onChange(options.copy(decade = null)) }) +
                Decade.entries.map { d -> d.label to { onChange(options.copy(decade = d)) } }
            open("Jahr", list, options.decade?.let { it.ordinal + 1 } ?: 0)
        }
        BarButton(ratingButtonLabel(options.minRating), "browse:rating") {
            val list = listOf<Pair<String, () -> Unit>>("Alle" to { onChange(options.copy(minRating = null)) }) +
                RATING_STEPS.map { r -> "ab $r" to { onChange(options.copy(minRating = r)) } }
            open("Bewertung", list, options.minRating?.let { RATING_STEPS.indexOf(it) + 1 } ?: 0)
        }
        if (options.active) {
            TvButton("✕ zurücksetzen", Modifier.testTag("browse:reset"), style = ButtonStyle.Secondary) {
                runCatching { first.requestFocus() }
                onChange(BrowseOptions())
            }
        }
    }
}

@Composable
private fun BarButton(label: String, tag: String, modifier: Modifier = Modifier, onClick: () -> Unit) =
    TvButton(label, modifier.testTag(tag), icon = Icons.Rounded.ArrowDropDown, style = ButtonStyle.Secondary, onClick = onClick)
