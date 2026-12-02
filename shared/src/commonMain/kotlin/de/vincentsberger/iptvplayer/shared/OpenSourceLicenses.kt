package de.vincentsberger.iptvplayer.shared

/** Eine mitgelieferte Open-Source-Bibliothek mit ihrer Lizenz. */
data class OssLicense(val name: String, val license: String, val url: String)

/**
 * Direkt eingebundene Bibliotheken je Gerät für „Open-Source-Lizenzen“. Bewusst eine gepflegte Liste statt eines Gradle-Plugins
 * (AboutLibraries): rund zehn Einträge je Gerät, kein zusätzliches Plugin über drei Targets. Neue Abhängigkeit → hier eintragen.
 */
object OpenSourceLicenses {
    private const val APACHE = "Apache License 2.0"
    private const val LGPL = "GNU LGPL 2.1 oder neuer"

    private val common = listOf(
        OssLicense("Kotlin, kotlinx.coroutines, kotlinx.serialization", APACHE, "https://github.com/JetBrains/kotlin"),
        OssLicense("Compose Runtime", APACHE, "https://github.com/JetBrains/compose-multiplatform"),
    )
    private val okHttp = OssLicense("OkHttp", APACHE, "https://github.com/square/okhttp")
    private val coil = OssLicense("Coil", APACHE, "https://github.com/coil-kt/coil")
    private val composeMp = OssLicense("Compose Multiplatform", APACHE, "https://github.com/JetBrains/compose-multiplatform")

    fun forDevice(d: Device): List<OssLicense> = common + when (d) {
        Device.TV -> listOf(
            OssLicense("AndroidX, Jetpack Compose, Compose for TV", APACHE, "https://developer.android.com/jetpack/androidx"),
            OssLicense("Media3 ExoPlayer", APACHE, "https://github.com/androidx/media"),
            okHttp, coil,
            OssLicense("ZXing", APACHE, "https://github.com/zxing/zxing"),
        )
        Device.PC -> listOf(
            composeMp, okHttp, coil,
            OssLicense("JNA", APACHE, "https://github.com/java-native-access/jna"),
            OssLicense("vlcj", "GNU GPL 3.0", "https://github.com/caprica/vlcj"),
            OssLicense("libVLC (VideoLAN)", LGPL, "https://www.videolan.org/vlc/libvlc.html"),
        )
        Device.IPHONE -> listOf(
            composeMp, coil,
            OssLicense("Ktor", APACHE, "https://github.com/ktorio/ktor"),
            OssLicense("MobileVLCKit / libVLC (VideoLAN)", LGPL, "https://code.videolan.org/videolan/VLCKit"),
        )
    }
}
