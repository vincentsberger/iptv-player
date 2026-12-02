package de.vincentsberger.iptvplayer.app

import android.app.ActivityManager
import android.app.Application
import android.os.Build
import de.vincentsberger.iptvplayer.shared.isLowEndDevice
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

/** Parallele Hintergrundarbeit im Sparmodus – zwei Kerne bleiben für Oberfläche und Eingaben frei. */
private const val LOW_END_PARALLELISM = 2

/**
 * Erkennt einmal beim Start, ob das Gerät schwach ist (Fire TV Stick Gen 1/2 & Co.), und stellt passend gedrosselte
 * Werkzeuge bereit. Die Oberfläche liest das Ergebnis über `LocalLowEndDevice`.
 */
class IptvApplication : Application() {

    /** Schwaches Gerät → Sparmodus (Regel: [isLowEndDevice]). */
    val lowEnd: Boolean by lazy {
        val am = getSystemService(ACTIVITY_SERVICE) as ActivityManager // getSystemService(Class) erst ab API 23
        val memory = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
        isLowEndDevice(am.isLowRamDevice, memory.totalMem, Build.VERSION.SDK_INT)
    }

    /** Für Laden, Parsen und Vorberechnen: im Sparmodus höchstens [LOW_END_PARALLELISM] Kerne, sonst alle. */
    val work: CoroutineDispatcher by lazy {
        if (lowEnd) Dispatchers.Default.limitedParallelism(LOW_END_PARALLELISM) else Dispatchers.Default
    }
}
