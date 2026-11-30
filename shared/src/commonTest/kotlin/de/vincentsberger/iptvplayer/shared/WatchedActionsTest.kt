package de.vincentsberger.iptvplayer.shared

import de.vincentsberger.iptvplayer.shared.data.Item
import de.vincentsberger.iptvplayer.shared.data.Season
import de.vincentsberger.iptvplayer.shared.data.Section
import de.vincentsberger.iptvplayer.shared.data.Storage
import de.vincentsberger.iptvplayer.shared.state.HistoryStore
import de.vincentsberger.iptvplayer.shared.state.LibraryStore
import de.vincentsberger.iptvplayer.shared.state.SettingsStore
import de.vincentsberger.iptvplayer.shared.testing.InMemoryKeyValueStore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Menüeinträge „gesehen/ungesehen“ für eine Folge und ihre Staffel. */
class WatchedActionsTest {

    private val storage = Storage(InMemoryKeyValueStore())
    private val s = HistoryStore(storage, LibraryStore(storage, SettingsStore(storage) { 0L })) { 1L }

    private fun ep(id: String) = Item(id, "Folge $id", null, "200", "http://srv/series/u/p/$id.mkv", Section.SERIES)
    private val ep1 = ep("1")
    private val seasons = listOf(Season("1", listOf(ep1, ep("2"))), Season("2", listOf(ep("3"), ep("4"))))
    private val movie = Item("9", "Film", null, "10", "http://srv/movie/u/p/9.mp4", Section.MOVIES)

    @Test
    fun unwatchedEpisodeOffersMarkWatchedForEpisodeAndSeason() =
        assertEquals(listOf("Als gesehen markieren", "Staffel als gesehen markieren"), watchedActions(s, seasons, ep1).map { it.label })

    @Test
    fun fullyWatchedSeasonOffersUnwatched() {
        s.setWatched(seasons[0].episodes, true)
        assertEquals(listOf("Als ungesehen markieren", "Staffel als ungesehen markieren"), watchedActions(s, seasons, ep1).map { it.label })
    }

    @Test
    fun seasonActionMarksAllEpisodesOfThatSeasonOnly() {
        watchedActions(s, seasons, ep1)[1].run()
        assertTrue(seasons[0].episodes.all(s::isWatched))
        assertFalse(seasons[1].episodes.any(s::isWatched))
    }

    @Test
    fun episodeActionTogglesOnlyThatEpisode() {
        watchedActions(s, seasons, ep1)[0].run()
        assertTrue(s.isWatched(ep1))
        assertFalse(s.isWatched(ep("2")))
        watchedActions(s, seasons, ep1)[0].run()
        assertFalse(s.isWatched(ep1))
    }

    @Test
    fun singleEpisodeSeasonAndMoviesGetNoSeasonAction() {
        assertEquals(1, watchedActions(s, listOf(Season("1", listOf(ep1))), ep1).size)
        assertTrue(watchedActions(s, seasons, movie).isEmpty())
    }
}
