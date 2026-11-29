package de.vincentsberger.iptvplayer.app

import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.vincentsberger.iptvplayer.app.ui.TransferCounter
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** Byte-Zähler der Player-Datenquelle (Datenrate der Statistik). */
@UnstableApi
@RunWith(AndroidJUnit4::class)
class TransferCounterTest {
    private val source = DefaultHttpDataSource.Factory().createDataSource()
    private val spec = DataSpec(android.net.Uri.parse("http://127.0.0.1:1/x.ts"))

    @Test fun countsNetworkBytesOnlyWhileActive() {
        val c = TransferCounter()
        c.onBytesTransferred(source, spec, true, 100)
        assertEquals(0L, c.total)
        c.active = true
        c.onBytesTransferred(source, spec, true, 100)
        c.onBytesTransferred(source, spec, true, 50)
        assertEquals(150L, c.total)
        c.active = false
        c.onBytesTransferred(source, spec, true, 70)
        assertEquals(150L, c.total)
    }

    @Test fun ignoresCacheReadsAndResets() {
        val c = TransferCounter().also { it.active = true }
        c.onBytesTransferred(source, spec, false, 999)
        assertEquals(0L, c.total)
        c.onBytesTransferred(source, spec, true, 10)
        c.reset()
        assertEquals(0L, c.total)
    }

    /** Datenquelle, die schon geöffnet ist und ihre (weitergeleitete) Adresse meldet – wie DefaultHttpDataSource nach open(). */
    private class OpenedAt(private val at: String) : androidx.media3.datasource.DataSource {
        override fun addTransferListener(transferListener: androidx.media3.datasource.TransferListener) = Unit
        override fun open(dataSpec: DataSpec): Long = 0
        override fun read(buffer: ByteArray, offset: Int, length: Int): Int = -1
        override fun getUri(): android.net.Uri = android.net.Uri.parse(at)
        override fun close() = Unit
    }

    @Test fun remembersTheAddressThatReallyDelivers() {
        val c = TransferCounter() // auch ohne offene Statistik: die Weiterleitung passiert beim Öffnen
        c.onTransferStart(OpenedAt("http://portal.tv:8080/live/u/p/1.m3u8"), spec, true)
        c.onTransferStart(OpenedAt("http://edge7.cdn.net/seg/2.ts"), spec, true)
        assertEquals("http://edge7.cdn.net/seg/2.ts", c.lastUri)
        c.onTransferStart(OpenedAt("file:///cache/3.ts"), spec, false)
        assertEquals("http://edge7.cdn.net/seg/2.ts", c.lastUri)
        c.reset()
        assertEquals(null, c.lastUri)
    }

    @Test fun playlistReloadsDoNotReplaceTheSegmentServer() {
        val c = TransferCounter()
        c.onTransferStart(OpenedAt("http://edge7.cdn.net/seg/2.ts"), spec, true)
        c.onTransferStart(OpenedAt("http://portal.tv:8080/live/u/p/1.m3u8?token=x"), spec, true) // Live-Playlist neu geladen
        assertEquals("http://edge7.cdn.net/seg/2.ts", c.lastUri)
    }
}
