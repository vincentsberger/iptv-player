package de.vincentsberger.iptvplayer.shared.data

import de.vincentsberger.iptvplayer.shared.SectionState
import de.vincentsberger.iptvplayer.shared.progressUpdate
import de.vincentsberger.iptvplayer.shared.testing.FakeHttp
import de.vincentsberger.iptvplayer.shared.testing.InMemoryPlaylistCache
import de.vincentsberger.iptvplayer.shared.testing.SampleData
import de.vincentsberger.iptvplayer.shared.testing.testAppState
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Zwischenstände beim Laden einer Liste: welcher Schritt, wie viele Einträge schon da sind. */
class LoadProgressTest {

    private val cache = InMemoryPlaylistCache()

    @Test
    fun xtreamReportsCategoriesThenReceivedEntries() = runTest {
        val phases = mutableListOf<LoadPhase>()
        val loaded = Repository(SampleData.account, SampleData.http(), cache).load(Section.LIVE) { phases += it }
        assertEquals(LoadPhase.Categories, phases.first())
        val received = phases.filterIsInstance<LoadPhase.Receiving>()
        assertEquals(loaded.items.size, received.last().count, "zuletzt gemeldete Zahl = alle Einträge")
        assertFalse(received.any { it.wholePlaylist })
    }

    @Test
    fun cacheReportsOnlyFromCache() = runTest {
        Repository(SampleData.account, SampleData.http(), cache).load(Section.LIVE)
        val phases = mutableListOf<LoadPhase>()
        Repository(SampleData.account, SampleData.http(), cache).load(Section.LIVE, fromCache = true) { phases += it }
        assertEquals(listOf<LoadPhase>(LoadPhase.FromCache), phases)
    }

    @Test
    fun m3uReportsTheWholePlaylist() = runTest {
        val http = FakeHttp { "#EXTM3U\n#EXTINF:-1,ARD\nhttp://srv/live/1.ts\n#EXTINF:-1,ZDF\nhttp://srv/live/2.ts" }
        val phases = mutableListOf<LoadPhase>()
        Repository(Account.M3u("http://srv/list.m3u"), http, cache).load(Section.LIVE) { phases += it }
        assertEquals(LoadPhase.Receiving(2, wholePlaylist = true), phases.filterIsInstance<LoadPhase.Receiving>().last())
    }

    @Test
    fun gateLetsPhaseChangesThroughAndThrottlesCounts() {
        val gate = ProgressGate(intervalMs = 250)
        assertTrue(gate.pass(0, LoadPhase.Categories))
        assertTrue(gate.pass(10, LoadPhase.Receiving(500, false)), "Phasenwechsel sofort")
        assertFalse(gate.pass(100, LoadPhase.Receiving(1000, false)), "Zähler innerhalb 250 ms gedrosselt")
        assertTrue(gate.pass(260, LoadPhase.Receiving(1500, false)))
        assertTrue(gate.pass(270, LoadPhase.Preparing))
    }

    @Test
    fun finishedSectionHasNoProgressLeft() {
        val app = testAppState()
        Section.entries.forEach { assertNull(app.sections[it]?.progress, "$it") }
    }

    @Test
    fun progressOnlyWhileLoadingForTheSameProvider() {
        val loading = SectionState(loading = true)
        val receiving = LoadPhase.Receiving(500, wholePlaylist = false)
        assertEquals(SectionState(loading = true, progress = receiving), progressUpdate(loading, receiving, sameProvider = true))
        assertNull(progressUpdate(loading, receiving, sameProvider = false), "Anbieter gewechselt: nichts vom alten")
        assertNull(progressUpdate(SectionState(error = "x"), receiving, sameProvider = true), "Fehler: kein Zwischenstand mehr")
        assertNull(progressUpdate(SectionState(), receiving, sameProvider = true), "fertig: kein Zwischenstand mehr")
        assertNull(progressUpdate(null, receiving, sameProvider = true))
        val preparing = SectionState(loading = true, progress = LoadPhase.Preparing)
        assertNull(progressUpdate(preparing, receiving, sameProvider = true), "verspäteter Zähler überschreibt „Wird aufbereitet“ nicht")
    }
}
