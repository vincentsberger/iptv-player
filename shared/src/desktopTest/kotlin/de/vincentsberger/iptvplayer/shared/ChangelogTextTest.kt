package de.vincentsberger.iptvplayer.shared

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/** Die App trägt `CHANGELOG.md` als erzeugte Kotlin-Quelle in sich – Zeichen für Zeichen. */
class ChangelogTextTest {
    @Test
    fun bundledEqualsFile() {
        assertEquals(File("../CHANGELOG.md").readText(), ChangelogText.markdown)
    }
}
