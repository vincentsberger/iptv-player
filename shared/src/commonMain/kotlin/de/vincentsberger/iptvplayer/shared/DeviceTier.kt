package de.vincentsberger.iptvplayer.shared

/** Unter diesem Gesamtspeicher gilt ein Gerät als schwach (Fire TV Stick Gen 1/2: 1 GB). */
private const val LOW_END_RAM_BYTES = 1_536L * 1024 * 1024

/** Android 7 (API 24): erst ab hier kompiliert ART nach Nutzungsprofil – ältere Geräte sind durchweg leistungsschwach. */
private const val LOW_END_BELOW_SDK = 24

/**
 * Schwaches Gerät → Sparmodus der TV-App (Spec `2026-12-02-low-end-performance-design`): weniger Animationen, weniger
 * parallele Hintergrundarbeit. Reine Regel, damit sie ohne Gerät prüfbar ist; die App liefert die Messwerte.
 */
fun isLowEndDevice(lowRamFlag: Boolean, totalRamBytes: Long, sdkInt: Int): Boolean =
    lowRamFlag || totalRamBytes < LOW_END_RAM_BYTES || sdkInt < LOW_END_BELOW_SDK
