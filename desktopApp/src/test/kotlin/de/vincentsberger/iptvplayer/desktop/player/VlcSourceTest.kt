package de.vincentsberger.iptvplayer.desktop.player

import de.vincentsberger.iptvplayer.shared.data.Section
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Was VLC je Bereich und Grenze bekommt (Spec 2026-11-29-bandwidth-design). */
class VlcSourceTest {
    private val proxy: (String) -> String = { "http://127.0.0.1:1/s?u=$it" }
    private val url = "http://anbieter/movie/u/p/1.mkv"

    @Test fun liveNeverUsesProxy() {
        val (u, opts) = vlcSource(url, Section.LIVE, limitMbps = 10, startMs = 0, viaProxy = proxy)
        assertEquals(url, u)
        assertFalse(opts.any { it.startsWith(":prefetch-buffer-size") })
    }

    @Test fun movieWithLimitUsesProxyAndPrefetch() {
        val (u, opts) = vlcSource(url, Section.MOVIES, limitMbps = 10, startMs = 61_000, viaProxy = proxy)
        assertEquals(proxy(url), u)
        assertTrue(":prefetch-buffer-size=4096" in opts)
        assertTrue(":start-time=61" in opts)
        assertTrue(":network-caching=1500" in opts && ":http-reconnect" in opts)
    }

    /** Die Statistik zeigt „gedrosselt“ nur, wenn VLC wirklich über den Zwischenserver liest. */
    @Test fun reportsWhetherProxyIsUsed() {
        assertTrue(vlcSource(url, Section.MOVIES, limitMbps = 10, startMs = 0, viaProxy = proxy).viaProxy)
        assertFalse(vlcSource(url, Section.MOVIES, limitMbps = 0, startMs = 0, viaProxy = proxy).viaProxy)
        assertFalse(vlcSource(url, Section.LIVE, limitMbps = 10, startMs = 0, viaProxy = proxy).viaProxy)
    }

    @Test fun movieWithoutLimitIsDirectButSmallPrefetch() {
        val (u, opts) = vlcSource(url, Section.SERIES, limitMbps = 0, startMs = 0, viaProxy = proxy)
        assertEquals(url, u)
        assertTrue(":prefetch-buffer-size=4096" in opts)
    }
}
