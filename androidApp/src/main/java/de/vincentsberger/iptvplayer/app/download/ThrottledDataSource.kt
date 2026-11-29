package de.vincentsberger.iptvplayer.app.download

import android.net.Uri
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import de.vincentsberger.iptvplayer.shared.net.TokenBucket

/**
 * Datenquelle, die nach jedem Lesen über [Bandwidth] wartet, wenn [priority] eine Priorität liefert
 * („Bandbreite begrenzen“, Spec `2026-11-29-bandwidth-design`). `null` = ungedrosselt (Live).
 */
@UnstableApi
class ThrottledDataSource(private val upstream: DataSource, private val priority: () -> TokenBucket.Priority?) : DataSource {

    class Factory(private val upstream: DataSource.Factory, private val priority: () -> TokenBucket.Priority?) : DataSource.Factory {
        override fun createDataSource(): DataSource = ThrottledDataSource(upstream.createDataSource(), priority)
    }

    override fun addTransferListener(transferListener: TransferListener) = upstream.addTransferListener(transferListener)
    override fun open(dataSpec: DataSpec): Long = upstream.open(dataSpec)
    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        val n = upstream.read(buffer, offset, length)
        if (n > 0) priority()?.let { Bandwidth.await(n, it) }
        return n
    }
    override fun getUri(): Uri? = upstream.uri
    override fun getResponseHeaders(): Map<String, List<String>> = upstream.responseHeaders
    override fun close() = upstream.close()
}
