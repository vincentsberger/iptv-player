package de.vincentsberger.iptvplayer.shared.player.stats

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

/** „Server“ in der Statistik: der Host, der den Stream nach allen Weiterleitungen wirklich liefert. */
class RedirectedServerTest {

    private val pulse = EnginePulse(timeMs = 0, lastProgressAt = 0, startedAt = 0, now = 0)
    private fun ctx(url: String) = StatsContext(url, "1/1", 0, reconnecting = false, connectionLost = false, isLive = true, shouldPlay = true)
    private fun sample(url: String, delivered: String?) = StatsSampler().sample(EngineStats(deliveredUrl = delivered), pulse, ctx(url))

    @Test
    fun redirectShowsDeliveringHostAndWhereItCameFrom() {
        val s = sample("http://portal.tv:8080/live/u/p/1.ts", "http://edge7.cdn.net/s/tok123/1.ts")
        assertEquals("edge7.cdn.net", s.server)
        assertEquals("portal.tv:8080", s.redirectedFrom)
        assertEquals("weitergeleitet von portal.tv:8080", redirectNote(s))
        listOf("tok123", "/u/", "/p/").forEach { assertFalse(it in s.server + redirectNote(s), "keine Zugangsdaten: $it") }
    }

    @Test
    fun withoutKnownDeliveryTheProviderHostStays() {
        val s = sample("http://portal.tv:8080/live/u/p/1.ts", null)
        assertEquals("portal.tv:8080", s.server)
        assertNull(s.redirectedFrom)
        assertNull(redirectNote(s))
    }

    @Test
    fun redirectOnTheSameHostIsNoRedirectNote() {
        val s = sample("http://portal.tv:8080/live/u/p/1.ts", "http://portal.tv:8080/hls/abc/1.ts")
        assertEquals("portal.tv:8080", s.server)
        assertNull(s.redirectedFrom)
    }

    @Test
    fun localFileStaysAFile() {
        val s = sample("file:///data/downloads/1.mp4", "file:///data/downloads/1.mp4")
        assertEquals("Datei auf dem Gerät", s.server)
        assertNull(s.redirectedFrom)
    }
}
