package de.vincentsberger.iptvplayer.shared.pairing

import de.vincentsberger.iptvplayer.shared.data.Account
import de.vincentsberger.iptvplayer.shared.data.HttpErrors
import de.vincentsberger.iptvplayer.shared.data.HttpReply
import de.vincentsberger.iptvplayer.shared.data.TvException
import de.vincentsberger.iptvplayer.shared.testing.FakeHttp
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ManagerPairingTest {
    private val startJson = """{"deviceCode":"dc","userCode":"K7M-3XQ","verificationUri":"https://tv.example.de/link",""" +
        """"verificationUriComplete":"https://tv.example.de/link?code=K7M3XQ","interval":5,"expiresIn":600}"""
    private val start = PairStart("dc", "K7M-3XQ", "https://tv.example.de/link", "https://tv.example.de/link?code=K7M3XQ", 5, 600)

    private fun rfcError(code: String) = HttpReply(400, """{"error":"$code"}""")
    private val approved = HttpReply(200, """{"serverUrl":"https://tv.example.de","username":"abcdefghjkmn","password":"pqrstuvwxyz2"}""")

    private fun http(vararg polls: HttpReply): FakeHttp {
        val queue = ArrayDeque(polls.toList())
        return FakeHttp(responder = { error("kein GET erwartet") }) { url, _ ->
            if (url.endsWith("/api/pair/start")) HttpReply(200, startJson) else queue.removeFirst()
        }
    }

    @Test
    fun normalizesAddresses() {
        assertEquals("https://tv.example.de", ManagerPairing.normalizeBaseUrl("tv.example.de/"))
        assertEquals("http://10.0.0.5:3000", ManagerPairing.normalizeBaseUrl(" http://10.0.0.5:3000/link?x "))
        assertNull(ManagerPairing.normalizeBaseUrl("ftp://x"))
        assertNull(ManagerPairing.normalizeBaseUrl(""))
    }

    @Test
    fun startPostsDeviceNameAndParsesTheAnswer() = runTest {
        val h = http()
        assertEquals(start, ManagerPairing.start(h, "https://tv.example.de", "Fire TV"))
        assertEquals("https://tv.example.de/api/pair/start" to """{"deviceName":"Fire TV"}""", h.posts.single())
    }

    @Test
    fun startOnHtmlOr404SaysUnreachable() = runTest {
        for (reply in listOf(HttpReply(200, "<html>Router</html>"), HttpReply(404, "Not found"))) {
            val h = FakeHttp(responder = { "" }) { _, _ -> reply }
            val e = assertFailsWith<PairingException> { ManagerPairing.start(h, "https://tv.example.de", "TV") }
            assertTrue(e.message!!.contains("nicht erreichbar"), e.message)
        }
    }

    @Test
    fun startThrottledSaysTryLater() = runTest {
        val h = FakeHttp(responder = { "" }) { _, _ -> HttpReply(429, """{"error":"Zu viele Versuche"}""") }
        val e = assertFailsWith<PairingException> { ManagerPairing.start(h, "https://tv.example.de", "TV") }
        assertTrue(e.message!!.contains("später"), e.message)
    }

    @Test
    fun pollMapsRfcErrors() = runTest {
        val h = http(rfcError("authorization_pending"), rfcError("slow_down"), rfcError("access_denied"), rfcError("expired_token"))
        assertEquals(PollResult.Pending, ManagerPairing.poll(h, "https://tv.example.de", "dc"))
        assertEquals(PollResult.SlowDown, ManagerPairing.poll(h, "https://tv.example.de", "dc"))
        assertEquals(PollResult.Denied, ManagerPairing.poll(h, "https://tv.example.de", "dc"))
        assertEquals(PollResult.Expired, ManagerPairing.poll(h, "https://tv.example.de", "dc"))
        assertEquals("https://tv.example.de/api/pair/poll" to """{"deviceCode":"dc"}""", h.posts.first())
    }

    @Test
    fun approvedPollBecomesAnXtreamAccount() = runTest {
        val result = ManagerPairing.poll(http(approved), "https://tv.example.de", "dc")
        assertEquals(PollResult.Approved(Account.Xtream("https://tv.example.de", "abcdefghjkmn", "pqrstuvwxyz2", paired = true)), result)
    }

    @Test
    fun awaitApprovalHonoursIntervalAndSlowDown() = runTest {
        val waits = mutableListOf<Long>()
        val h = http(rfcError("authorization_pending"), rfcError("slow_down"), rfcError("slow_down"), approved)
        val result = ManagerPairing.awaitApproval(h, "https://tv.example.de", start, wait = { waits += it }, now = { 0L })
        assertTrue(result is PollResult.Approved)
        assertEquals(listOf(5000L, 5000L, 10000L, 15000L), waits)
    }

    @Test
    fun awaitApprovalStopsAfterExpiry() = runTest {
        var clock = 0L
        val h = http(rfcError("authorization_pending"), rfcError("authorization_pending"))
        val result = ManagerPairing.awaitApproval(h, "https://tv.example.de", start, wait = { clock += 400_000 }, now = { clock })
        assertEquals(PollResult.Expired, result)
        assertEquals(1, h.posts.size)
    }

    @Test
    fun aNetworkBlipWhilePollingDoesNotAbortThePairing() = runTest {
        var polls = 0
        val h = FakeHttp(responder = { "" }) { _, _ ->
            if (++polls == 1) throw TvException(HttpErrors.UNREACHABLE) else approved
        }
        val result = ManagerPairing.awaitApproval(h, "https://tv.example.de", start, wait = {}, now = { 0L })
        assertTrue(result is PollResult.Approved, "$result")
    }
}
