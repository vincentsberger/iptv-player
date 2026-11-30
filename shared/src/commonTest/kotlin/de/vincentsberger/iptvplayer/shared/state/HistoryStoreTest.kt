package de.vincentsberger.iptvplayer.shared.state

import de.vincentsberger.iptvplayer.shared.data.Item
import de.vincentsberger.iptvplayer.shared.data.Section
import de.vincentsberger.iptvplayer.shared.data.Storage
import de.vincentsberger.iptvplayer.shared.testing.InMemoryKeyValueStore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HistoryStoreTest {

    private val storage = Storage(InMemoryKeyValueStore())
    private val library = LibraryStore(storage, SettingsStore(storage) { 0L })
    private var now = 1L
    private fun store() = HistoryStore(storage, library) { now }

    private fun movie(id: String) = Item(id, "Film $id", null, "10", "http://srv/movie/u/p/$id.mp4", Section.MOVIES)
    private fun episode(id: String, url: String = "http://srv/series/u/p/$id.mkv") = Item(id, "Folge $id", null, "200", url, Section.SERIES)

    @Test
    fun progressIsSavedNewestFirst() {
        val s = store()
        s.saveProgress(movie("1"), 60_000, 600_000)
        now = 2L
        s.saveProgress(movie("2"), 90_000, 600_000)
        assertEquals(listOf("2", "1"), s.history.map { it.item.id })
        assertEquals(listOf("2", "1"), store().history.map { it.item.id })
    }

    @Test
    fun favoriteOfACollapsedDuplicateMovesToTheKeptEntry() {
        val s = store()
        val kept = movie("1")
        val duplicate = movie("1b")
        s.toggleFavorite(duplicate)
        s.keepFavoritesOfDuplicates(mapOf(kept.favKey to listOf(duplicate)))
        assertTrue(kept.favKey in s.favorites)
    }

    @Test
    fun finishedEpisodeIsMarkedWatched() {
        val s = store()
        s.saveProgress(episode("1"), 580_000, 600_000)
        assertTrue(s.isWatched(episode("1")))
        assertTrue(store().isWatched(episode("1")))
    }

    @Test
    fun unfinishedEpisodeAndFinishedMovieAreNotMarked() {
        val s = store()
        s.saveProgress(episode("1"), 300_000, 600_000)
        s.saveProgress(movie("9"), 600_000, 600_000)
        assertFalse(s.isWatched(episode("1")))
        assertFalse(s.isWatched(movie("9")))
    }

    @Test
    fun watchedSurvivesUrlChange() {
        val s = store()
        s.setWatched(listOf(episode("1")), true)
        assertTrue(s.isWatched(episode("1", url = "http://srv/series/u/NEWPASS/1.mkv")))
    }

    @Test
    fun watchedSurvivesHistoryCap() {
        val s = store()
        s.saveProgress(episode("1"), 590_000, 600_000)
        repeat(60) { s.saveProgress(movie("m$it"), 60_000, 600_000) }
        assertTrue(s.isWatched(episode("1")))
    }

    @Test
    fun markingWatchedAddsNoHistoryEntry() {
        val s = store()
        s.setWatched(listOf(episode("1"), episode("2")), true)
        assertTrue(s.history.isEmpty())
    }

    @Test
    fun markingWatchedDropsResumeProgress() {
        val s = store()
        s.saveProgress(episode("1"), 300_000, 600_000)
        s.setWatched(listOf(episode("1")), true)
        assertEquals(0f, s.progressOf(episode("1")))
        assertTrue(s.continueWatchingAll.isEmpty())
    }

    @Test
    fun markingUnwatchedDropsProgress() {
        val s = store()
        s.setWatched(listOf(episode("1")), true)
        s.saveProgress(episode("1"), 300_000, 600_000)
        s.setWatched(listOf(episode("1")), false)
        assertFalse(s.isWatched(episode("1")))
        assertEquals(0f, s.progressOf(episode("1")))
    }

    @Test
    fun watchedIsPerProfile() {
        val s = store()
        s.setWatched(listOf(episode("1")), true)
        storage.activeProfileId = storage.addProfile("Anna")!!.id
        s.reloadForAccount()
        assertFalse(s.isWatched(episode("1")))
    }

    @Test
    fun m3uSeriesEntriesAreNotTrackedAsWatched() {
        val s = store()
        val m3u = Item("m3u-3", "Serie S01E01", null, "SERIES:Gruppe", "http://m3u.example/series/a.mkv", Section.SERIES)
        s.saveProgress(m3u, 300_000, 600_000)
        s.setWatched(listOf(m3u), true)
        assertFalse(s.isWatched(m3u))
        assertTrue(s.progressOf(m3u) > 0f, "Fortschritt bleibt, weil M3U keine Haken kennt")
        s.saveProgress(m3u, 590_000, 600_000)
        assertTrue(s.watched.isEmpty())
    }

    @Test
    fun markingSeasonWatchedKeepsFinishedEntriesAsAnchor() {
        val s = store()
        s.saveProgress(episode("1"), 590_000, 600_000)
        s.setWatched(listOf(episode("1"), episode("2")), true)
        assertEquals("1", s.lastEpisodeOf(Item("200", "Serie", null, "20", "", Section.SERIES))?.item?.id)
    }
}
