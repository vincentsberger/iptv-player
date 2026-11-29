# Ladebildschirm mit Zwischenständen – Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans. Steps use checkbox (`- [ ]`) syntax.

**Goal:** TV/PC zeigen beim Laden je Bereich den Schritt mit Zähler; jeder Spinner hat einen Text.
**Architecture:** Parser zählen → `Repository.load(progress)` → `AppState` (gedrosselt) → `SectionState.progress` → Texte in shared → Oberflächen.
**Spec:** `docs/superpowers/specs/2026-11-29-loading-progress-design.md`

## Global Constraints

- Texte exakt wie in der Spec. Zahlen mit `formatCount` (Tausenderpunkt).
- Drossel 250 ms; Phasenwechsel sofort. Schreiben nur bei `repo === r` und `loading`.
- iosUi muss kompilieren; `LogoLoader`-Signatur dort unverändert.

## Review Focus

- Anbieterwechsel während des Ladens → kein Fortschritt des alten Anbieters → Test Task 1.
- Zwischenspeicher-Start → nur `FromCache`, kein `Receiving` → Test Task 1.
- Fehler beim Laden → Zeile „Fehler“, kein hängender Zwischenstand → Test Task 1 (`progress == null` nach Fehler).
- Sehr große Listen → Aktualisierung gedrosselt → Test Task 1 (Drossel).

---

### Task 1: shared – Phasen, Zählen, Drossel, Texte
**Files:** neu `shared/…/data/LoadPhase.kt`; `XtreamClient.parseItems(…, onCount)`, `M3uParser.parse(…, onCount)`, `Repository.load(…, progress)`, `AppState.load/loadSection`, `SectionState`, `brand/StartupText.kt`; Tests `shared/src/commonTest/…/data/LoadProgressTest.kt`, `…/brand/StartupTextTest.kt` (anlegen/erweitern).
**Produces:** `sealed interface LoadPhase { data object Categories; data class Receiving(val count: Int, val wholePlaylist: Boolean); data object FromCache; data object Preparing }`; `SectionState.progress: LoadPhase?`; `class ProgressGate(intervalMs: Long) { fun pass(now: Long, phase: LoadPhase): Boolean }`; `fun loadPhaseText(p: LoadPhase): String`; `fun sectionStatusText(step: LoadStep, raw: SectionState?, doneCount: Int, s: Section): String`.
- [ ] Tests: Xtream-Netz → Phasen beginnen mit `Categories`, enthalten `Receiving`, letzte `Receiving.count` = Anzahl Einträge; Zwischenspeicher → genau `[FromCache]`; M3U → `Receiving(_, wholePlaylist = true)`. Drossel: gleiche Phase innerhalb 250 ms → false, Phasenwechsel → true, nach 250 ms → true. Texte exakt. AppState: nach Laden `progress == null`; nach Fehler `progress == null`.
- [ ] RED → umsetzen (Parser melden alle 500 Einträge und am Ende; `Preparing` setzt AppState vor `collapseDuplicates`) → GREEN → Commit `Report loading phases and counts per section`.

### Task 2: PC – Ladebildschirm, Pflichttexte
**Files:** `desktopApp/…/ui/Components.kt:365,705`, `Logo.kt:61,171`, `Skeletons.kt:83`, `HomeScreen.kt:1109`; Test `desktopApp/src/test/…/ui/LogoTest.kt`/`SettingsFavoritesLoadingTest.kt` anpassen, neu `PlaylistLoadingProgressTest.kt`.
- [ ] Test: Ladebildschirm mit `sections` = LIVE fertig (3 Einträge), MOVIES `Receiving(12400,false)`, SERIES null → Texte „3 Sender“, „12.400 Einträge empfangen …“, „wartet“, „Gesamt“ und „33 %“.
- [ ] `Loading(text)` ohne Vorgabe; `LogoLoader(size, label: String?)` ohne Vorgabe; `Spinner(label: String?, …)`; Player-Logo „Stream wird geladen …“, Puffern „Puffert …“ (sichtbarer Text, nicht nur contentDescription).
- [ ] GREEN, `:desktopApp:test` → Commit `Desktop: loading screen with per-section progress, labels under spinners`.

### Task 3: TV – Ladebildschirm, Pflichttexte
**Files:** `androidApp/…/ui/Components.kt:433,733`, `Logo.kt:116,146`, `PlayerScreen.kt:398`, `SeriesScreen.kt:104`, `BrowseScreens.kt:299`, `LoginScreen.kt:190`; Test `androidApp/src/androidTest/…/LoadingScreenTest.kt`.
- [ ] Test wie PC (Texte), plus Player-Spinner-Text, Serien-Spinner-Text.
- [ ] Umsetzen wie PC; `Spinner(label: String?, size)`.
- [ ] Kompilieren → Commit `TV: loading screen with per-section progress, labels under spinners`.

### Task 4: Doku und Gesamtprüfung
- [ ] PLATTFORMEN-Zeile „Ladebildschirm mit Zwischenständen“; Spec `umgesetzt`.
- [ ] shared/desktop/detekt/compile-all inkl. iOS, `connectedDebugAndroidTest` → Commit `Document loading progress`.
