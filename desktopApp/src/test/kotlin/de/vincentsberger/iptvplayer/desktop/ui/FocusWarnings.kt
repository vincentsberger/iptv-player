package de.vincentsberger.iptvplayer.desktop.ui

import java.io.OutputStream
import java.io.PrintStream

/**
 * Fängt Composes „FocusRequester is not initialized“ ab (Compose ≥ 1.9 warnt nur noch auf stdout, statt zu werfen –
 * `runCatching` um `requestFocus()` schützt nicht mehr) und liefert, wie oft sie während [block] kam.
 */
fun focusWarnings(block: () -> Unit): Int {
    val orig = System.out
    var count = 0
    val tail = StringBuilder()
    System.setOut(PrintStream(object : OutputStream() {
        override fun write(b: Int) {
            orig.write(b)
            tail.append(b.toChar())
            if (tail.endsWith("FocusRequester is not initialized")) { count++; tail.clear() }
            if (tail.length > 200) tail.delete(0, 100)
        }
    }, true))
    try { block() } finally { System.setOut(orig) }
    return count
}
