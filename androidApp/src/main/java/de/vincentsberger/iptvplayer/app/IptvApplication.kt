package de.vincentsberger.iptvplayer.app

import android.app.ActivityManager
import android.app.Application
import android.os.Build
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import de.vincentsberger.iptvplayer.shared.isLowEndDevice
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

/** Parallele Hintergrundarbeit im Sparmodus – zwei Kerne bleiben für Oberfläche und Eingaben frei. */
private const val LOW_END_PARALLELISM = 2

/** Bild-Festplattencache – ältere Sticks haben nur 8 GB Speicher insgesamt. */
private const val IMAGE_DISK_CACHE_BYTES = 100L * 1024 * 1024

/** Anteil des App-Speichers für Bilder im Sparmodus (Coil-Standard: 25 %). */
private const val LOW_END_IMAGE_MEMORY_PERCENT = 0.15

/**
 * Erkennt einmal beim Start, ob das Gerät schwach ist (Fire TV Stick Gen 1/2 & Co.), und stellt passend gedrosselte
 * Werkzeuge bereit. Die Oberfläche liest das Ergebnis über `LocalLowEndDevice`.
 */
class IptvApplication : Application(), ImageLoaderFactory {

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

    /**
     * Coil für die ganze App. Verzeichnis `image_cache` = Coil-Standard, damit der vorhandene Cache erhalten bleibt.
     * Bei Speichermangel verkleinert Coil seinen Speicher-Cache selbst (eigene `ComponentCallbacks2`).
     * Sparmodus: Bilder mit halbem Speicherbedarf (RGB565, ohne Transparenz) und nur zwei gleichzeitig dekodiert.
     */
    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .diskCache { DiskCache.Builder().directory(cacheDir.resolve("image_cache")).maxSizeBytes(IMAGE_DISK_CACHE_BYTES).build() }
        .apply {
            if (lowEnd) {
                allowRgb565(true)
                decoderDispatcher(Dispatchers.IO.limitedParallelism(LOW_END_PARALLELISM))
                memoryCache { MemoryCache.Builder(this@IptvApplication).maxSizePercent(LOW_END_IMAGE_MEMORY_PERCENT).build() }
            }
        }
        .build()
}
