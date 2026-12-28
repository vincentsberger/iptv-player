package de.vincentsberger.iptvplayer.desktop.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.text
import androidx.compose.ui.unit.dp
import de.vincentsberger.iptvplayer.shared.AppState
import de.vincentsberger.iptvplayer.shared.applyBrowseOptions
import de.vincentsberger.iptvplayer.shared.Tab
import de.vincentsberger.iptvplayer.shared.data.Section
import de.vincentsberger.iptvplayer.shared.data.splitCategoryName
import de.vincentsberger.iptvplayer.shared.data.stableKeys
import de.vincentsberger.iptvplayer.shared.effectiveBrowseOptions
import de.vincentsberger.iptvplayer.shared.genreChoices

@Composable
internal fun BrowseScreen(app: AppState, section: Section) {
    val state = app.section(section)
    Crossfade(state.loading, animationSpec = tween(LOAD_FADE_MS), label = "browse-loading") { loading -> when {
        loading -> GridSkeleton()
        state.error != null -> ErrorView(state.error.orEmpty(), onDownloads = { app.selectTab(Tab.DOWNLOADS) }) { app.reloadAll() }
        state.items.isEmpty() -> EmptyView("Keine ${section.title}", "Dein Anbieter stellt hier keine Inhalte bereit.", sectionIcon(section))
        else -> {
            val hasContinue = app.continueWatching(section).isNotEmpty()
            val cats = remember(state.categories, hasContinue) { app.browseCategories(section) }
            // Zuletzt gewählte Kategorie wiederherstellen, sofern es sie noch gibt.
            var selected by rememberSaveable(section) { mutableStateOf(app.initialBrowseCategory(section)) }
            LaunchedEffect(selected) { app.rememberBrowseCategory(section, selected) }
            var filter by rememberSaveable(section) { mutableStateOf("") }
            val base = remember(selected, state.items, app.favorites, app.history, filter) {
                val all = app.browseItems(section, selected)
                if (filter.isBlank()) all else all.filter { it.name.contains(filter.trim(), ignoreCase = true) }
            }
            val stored = app.browseOptions(section)
            val genres = remember(base) { genreChoices(base, app::genresOf) }
            val keepOrder = selected == AppState.BROWSE_CONTINUE // Weiterschauen: Verlaufsreihenfolge
            val options = effectiveBrowseOptions(stored, genres, keepOrder)
            val items = remember(base, options) { applyBrowseOptions(base, options, app::genresOf) }
            Row(Modifier.fillMaxSize().padding(start = 32.dp, top = 28.dp, bottom = 24.dp)) {
                CategoryList(section.title, sectionIcon(section), "${state.items.size} Titel", cats, selected, onHide = { app.toggleHidden(section, it) }) { selected = it }
                Column(Modifier.weight(1f).fillMaxHeight()) {
                    // Oben ausgerichtet wie in Live TV: Die Überschrift steht auf derselben Höhe, egal wie hoch das Suchfeld ist.
                    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 28.dp, bottom = 12.dp), verticalAlignment = Alignment.Top) {
                        Column(Modifier.weight(1f).padding(top = 14.dp)) {
                            CategoryHeading(splitCategoryName(cats.firstOrNull { it.id == selected }?.name ?: "").name)
                            Text("${items.size} Titel", color = Muted)
                        }
                        OutlinedTextField(
                            filter, { filter = it }, singleLine = true,
                            placeholder = { Text("In dieser Liste suchen", color = Muted) },
                            leadingIcon = { Icon(Icons.Rounded.Search, null) },
                            shape = Corner,
                            colors = fieldColors(),
                            modifier = Modifier.width(300.dp).testTag("browse-filter"),
                        )
                    }
                    BrowseOptionsBar(
                        options, genres, { app.setBrowseOptions(section, if (keepOrder) it.copy(sort = stored.sort) else it) },
                        Modifier.padding(start = 16.dp, end = 28.dp, bottom = 4.dp), showSort = !keepOrder,
                    )
                    if (items.isEmpty()) {
                        EmptyView("Nichts gefunden", icon = Icons.Rounded.SearchOff, text = if (selected == AppState.BROWSE_FAV) "Klicke auf den Stern bei einem Titel, um ihn hier zu speichern." else "Hier gibt es keine passenden Titel.")
                    } else {
                        val gridState = rememberLazyGridState()
                        Box {
                            LazyVerticalGrid(
                                columns = cardColumns(wide = section == Section.SERIES && selected == AppState.BROWSE_CONTINUE),
                                state = gridState,
                                // Oben Platz für Hover-Ring und Vergrößerung der ersten Reihe (sonst schneidet der Rand sie ab).
                                contentPadding = PaddingValues(start = 16.dp, end = 32.dp, top = 16.dp, bottom = 32.dp),
                                horizontalArrangement = Arrangement.spacedBy(18.dp),
                                verticalArrangement = Arrangement.spacedBy(22.dp),
                            ) {
                                val keys = stableKeys(items)
                                itemsIndexed(items, key = { i, _ -> keys[i] }) { i, item ->
                                    MediaCard(item, item.favKey in app.favorites, app.progressOf(item),
                                        { if (selected == AppState.BROWSE_CONTINUE) app.play(items, i) else app.open(items, i) }, { app.toggleFavorite(item) }, Modifier.animateItem(), fillCell = true)
                                }
                            }
                            VerticalScrollbar(rememberScrollbarAdapter(gridState), Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(end = 8.dp))
                        }
                    }
                }
            }
        }
    } }
}

@Composable
internal fun FavoritesScreen(app: AppState) {
    val rows = Section.entries.map { it to app.favoriteItems(it) }.filter { it.second.isNotEmpty() }
    Column(Modifier.fillMaxSize()) {
        // Ein Symbol für Seitenleiste, Kopf und Leerzustand: der Stern, mit dem man merkt. Die Erklärung steht nur im Leerzustand.
        PageHeader("Favoriten", icon = Icons.Rounded.Star)
        if (rows.isEmpty()) {
            EmptyView("Noch keine Favoriten", "Deine Lieblingssender, Filme und Serien erscheinen hier.", Icons.Rounded.StarBorder)
        } else {
            val state = rememberLazyListState()
            Box {
                LazyColumn(state = state) {
                    items(rows, key = { it.first.name }) { (section, list) ->
                        ItemsRow(section.title, list, app.favorites, app::progressOf, app::open, app::toggleFavorite)
                    }
                }
                VerticalScrollbar(rememberScrollbarAdapter(state), Modifier.align(Alignment.CenterEnd).fillMaxHeight())
            }
        }
    }
}
