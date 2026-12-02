package de.vincentsberger.iptvplayer.shared

import de.vincentsberger.iptvplayer.shared.data.Item

/**
 * Namenssuche über eine feste Liste: Die Namen werden einmal kleingeschrieben abgelegt, danach ist jede Suche ein
 * einfaches `contains` ohne erneutes Umwandeln – bei ~60.000 Filmen auf einem Fire TV Stick spürbar.
 *
 * Das Vorbereiten passiert beim ersten [find] (thread-sicher, `lazy`), also im Hintergrund, wenn der Aufrufer dort
 * sucht. Die Liste selbst wird nie verändert; neue Liste → neuer Index.
 */
class SearchIndex(val items: List<Item>) {
    private val names: Array<String> by lazy { Array(items.size) { items[it].name.lowercase() } }

    /** Einträge, deren Name [query] enthält (ohne Groß-/Kleinschreibung), in Listenreihenfolge, höchstens [limit]. */
    fun find(query: String, limit: Int = Int.MAX_VALUE): List<Item> {
        val q = query.lowercase()
        val hits = ArrayList<Item>()
        for (i in names.indices) {
            if (hits.size >= limit) break
            if (names[i].contains(q)) hits.add(items[i])
        }
        return hits
    }
}
