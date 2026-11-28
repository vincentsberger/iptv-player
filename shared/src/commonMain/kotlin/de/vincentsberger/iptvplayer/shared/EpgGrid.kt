package de.vincentsberger.iptvplayer.shared

import de.vincentsberger.iptvplayer.shared.data.EpgEntry
import de.vincentsberger.iptvplayer.shared.data.epgSeconds

/** Wo eine Sendung zur Ortszeit steht. */
enum class Airing { PAST, NOW, FUTURE }

/**
 * Eine Zelle einer Raster-Zeile von [start] bis [end] (Sekunden im Maßstab von [epgSeconds], also der EPG-Texte).
 * [entry] null = Lücke oder keine Programmdaten.
 */
data class GridCell(val entry: EpgEntry?, val start: Long, val end: Long)

/**
 * Logik des Programmführer-Rasters, ohne Oberfläche – damit TV, PC und iPhone dieselben Regeln nutzen
 * (Spec `docs/superpowers/specs/2026-11-28-epg-grid-design.md`). Alle Zeiten in Sekunden über [epgSeconds] aus
 * `startAt`/`endAt` bzw. `localNow()` – nie über die oft falschen Timestamps des Anbieters.
 */
@Suppress("TooManyFunctions") // eine Regelsammlung fürs Raster, bewusst an einer Stelle für TV, PC und iPhone
object EpgGrid {
    /** Raster der Kopfzeile und des Fensterbeginns: halbe Stunde. */
    const val SLOT_S = 1800L

    /** Sichtbare Breite des Rasters: zwei Stunden. */
    const val VISIBLE_S = 7200L

    private const val DAY_S = 86_400L
    private const val HOUR_S = 3600L
    private const val MINUTE_S = 60L

    /** Wochentag des 1.1.1970 (Donnerstag) als Index in [WEEKDAYS]. */
    private const val EPOCH_WEEKDAY = 4L

    /** Fensterbeginn beim Öffnen: letzte volle oder halbe Stunde vor [now]. */
    fun openingStart(now: Long): Long = floorSlot(now)

    /** Linke Grenze des ganzen Rasters: so weit zurück wie das längste Archiv der Kategorie, ohne Archiv der Fensterbeginn. */
    fun leftLimit(now: Long, openingStart: Long, maxArchiveDays: Int): Long =
        if (maxArchiveDays > 0) now - maxArchiveDays * DAY_S else openingStart

    /** Rechte Grenze: spätestes Ende über alle Zeilen, mindestens das Ende des ersten Fensters. */
    fun rightLimit(rows: List<List<EpgEntry>>, openingStart: Long): Long {
        val latest = rows.asSequence().flatten().mapNotNull { epgSeconds(it.endAt) }.maxOrNull()
        return maxOf(latest ?: Long.MIN_VALUE, openingStart + VISIBLE_S)
    }

    /**
     * Zellen einer Zeile, lückenlos von [from] bis [to]: Sendungen am Rand zugeschnitten, Lücken als leere Zellen,
     * Einträge ohne lesbare Zeiten fallen weg. Ohne Daten genau eine leere Zelle.
     */
    fun cells(entries: List<EpgEntry>, from: Long, to: Long): List<GridCell> {
        val timed = entries.mapNotNull { e ->
            val s = epgSeconds(e.startAt) ?: return@mapNotNull null
            val end = epgSeconds(e.endAt) ?: return@mapNotNull null
            Triple(e, s, end).takeIf { end > s }
        }.sortedBy { it.second }
        val out = ArrayList<GridCell>()
        var cursor = from
        for ((entry, s, e) in timed) {
            val start = maxOf(s, cursor)
            val end = minOf(e, to)
            if (end <= start) continue
            if (start > cursor) out += GridCell(null, cursor, start)
            out += GridCell(entry, start, end)
            cursor = end
        }
        if (cursor < to) out += GridCell(null, cursor, to)
        return out
    }

    /** Index der Zelle, die [time] überdeckt; davor die erste, danach die letzte. */
    fun cellAt(cells: List<GridCell>, time: Long): Int {
        val i = cells.indexOfFirst { time >= it.start && time < it.end }
        return when {
            i >= 0 -> i
            cells.isNotEmpty() && time < cells.first().start -> 0
            else -> cells.lastIndex.coerceAtLeast(0)
        }
    }

