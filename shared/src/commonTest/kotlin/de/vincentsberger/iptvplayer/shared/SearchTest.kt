package de.vincentsberger.iptvplayer.shared

import de.vincentsberger.iptvplayer.shared.data.Section
import de.vincentsberger.iptvplayer.shared.testing.FakeHttp
import de.vincentsberger.iptvplayer.shared.testing.SampleData
import de.vincentsberger.iptvplayer.shared.testing.awaitSearch
import de.vincentsberger.iptvplayer.shared.testing.testAppState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Suche verzögert im Hintergrund (Spec `2026-12-02-low-end-performance-design`, Teil C). */
@OptIn(ExperimentalCoroutinesApi::class)
class SearchTest {

    private fun TestScope.app(loggedIn: Boolean = true) =
        testAppState(scope = this, loggedIn = loggedIn, searchWork = StandardTestDispatcher(testScheduler), searchDelayMs = 300)
            .also { it.selectTab(Tab.SEARCH); advanceUntilIdle() } // lädt alle Bereiche

    private fun AppState.movieHits() = searchResults[Section.MOVIES].orEmpty().map { it.name }

    private fun TestScope.type(app: AppState, text: String) {
        app.query = text
        app.awaitSearch()
        runCurrent()
    }

    @Test
    fun testHelperSearchesImmediately() {
        // Standard von testAppState: ohne Verzögerung, sofort – awaitSearch() genügt (Grundlage der übrigen Suchtests).
        val app = testAppState()
        app.selectTab(Tab.SEARCH)
        app.query = "arr"
        app.awaitSearch()
        assertEquals(listOf("Arrival"), app.movieHits())
    }

    @Test
    fun resultsAppearAfterDelay() = runTest {
        val app = app()
        type(app, "arr")
        advanceTimeBy(299)
        assertEquals(emptyList(), app.movieHits())
        advanceUntilIdle()
        assertEquals(listOf("Arrival"), app.movieHits())
    }

    @Test
    fun onlyLastQueryWins() = runTest {
        val app = app()
        type(app, "arr")
        advanceTimeBy(100)
        type(app, "dun")
        advanceUntilIdle()
        assertEquals(listOf("Dune"), app.movieHits())
    }

    @Test
    fun shortQueryClearsImmediately() = runTest {
        val app = app()
        type(app, "arr")
        advanceUntilIdle()
        assertEquals(listOf("Arrival"), app.movieHits())
        type(app, "a")
        assertTrue(app.searchResults.isEmpty())
    }

    @Test
    fun resultsFollowReloadedCatalog() = runTest {
        // Anbieter liefert „Arrival“ erst beim Neuladen – der Suchtext steht schon vorher.
        var withArrival = false
        val http = FakeHttp { url -> if (FakeHttp.actionOf(url) == "get_vod_streams" && !withArrival) "[]" else SampleData.respond(url) }
        val app = testAppState(http = http, scope = this, searchWork = StandardTestDispatcher(testScheduler), searchDelayMs = 300)
        app.selectTab(Tab.SEARCH)
        advanceUntilIdle()
        type(app, "arr")
        advanceUntilIdle()
        assertEquals(emptyList(), app.movieHits())

        withArrival = true
        app.reloadFromNetwork()
        advanceUntilIdle()
        app.awaitSearch()
        advanceUntilIdle()
        assertEquals("arr", app.query, "Neuladen behält den Suchtext")
        assertEquals(listOf("Arrival"), app.movieHits(), "Treffer erscheinen ohne neue Eingabe, sobald die Liste da ist")
    }

    @Test
    fun pendingWhileWaitingSoUiShowsNoFalseEmptyState() = runTest {
        // Review-Befund 1: Während der Wartezeit darf die Oberfläche nicht „Keine Treffer“ zeigen.
        val app = app()
        type(app, "arr")
        advanceTimeBy(100)
        assertTrue(app.searchPending, "Suche steht noch aus")
        advanceUntilIdle()
        assertEquals(false, app.searchPending)
        type(app, "a")
        assertEquals(false, app.searchPending, "unter 2 Zeichen gibt es nichts zu suchen")
    }

    @Test
    fun listChangeSearchesWithoutWaitingAgain() = runTest {
        // Review-Befund 2: Ändern sich nur die Listen (Laden, Neuladen), sofort suchen – sonst startet jeder
        // Lade-Zwischenstand die Wartezeit neu und die Suche kommt während des Ladens nie zum Zug.
        var withArrival = false
        val http = FakeHttp { url -> if (FakeHttp.actionOf(url) == "get_vod_streams" && !withArrival) "[]" else SampleData.respond(url) }
        val app = testAppState(http = http, scope = this, searchWork = StandardTestDispatcher(testScheduler), searchDelayMs = 300)
        app.selectTab(Tab.SEARCH)
        advanceUntilIdle()
        type(app, "arr")
        advanceUntilIdle()

        withArrival = true
        app.reloadFromNetwork()
        runCurrent()
        app.awaitSearch()
        runCurrent()
        assertEquals(listOf("Arrival"), app.movieHits(), "ohne erneute 300 ms Wartezeit")
    }

    @Test
    fun providerRemovalDropsOldResults() = runTest {
        val app = app()
        type(app, "arr")
        advanceUntilIdle()
        assertEquals(listOf("Arrival"), app.movieHits())

        app.logout()
        advanceUntilIdle()
        app.awaitSearch()
        advanceUntilIdle()
        assertTrue(app.searchResults.isEmpty(), "keine Treffer des entfernten Anbieters")
    }
}
