package de.vincentsberger.iptvplayer.desktop.ui

/** Abschnitte der Einstellungen in Lesereihenfolge – links als Inhaltsverzeichnis. */
internal enum class SettingsPart(val title: String) {
    ACCOUNT("Anbieter"), PROFILES("Profile"), PLAYBACK("Wiedergabe"), HOME("Startseite"), FILTER("Listen & Filter"), APP("App"),
}

/** Abschnitt, in dem man gerade liest: der letzte, dessen Anfang schon (fast) oben angekommen ist. */
internal fun currentSettingsPart(tops: Map<SettingsPart, Int>, scrolled: Int, slack: Int = 48): SettingsPart =
    SettingsPart.entries.lastOrNull { p -> tops[p]?.let { it <= scrolled + slack } == true } ?: SettingsPart.ACCOUNT
