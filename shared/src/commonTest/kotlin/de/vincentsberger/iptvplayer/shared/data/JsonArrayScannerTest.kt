package de.vincentsberger.iptvplayer.shared.data

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** Stückweises Lesen der obersten JSON-Liste (Spec 2026-11-29-streaming-catalog-design). */
class JsonArrayScannerTest {

    private fun scan(text: String, chunk: Int = 8192): List<JsonObject> =
        mutableListOf<JsonObject>().also { out -> JsonArrayScanner.forEachObject(StringCharReader(text, chunk)) { out += it } }

    private fun JsonObject.s(key: String) = this[key]!!.jsonPrimitive.content

    @Test fun readsAllObjects() {
        val r = scan("""[{"a":"1"},{"a":"2"} , {"a":"3"}]""")
        assertEquals(listOf("1", "2", "3"), r.map { it.s("a") })
    }

    @Test fun nestedStructures() {
        val r = scan("""[{"a":{"b":[1,2,{"c":"]"}]},"d":"x"},{"e":[]}]""")
        assertEquals(2, r.size)
        assertEquals("x", r[0].s("d"))
    }

    private val tricky = """[{"n":"a]b}c\"d\\\\","u":"äö"},{"n":"{[,]}"}]"""

    @Test fun stringsWithBracketsAndQuotes() {
        val r = scan(tricky)
        assertEquals("a]b}c\"d\\\\", r[0].s("n"))
        assertEquals("äö", r[0].s("u"))
        assertEquals("{[,]}", r[1].s("n"))
    }

    @Test fun escapesAcrossChunkBoundaries() {
        val whole = scan(tricky)
        assertEquals(whole, scan(tricky, chunk = 1))
        assertEquals(whole, scan(tricky, chunk = 7))
    }

    @Test fun emptyArray() = assertTrue(scan(" [ ] ").isEmpty())

    @Test fun nonArrayGivesEmpty() {
        assertTrue(scan("""{"user_info":{"auth":0}}""").isEmpty())
        assertTrue(scan("").isEmpty())
    }

    @Test fun nonObjectElementsSkipped() = assertEquals(1, scan("""[1,"x",{"a":1},null]""").size)

    @Test fun truncatedThrows() {
        val e = assertFailsWith<TvException> { scan("""[{"a":1},{"b":""") }
        assertEquals(HttpErrors.INVALID_DATA, e.message)
    }

    @Test fun brokenElementThrows() {
        assertFailsWith<TvException> { scan("""[{"a":1},{"b":}]""") }
    }
}
