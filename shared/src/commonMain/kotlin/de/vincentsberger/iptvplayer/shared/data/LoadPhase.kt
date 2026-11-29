package de.vincentsberger.iptvplayer.shared.data

/** Schritt beim Laden eines Bereichs – für den Ladebildschirm („was passiert gerade, wie weit ist es“). */
sealed interface LoadPhase {
    /** Kategorien werden beim Anbieter abgerufen (Xtream). */
    data object Categories : LoadPhase

    /** So viele Einträge sind schon eingelesen; [wholePlaylist] = M3U, ein Abruf für alle Bereiche. */
    data class Receiving(val count: Int, val wholePlaylist: Boolean) : LoadPhase

    /** Gespeicherter Stand wird gelesen. */
    data object FromCache : LoadPhase

    /** Geladen; Doppelte werden zusammengeführt, Namen zerlegt. */
    data object Preparing : LoadPhase
}

/** Alle so viele Einträge melden die Parser ihren Zählerstand (und einmal am Ende). */
internal const val COUNT_STEP = 500

/**
 * Drossel für Zwischenstände: ein neuer Schritt kommt sofort durch, ein bloß höherer Zähler höchstens alle [intervalMs] –
 * sonst schriebe ein schnelles Einlesen großer Listen den Oberflächen-Zustand tausendfach.
 */
class ProgressGate(private val intervalMs: Long) {
    private var lastAt = Long.MIN_VALUE / 2
    private var lastKind: Any? = null

    fun pass(now: Long, phase: LoadPhase): Boolean {
        val kind = phase::class
        if (kind != lastKind || now - lastAt >= intervalMs) {
            lastKind = kind
            lastAt = now
            return true
        }
        return false
    }
}
