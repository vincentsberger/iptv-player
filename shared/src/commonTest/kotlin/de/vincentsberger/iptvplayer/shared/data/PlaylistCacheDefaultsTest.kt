package de.vincentsberger.iptvplayer.shared.data

import de.vincentsberger.iptvplayer.shared.testing.InMemoryPlaylistCache
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** Mitschreiben beim Lesen über die Standard-Umsetzung (Attrappen, iOS). */
class PlaylistCacheDefaultsTest {

    private fun readAll(r: CharReader): String = buildString { val b = CharArray(3); while (true) { val n = r.read(b); if (n < 0) break; appendRange(b, 0, n) } }

    @Test fun teeKeepsWhenAccepted() {
        val cache = InMemoryPlaylistCache()
        assertEquals("abcdef", cache.teeChars("k", StringCharReader("abcdef", 2), ::readAll) { true })
        assertEquals("abcdef", cache.readChars("k", ::readAll))
    }

    @Test fun teeDiscardsWhenRejected() {
        val cache = InMemoryPlaylistCache().apply { writeText("k", "alt") }
        cache.teeChars("k", StringCharReader("neu"), ::readAll) { false }
        assertEquals("alt", cache.readText("k"))
    }

    @Test fun teeRethrowsAndKeepsOld() {
        val cache = InMemoryPlaylistCache().apply { writeText("k", "alt") }
        assertFailsWith<TvException> { cache.teeChars("k", StringCharReader("neu"), { readAll(it); throw TvException("kaputt") }) { true } }
        assertEquals("alt", cache.readText("k"))
    }
}
