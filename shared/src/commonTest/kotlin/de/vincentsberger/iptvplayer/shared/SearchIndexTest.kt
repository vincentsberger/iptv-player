package de.vincentsberger.iptvplayer.shared

import de.vincentsberger.iptvplayer.shared.data.Item
import de.vincentsberger.iptvplayer.shared.data.Section
import kotlin.test.Test
import kotlin.test.assertEquals

class SearchIndexTest {
    private fun item(name: String) = Item(name, name, null, "c", "http://x/$name", Section.LIVE)

    @Test
    fun findsIgnoringCase() {
        val index = SearchIndex(listOf(item("ARD HD"), item("Sport1")))
        assertEquals(listOf("ARD HD"), index.find("ard").map { it.name })
    }

    @Test
    fun findsUmlauts() {
        val index = SearchIndex(listOf(item("ÜBER UNS"), item("Uber")))
        assertEquals(listOf("ÜBER UNS"), index.find("über").map { it.name })
    }

    @Test
    fun respectsLimit() {
        val index = SearchIndex((1..100).map { item("a$it") })
        assertEquals(60, index.find("a", limit = 60).size)
    }

    @Test
    fun keepsListOrder() {
        val index = SearchIndex(listOf(item("Zdf"), item("Arte"), item("Zdf neo")))
        assertEquals(listOf("Zdf", "Zdf neo"), index.find("zdf").map { it.name })
    }
}
