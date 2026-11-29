package de.vincentsberger.iptvplayer.shared

import de.vincentsberger.iptvplayer.shared.data.Item
import de.vincentsberger.iptvplayer.shared.data.Section
import de.vincentsberger.iptvplayer.shared.data.Storage
import de.vincentsberger.iptvplayer.shared.testing.InMemoryKeyValueStore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Sortieren und Filtern in Filmen und Serien. */
class BrowseOptionsTest {

    private fun film(id: String, name: String, rating: Double? = null, added: Long? = null, genre: String? = null) =
        Item(id, name, null, "c", "http://x/$id.mp4", Section.MOVIES, addedAt = added, rating = rating, genre = genre)

    private val dune = film("1", "Dune (2021)", rating = 8.0, added = 300, genre = "Sci-Fi, Drama")
    private val heat = film("2", "Heat (1995)", rating = 8.3, added = 100, genre = "Krimi")
    private val ohne = film("3", "Ohne Jahr", added = 200)
    private val alien = film("4", "Alien (1979)", rating = 6.5, genre = "Sci-Fi")
    private val list = listOf(dune, heat, ohne, alien)
    private val genres: (Item) -> List<String>? = { it.genre?.split(",")?.map(String::trim) }
    private fun apply(o: BrowseOptions) = applyBrowseOptions(list, o, genres).map { it.id }

    @Test
    fun sortsWithMissingValuesLast() {
        assertEquals(listOf("1", "2", "3", "4"), apply(BrowseOptions()), "Standard = Reihenfolge des Anbieters")
        assertEquals(listOf("4", "1", "2", "3"), apply(BrowseOptions(sort = BrowseSort.AZ)))
        assertEquals(listOf("1", "2", "4", "3"), apply(BrowseOptions(sort = BrowseSort.YEAR)))
        assertEquals(listOf("2", "1", "4", "3"), apply(BrowseOptions(sort = BrowseSort.RATING)))
        assertEquals(listOf("1", "3", "2", "4"), apply(BrowseOptions(sort = BrowseSort.ADDED)))
    }

    @Test
    fun filtersAndCombines() {
        assertEquals(listOf("1", "4"), apply(BrowseOptions(genre = "Sci-Fi")))
        assertEquals(listOf("2"), apply(BrowseOptions(decade = Decade.D1990)))
        assertEquals(listOf("4"), apply(BrowseOptions(decade = Decade.OLDER)))
        assertEquals(listOf("1", "2"), apply(BrowseOptions(minRating = 7)))
        assertEquals(listOf("1"), apply(BrowseOptions(genre = "Sci-Fi", minRating = 7)))
    }

    @Test
    fun genreNotInThisListIsIgnored() {
        // Gemerktes Genre aus einer anderen Kategorie darf die Liste nicht leer „verriegeln“.
        assertEquals(listOf("1", "2", "3", "4"), apply(BrowseOptions(genre = "Western")))
    }

    @Test
    fun genreChoicesWithCountsAndThreshold() {
        assertEquals(listOf("Sci-Fi" to 2, "Drama" to 1, "Krimi" to 1), genreChoices(list, genres))
        val fewGenres = listOf(dune) + List(9) { film("x$it", "X $it") } // 10 % mit Genre
        assertEquals(emptyList(), genreChoices(fewGenres, genres), "unter 20 % kein Genre-Knopf")
    }

    @Test
    fun labels() {
        assertEquals("Sortieren: Bewertung", sortButtonLabel(BrowseSort.RATING))
        assertEquals("Genre: alle", genreButtonLabel(null))
        assertEquals("Jahr: 2010er", decadeButtonLabel(Decade.D2010))
        assertEquals("Bewertung: ab 7", ratingButtonLabel(7))
        assertEquals("Bewertung: alle", ratingButtonLabel(null))
        assertFalse(BrowseOptions(sort = BrowseSort.YEAR).filtered)
        assertTrue(BrowseOptions(minRating = 6).filtered)
    }

    @Test
    fun storedPerProfileAndSection() {
        val kv = InMemoryKeyValueStore()
        val store = Storage(kv)
        val o = BrowseOptions(BrowseSort.RATING, "Drama", Decade.D2000, 7)
        store.saveBrowseOptions(Section.MOVIES, o)
        assertEquals(o, store.browseOptions(Section.MOVIES))
        assertEquals(BrowseOptions(), store.browseOptions(Section.SERIES))
        kv.putString("p:${store.activeProfileId}:browse:SERIES", "Unsinn|||x")
        assertEquals(BrowseOptions(), store.browseOptions(Section.SERIES), "kaputter Wert → Standard")
    }

    @Test
    fun formerNewestFirstSwitchBecomesYearSortForEveryProfile() {
        val store = Storage(InMemoryKeyValueStore())
        val first = store.addProfile("Eins")!!
        val second = store.addProfile("Zwei")!!
        store.activeProfileId = first.id
        store.sortByYear = true
        assertEquals(BrowseSort.DEFAULT, store.browseOptions(Section.MOVIES).sort, "Lesen allein übernimmt nichts")
        store.adoptNewestFirst()
        assertFalse(store.sortByYear, "Schalter ist übernommen und aus")
        assertEquals(BrowseSort.YEAR, store.browseOptions(Section.SERIES).sort)
        store.activeProfileId = second.id
        assertEquals(BrowseSort.YEAR, store.browseOptions(Section.MOVIES).sort, "auch das andere Profil")
    }

    @Test
    fun optionsAreSeparatePerProfile() {
        val store = Storage(InMemoryKeyValueStore())
        val first = store.addProfile("Eins")!!
        val second = store.addProfile("Zwei")!!
        store.activeProfileId = first.id
        store.saveBrowseOptions(Section.MOVIES, BrowseOptions(minRating = 8))
        store.activeProfileId = second.id
        assertEquals(BrowseOptions(), store.browseOptions(Section.MOVIES))
    }

    @Test
    fun appStateAdoptsTheSwitchAndTurnsItOff() {
        val app = de.vincentsberger.iptvplayer.shared.testing.testAppState()
        app.sortByYear = true
        app.adoptNewestFirst()
        assertFalse(app.sortByYear, "auch im laufenden Zustand aus – sonst sortierte die Bibliothek weiter nach Jahr")
        assertEquals(BrowseSort.YEAR, app.browseOptions(Section.MOVIES).sort)
    }

    @Test
    fun effectiveOptionsDropUnknownGenreAndKeepHistoryOrder() {
        val o = BrowseOptions(sort = BrowseSort.YEAR, genre = "Western", minRating = 7)
        assertEquals(BrowseOptions(sort = BrowseSort.YEAR, minRating = 7), effectiveBrowseOptions(o, listOf("Drama" to 3), keepOrder = false))
        assertEquals(BrowseOptions(genre = "Drama"), effectiveBrowseOptions(BrowseOptions(BrowseSort.AZ, "Drama"), listOf("Drama" to 3), keepOrder = true),
            "Weiterschauen behält die Verlaufsreihenfolge")
    }
}
