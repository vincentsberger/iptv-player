package de.vincentsberger.iptvplayer.app

import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.ByteArrayDataSource
import androidx.media3.datasource.DataSpec
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.vincentsberger.iptvplayer.app.download.Bandwidth
import de.vincentsberger.iptvplayer.app.download.ThrottledDataSource
import de.vincentsberger.iptvplayer.shared.net.TokenBucket
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream

/** Drosselnde Datenquelle für Player und Downloads (Spec 2026-11-29-bandwidth-design). */
@UnstableApi
@RunWith(AndroidJUnit4::class)
class ThrottledDataSourceTest {

    private val data = ByteArray(1_000_000) { (it % 251).toByte() }

    @After fun reset() { Bandwidth.setLimitMbps(0); Bandwidth.throttlePlayback = false }

    /** Liest alles und gibt Bytes und Dauer in ms zurück. */
    private fun readAll(priority: () -> TokenBucket.Priority?): Pair<ByteArray, Long> {
        val source = ThrottledDataSource(ByteArrayDataSource(data), priority)
        val out = ByteArrayOutputStream()
        val buf = ByteArray(16 * 1024)
        val start = System.nanoTime()
        source.open(DataSpec(Uri.parse("http://test/vod.mp4")))
        while (true) {
            val n = source.read(buf, 0, buf.size)
            if (n < 0) break
            out.write(buf, 0, n)
        }
        source.close()
        return out.toByteArray() to (System.nanoTime() - start) / 1_000_000
    }

    @Test fun passesBytesUnchanged() = assertArrayEquals(data, readAll { TokenBucket.Priority.PLAYBACK }.first)

    @Test fun noPriorityMeansNoWait() {
        Bandwidth.setLimitMbps(1)
        val ms = readAll { null }.second
        assertTrue("$ms ms", ms < 300)
    }

    @Test fun throttlesWithPriority() {
        Bandwidth.setLimitMbps(8)
        val ms = readAll { TokenBucket.Priority.PLAYBACK }.second
        assertTrue("$ms ms", ms >= 700)
    }

    @Test fun livePlaybackIsNotThrottled() {
        Bandwidth.setLimitMbps(8)
        Bandwidth.throttlePlayback = false
        val ms = readAll { if (Bandwidth.throttlePlayback) TokenBucket.Priority.PLAYBACK else null }.second
        assertTrue("$ms ms", ms < 300)
    }
}
