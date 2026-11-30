package de.vincentsberger.iptvplayer.shared

import kotlin.math.pow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Lesbarkeit aus 3 m Abstand: Jede Palette muss diese Kontraste (WCAG 2.x) halten – sonst scheitert der Test,
 * bevor eine neue Farbe auf dem Fernseher landet.
 */
class PaletteTest {

    private fun luminance(argb: Long): Double {
        fun channel(shift: Int): Double {
            val c = ((argb shr shift) and 0xFF) / 255.0
            return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel(16) + 0.7152 * channel(8) + 0.0722 * channel(0)
    }

    private fun contrast(a: Long, b: Long): Double {
        val (hi, lo) = listOf(luminance(a), luminance(b)).sortedDescending()
        return (hi + 0.05) / (lo + 0.05)
    }

    private fun assertContrast(name: String, fg: Long, bg: Long, min: Double = 4.5) {
        val c = contrast(fg, bg)
        assertTrue(c >= min, "$name: ${(c * 100).toInt() / 100.0}:1, nötig $min:1")
    }

    @Test
    fun textIsReadableOnEverySurface() = ColorTheme.entries.forEach { t ->
        with(t.palette) {
            listOf(bgDeep, bg, surface0, surface1, surface2).forEach { surface ->
                assertContrast("${t.name} Text", text, surface)
                assertContrast("${t.name} TextSoft", textSoft, surface)
                assertContrast("${t.name} Muted", muted, surface)
            }
        }
    }

    @Test
    fun accentAndErrorsStayReadableAsText() = ColorTheme.entries.forEach { t ->
        with(t.palette) {
            listOf(bg, surface1, surface2).forEach { surface ->
                assertContrast("${t.name} Signal", signal, surface)
                assertContrast("${t.name} Danger", danger, surface)
            }
            assertContrast("${t.name} OnSignal auf Signal", onSignal, signal)
            assertContrast("${t.name} OnSignal auf Danger (Bestätigen-Knopf)", onSignal, danger)
        }
    }

    @Test
    fun focusStandsOutFromTheListAndCarriesText() = ColorTheme.entries.forEach { t ->
        with(t.palette) {
            assertContrast("${t.name} Fokustext", focusFg, focusBg, min = 7.0)
            // Die Fokuskarte muss sich deutlich vom Rest abheben – das stärkste Signal auf dem Bildschirm.
            assertContrast("${t.name} Fokus zu Karte", focusBg, surface1, min = 7.0)
        }
    }

    /** Unbekannte oder fehlende Werte (alter Speicherstand, umbenanntes Theme) fallen auf den Standard zurück. */
    @Test
    fun defaultIsNachtblauAndLabelsAreUnique() {
        assertEquals(ColorTheme.NACHTBLAU, ColorTheme.fromName(null))
        assertEquals(ColorTheme.NACHTBLAU, ColorTheme.fromName("GIBTSNICHT"))
        assertEquals(Palette.Nachtblau, Palette.Brand, "Marke = Standard-Thema")
        assertEquals(ColorTheme.SCHIEFER, ColorTheme.fromName("SCHIEFER"))
        assertEquals(ColorTheme.entries.size, ColorTheme.entries.map { it.label }.toSet().size)
    }
}
