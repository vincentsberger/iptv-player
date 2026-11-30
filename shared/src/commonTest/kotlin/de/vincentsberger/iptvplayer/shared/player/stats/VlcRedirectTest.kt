package de.vincentsberger.iptvplayer.shared.player.stats

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Weiterleitungen lesen PC- und iPhone-Player aus dem VLC-Protokoll – libvlc selbst nennt nur die ursprüngliche Adresse. */
class VlcRedirectTest {

    @Test
    fun readsTheTargetOfARedirect() {
        assertEquals("http://edge7.cdn.net/s/1.ts", redirectTarget("redirecting to: http://edge7.cdn.net/s/1.ts "))
    }

    @Test
    fun ignoresEverythingElse() {
        assertNull(redirectTarget("creating access: http://portal.tv:8080/live/u/p/1.ts"))
        assertNull(redirectTarget("net: connecting to 10.0.0.1 port 80"))
        assertNull(redirectTarget("redirecting to: "))
    }
}
