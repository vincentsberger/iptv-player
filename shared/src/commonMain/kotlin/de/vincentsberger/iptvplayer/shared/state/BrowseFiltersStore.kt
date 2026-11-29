package de.vincentsberger.iptvplayer.shared.state

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import de.vincentsberger.iptvplayer.shared.BrowseOptions
import de.vincentsberger.iptvplayer.shared.data.Item
import de.vincentsberger.iptvplayer.shared.splitGenres
import de.vincentsberger.iptvplayer.shared.data.Section
import de.vincentsberger.iptvplayer.shared.data.Storage

/** Sortierung und Filter der Titel-Liste in Filmen/Serien (je Profil und Bereich gespeichert). */
interface BrowseFilters {
    fun browseOptions(s: Section): BrowseOptions
    fun setBrowseOptions(s: Section, o: BrowseOptions)
    /** Genres eines Titels (aus der Liste des Anbieters, zerlegt); null = keine. */
    fun genresOf(item: Item): List<String>?
}

class BrowseFiltersStore(private val store: Storage) : BrowseFilters {
    /** Zählt hoch, wenn sich Sortierung/Filter ändern – wer [browseOptions] liest, zeichnet dann neu. */
    private var version by mutableIntStateOf(0)

    override fun browseOptions(s: Section): BrowseOptions {
        version // Lesen abonniert Änderungen
        return store.browseOptions(s)
    }

    override fun setBrowseOptions(s: Section, o: BrowseOptions) {
        store.saveBrowseOptions(s, o)
        version++
    }

    override fun genresOf(item: Item): List<String>? = item.genre?.let(::splitGenres)?.takeIf { it.isNotEmpty() }
}
