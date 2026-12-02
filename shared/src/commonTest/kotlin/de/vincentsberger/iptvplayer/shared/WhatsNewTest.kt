package de.vincentsberger.iptvplayer.shared

import de.vincentsberger.iptvplayer.shared.data.Storage
import de.vincentsberger.iptvplayer.shared.state.ReleaseNotesView
import de.vincentsberger.iptvplayer.shared.state.title
import de.vincentsberger.iptvplayer.shared.testing.InMemoryKeyValueStore
import de.vincentsberger.iptvplayer.shared.testing.testAppState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class WhatsNewTest {

    private val entries = Changelog.parse(
        """
        ## 2.8.0 – 2026-12-20
        Nur bekannte Probleme am TV, Neues am iPhone.
        ### iPhone
        #### Neu
        - Etwas fürs iPhone
        ### Bekannte Probleme
        - Untertitel fehlen manchmal

        ## 2.7.0 – 2026-12-10
        ### Fire TV / Android TV
        #### Neu
        - Was ist neu

        ## 2.6.0 – 2026-11-01
        ### Fire TV / Android TV
        #### Verbessert
        - Schneller

        ## 2.5.0 – 2026-10-01
        ### Fire TV / Android TV
        #### Behoben
        - Absturz
        """.trimIndent(),
    )

    private val hint = { v: String -> "Aktualisiert auf $v – Details unter Einstellungen → App" }

    private fun state(loggedIn: Boolean = true, lastSeen: String? = null): Pair<AppState, InMemoryKeyValueStore> {
        val kv = InMemoryKeyValueStore()
        if (lastSeen != null) Storage(kv).lastSeenVersion = lastSeen
        return testAppState(kv = kv, loggedIn = loggedIn) to kv
    }

    private fun versions(app: AppState) = assertIs<ReleaseNotesView.WhatsNew>(app.releaseNotesView).entries.map { it.version }

    @Test
    fun freshInstallShowsNothing() {
        val (app, kv) = state(loggedIn = false)
        assertNull(app.checkWhatsNew("2.7.0", Device.TV, entries))
        assertNull(app.releaseNotesView)
        assertEquals("2.7.0", Storage(kv).lastSeenVersion)
        assertNull(app.checkWhatsNew("2.7.0", Device.TV, entries))
        assertNull(app.releaseNotesView)
    }

    @Test
    fun existingUserFirstTimeSeesCurrentOnly() {
        val (app, _) = state(loggedIn = true)
        assertNull(app.checkWhatsNew("2.7.0", Device.TV, entries))
        assertEquals(listOf("2.7.0"), versions(app))
    }

    @Test
    fun skippedVersionsAreCombined() {
        val (app, _) = state(lastSeen = "2.5.0")
        app.checkWhatsNew("2.7.0", Device.TV, entries)
        assertEquals(listOf("2.7.0", "2.6.0"), versions(app))
        assertEquals("2.5.0", assertIs<ReleaseNotesView.WhatsNew>(app.releaseNotesView).since)
    }

    @Test
    fun bugfixOnlyGivesHint() {
        val (app, kv) = state(lastSeen = "2.4.0")
        assertEquals(hint("2.5.0"), app.checkWhatsNew("2.5.0", Device.TV, entries))
        assertNull(app.releaseNotesView)
        assertEquals("2.5.0", Storage(kv).lastSeenVersion)
    }

    @Test
    fun updateWithoutEntryGivesHint() {
        val (app, kv) = state(lastSeen = "2.7.0")
        assertEquals(hint("2.7.1"), app.checkWhatsNew("2.7.1", Device.TV, entries))
        assertNull(app.releaseNotesView)
        assertEquals("2.7.1", Storage(kv).lastSeenVersion)
    }

    @Test
    fun devBuildHigherThanAll() {
        val (app, _) = state(lastSeen = "2.8.0")
        assertEquals(hint("9.9.9"), app.checkWhatsNew("9.9.9", Device.PC, entries))
        assertNull(app.releaseNotesView)
    }

    @Test
    fun dismissStoresVersion() {
        val (app, kv) = state(lastSeen = "2.6.0")
        app.checkWhatsNew("2.7.0", Device.TV, entries)
        assertEquals("2.6.0", Storage(kv).lastSeenVersion) // erst beim Schließen als gesehen merken
        app.dismissReleaseNotes()
        assertNull(app.releaseNotesView)
        assertEquals("2.7.0", Storage(kv).lastSeenVersion)
        assertNull(app.checkWhatsNew("2.7.0", Device.TV, entries))
        assertNull(app.releaseNotesView)
    }

    @Test
    fun downgradeShowsNothing() {
        val (app, kv) = state(lastSeen = "2.7.0")
        assertNull(app.checkWhatsNew("2.6.0", Device.TV, entries))
        assertNull(app.releaseNotesView)
        assertEquals("2.6.0", Storage(kv).lastSeenVersion)
    }

    @Test
    fun knownIssuesAloneNoDialog() {
        val (app, _) = state(lastSeen = "2.7.0")
        assertEquals(hint("2.8.0"), app.checkWhatsNew("2.8.0", Device.TV, entries))
        assertNull(app.releaseNotesView)
    }

    @Test
    fun otherDeviceIgnored() {
        val (app, _) = state(lastSeen = "2.7.0")
        assertNull(app.checkWhatsNew("2.8.0", Device.IPHONE, entries))
        assertEquals(listOf("2.8.0"), versions(app))
    }

    @Test
    fun historyListsAll() {
        val (app, _) = state()
        app.showVersionHistory(entries)
        val view = assertIs<ReleaseNotesView.History>(app.releaseNotesView)
        assertEquals(listOf("2.8.0", "2.7.0", "2.6.0", "2.5.0"), view.entries.map { it.version })
        app.dismissReleaseNotes()
        assertNull(app.releaseNotesView)
    }

    @Test
    fun titles() {
        assertEquals("Neu in VistoPlayer 2.7.0", ReleaseNotesView.WhatsNew(entries.subList(1, 2), since = "2.6.0").title)
        assertEquals("Neu seit Version 2.5.0", ReleaseNotesView.WhatsNew(entries.subList(1, 3), since = "2.5.0").title)
        assertEquals("Versionsverlauf", ReleaseNotesView.History(entries).title)
    }
}
