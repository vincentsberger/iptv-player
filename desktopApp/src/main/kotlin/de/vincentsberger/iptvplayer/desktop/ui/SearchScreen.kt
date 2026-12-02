package de.vincentsberger.iptvplayer.desktop.ui

import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.vincentsberger.iptvplayer.shared.AppState
import de.vincentsberger.iptvplayer.shared.data.Item
import de.vincentsberger.iptvplayer.shared.data.Section

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SearchSection(title: String, list: List<Item>, app: AppState) {
    Column(Modifier.padding(bottom = 28.dp)) {
        Headline(title, 20.sp, Modifier.padding(start = 40.dp, end = 40.dp, top = 14.dp, bottom = 10.dp))
        FlowRow(
            Modifier.padding(horizontal = 40.dp).testTag("search-grid:$title"),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            list.forEachIndexed { i, item ->
                MediaCard(item, item.favKey in app.favorites, app.progressOf(item), { app.rememberSearch(); app.open(list, i) }, { app.toggleFavorite(item) })
            }
        }
    }
}

@Composable
internal fun SearchScreen(app: AppState) {
    val results = app.searchResults
    val loading = Section.entries.any { app.section(it).loading }
    // Beim Öffnen gleich tippen können; Strg+F holt den Fokus zurück, auch wenn die Suche schon offen ist.
    val field = remember { FocusRequester() }
    val focusRequests = LocalKeyboard.current.searchFocusRequests
    LaunchedEffect(focusRequests) { runCatching { field.requestFocus() } }
    Column(Modifier.fillMaxSize()) {
        PageHeader("Suche", icon = Icons.Rounded.Search)
        OutlinedTextField(
            app.query, { app.query = it }, singleLine = true,
            placeholder = { Text("Sender, Filme oder Serien suchen", color = Muted) },
            leadingIcon = { Icon(Icons.Rounded.Search, null) },
            shape = Corner,
            colors = fieldColors(),
            modifier = Modifier.padding(horizontal = 40.dp).width(640.dp).focusRequester(field).testTag("search-field"),
        )
        Spacer(Modifier.height(16.dp))
        when {
            app.query.trim().length < 2 -> Column {
                RecentSearches(app)
                EmptyView("Was möchtest du sehen?", "Gib mindestens zwei Buchstaben ein. Gesucht wird in Live TV, Filmen und Serien.", Icons.Rounded.Search)
            }
            results.isEmpty() && loading -> Column(Modifier.fillMaxWidth().padding(top = 48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Spinner("Listen werden geladen …")
            }
            results.isEmpty() && app.searchPending -> Box(Modifier.fillMaxWidth()) // Tipp-Pause: noch kein „Keine Treffer“
            results.isEmpty() -> EmptyView("Keine Treffer", "Versuche einen anderen Suchbegriff.", Icons.Rounded.SearchOff)
            else -> {
                // Treffer als Raster je Bereich: alles auf einen Blick, das Mausrad blättert senkrecht.
                val state = rememberLazyListState()
                Box {
                    LazyColumn(state = state, contentPadding = PaddingValues(bottom = 32.dp)) {
                        items(results.entries.toList(), key = { it.key.name }) { (section, list) ->
                            SearchSection("${section.title} (${list.size})", list, app)
                        }
                    }
                    VerticalScrollbar(rememberScrollbarAdapter(state), Modifier.align(Alignment.CenterEnd).fillMaxHeight())
                }
            }
        }
    }
}

/** Zuletzt gesuchte Begriffe als Knöpfe – ein Klick sucht wieder. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecentSearches(app: AppState) {
    if (app.recentSearches.isEmpty()) return
    Column(Modifier.padding(horizontal = 40.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Kicker("Zuletzt gesucht")
            Spacer(Modifier.width(12.dp))
            Text(
                "Löschen", color = Muted, fontSize = 13.sp,
                modifier = Modifier.clip(Corner).handCursor().clickable { app.clearRecentSearches() }.padding(4.dp),
            )
        }
        FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            app.recentSearches.forEach { term ->
                Text(
                    term, color = TextColor, fontSize = 14.sp,
                    modifier = Modifier.clip(Corner).background(Surface2).handCursor().clickable { app.query = term }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
    }
}
