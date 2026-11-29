package de.vincentsberger.iptvplayer.shared

import de.vincentsberger.iptvplayer.shared.data.Account
import de.vincentsberger.iptvplayer.shared.data.Storage
import de.vincentsberger.iptvplayer.shared.testing.InMemoryKeyValueStore
import de.vincentsberger.iptvplayer.shared.testing.testAppState
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Farbthema: gehört zur Person (nicht zum Anbieter), überlebt Neustart und Anbieterwechsel. */
class ColorThemeSettingTest {

    private fun annaId(kv: InMemoryKeyValueStore) = Storage(kv).profiles().first { it.name == "Anna" }.id

    @Test
    fun defaultIsAnthrazit() {
        assertEquals(ColorTheme.ANTHRAZIT, testAppState().colorTheme)
    }

    @Test
    fun choiceIsKeptAfterRestart() {
        val kv = InMemoryKeyValueStore()
        testAppState(kv = kv).colorTheme = ColorTheme.SCHIEFER
        assertEquals(ColorTheme.SCHIEFER, testAppState(kv = kv).colorTheme)
    }

    @Test
    fun eachProfileHasItsOwnTheme() {
        val kv = InMemoryKeyValueStore()
        Storage(kv).addProfile("Anna")
        val app = testAppState(kv = kv).also { it.skipProfileChoice() }
        val me = app.activeProfile.id
        app.colorTheme = ColorTheme.NACHTBLAU

        app.switchProfile(annaId(kv))
        assertEquals(ColorTheme.ANTHRAZIT, app.colorTheme)
        app.colorTheme = ColorTheme.OLED

        app.switchProfile(me)
        assertEquals(ColorTheme.NACHTBLAU, app.colorTheme)
    }

    @Test
    fun themeSurvivesAccountSwitch() = runTest {
        val app = testAppState()
        val first = app.activeAccountId!!
        app.colorTheme = ColorTheme.SCHIEFER

        app.addAccount()
        app.login(Account.Xtream("http://anderer.example", "zwei", "geheim"))
        assertEquals(ColorTheme.SCHIEFER, app.colorTheme)
        app.logout() // entfernt den zweiten Anbieter samt seiner Daten
        assertEquals(first, app.activeAccountId)
        assertEquals(ColorTheme.SCHIEFER, app.colorTheme)
    }

    @Test
    fun newProfileWithReusedIdStartsWithDefault() {
        val kv = InMemoryKeyValueStore()
        Storage(kv).addProfile("Anna")
        val app = testAppState(kv = kv).also { it.skipProfileChoice() }
        val me = app.activeProfile.id
        val anna = annaId(kv)
        app.switchProfile(anna)
        app.colorTheme = ColorTheme.OLED
        app.switchProfile(me)

        assertTrue(app.removeProfile(anna))
        val ben = app.addProfile("Ben")!!
        assertEquals(anna, ben.id, "Voraussetzung: die Kennung wird wiederverwendet")
        app.switchProfile(ben.id)
        assertEquals(ColorTheme.ANTHRAZIT, app.colorTheme)
    }

    @Test
    fun removingTheActiveProfileShowsTheNextOnesTheme() {
        val kv = InMemoryKeyValueStore()
        Storage(kv).addProfile("Anna")
        val app = testAppState(kv = kv).also { it.skipProfileChoice() }
        val me = app.activeProfile.id
        app.colorTheme = ColorTheme.NACHTBLAU
        app.switchProfile(annaId(kv))
        app.colorTheme = ColorTheme.OLED

        assertTrue(app.removeProfile(annaId(kv)))
        assertEquals(me, app.activeProfile.id)
        assertEquals(ColorTheme.NACHTBLAU, app.colorTheme)
    }

    @Test
    fun unknownStoredValueFallsBackToDefault() {
        val kv = InMemoryKeyValueStore()
        val me = Storage(kv).activeProfileId
        kv.putString("p:$me:theme", "LILA")
        assertEquals(ColorTheme.ANTHRAZIT, testAppState(kv = kv).colorTheme)
    }

    @Test
    fun themeOfLastActiveProfileAppliesBeforeChoice() {
        val kv = InMemoryKeyValueStore()
        Storage(kv).addProfile("Anna")
        testAppState(kv = kv).also { it.skipProfileChoice(); it.switchProfile(annaId(kv)) }.colorTheme = ColorTheme.SCHIEFER

        val restarted = testAppState(kv = kv)
        assertTrue(restarted.profileChoicePending)
        assertEquals(ColorTheme.SCHIEFER, restarted.colorTheme)
    }
}
