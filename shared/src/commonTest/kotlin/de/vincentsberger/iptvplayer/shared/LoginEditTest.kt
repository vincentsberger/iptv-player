package de.vincentsberger.iptvplayer.shared

import de.vincentsberger.iptvplayer.shared.data.Account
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
        assertTrue(movie.favKey in app.favorites, "Favorit bleibt")
        assertNull(app.loginEdit)
        assertEquals(Screen.Home, app.screen)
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
