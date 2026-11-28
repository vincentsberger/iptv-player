package de.vincentsberger.iptvplayer.shared

import de.vincentsberger.iptvplayer.shared.data.Storage
import de.vincentsberger.iptvplayer.shared.state.SettingsStore
import de.vincentsberger.iptvplayer.shared.testing.InMemoryKeyValueStore
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Ansicht der Live-TV-Seite am PC: Liste oder Raster (Spec 2026-11-28-epg-grid-pc-design). */
class LiveGridSettingTest {
    @Test fun offByDefaultAndRemembered() {
        val kv = InMemoryKeyValueStore()
        val settings = SettingsStore(Storage(kv), clock = { 0L })
        assertFalse(settings.liveGrid, "ohne gespeicherte Wahl gilt die Liste")
        settings.liveGrid = true
        assertTrue(SettingsStore(Storage(kv), clock = { 0L }).liveGrid, "bleibt nach Neustart")
    }
}
