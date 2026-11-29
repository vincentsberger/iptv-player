package de.vincentsberger.iptvplayer.app

import android.content.pm.ApplicationInfo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Große Anbieter (Film-/Serienlisten mit ~90 MB JSON) sprengen die normale Heap-Grenze von 192 MB → OutOfMemoryError
 * beim Laden. Mit `largeHeap` darf die App den großen Heap nutzen (Emulator/Fire TV: 512 MB).
 */
@RunWith(AndroidJUnit4::class)
class LargeHeapTest {
    @Test
    fun appRequestsLargeHeap() {
        val info = InstrumentationRegistry.getInstrumentation().targetContext.applicationInfo
        assertTrue("android:largeHeap fehlt", info.flags and ApplicationInfo.FLAG_LARGE_HEAP != 0)
    }
}
