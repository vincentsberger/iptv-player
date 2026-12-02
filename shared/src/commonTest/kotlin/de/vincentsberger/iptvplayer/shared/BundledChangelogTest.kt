package de.vincentsberger.iptvplayer.shared

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BundledChangelogTest {
    @Test
    fun bundledParses() {
        assertTrue(BundledChangelog.entries.isNotEmpty())
        assertEquals("2.6.4", BundledChangelog.entries.first().version)
    }
}
