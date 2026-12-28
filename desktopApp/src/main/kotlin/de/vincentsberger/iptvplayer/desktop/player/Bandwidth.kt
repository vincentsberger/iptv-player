package de.vincentsberger.iptvplayer.desktop.player

import de.vincentsberger.iptvplayer.shared.data.USER_AGENT
import de.vincentsberger.iptvplayer.shared.net.TokenBucket

/** Gerätweite Drossel für „Bandbreite begrenzen“ (PC): Filme und Serien laufen bei aktiver Grenze über den Zwischenserver. */
object Bandwidth {
    private val bucket = TokenBucket()
    private var proxy: ThrottlingProxy? = null

    @Volatile var limitMbps: Int = 0
        private set

    fun setLimitMbps(mbps: Int) {
        synchronized(bucket) { bucket.limitBps = mbps * BPS_PER_MBPS }
        limitMbps = mbps
    }

    /** Blockiert den Kopier-Thread des Zwischenservers, bis [bytes] weitergegeben werden dürfen. */
    fun await(bytes: Int) {
        val wait = synchronized(bucket) { bucket.reserve(bytes, TokenBucket.Priority.PLAYBACK, System.nanoTime() / NANOS_PER_MS) }.waitMs
        if (wait > 0) Thread.sleep(wait)
    }

    /** Wie [await] für Downloads: Sie warten zusätzlich, solange die Wiedergabe das Limit braucht. */
    fun awaitDownload(bytes: Int) {
        while (true) {
            val grant = synchronized(bucket) { bucket.reserve(bytes, TokenBucket.Priority.DOWNLOAD, System.nanoTime() / NANOS_PER_MS) }
            if (grant.waitMs > 0) Thread.sleep(grant.waitMs)
            if (grant.booked) return
        }
    }

    /** Adresse über den Zwischenserver; startet ihn beim ersten Bedarf. */
    @Synchronized
    fun proxyUrl(original: String): String = (proxy ?: ThrottlingProxy(USER_AGENT, ::await).also { it.start(); proxy = it }).urlFor(original)

    @Synchronized
    fun stop() {
        proxy?.stop()
        proxy = null
    }

    private const val BPS_PER_MBPS = 1_000_000L
    private const val NANOS_PER_MS = 1_000_000L
}
