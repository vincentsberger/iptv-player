package de.vincentsberger.iptvplayer.shared.pairing

import de.vincentsberger.iptvplayer.shared.data.Account
import de.vincentsberger.iptvplayer.shared.data.HttpReply
import de.vincentsberger.iptvplayer.shared.data.TvException
import de.vincentsberger.iptvplayer.shared.testing.FakeHttp
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class PairingSessionTest {
    private val base = "https://tv.example.de"
    private val startJson = """{"deviceCode":"dc","userCode":"K7M-3XQ","verificationUri":"$base/link",""" +
        """"verificationUriComplete":"$base/link?code=K7M3XQ","interval":5,"expiresIn":600}"""
    private val pending = HttpReply(400, """{"error":"authorization_pending"}""")
    private val approved = HttpReply(200, """{"serverUrl":"$base","username":"abcdefghjkmn","password":"pqrstuvwxyz2"}""")

    private fun http(poll: () -> HttpReply) = FakeHttp(responder = { "" }) { url, _ ->
        if (url.endsWith("/api/pair/start")) HttpReply(200, startJson) else poll()
    }

    private fun TestScope.session(h: FakeHttp, logins: MutableList<Pair<Account.Xtream, String>> = mutableListOf()) =
        PairingSession(h, backgroundScope, "Fire TV", now = { testScheduler.currentTime }) { a, n -> logins += a to n }

    @Test
    fun happyPathEndsInDoneAndLogsIn() = runTest {
        var polls = 0
        val logins = mutableListOf<Pair<Account.Xtream, String>>()
        val s = session(http { if (++polls < 2) pending else approved }, logins)
        assertEquals("$base/link?code=K7M3XQ", s.begin(base))
        assertEquals(PairingUiState.Waiting("K7M-3XQ", "$base/link"), s.state.value)
        advanceTimeBy(10_001)
        runCurrent()
        assertEquals(PairingUiState.Done, s.state.value)
        assertEquals(Account.Xtream(base, "abcdefghjkmn", "pqrstuvwxyz2", paired = true) to "IPTV Manager · Fire TV", logins.single())
    }

    @Test
    fun cancelStopsPolling() = runTest {
        val h = http { pending }
        val s = session(h)
        s.begin(base)
        advanceTimeBy(5_001)
        runCurrent()
        val polled = h.posts.size
        s.cancel()
        advanceTimeBy(60_000)
        runCurrent()
        assertEquals(polled, h.posts.size)
        assertEquals(PairingUiState.Idle, s.state.value)
    }

    @Test
    fun secondBeginReturnsTheSameUrl() = runTest {
        val h = http { pending }
        val s = session(h)
        val first = s.begin(base)
        val second = s.begin(base)
        assertEquals(first, second)
        assertEquals(1, h.posts.count { it.first.endsWith("/api/pair/start") })
    }

    @Test
    fun deniedAndExpiredOfferRetry() = runTest {
        val denied = session(http { HttpReply(400, """{"error":"access_denied"}""") })
        denied.begin(base)
        advanceTimeBy(5_001)
        runCurrent()
        assertEquals(PairingUiState.Failed("Am Handy abgelehnt"), denied.state.value)

        val expired = session(http { pending })
        expired.begin(base)
        advanceTimeBy(601_000)
        runCurrent()
        assertEquals(PairingUiState.Failed("Code abgelaufen"), expired.state.value)
    }

    @Test
    fun unreachableManagerFailsWithoutUrl() = runTest {
        val s = PairingSession(FakeHttp(responder = { "" }) { _, _ -> HttpReply(404, "") }, backgroundScope, "TV") { _, _ -> }
        assertNull(s.begin(base))
        val state = s.state.value
        assertTrue(state is PairingUiState.Failed && "nicht erreichbar" in state.message, "$state")
    }

    @Test
    fun aFailedLoginAfterApprovalRetriesTheLoginNotThePairing() = runTest {
        val h = http { approved }
        var attempts = 0
        val s = PairingSession(h, backgroundScope, "Fire TV", now = { testScheduler.currentTime }) { _, _ ->
            if (++attempts == 1) throw TvException("Server nicht erreichbar")
        }
        s.begin(base)
        advanceTimeBy(5_001)
        runCurrent()
        assertEquals(PairingUiState.Failed("Server nicht erreichbar"), s.state.value)
        s.retry()
        runCurrent()
        assertEquals(PairingUiState.Done, s.state.value)
        assertEquals(2, attempts)
        assertEquals(1, h.posts.count { it.first.endsWith("/api/pair/start") })
    }

    @Test
    fun unexpectedErrorsFailTheSessionInsteadOfCrashing() = runTest {
        val h = FakeHttp(responder = { "" }) { _, _ -> throw IllegalStateException("Verbindung mitten im Lesen abgerissen") }
        val s = PairingSession(h, backgroundScope, "TV") { _, _ -> }
        assertNull(s.begin(base))
        assertTrue(s.state.value is PairingUiState.Failed)
    }
}