    /**
     * Zeitstelle, die beim Wechsel der Zeile (▲▼) erhalten bleibt: Beginn der Zelle, aber nicht vor dem Fenster. Läuft die
     * Sendung gerade, mindestens [now] – sonst landete ▼ auf Sendungen zwischen Fensterbeginn und jetzt, die schon vorbei
     * sind, und OK schaltete nicht mehr um. Leere Zellen (Lücke, keine Daten, lädt noch) behalten [current].
     */
    fun verticalAnchor(cell: GridCell, windowStart: Long, now: Long, current: Long): Long {
        val entry = cell.entry ?: return current
        val start = maxOf(cell.start, windowStart)
        return if (airing(entry, now) == Airing.NOW) maxOf(start, now) else start
    }

    /**
     * Neuer Fensterbeginn, damit [cell] sichtbar ist – auf [SLOT_S] gerastert und auf `[left, right − visible]`
     * begrenzt. Liegt die Zelle links vom Fenster, beginnt es an ihr; ragt sie rechts hinaus, rückt das Fenster so weit,
     * dass ihr Ende sichtbar wird, aber nie über ihren Beginn hinaus (lange Sendungen zeigen ihren Anfang).
     * [visible] = sichtbare Breite in Sekunden: TV fest [VISIBLE_S], PC je nach Fensterbreite.
     */
    fun scrollTo(windowStart: Long, cell: GridCell, left: Long, right: Long, visible: Long = VISIBLE_S): Long {
        val wanted = when {
            cell.start < windowStart -> floorSlot(cell.start)
            cell.end > windowStart + visible -> minOf(ceilSlot(cell.end - visible), floorSlot(cell.start))
            else -> return windowStart
        }
        return clampWindow(wanted, left, right, visible)
    }

    /**
     * Fensterbeginn [start] auf `[left, right − visible]` begrenzt – für freies Scrollen (Maus, Touchpad) und wenn sich die
     * sichtbare Breite ändert. Ist das Fenster breiter als die Daten, bleibt es an [left].
     */
    fun clampWindow(start: Long, left: Long, right: Long, visible: Long): Long = start.coerceIn(left, maxOf(left, right - visible))

    /** Läuft [entry] zur Ortszeit [now], ist sie vorbei oder kommt sie noch? Unlesbare Zeiten gelten als künftig. */
    fun airing(entry: EpgEntry, now: Long): Airing {
        val start = epgSeconds(entry.startAt) ?: return Airing.FUTURE
        val end = epgSeconds(entry.endAt) ?: return Airing.FUTURE
        return when {
            now >= end -> Airing.PAST
            now >= start -> Airing.NOW
            else -> Airing.FUTURE
        }
    }

    /** Ortszeit-Text („yyyy-MM-dd HH:mm:ss“, z. B. `localNow()`) in Sekunden – derselbe Maßstab wie die Zellen. */
    fun seconds(text: String): Long? = epgSeconds(text)

    /** Beschriftung der Zeitleiste: „20:30“, um Mitternacht mit Wochentag („So 00:00“). */
    fun timeLabel(t: Long): String {
        val secOfDay = t.mod(DAY_S)
        val hhmm = "${(secOfDay / HOUR_S).toString().padStart(2, '0')}:${(secOfDay % HOUR_S / MINUTE_S).toString().padStart(2, '0')}"
        return if (secOfDay == 0L) "${WEEKDAYS[(t.floorDiv(DAY_S) + EPOCH_WEEKDAY).mod(WEEKDAYS.size.toLong()).toInt()]} $hhmm" else hhmm
    }

    /** Index 0 = Sonntag. */
    private val WEEKDAYS = listOf("So", "Mo", "Di", "Mi", "Do", "Fr", "Sa")
}

private fun floorSlot(t: Long): Long = t - t.mod(EpgGrid.SLOT_S)

private fun ceilSlot(t: Long): Long = floorSlot(t + EpgGrid.SLOT_S - 1)
