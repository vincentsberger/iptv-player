package de.vincentsberger.iptvplayer.shared

import de.vincentsberger.iptvplayer.shared.data.Account
import de.vincentsberger.iptvplayer.shared.data.NoPlaylistCache
import de.vincentsberger.iptvplayer.shared.data.Section
import de.vincentsberger.iptvplayer.shared.testing.SampleData
import de.vincentsberger.iptvplayer.shared.testing.testAppState
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Abgelehnter Zugang führt zur vorbefüllten Anmeldung; geänderte Zugangsdaten behalten Favoriten, Verlauf usw. */
class LoginEditTest {

    private val rejected = """{"user_info":{"auth":0}}"""

    @Test
    fun authFailureAtStartOpensPrefilledLogin() = runTest {
        // Gespeichertes Konto, Passwort inzwischen falsch: Anbieter antwortet auf Listen mit auth 0 statt mit der Liste.
        val app = testAppState(http = SampleData.http(mapOf("get_live_categories" to rejected, "get_live_streams" to rejected)))
        assertEquals(Screen.Login, app.screen)
        val edit = app.loginEdit!!
        assertEquals(SampleData.account.server, (edit.account as Account.Xtream).server)
        assertEquals(SampleData.account.username, edit.account.username)
        assertEquals(LOGIN_REJECTED_NOTICE, edit.notice)
        assertTrue(app.canCancelLogin, "Zurück führt in die App")
    }

    @Test
    fun resumeAfterLongPauseShowsFormAgainWhenStillRejected() = runTest {
        // Neustart nach langer Pause setzt die Bildschirme zurück – die alte Maske darf das erneute Öffnen nicht blockieren.
        val app = testAppState(http = SampleData.http(mapOf("get_live_categories" to rejected, "get_live_streams" to rejected)))
        assertEquals(Screen.Login, app.screen)
        app.onAppResumed(backgroundMillis = 2 * 60 * 60 * 1000L)
        assertEquals(Screen.Login, app.screen, "erneut abgelehnt → wieder die Maske, keine leeren Listen")
        assertEquals(LOGIN_REJECTED_NOTICE, app.loginEdit?.notice)
    }

    @Test
    fun loginWhileEditingUpdatesSameAccount() = runTest {
        val app = testAppState()
        val id = app.activeAccountId!!
        val movie = app.section(Section.MOVIES).items.first()
        app.toggleFavorite(movie)

        app.editAccount(id)
        app.login(Account.Xtream(SampleData.account.server, "neuer-name", "neu"))

        assertEquals(id, app.activeAccountId)
        assertEquals(1, app.accounts.size)
        assertEquals("neuer-name", (app.accounts.single().account as Account.Xtream).username)
        assertEquals(listOf(movie.id), app.favoriteItems(Section.MOVIES).map { it.id }, "Favorit bleibt (mit neuer Adresse)")
        assertNull(app.loginEdit)
        assertEquals(Screen.Home, app.screen)
    }

    @Test
    fun changedPasswordKeepsFavoritesAndResumeUsable() = runTest {
        // Xtream-Adressen enthalten Benutzername und Passwort: nach dem Ändern müssen die gemerkten Einträge die neuen Adressen finden.
        val app = testAppState()
        val movie = app.section(Section.MOVIES).items.first()
        app.toggleFavorite(movie)
        app.saveProgress(movie, 600_000, 6_000_000)

        app.editAccount(app.activeAccountId!!)
        app.login(Account.Xtream(SampleData.account.server, SampleData.account.username, "neues-passwort"))

        val fresh = app.section(Section.MOVIES).items.first { it.id == movie.id }
        assertTrue("/neues-passwort/" in fresh.url, "Liste mit neuen Adressen geladen")
        assertEquals(listOf(fresh.url), app.favoriteItems(Section.MOVIES).map { it.url }, "Favorit gefunden")
        assertEquals(fresh.url, app.history.single().item.url, "Weiterschauen spielt mit den neuen Zugangsdaten")
        assertTrue(app.progressOf(fresh) > 0f, "Fortschritt bleibt")
    }

    @Test
    fun reloadAfterChangedUserNameKeepsCacheOfSameAccount() = runTest {
        // Zwischenspeicher hängt an der Kennung des Anbieters, nicht an den Zugangsdaten – sonst liest der nächste Start den alten.
        val cacheIds = mutableListOf<String>()
        val app = testAppState(playlistCache = { id -> cacheIds += id; NoPlaylistCache })
        val id = app.activeAccountId!!
        app.editAccount(id)
        app.login(Account.Xtream(SampleData.account.server, "neuer-name", "pass"))

        cacheIds.clear()
        app.reloadFromNetwork()
        assertEquals(listOf(id), cacheIds)
    }

    @Test
    fun cancellingEditKeepsAccountAndClearsForm() = runTest {
        val app = testAppState()
        app.editAccount(app.activeAccountId!!)
        assertEquals(Screen.Login, app.screen)
        assertNull(app.loginEdit!!.notice)
        app.back()
        assertEquals(Screen.Home, app.screen)
        assertNull(app.loginEdit)
    }
}
