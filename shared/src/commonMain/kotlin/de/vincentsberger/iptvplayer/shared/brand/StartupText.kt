package de.vincentsberger.iptvplayer.shared.brand

import de.vincentsberger.iptvplayer.shared.SectionState
import de.vincentsberger.iptvplayer.shared.data.Section
import de.vincentsberger.iptvplayer.shared.countLabel
import de.vincentsberger.iptvplayer.shared.formatCount
import de.vincentsberger.iptvplayer.shared.data.LoadPhase

/** Ladeschritt eines Bereichs; [active] = erster noch nicht fertiger Bereich (lädt, auch wenn sein Zustand noch fehlt). */
fun loadStep(raw: SectionState?, active: Boolean): LoadStep = when {
    raw == null -> if (active) LoadStep.LOADING else LoadStep.WAITING
    raw.loading -> LoadStep.LOADING
    raw.error != null -> LoadStep.FAILED
    else -> LoadStep.DONE
}

/** Überschrift für den ersten noch offenen Bereich (LIVE, MOVIES, SERIES); `null` = nichts offen, die UI behält die letzte. */
fun loadingHeadline(sections: Map<Section, SectionState?>): String? {
    // Der Bereich, der wirklich gerade lädt (meldet Zwischenstände) – sonst der erste noch offene.
    val open = Section.entries.firstOrNull { s -> sections[s]?.let { it.loading && it.progress != null } == true }
        ?: Section.entries.firstOrNull { s -> sections[s].let { it == null || it.loading } } ?: return null
    return when (open) {
        Section.LIVE -> "Sender werden gesucht"
        Section.MOVIES -> "Filme werden gesucht"
        Section.SERIES -> "Serien werden gesucht"
    }
}

/** Text zu einem Ladeschritt: „Kategorien werden abgerufen …“, „12.400 Einträge empfangen …“ usw. */
fun loadPhaseText(p: LoadPhase): String = when (p) {
    LoadPhase.Categories -> "Kategorien werden abgerufen …"
    is LoadPhase.Receiving ->
        if (p.wholePlaylist) "Playlist wird empfangen · ${formatCount(p.count)} Einträge …" else "${formatCount(p.count)} Einträge empfangen …"
    LoadPhase.FromCache -> "Aus dem Zwischenspeicher …"
    LoadPhase.Preparing -> "Wird aufbereitet …"
}

/** Zustand einer Bereichszeile im Ladebildschirm; [doneCount] = Einträge des fertigen Bereichs. */
fun sectionStatusText(step: LoadStep, raw: SectionState?, doneCount: Int, s: Section): String = when (step) {
    LoadStep.WAITING -> "wartet"
    LoadStep.LOADING -> raw?.progress?.let(::loadPhaseText) ?: "wird geladen …"
    LoadStep.DONE -> "${formatCount(doneCount)} ${countLabel(s)}"
    LoadStep.FAILED -> "Fehler"
}

/** Gesamtstand beim Start: Anteil der fertigen Bereiche (0..1). */
fun overallProgress(sections: Map<Section, SectionState?>): Float =
    Section.entries.count { sections[it]?.loading == false }.toFloat() / Section.entries.size
