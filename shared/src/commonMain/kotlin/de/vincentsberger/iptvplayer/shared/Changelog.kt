package de.vincentsberger.iptvplayer.shared

/** Gerätetyp in den Release-Notizen – [heading] ist die Überschrift in `CHANGELOG.md` und im Release-Text. */
enum class Device(val heading: String) {
    TV("Fire TV / Android TV"), PC("PC (Windows/Linux)"), IPHONE("iPhone"),
}

/** Gerät zur Update-Plattform: TV-App oder PC (Windows und Linux teilen sich einen Abschnitt). */
fun UpdatePlatform.device(): Device = when (this) {
    UpdatePlatform.ANDROID -> Device.TV
    UpdatePlatform.LINUX, UpdatePlatform.WINDOWS -> Device.PC
}

/** Änderungen einer Version für ein Gerät, Punkte schon ohne Markdown ([Changelog.plain]). */
data class DeviceNotes(val new: List<String> = emptyList(), val improved: List<String> = emptyList(), val fixed: List<String> = emptyList()) {
    val isEmpty: Boolean get() = new.isEmpty() && improved.isEmpty() && fixed.isEmpty()

    /** Nichts Neues, nichts Verbessertes – nur Fehlerbehebungen (oder gar nichts): dafür reicht ein kurzer Hinweis. */
    val isBugfixOnly: Boolean get() = new.isEmpty() && improved.isEmpty()
}

/** Ein Versionseintrag aus `CHANGELOG.md` (oder ein GitHub-Release-Text, siehe [Changelog.parseRelease]). */
data class ReleaseNotes(
    val version: String,
    val date: String?,
    val summary: String,
    val devices: Map<Device, DeviceNotes>,
    val knownIssues: List<String>,
    val thanks: List<String>,
) {
    fun forDevice(d: Device): DeviceNotes = devices[d] ?: DeviceNotes()

    /** Datum zum Anzeigen: „2026-12-10“ → „10.12.2026“; ohne oder mit unbekanntem Format null bzw. unverändert. */
    val displayDate: String?
        get() = date?.split('-')?.takeIf { it.size == 3 }?.reversed()?.joinToString(".") ?: date
}

/**
 * Liest `CHANGELOG.md` (Format: `docs/superpowers/specs/2026-12-02-release-notes-whats-new-design.md`).
 *
 * Abschnitte werden am Überschriftentext erkannt, nicht an der Ebene – so liest derselbe Parser die Datei (`## 2.7.0`,
 * `### Fire TV / Android TV`, `#### Neu`) und den daraus erzeugten Release-Text. Unbekanntes wird übersprungen, nie geworfen:
 * Ein Tippfehler im Changelog darf die App nicht am Start hindern.
 */
object Changelog {
    private val VERSION_HEADING = Regex("""^(\d+\.\d+\.\d+)(?:\s*[–—-]\s*(\S+))?\s*$""")
    private val HEADING = Regex("""^#{1,6}\s+(.*)$""")
    private val BULLET = Regex("""^[-*]\s+(.*)$""")

    private enum class Kind { NEW, IMPROVED, FIXED, KNOWN, THANKS }

    /** Sammelt einen Eintrag Zeile für Zeile. */
    private class Builder(val version: String, val date: String?) {
        val summary = mutableListOf<String>()
        val lists = mutableMapOf<Pair<Device?, Kind>, MutableList<String>>()
        var device: Device? = null
        var kind: Kind? = null
        var inSummary = true

        fun heading(text: String) {
            inSummary = false
            Device.entries.firstOrNull { it.heading == text }?.let { device = it; kind = null; return }
            kind = when (text) {
                "Neu" -> Kind.NEW
                "Verbessert" -> Kind.IMPROVED
                "Behoben" -> Kind.FIXED
                "Bekannte Probleme" -> { device = null; Kind.KNOWN }
                "Danke" -> { device = null; Kind.THANKS }
                else -> { device = null; null } // unbekannter Abschnitt: bis zur nächsten Überschrift ignorieren
            }
        }

        /** Liste, in die ein Punkt gehört – Geräte-Unterabschnitte nur unter einem Gerät, Probleme/Danke nur ohne. */
        fun target(): MutableList<String>? {
            val k = kind ?: return null
            val forDevice = k == Kind.NEW || k == Kind.IMPROVED || k == Kind.FIXED
            if (forDevice != (device != null)) return null
            return lists.getOrPut(device to k) { mutableListOf() }
        }

