package de.vincentsberger.iptvplayer.shared

/** Die mit der App ausgelieferte `CHANGELOG.md` (Kotlin-Quelle aus `:shared:generateChangelog`), geparst beim ersten Zugriff. */
object BundledChangelog {
    val entries: List<ReleaseNotes> by lazy { Changelog.parse(ChangelogText.markdown) }
}
