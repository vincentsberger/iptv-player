package de.vincentsberger.iptvplayer.shared.data

import de.vincentsberger.iptvplayer.shared.testing.FakeHttp
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Lücke korrekt erkannt: null oder echter Text – nie "", nur Leerzeichen oder "null". */
private fun String?.isNullOrFilled() = this == null || (isNotBlank() && this != "null")

private val idParam = Regex("""[?&](?:vod_id|series_id|stream_id)=(\d+)""")

/** Datei zur Anfrage – Schema von `demo_server.py --dump`: `<action>[-<id>].json`, ohne Aktion `login.json`. */
private fun fileFor(url: String): String {
    val action = FakeHttp.actionOf(url)
    if (action == "login") return "login.json"
    return idParam.find(url)?.let { "$action-${it.groupValues[1]}.json" } ?: "$action.json"
}

/**
 * Schickt alle Antworten des Demo-Servers (`make demo-fixtures`, Lücken und Eigenheiten echter Anbieter) durch den
 * echten Parser: nichts darf brechen, Lücken werden null bzw. leer – nie "" oder "null".
 */
class DemoServerResponsesTest {

    // Muss zu tools/demo-server/demo_server.py passen (Abschnitt „Eigenheiten echter Anbieter“ und DUMP_IDS).
    private val vodInfoEmpty = "1004"
    private val seriesWithoutEpisodes = listOf("2010", "2011")
    private val orphanCategory = "999"
    private val emptyLiveCategory = "13"
    private val vodInfoIds = listOf("1000", "1001", "1002", "1003", "1004")
    private val seriesInfoIds = listOf("2000", "2001", "2002", "2010", "2011")

    private fun fixture(name: String): String =
        checkNotNull(javaClass.getResource("/demo-server/$name")) { "Fehlt: $name – make demo-fixtures" }.readText()

    private fun client() = XtreamClient(Account.Xtream("demo.local:8099", "demo", "demo"), FakeHttp { fixture(fileFor(it)) })

    private fun rawList(name: String): List<JsonObject> = Json.parseToJsonElement(fixture(name)).jsonArray.map { it.jsonObject }

    private suspend fun loaded(): Triple<XtreamClient, Map<Section, List<Item>>, Map<Section, List<Category>>> {
        val c = client()
        c.login()
        return Triple(c, Section.entries.associateWith { c.items(it) }, Section.entries.associateWith { c.categories(it) })
    }

    @Test
    fun everyResponseParses() = runTest {
        val (c, items, cats) = loaded()
        assertNotNull(c.fetchAccountInfo().expiresAt)
        Section.entries.forEach { s ->
            assertTrue(items.getValue(s).isNotEmpty(), "$s ohne Einträge")
            assertTrue(cats.getValue(s).isNotEmpty(), "$s ohne Kategorien")
        }
        vodInfoIds.forEach { id -> c.vodInfo(items.getValue(Section.MOVIES).first { it.id == id }) }
        seriesInfoIds.forEach { id -> c.seasonsAndInfo(items.getValue(Section.SERIES).first { it.id == id }) }
        assertTrue(c.shortEpg("1").isNotEmpty())
        assertTrue(c.shortEpg("6").isEmpty(), "Sender 6 hat kein Programm")
        assertTrue(c.fullEpg("1").isNotEmpty())
    }

    @Test
    fun blankFieldsBecomeNullNotEmpty() = runTest {
        val (c, items, _) = loaded()
        items.values.flatten().forEach { item ->
            assertTrue(item.name.isNotBlank() && item.name != "null", "Name: $item")
            listOf(item.logo, item.genre, item.backdrop, item.trailer, item.plot).forEach { assertTrue(it.isNullOrFilled(), "$it in $item") }
        }
        val infos = vodInfoIds.mapNotNull { id -> c.vodInfo(items.getValue(Section.MOVIES).first { it.id == id }) } +
            seriesInfoIds.mapNotNull { id -> c.seasonsAndInfo(items.getValue(Section.SERIES).first { it.id == id }).second }
        assertTrue(infos.isNotEmpty())
        infos.forEach { info ->
            listOf(info.year, info.plot, info.director, info.country, info.originalTitle, info.backdrop, info.trailer)
                .forEach { assertTrue(it.isNullOrFilled(), "$it in $info") }
            assertTrue(info.genres.none { it.isBlank() } && info.cast.none { it.isBlank() }, "$info")
            assertTrue((info.rating ?: 1.0) > 0, "Bewertung 0 statt null: $info")
        }
        seriesInfoIds.forEach { id ->
            c.seasonsAndInfo(items.getValue(Section.SERIES).first { it.id == id }).first.forEach { season ->
                season.details.values.forEach { d -> assertTrue(d.plot.isNullOrFilled() && (d.durationSecs ?: 1) > 0, "$d") }
            }
        }
    }

    @Test
    fun ratingAsTextEqualsRatingAsNumber() = runTest {
        val (_, items, _) = loaded()
        val movies = items.getValue(Section.MOVIES).associateBy { it.id }
        val raw = rawList("get_vod_streams.json")
        var numbers = 0
        var texts = 0
        raw.forEach { m ->
            val r = m["rating"]
            val expected = when (r) {
                null, JsonNull -> null
                is JsonPrimitive -> r.content.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0 }
                else -> null
            }
            if (r is JsonPrimitive && !r.isString) numbers++
            if (r is JsonPrimitive && r.isString && expected != null) texts++
            assertEquals(expected, movies.getValue(m.getValue("stream_id").toString()).rating, "rating=$r")
        }
        assertTrue(numbers > 0 && texts > 0, "beide Formen müssen vorkommen")
    }

    @Test
    fun specialEntriesGiveEmptyResultsNotErrors() = runTest {
        val (c, items, cats) = loaded()
        assertNull(c.vodInfo(items.getValue(Section.MOVIES).first { it.id == vodInfoEmpty }), "info: [] → keine Infos")
        seriesWithoutEpisodes.forEach { id ->
            assertTrue(c.seasonsAndInfo(items.getValue(Section.SERIES).first { it.id == id }).first.isEmpty(), "Serie $id")
        }
        val orphan = items.getValue(Section.LIVE).first { it.categoryId == orphanCategory }
        assertEquals("DE: Advent 🎄 Lichterkanal ★ & Co.", orphan.name)
        assertTrue(items.getValue(Section.MOVIES).any { it.categoryId == orphanCategory })
        assertTrue(cats.getValue(Section.LIVE).any { it.id == emptyLiveCategory })
        assertTrue(items.getValue(Section.LIVE).any { !it.hasEpg }, "Sender ohne epg_channel_id")
    }

    @Test
    fun authFailedFixtureIsAnError() = runTest {
        // So antwortet der Demo-Server (wie echte Anbieter) auf Listen bei falschem Passwort – nie eine leere Liste.
        assertEquals(WRONG_CREDENTIALS, assertFailsWith<TvException> { client().parseCategories(fixture("auth-failed.json")) }.message)
    }

    @Test
    fun missingDatesMeanUnknown() = runTest {
        val (_, items, _) = loaded()
        val movies = items.getValue(Section.MOVIES).associateBy { it.id }
        rawList("get_vod_streams.json").forEach { m ->
            val added = (m["added"] as? JsonPrimitive)?.takeUnless { it is JsonNull }?.content.orEmpty()
            val item = movies.getValue(m.getValue("stream_id").toString())
            if (added.isBlank()) assertNull(item.addedAt, "added=${m["added"]}") else assertNotNull(item.addedAt)
        }
    }
}