        fun build(): ReleaseNotes {
            fun list(d: Device?, k: Kind) = lists[d to k].orEmpty().map(::plain)
            val devices = Device.entries.associateWith { DeviceNotes(list(it, Kind.NEW), list(it, Kind.IMPROVED), list(it, Kind.FIXED)) }
                .filterValues { !it.isEmpty }
            return ReleaseNotes(version, date, plain(summary.joinToString(" ")), devices, list(null, Kind.KNOWN), list(null, Kind.THANKS))
        }
    }

    /** Alle Versionen der Datei, in Dateireihenfolge (neueste oben). Überschriften ohne gültigen Versionskopf beenden einen Eintrag. */
    fun parse(markdown: String): List<ReleaseNotes> {
        val out = mutableListOf<ReleaseNotes>()
        var current: Builder? = null
        fun flush() { current?.let { out += it.build() }; current = null }
        readInto(markdown, onHeading = { text ->
            val v = VERSION_HEADING.find(text)
            when {
                v != null -> { flush(); current = Builder(v.groupValues[1], v.groupValues[2].ifBlank { null }) }
                // Auch ein verunglückter Versionskopf („2.6.9 – … (Hotfix)“) beendet den Eintrag – sonst landeten seine Punkte
                // in der Version darüber. tools/release/release-notes.py check meldet ihn als Fehler.
                current == null || isTopLevel(text) || text.firstOrNull()?.isDigit() == true -> flush()
                else -> current?.heading(text)
            }
        }, builder = { current })
        flush()
        return out
    }

    /** Ein GitHub-Release-Text: kein Versionskopf, sonst dieselben Abschnitte. */
    fun parseRelease(body: String, version: String): ReleaseNotes {
        val b = Builder(version, null)
        readInto(body, onHeading = b::heading, builder = { b })
        return b.build()
    }

    /** Markdown auf Text reduzieren: Links → Linktext, Hervorhebungen und Code-Striche weg. `#123` bleibt stehen. */
    fun plain(line: String): String = line
        .replace(Regex("""!?\[([^\]]*)]\([^)]*\)"""), "$1")
        .replace("**", "").replace("__", "").replace("`", "")
        .replace(Regex("""(?<![\w*])[*_]([^*_]+)[*_](?![\w*])"""), "$1")
        .replace(Regex("""\s+"""), " ")
        .trim()

    /** Einträge mit [after] < Version ≤ [upTo], neueste zuerst. */
    fun between(all: List<ReleaseNotes>, after: String, upTo: String): List<ReleaseNotes> = all
        .filter { Updates.isNewer(it.version, after) && !Updates.isNewer(it.version, upTo) }
        .sortedWith { a, b -> if (a.version == b.version) 0 else if (Updates.isNewer(a.version, b.version)) -1 else 1 }

    /** Titel wie „Änderungen“ oder „Unveröffentlicht“ – trennen Einträge, gehören zu keinem. */
    private fun isTopLevel(text: String) = text == "Änderungen" || text == "Unveröffentlicht"

    private fun readInto(markdown: String, onHeading: (String) -> Unit, builder: () -> Builder?) {
        var last: MutableList<String>? = null
        for (raw in markdown.lines()) {
            val line = raw.trimEnd()
            val trimmed = line.trim()
            val b = builder()
            when {
                trimmed.isEmpty() -> last = null
                trimmed == "---" -> { b?.heading(""); last = null }
                HEADING.matches(trimmed) -> { onHeading(HEADING.find(trimmed)!!.groupValues[1].trim()); last = null }
                b == null -> Unit
                BULLET.matches(trimmed) && line == trimmed -> {
                    b.inSummary = false
                    last = b.target()?.also { it += BULLET.find(trimmed)!!.groupValues[1] }
                }
                line != trimmed && last != null -> last[last.lastIndex] = last.last() + " " + trimmed
                b.inSummary -> b.summary += trimmed
                else -> Unit // Fließtext in Abschnitten („Keine Änderungen – …“) zählt nicht als Punkt
            }
        }
    }
}
