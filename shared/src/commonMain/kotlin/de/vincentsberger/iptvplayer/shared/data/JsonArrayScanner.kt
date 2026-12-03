package de.vincentsberger.iptvplayer.shared.data

import kotlinx.serialization.json.JsonObject

/** Liest Zeichen in [buf]; Anzahl gelesener Zeichen oder −1 am Ende. */
fun interface CharReader {
    fun read(buf: CharArray): Int
}

/** [CharReader] über einen fertigen Text (Attrappen, iOS); [chunk] für Tests mit kleinen Blöcken. */
class StringCharReader(private val text: String, private val chunk: Int = DEFAULT_CHUNK) : CharReader {
    private var pos = 0

    override fun read(buf: CharArray): Int {
        if (pos >= text.length) return -1
        val n = minOf(chunk, buf.size, text.length - pos)
        text.toCharArray(buf, 0, pos, pos + n)
        pos += n
        return n
    }

    private companion object {
        const val DEFAULT_CHUNK = 8192
    }
}

/**
 * Liest die oberste JSON-Liste einer Antwort stückweise (Spec `2026-11-29-streaming-catalog-design`): Je Element wird nur
 * dieses eine Stück gesammelt und geparst – nie der ganze Text, nie der ganze Baum. So passen auch Film-Listen mit
 * 100 MB JSON in den Speicher eines Fire-TV-Sticks.
 *
 * Keine Liste → kein Aufruf von onObject; ein Objekt (z. B. `{"user_info":{"auth":0}}` statt der Liste) geht ganz an
 * onNonArray – so kann der Aufrufer einen abgelehnten Zugang erkennen, statt still eine leere Liste zu zeigen.
 * Element, das kein Objekt ist → übersprungen.
 * Abgeschnittene Antwort oder kaputtes Element → [TvException] mit [HttpErrors.INVALID_DATA] (keine stille Teilliste).
 */
object JsonArrayScanner {
    private const val BUFFER = 8192
    private const val MAX_OBJECT = 65_536

    fun forEachObject(reader: CharReader, onNonArray: (String) -> Unit = {}, onObject: (JsonObject) -> Unit) {
        val input = Chars(reader)
        var c = input.next()
        while (c >= 0 && c.toChar().isWhitespace()) c = input.next()
        if (c == '{'.code) { onNonArray(readObject(input)); return }
        if (c != '['.code) return
        val splitter = Splitter()
        while (true) {
            c = input.next()
            if (c < 0) throw TvException(HttpErrors.INVALID_DATA)
            when (splitter.feed(c.toChar())) {
                Splitter.ELEMENT_END -> emit(splitter.element, onObject)
                Splitter.ARRAY_END -> { emit(splitter.element, onObject); return }
            }
        }
    }

    /** Rest eines Objekts als Text – gedeckelt, Fehlerobjekte sind klein (eine Riesenantwort wäre ohnehin keine Absage). */
    private fun readObject(input: Chars): String {
        val text = StringBuilder("{")
        var c = input.next()
        while (c >= 0 && text.length < MAX_OBJECT) { text.append(c.toChar()); c = input.next() }
        return text.toString()
    }

    private fun emit(element: StringBuilder, onObject: (JsonObject) -> Unit) {
        val text = element.trim().toString()
        element.setLength(0)
        if (text.isEmpty()) return
        val parsed = try {
            lenientJson.parseToJsonElement(text)
        } catch (_: IllegalArgumentException) {
            throw TvException(HttpErrors.INVALID_DATA)
        }
        if (parsed is JsonObject) onObject(parsed)
    }

    /** Zerlegt die Liste in Elemente: zählt Klammertiefe außerhalb von Zeichenketten, Escapes auch über Blockgrenzen. */
    private class Splitter {
        val element = StringBuilder()
        private var depth = 0
        private var inString = false
        private var escaped = false

        fun feed(ch: Char): Int {
            if (inString) {
                element.append(ch)
                when {
                    escaped -> escaped = false
                    ch == '\\' -> escaped = true
                    ch == '"' -> inString = false
                }
                return CONTINUE
            }
            if (depth == 0 && ch == ']') return ARRAY_END
            if (depth == 0 && ch == ',') return ELEMENT_END
            track(ch)
            element.append(ch)
            return CONTINUE
        }

        private fun track(ch: Char) {
            when (ch) {
                '"' -> inString = true
                '{', '[' -> depth++
                '}', ']' -> if (depth == 0) throw TvException(HttpErrors.INVALID_DATA) else depth--
            }
        }

        companion object {
            const val CONTINUE = 0
            const val ELEMENT_END = 1
            const val ARRAY_END = 2
        }
    }

    /** Zeichenweiser Zugriff über Blöcke des [CharReader]. */
    private class Chars(private val reader: CharReader) {
        private val buf = CharArray(BUFFER)
        private var n = 0
        private var i = 0

        fun next(): Int {
            if (i >= n) {
                n = reader.read(buf)
                i = 0
                if (n <= 0) return -1
            }
            return buf[i++].code
        }
    }
}
