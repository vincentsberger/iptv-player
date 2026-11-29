package de.vincentsberger.iptvplayer.app.download

import android.os.SystemClock
import de.vincentsberger.iptvplayer.shared.net.TokenBucket
import java.io.InterruptedIOException

/**
 * Gerätweite Drossel für „Bandbreite begrenzen“ (TV, Spec `2026-11-29-bandwidth-design`): ein Topf für Wiedergabe und
 * Downloads, die Wiedergabe hat Vorrang. Blockiert den Lese-Thread von ExoPlayer bzw. des DownloadManagers.
 */
object Bandwidth {
    private val bucket = TokenBucket()

    /** Vom Player je Eintrag gesetzt: Filme, Serien, „Sendung verpasst“ ja – Live nie. */
    @Volatile var throttlePlayback: Boolean = false

    fun setLimitMbps(mbps: Int) = synchronized(bucket) { bucket.limitBps = mbps * BPS_PER_MBPS }

    /** Wartet, bis [bytes] mit [priority] geladen werden dürfen. Abbruch des Ladens (Interrupt) → [InterruptedIOException]. */
    fun await(bytes: Int, priority: TokenBucket.Priority) {
        while (true) {
            val grant = synchronized(bucket) { bucket.reserve(bytes, priority, SystemClock.elapsedRealtime()) }
            if (grant.waitMs > 0) sleepOrAbort(grant.waitMs)
            if (grant.booked) return
        }
    }

    private fun sleepOrAbort(ms: Long) {
        try {
            Thread.sleep(ms)
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
            throw InterruptedIOException("Laden abgebrochen").apply { initCause(e) }
        }
    }

    private const val BPS_PER_MBPS = 1_000_000L
}
