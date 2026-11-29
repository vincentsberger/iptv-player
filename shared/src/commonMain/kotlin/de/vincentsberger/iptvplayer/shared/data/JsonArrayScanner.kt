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
 * Keine Liste (z. B. Fehlerobjekt des Anbieters, leer) → kein Aufruf. Element, das kein Objekt ist → übersprungen.
 * Abgeschnittene Antwort oder kaputtes Element → [TvException] mit [HttpErrors.INVALID_DATA] (keine stille Teilliste).
 */
object JsonArrayScanner {
    private const val BUFFER = 8192

    fun forEachObject(reader: CharReader, onObject: (JsonObject) -> Unit) {
        val input = Chars(reader)
        var c = input.next()
        while (c >= 0 && c.toChar().isWhitespace()) c = input.next()
        if (c != '['.code) return
        val element = StringBuilder()
        var depth = 0
        var inString = false
        var escaped = false
        while (true) {
            c = input.next()
            if (c < 0) throw TvException(HttpErrors.INVALID_DATA)
            val ch = c.toChar()
            if (inString) {
                element.append(ch)
                when {
                    escaped -> escaped = false
                    ch == '\\' -> escaped = true
                    ch == '"' -> inString = false
                }
                continue
            }
            when {
                ch == '"' -> { inString = true; element.append(ch) }
                ch == '{' || ch == '[' -> { depth++; element.append(ch) }
                depth == 0 && ch == ']' -> { emit(element, onObject); return }
                depth == 0 && ch == ',' -> emit(element, onObject)
                ch == '}' || ch == ']' -> {
                    if (depth == 0) throw TvException(HttpErrors.INVALID_DATA)
                    depth--
                    element.append(ch)
                }
                else -> element.append(ch)
            }
        }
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
