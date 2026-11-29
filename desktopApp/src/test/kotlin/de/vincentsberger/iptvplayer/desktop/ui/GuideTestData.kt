package de.vincentsberger.iptvplayer.desktop.ui

import de.vincentsberger.iptvplayer.shared.AppState
import de.vincentsberger.iptvplayer.shared.testing.SampleData
import de.vincentsberger.iptvplayer.shared.testing.testAppState
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

/**
 * Testdaten fürs Programm-Raster: Ortszeit 28.11.2026 20:10. Kategorie „1“: Das Erste (mit Programm), ZDF (ohne
 * `epg_channel_id` → keine Programmdaten); Kategorie „2“: Sport1. Jeder Sender mit EPG bekommt dasselbe Programm:
 * Vorher 19:00–20:00 (vorbei, kein Archiv), Jetzt 20:00–21:00, Später 21:00–22:00.
 */
@OptIn(ExperimentalEncodingApi::class)
internal fun guideTestApp(): AppState {
    fun b64(s: String) = Base64.encode(s.encodeToByteArray())
    fun listing(title: String, from: String, to: String) =
        """{"title":"${b64(title)}","description":"${b64("Über $title")}","start":"2026-11-28 $from:00","end":"2026-11-28 $to:00"}"""
    val streams = """[
        {"stream_id":1,"name":"Das Erste","category_id":"1","epg_channel_id":"a"},
        {"stream_id":2,"name":"ZDF","category_id":"1","epg_channel_id":""},
        {"stream_id":3,"name":"Sport1","category_id":"2","epg_channel_id":"c"}
    ]"""
    val epg = """{"epg_listings":[${listing("Vorher", "19:00", "20:00")},${listing("Jetzt", "20:00", "21:00")},${listing("Später", "21:00", "22:00")}]}"""
    return testAppState(
        http = SampleData.http(mapOf("get_live_streams" to streams, "get_simple_data_table" to epg)),
        localTime = { "2026-11-28 20:10:00" },
    )
}
