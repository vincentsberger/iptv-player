package de.vincentsberger.iptvplayer.shared.net

import de.vincentsberger.iptvplayer.shared.net.TokenBucket.Priority.DOWNLOAD
import de.vincentsberger.iptvplayer.shared.net.TokenBucket.Priority.PLAYBACK
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Drossel für „Bandbreite begrenzen“ (Spec 2026-11-29-bandwidth-design): Rate, Burst, Ratenwechsel, Vorrang. */
class TokenBucketTest {

    private fun bucket(mbps: Int) = TokenBucket().apply { limitBps = mbps * 1_000_000L }

    @Test fun offMeansNoWait() = assertEquals(TokenBucket.Grant(0, true), TokenBucket().reserve(10_000_000, PLAYBACK, 0))

    @Test fun burstPassesWithoutWait() = assertEquals(0L, bucket(8).reserve(250_000, PLAYBACK, 0).waitMs)

    @Test fun rateIsKept() {
        val b = bucket(8)
        var last = 0L
        repeat(10) { last = b.reserve(1_000_000, PLAYBACK, 0).waitMs }
        // 10 MB = 80 Mbit bei 8 Mbit/s ≈ 10 s, abzüglich Burst (0,25 s)
        assertTrue(abs(last - 10_000) <= 300, "Wartezeit $last ms")
    }

    @Test fun refillsOverTime() {
        val b = bucket(8)
        b.reserve(2_000_000, PLAYBACK, 0) // ≈ 2 s Schuld
        assertEquals(0L, b.reserve(1_000, PLAYBACK, 3_000).waitMs)
    }

    @Test fun rateChangeTakesEffectImmediately() {
        val b = bucket(1)
        b.reserve(5_000_000, PLAYBACK, 0) // 40 s Schuld bei 1 Mbit/s
        b.limitBps = 30_000_000
        assertEquals(0L, b.reserve(10_000, PLAYBACK, 0).waitMs)
    }

    @Test fun downloadWaitsWhilePlaybackIsWaiting() {
        val b = bucket(8)
        assertTrue(b.reserve(2_000_000, PLAYBACK, 0).waitMs > 0)
        assertFalse(b.reserve(1_000, DOWNLOAD, 500).booked)
        assertTrue(b.reserve(1_000, DOWNLOAD, 1_600).booked)
    }
}
