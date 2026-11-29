package de.vincentsberger.iptvplayer.shared.net

/** Wählbare Obergrenzen für „Bandbreite begrenzen“ in Mbit/s; 0 = aus. */
val BANDWIDTH_LIMITS_MBPS: List<Int> = listOf(0, 10, 20, 30)

/**
 * Drossel für „Bandbreite begrenzen“ (Spec `2026-11-29-bandwidth-design`) als Token-Bucket: sagt zu einer Byte-Menge,
 * wie lange der Aufrufer warten muss, und bucht sie. Ein Topf je Gerät; die Wiedergabe hat Vorrang vor Downloads.
 * Nicht threadsicher – die Aufrufer (TV: Datenquelle, PC: Zwischenserver) synchronisieren. Zeit in ms, monoton, injiziert.
 */
class TokenBucket {
    enum class Priority { PLAYBACK, DOWNLOAD }

    /** [waitMs] warten; [booked] false = noch nicht gebucht, nach dem Warten erneut fragen (Download hinter Wiedergabe). */
    data class Grant(val waitMs: Long, val booked: Boolean)

    /** Obergrenze in Bit/s, 0 = aus. Setzen beginnt mit vollem Burst – ein Wechsel wirkt sofort, ohne alte Schulden. */
    var limitBps: Long = 0
        set(v) {
            field = v.coerceAtLeast(0)
            tokens = capacity()
            lastMs = null
        }

    private var tokens = 0.0
    private var lastMs: Long? = null
    private var lastPlaybackWaitMs: Long? = null

    fun reserve(bytes: Int, priority: Priority, nowMs: Long): Grant {
        if (limitBps == 0L) return Grant(0, true)
        refill(nowMs)
        val playbackWaited = lastPlaybackWaitMs?.let { nowMs - it < PLAYBACK_PRIORITY_MS } == true
        if (priority == Priority.DOWNLOAD && playbackWaited) return Grant(DOWNLOAD_RETRY_MS, false)
        tokens -= bytes * BITS_PER_BYTE
        val waitMs = if (tokens >= 0) 0L else (-tokens * MS_PER_S / limitBps).toLong()
        if (priority == Priority.PLAYBACK && waitMs > 0) lastPlaybackWaitMs = nowMs
        return Grant(waitMs, true)
    }

    private fun refill(nowMs: Long) {
        val last = lastMs
        if (last != null && nowMs > last) tokens = minOf(capacity(), tokens + (nowMs - last) * limitBps / MS_PER_S)
        if (last == null || nowMs > last) lastMs = nowMs
    }

    private fun capacity(): Double = limitBps * BURST_S

    private companion object {
        const val BURST_S = 0.25
        const val BITS_PER_BYTE = 8.0
        const val MS_PER_S = 1000.0
        const val PLAYBACK_PRIORITY_MS = 1000L
        const val DOWNLOAD_RETRY_MS = 200L
    }
}
