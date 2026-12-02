package de.vincentsberger.iptvplayer.shared

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ChangelogTest {

    private val sample = """
        # Änderungen

        Neueste Version oben.

        ## Unveröffentlicht

        - Noch nicht erschienen

        ## 2.7.0 – 2026-12-10

        Nach dem Update zeigt die App, was neu ist.
        Zweite Zeile der Kurzfassung.

        ### Fire TV / Android TV
        #### Neu
        - Was ist neu nach dem Update
        - Langer Punkt, der
          in der nächsten Zeile weitergeht
        #### Behoben
        - Absturz beim **Zappen** behoben (#12)

        ### PC (Windows/Linux)
        #### Verbessert
        * Schnellere Suche

        ### Irgendwas Unbekanntes
        - wird ignoriert

        ### Bekannte Probleme
        - Untertitel fehlen manchmal

        ### Danke
        - Anna für den Hinweis in #12

        ## 2.6.4 – 2026-11-20

        ## Fire TV / Android TV
        ### Behoben
        - Update-Installation auf Fire OS 5
    """.trimIndent()

    private val all = Changelog.parse(sample)

    @Test
    fun parsesVersionsNewestFirst() {
        assertEquals(listOf("2.7.0", "2.6.4"), all.map { it.version })
        assertEquals("2026-12-10", all[0].date)
        assertEquals("10.12.2026", all[0].displayDate)
        assertEquals(null, Changelog.parseRelease("x", "1.0.0").displayDate)
    }

    @Test
    fun ignoresNonVersionHeadings() {
        assertTrue(all.none { n -> n.devices.values.any { "Noch nicht erschienen" in it.new } })
    }

    @Test
    fun readsSummaryAndDeviceSections() {
        val n = all[0]
        assertEquals("Nach dem Update zeigt die App, was neu ist. Zweite Zeile der Kurzfassung.", n.summary)
        assertEquals(listOf("Was ist neu nach dem Update", "Langer Punkt, der in der nächsten Zeile weitergeht"), n.forDevice(Device.TV).new)
        assertEquals(listOf("Absturz beim Zappen behoben (#12)"), n.forDevice(Device.TV).fixed)
        assertEquals(listOf("Schnellere Suche"), n.forDevice(Device.PC).improved)
        assertEquals(listOf("Untertitel fehlen manchmal"), n.knownIssues)
        assertEquals(listOf("Anna für den Hinweis in #12"), n.thanks)
    }

    @Test
    fun missingDeviceIsEmpty() {
        assertTrue(all[0].forDevice(Device.IPHONE).isEmpty)
    }

    @Test
    fun headingLevelDoesNotMatter() {
        assertEquals(listOf("Update-Installation auf Fire OS 5"), all[1].forDevice(Device.TV).fixed)
    }

    @Test
    fun unknownSectionsAreIgnored() {
        assertTrue(all[0].devices.values.none { "wird ignoriert" in it.new + it.improved + it.fixed })
        assertTrue("wird ignoriert" !in all[0].knownIssues + all[0].thanks)
    }

    @Test
    fun neverThrows() {
        assertEquals(emptyList(), Changelog.parse(""))
        assertEquals(emptyList(), Changelog.parse("### Neu\n- x\n#### \n- \n```\n## 1.2\n"))
        Changelog.parseRelease("", "1.0.0")
    }

    @Test
    fun plainStripsMarkup() {
        assertEquals("Neu: Hilfe für #12", Changelog.plain("**Neu:** [Hilfe](https://x) für #12"))
        assertEquals("Code und kursiv", Changelog.plain("`Code` und _kursiv_"))
    }

    @Test
    fun betweenSkipsAndOrders() {
        assertEquals(listOf("2.7.0", "2.6.4"), Changelog.between(all, after = "2.5.0", upTo = "2.7.0").map { it.version })
        assertEquals(listOf("2.6.4"), Changelog.between(all, after = "2.5.0", upTo = "2.6.4").map { it.version })
        assertEquals(emptyList(), Changelog.between(all, after = "2.7.0", upTo = "2.7.0"))
    }

    @Test
    fun parseReleaseReadsBody() {
        val body = """
            Kurzfassung des Release.

            ### Fire TV / Android TV
            #### Neu
            - Vorschau im Update-Hinweis

            ### PC (Windows/Linux)
            Keine Änderungen – es bleibt bei Version 2.6.3.

            ---
            Installation und Systemvoraussetzungen: [README](https://example.org#installation)
        """.trimIndent()
        val n = Changelog.parseRelease(body, "2.7.0")
        assertEquals("2.7.0", n.version)
        assertEquals("Kurzfassung des Release.", n.summary)
        assertEquals(listOf("Vorschau im Update-Hinweis"), n.forDevice(Device.TV).new)
        assertTrue(n.forDevice(Device.PC).isEmpty)
    }

    @Test
    fun bugfixOnly() {
        assertTrue(all[1].forDevice(Device.TV).isBugfixOnly)
        assertTrue(!all[0].forDevice(Device.TV).isBugfixOnly)
    }

    @Test
    fun updatePlatformMapsToDevice() {
        assertEquals(Device.TV, UpdatePlatform.ANDROID.device())
        assertEquals(Device.PC, UpdatePlatform.WINDOWS.device())
        assertEquals(Device.PC, UpdatePlatform.LINUX.device())
    }

    @Test
    fun malformedVersionHeadingEndsEntry() {
        val entries = Changelog.parse(
            """
            ## 2.7.0 – 2026-12-10
            ### PC (Windows/Linux)
            #### Neu
            - Neu am PC
            ## 2.6.9 – 2026-12-01 (Hotfix)
            ### PC (Windows/Linux)
            #### Behoben
            - Alter Fehler
            """.trimIndent(),
        )
        assertEquals(listOf("2.7.0"), entries.map { it.version })
        assertEquals(DeviceNotes(new = listOf("Neu am PC")), entries[0].forDevice(Device.PC))
    }
}
