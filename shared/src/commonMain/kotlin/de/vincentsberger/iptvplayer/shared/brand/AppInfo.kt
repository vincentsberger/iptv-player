package de.vincentsberger.iptvplayer.shared.brand

import de.vincentsberger.iptvplayer.shared.ChangelogText

/** Angaben für „Über VistoPlayer“ (Einstellungen → App) – eine Quelle für alle drei Oberflächen. */
object AppInfo {
    const val DEVELOPER = "Vincent Simonsberger"
    const val COPYRIGHT = "© 2026 Vincent Simonsberger"
    const val SOURCE_URL = "https://github.com/vincentsberger/iptv-player"
    const val ISSUES_URL = "$SOURCE_URL/issues"
    const val PRIVACY_URL = "$SOURCE_URL/blob/master/DATENSCHUTZ.md"
    const val LICENSE_NAME = "GNU GPL v3"
    const val LICENSE_URL = "$SOURCE_URL/blob/master/LICENSE"
    const val PRIVACY_SHORT = "Keine Werbung, keine Analyse, kein Konto."
    const val NO_CONTENT = "Diese App ist ein reiner Player und enthält keine Inhalte."

    /** Kurz-Hash des Commits (nur in CI-Builds), sonst „dev“. */
    val build: String get() = ChangelogText.COMMIT

    /** Adresse ohne „https://“ – unter dem QR-Code am Fernseher, zum Abtippen. */
    fun short(url: String): String = url.removePrefix("https://")
}
