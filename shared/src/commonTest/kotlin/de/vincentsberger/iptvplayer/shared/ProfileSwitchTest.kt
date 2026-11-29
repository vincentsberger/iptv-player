package de.vincentsberger.iptvplayer.shared

import de.vincentsberger.iptvplayer.shared.data.Section
import de.vincentsberger.iptvplayer.shared.data.Storage
import de.vincentsberger.iptvplayer.shared.testing.InMemoryKeyValueStore
import de.vincentsberger.iptvplayer.shared.testing.testAppState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Profile: eigener Verlauf je Person, gemeinsame Filter – und wann die App fragt, wer schaut. */
class ProfileSwitchTest {

    private val minute = 60_000L

    /** App mit zwei Profilen („Ich“ und „Anna“), Auswahl schon beantwortet. */
    private fun twoProfiles(): AppState {
        val kv = InMemoryKeyValueStore()
        Storage(kv).addProfile("Anna")
        return testAppState(kv = kv).also { it.skipProfileChoice() }
    }

    @Test
    fun switchingProfileSeparatesPersonalDataAndKeepsSharedFilters() {
        val app = testAppState()
        val movie = app.section(Section.MOVIES).items.first()
        val category = app.section(Section.LIVE).categories.first()
        app.toggleFavorite(movie)
        app.rememberSearch("tatort")
        app.saveProgress(movie, 10_000, 100_000)
        app.toggleHidden(Section.LIVE, category.id)
        app.toggleCountry(Section.LIVE, "DE")

        val anna = app.addProfile("Anna")!!
        app.switchProfile(anna.id)
        assertEquals(anna, app.activeProfile)
        assertTrue(app.favorites.isEmpty() && app.history.isEmpty() && app.recentSearches.isEmpty())
        assertTrue(app.isHidden(Section.LIVE, category.id) && "DE" in app.liveCountries)
        assertTrue(app.section(Section.LIVE).items.isNotEmpty(), "kein Neuladen")

        app.switchProfile("1")
        assertTrue(movie.favKey in app.favorites)
        assertEquals(listOf("tatort"), app.recentSearches)
        assertEquals(1, app.history.size)
    }

    @Test
    fun choiceIsPendingOnColdStartOnlyWithTwoProfiles() {
        val kv = InMemoryKeyValueStore()
        assertFalse(testAppState(kv = kv).profileChoicePending)
        Storage(kv).addProfile("Anna")
        assertTrue(testAppState(kv = kv).profileChoicePending)
    }

    @Test
    fun longPauseAsksAgainShortPauseDoesNot() {
        val app = twoProfiles()
        app.onAppResumed(29 * minute)
        assertFalse(app.profileChoicePending)
        app.onAppResumed(31 * minute)
        assertTrue(app.profileChoicePending)
    }

    @Test
    fun pauseOverAnHourStillAsks() {
        val app = twoProfiles()
        app.onAppResumed(61 * minute)
        assertTrue(app.profileChoicePending)
        assertEquals(Screen.Home, app.screen)
    }

    @Test
    fun skipProfileChoiceKeepsActiveProfile() {
        val app = twoProfiles()
        app.switchProfile("2")
        app.onAppResumed(31 * minute)
        app.skipProfileChoice()
        assertFalse(app.profileChoicePending)
        assertEquals("2", app.activeProfile.id)
    }

    @Test
    fun chooseProfileOpensThePicker() {
        val app = twoProfiles()
        app.chooseProfile()
        assertTrue(app.profileChoicePending)
        app.switchProfile("2")
        assertFalse(app.profileChoicePending)
    }

    @Test
    fun removingActiveProfileShowsDataOfRemaining() {
        val app = twoProfiles()
        val movie = app.section(Section.MOVIES).items.first()
        app.toggleFavorite(movie)
        app.switchProfile("2")
        assertTrue(app.removeProfile("2"))
        assertEquals("1", app.activeProfile.id)
        assertEquals(listOf("1"), app.profiles.map { it.id })
        assertTrue(movie.favKey in app.favorites)
    }

    @Test
    fun renameAndAddUpdateTheList() {
        val app = testAppState()
        assertTrue(app.renameProfile("1", "Papa"))
        app.addProfile("Anna")
        assertEquals(listOf("Papa", "Anna"), app.profiles.map { it.name })
        assertEquals("Papa", app.activeProfile.name)
    }

    @Test
    fun singleProfileNeverAsks() {
        val app = testAppState()
        app.onAppResumed(120 * minute)
        assertFalse(app.profileChoicePending)
    }
}
