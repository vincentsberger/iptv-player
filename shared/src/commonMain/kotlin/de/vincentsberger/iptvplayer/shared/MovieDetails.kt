package de.vincentsberger.iptvplayer.shared

import de.vincentsberger.iptvplayer.shared.data.Item
import de.vincentsberger.iptvplayer.shared.data.MediaInfo
import de.vincentsberger.iptvplayer.shared.data.Season

/** Infozeile der Film-Detailseite: Jahr · ★ Bewertung · Dauer · FSK · Genres · Land – nur, was vorhanden ist. */
fun movieFacts(info: MediaInfo?): List<String> = if (info == null) emptyList() else listOfNotNull(
    info.year, info.ratingLabel?.let { "★ $it" }, info.durationLabel, info.fskLabel, info.genresLabel, info.country,
)

/** Hauptknopf: „Abspielen“ oder „Weiterschauen ab 1:12:30“ (bzw. „ab 12:05“ unter einer Stunde). */
fun playLabel(resumeAtMs: Long): String {
    if (resumeAtMs <= 0) return "Abspielen"
    val s = resumeAtMs / 1000
    val (h, m, sec) = Triple(s / 3600, s / 60 % 60, s % 60)
    fun two(n: Long) = n.toString().padStart(2, '0')
    return "Weiterschauen ab " + if (h > 0) "$h:${two(m)}:${two(sec)}" else "$m:${two(sec)}"
}

/** Folgenliste: „45 min“, angefangen „45 min · noch 23 min“, gesehen „45 min · Gesehen“; ohne Dauer nur „Gesehen“ oder null. */
fun episodeMeta(durationSecs: Int?, progress: Float, watched: Boolean = false): String? {
    val showWatched = watched && progress <= 0f // erneut angefangen: der Fortschritt ist wichtiger
    val secs = durationSecs?.takeIf { it > 0 } ?: return if (showWatched) "Gesehen" else null
    fun label(s: Int): String { val min = (s + 30) / 60; return if (min >= 60) "${min / 60} h ${min % 60} min" else "$min min" }
    val left = (secs * (1f - progress)).toInt()
    return when {
        progress > 0f && progress < 1f -> "${label(secs)} · noch ${label(left)}"
        showWatched -> "${label(secs)} · Gesehen"
        else -> label(secs)
    }
}

/** Stelle einer Folge in den Staffeln: Index der Staffel und der Folge darin. */
data class EpisodePosition(val season: Int, val episode: Int)

/** Wo steht die Folge mit [url] (z. B. die zuletzt gesehene für „Weiterschauen“)? null, wenn es sie nicht gibt. */
fun episodePosition(seasons: List<Season>, url: String?): EpisodePosition? {
    if (url == null) return null
    seasons.forEachIndexed { s, season ->
        val e = season.episodes.indexOfFirst { it.url == url }
        if (e >= 0) return EpisodePosition(s, e)
    }
    return null
}

/** Beschriftung einer Staffel: „Staffel 2“ für den Knopf, mit [withCount] „Staffel 2 · 8 Folgen“ für die Auswahlliste. */
fun seasonLabel(season: Season, withCount: Boolean): String {
    val n = season.episodes.size
    return if (withCount) "Staffel ${season.number} · $n ${if (n == 1) "Folge" else "Folgen"}" else "Staffel ${season.number}"
}

/**
 * Wo eine Serie weitergeht: die zuletzt gesehene Folge ([lastUrl]), ist sie schon gesehen, die nächste ungesehene danach
 * (auch in der nächsten Staffel). Ohne Verlauf die erste ungesehene, sofern überhaupt etwas gesehen ist; sonst null.
 * Ist alles danach gesehen, bleibt es bei der letzten Folge.
 */
fun nextUpPosition(seasons: List<Season>, lastUrl: String?, isWatched: (Item) -> Boolean): EpisodePosition? {
    val all = seasons.flatMapIndexed { s, season -> season.episodes.indices.map { EpisodePosition(s, it) } }
    fun item(p: EpisodePosition) = seasons[p.season].episodes[p.episode]
    val start = episodePosition(seasons, lastUrl)
    if (start == null) return if (all.any { isWatched(item(it)) }) all.firstOrNull { !isWatched(item(it)) } else null
    if (!isWatched(item(start))) return start
    return all.drop(all.indexOf(start) + 1).firstOrNull { !isWatched(item(it)) } ?: start
}
