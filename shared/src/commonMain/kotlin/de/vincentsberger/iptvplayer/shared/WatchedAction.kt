package de.vincentsberger.iptvplayer.shared

import de.vincentsberger.iptvplayer.shared.data.Item
import de.vincentsberger.iptvplayer.shared.data.Season
import de.vincentsberger.iptvplayer.shared.state.Favorites

/** Ein Menüeintrag „gesehen/ungesehen“; [watched] = Zustand nach dem Ausführen (für Icon und Rückmeldung). */
data class WatchedAction(val label: String, val watched: Boolean, val run: () -> Unit)

/**
 * Menüeinträge für eine Folge – für alle drei Oberflächen gleich: die Folge selbst umschalten und, wenn ihre Staffel
 * mehr als eine Folge hat, die ganze Staffel (ungesehen nur, wenn schon alle Folgen gesehen sind). Für Filme und
 * Sender leer.
 */
fun watchedActions(state: Favorites, seasons: List<Season>, episode: Item): List<WatchedAction> {
    if (!episode.isEpisode) return emptyList()
    val seen = state.isWatched(episode)
    val episodeAction = WatchedAction(if (seen) "Als ungesehen markieren" else "Als gesehen markieren", !seen) {
        state.setWatched(listOf(episode), !seen)
    }
    val season = episodePosition(seasons, episode.url)?.let { seasons[it.season].episodes }?.takeIf { it.size > 1 }
        ?: return listOf(episodeAction)
    val seasonSeen = season.all(state::isWatched)
    val seasonAction = WatchedAction(if (seasonSeen) "Staffel als ungesehen markieren" else "Staffel als gesehen markieren", !seasonSeen) {
        state.setWatched(season, !seasonSeen)
    }
    return listOf(episodeAction, seasonAction)
}
