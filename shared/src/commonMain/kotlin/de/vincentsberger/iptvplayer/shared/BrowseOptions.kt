package de.vincentsberger.iptvplayer.shared

import de.vincentsberger.iptvplayer.shared.data.Item

/** Sortierung der Titel-Liste in Filmen/Serien; Titel ohne den jeweiligen Wert stehen am Ende. */
enum class BrowseSort(val label: String) {
    DEFAULT("Standard"), AZ("A–Z"), YEAR("Jahr"), RATING("Bewertung"), ADDED("Zuletzt hinzugefügt")
}

/** Jüngstes Jahrzehnt der Auswahl; die weiteren folgen in Zehnerschritten rückwärts. */
private const val NEWEST_DECADE = 2020
private const val DECADE_YEARS = 10

/** Jahrzehnt-Filter (Jahr aus dem Titel, z. B. „Dune (2021)“): 2020er, 2010er, 2000er, 1990er, älter. */
enum class Decade {
    D2020, D2010, D2000, D1990, OLDER;

    private val start: Int get() = NEWEST_DECADE - ordinal * DECADE_YEARS

    val label: String get() = if (this == OLDER) "Älter" else "${start}er"

    fun matches(year: Int): Boolean = if (this == OLDER) year < start + DECADE_YEARS else year in start until start + DECADE_YEARS
}

/** Mindestbewertungen, die die Leiste anbietet. */
val RATING_STEPS = listOf(6, 7, 8)

/** Sortierung und Filter der Titel-Liste – je Profil und Bereich gespeichert. */
data class BrowseOptions(
    val sort: BrowseSort = BrowseSort.DEFAULT,
    val genre: String? = null,
    val decade: Decade? = null,
    val minRating: Int? = null,
) {
    /** Ist ein Filter aktiv (nicht nur eine Sortierung)? */
    val filtered: Boolean get() = genre != null || decade != null || minRating != null

    /** Weicht irgendetwas vom Standard ab („✕ zurücksetzen“ zeigen)? */
    val active: Boolean get() = filtered || sort != BrowseSort.DEFAULT
}

private fun Item.year(): Int? = tagged.year?.toIntOrNull()

/**
 * Titel gefiltert und sortiert. Ein Genre, das in [items] gar nicht vorkommt (gemerkt aus einer anderen Kategorie), wird
 * ignoriert – sonst bliebe die Liste ohne erkennbaren Grund leer.
 */
fun applyBrowseOptions(items: List<Item>, o: BrowseOptions, genresOf: (Item) -> List<String>?): List<Item> {
    val genre = o.genre?.takeIf { g -> items.any { genresOf(it)?.contains(g) == true } }
    val filtered = items.filter { item ->
        (genre == null || genresOf(item)?.contains(genre) == true) &&
            (o.decade == null || item.year()?.let(o.decade::matches) == true) &&
            (o.minRating == null || (item.rating ?: -1.0) >= o.minRating)
    }
    // Schlüssel je Titel einmal berechnen (sortedBy ruft den Selektor bei jedem Vergleich auf); null ans Ende.
    fun <T : Comparable<T>> byDesc(key: (Item) -> T?): List<Item> {
        val keyed = filtered.map { it to key(it) }
        return keyed.filter { it.second != null }.sortedByDescending { it.second }.map { it.first } + keyed.filter { it.second == null }.map { it.first }
    }
    return when (o.sort) {
        BrowseSort.DEFAULT -> filtered
        BrowseSort.AZ -> filtered.map { it to it.tagged.name.lowercase() }.sortedBy { it.second }.map { it.first }
        BrowseSort.YEAR -> byDesc { it.year() }
        BrowseSort.RATING -> byDesc { it.rating }
        BrowseSort.ADDED -> byDesc { it.addedAt }
    }
}

/**
 * Was wirklich gilt und angezeigt wird: ein gemerktes Genre nur, wenn die Leiste es anbietet ([genres]); bei [keepOrder]
 * (Weiterschauen) bleibt die Verlaufsreihenfolge.
 */
fun effectiveBrowseOptions(o: BrowseOptions, genres: List<Pair<String, Int>>, keepOrder: Boolean): BrowseOptions = o.copy(
    sort = if (keepOrder) BrowseSort.DEFAULT else o.sort,
    genre = o.genre?.takeIf { g -> genres.any { it.first == g } },
)

/** Mindestanteil an Titeln mit Genre, ab dem die Leiste einen Genre-Filter anbietet (Filme haben oft keins). */
private const val GENRE_MIN_SHARE = 0.2

/** Genres der Liste mit Anzahl, häufigste zuerst; leer, wenn zu wenige Titel ein Genre haben. */
fun genreChoices(items: List<Item>, genresOf: (Item) -> List<String>?): List<Pair<String, Int>> {
    val lists = items.mapNotNull { genresOf(it)?.takeIf { g -> g.isNotEmpty() } }
    if (items.isEmpty() || lists.size < items.size * GENRE_MIN_SHARE) return emptyList()
    return lists.flatten().groupingBy { it }.eachCount().entries
        .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
        .map { it.key to it.value }
}

fun sortButtonLabel(s: BrowseSort) = "Sortieren: ${s.label}"
fun genreButtonLabel(g: String?) = "Genre: ${g ?: "alle"}"
fun decadeButtonLabel(d: Decade?) = "Jahr: ${d?.label ?: "alle"}"
fun ratingButtonLabel(r: Int?) = "Bewertung: ${r?.let { "ab $it" } ?: "alle"}"

/** Trennzeichen der gespeicherten Form – kommt in Genre-Namen nicht vor. */
private const val SEP = '\u001F'
private const val FIELDS = 4

internal fun encodeBrowseOptions(o: BrowseOptions): String =
    listOf(o.sort.name, o.genre.orEmpty(), o.decade?.name.orEmpty(), o.minRating?.toString().orEmpty()).joinToString(SEP.toString())

/** Gespeicherte Form lesen; alles Unlesbare → Standard. */
internal fun decodeBrowseOptions(raw: String?): BrowseOptions {
    val f = raw?.split(SEP)?.takeIf { it.size == FIELDS } ?: return BrowseOptions()
    val sort = BrowseSort.entries.firstOrNull { it.name == f[0] } ?: return BrowseOptions()
    return BrowseOptions(
        sort = sort,
        genre = f[1].ifEmpty { null },
        decade = Decade.entries.firstOrNull { it.name == f[2] },
        minRating = f[3].toIntOrNull()?.takeIf { it in RATING_STEPS },
    )
}
