package de.vincentsberger.iptvplayer.shared

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BundledChangelogTest {
    /** Ohne feste Versionsnummer – sonst schlüge der Test beim nächsten Release-Commit fehl („Unveröffentlicht“ → „## X.Y.Z“). */
    @Test
    fun bundledParsesNewestFirst() {
        val versions = BundledChangelog.entries.map { it.version }
        assertTrue(versions.isNotEmpty())
        assertEquals(versions.distinct(), versions)
        assertTrue(versions.zipWithNext().all { (a, b) -> Updates.isNewer(a, b) }, "neueste Version oben: $versions")
    }
}
