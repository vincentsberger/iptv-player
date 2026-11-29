package de.vincentsberger.iptvplayer.shared.net

import de.vincentsberger.iptvplayer.shared.player.stats.throttleLine
import de.vincentsberger.iptvplayer.shared.testing.InMemoryKeyValueStore
import de.vincentsberger.iptvplayer.shared.testing.testAppState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Einstellung „Bandbreite begrenzen“: je Gerät gespeichert, nur erlaubte Werte; Statistik-Zeile. */
class BandwidthSettingTest {

    @Test
    fun bandwidthLimitDefaultsToOffAndPersists() {
        val kv = InMemoryKeyValueStore()
        val app = testAppState(kv = kv)
        assertEquals(0, app.bandwidthLimitMbps)
        app.bandwidthLimitMbps = 20
        assertEquals(20, testAppState(kv = kv).bandwidthLimitMbps)
        app.bandwidthLimitMbps = 15
        assertEquals(0, testAppState(kv = kv).bandwidthLimitMbps)
        assertEquals(listOf(0, 10, 20, 30), BANDWIDTH_LIMITS_MBPS)
    }

    @Test
    fun throttleLineOnlyWhenLimitedAndNotLive() {
        assertEquals("gedrosselt auf 10 Mbit/s", throttleLine(10, live = false))
        assertNull(throttleLine(0, live = false))
        assertNull(throttleLine(10, live = true))
    }
}
