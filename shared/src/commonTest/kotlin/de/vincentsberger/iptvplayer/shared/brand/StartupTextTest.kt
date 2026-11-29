package de.vincentsberger.iptvplayer.shared.brand

import de.vincentsberger.iptvplayer.shared.SectionState
import de.vincentsberger.iptvplayer.shared.data.LoadPhase
import de.vincentsberger.iptvplayer.shared.data.Section
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Ladeschritt je Bereich und Überschrift beim Start. */
class StartupTextTest {
    private val loading = SectionState(loading = true)
    private val done = SectionState()
    private val failed = SectionState(error = "x")

    @Test
    fun loadStepStates() {
        assertEquals(LoadStep.WAITING, loadStep(null, active = false))
        assertEquals(LoadStep.LOADING, loadStep(null, active = true))
        assertEquals(LoadStep.LOADING, loadStep(loading, active = false))
        assertEquals(LoadStep.DONE, loadStep(done, active = false))
        assertEquals(LoadStep.FAILED, loadStep(failed, active = false))
    }

    @Test
    fun headlineFollowsFirstOpenSection() {
        assertEquals("Sender werden gesucht", loadingHeadline(mapOf(Section.LIVE to loading)))
        assertEquals("Filme werden gesucht", loadingHeadline(mapOf(Section.LIVE to done, Section.MOVIES to loading)))
        assertEquals("Serien werden gesucht", loadingHeadline(mapOf(Section.LIVE to done, Section.MOVIES to done, Section.SERIES to null)))
    }

    @Test
    fun failedSectionIsNotLoadingAndHeadlineMovesOn() {
        assertEquals("Filme werden gesucht", loadingHeadline(mapOf(Section.LIVE to failed, Section.MOVIES to loading)))
    }

    @Test
    fun headlineKeepsLastWhenNothingOpen() {
        assertNull(loadingHeadline(Section.entries.associateWith { done }))
    }

    @Test
    fun phaseTexts() {
        assertEquals("Kategorien werden abgerufen …", loadPhaseText(LoadPhase.Categories))
        assertEquals("12.400 Einträge empfangen …", loadPhaseText(LoadPhase.Receiving(12_400, wholePlaylist = false)))
        assertEquals("Playlist wird empfangen · 34.000 Einträge …", loadPhaseText(LoadPhase.Receiving(34_000, wholePlaylist = true)))
        assertEquals("Aus dem Zwischenspeicher …", loadPhaseText(LoadPhase.FromCache))
        assertEquals("Wird aufbereitet …", loadPhaseText(LoadPhase.Preparing))
    }

    @Test
    fun sectionStatusPerStep() {
        assertEquals("wartet", sectionStatusText(LoadStep.WAITING, null, 0, Section.MOVIES))
        assertEquals("wird geladen …", sectionStatusText(LoadStep.LOADING, null, 0, Section.MOVIES))
        assertEquals("Wird aufbereitet …", sectionStatusText(LoadStep.LOADING, SectionState(loading = true, progress = LoadPhase.Preparing), 0, Section.MOVIES))
        assertEquals("8.214 Sender", sectionStatusText(LoadStep.DONE, done, 8_214, Section.LIVE))
        assertEquals("Fehler", sectionStatusText(LoadStep.FAILED, failed, 0, Section.LIVE))
    }

    @Test
    fun headlineFollowsTheSectionThatIsReallyLoading() {
        // Zuletzt war „Filme“ offen: Filme holen sich den Abruf zuerst, Live TV wartet noch.
        val sections = mapOf(Section.LIVE to loading, Section.MOVIES to SectionState(loading = true, progress = LoadPhase.Categories))
        assertEquals("Filme werden gesucht", loadingHeadline(sections))
    }
}
