# Staffel-Dropdown und Handlungs-Auszug – Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Serienseite auf TV und PC: Staffelwahl als Dropdown statt Reiterleiste, Handlungs-Auszug unter jeder Folge auch bei Anbietern, die die Handlung nicht unter `plot` liefern.

**Architecture:** Beschriftung der Staffeln und Ersatzfelder der Handlung in `shared` (eine Quelle für beide Oberflächen). TV nutzt das vorhandene Optionsmenü (`OptionsMenu`/`LocalMenu`, gerendert von `TvChrome`), PC ein Material3-`DropdownMenu`.

**Tech Stack:** Kotlin Multiplatform, Compose (androidx tv-material / Compose Desktop Material3), kotlin.test, Compose UI-Tests.

**Spec:** `docs/superpowers/specs/2026-11-29-series-season-dropdown-design.md`

## Global Constraints

- Plattformen: TV ✅ · PC ✅ · iPhone ➖ – `iosUi` wird nicht angefasst, muss aber weiter kompilieren (shared ändert sich).
- Bezeichner englisch, KDoc/Kommentare deutsch, Zeilen bis 160. Commits englisch, ohne Co-Authored-By.
- Farben nur aus `Palette.kt`; Gestaltung nach `.tastemaker/style-lock.md`.
- Texte exakt: Knopf `Staffel N` + Aufklapp-Symbol; Listeneintrag `Staffel N · X Folgen` (bei 1: `· 1 Folge`); nur eine Staffel → Label `Staffel N` ohne Klickaktion.
- Handlung je Folge: `info.plot`, sonst `info.description`, sonst `info.overview` (jeweils getrimmt, leer → nächstes Feld).
- TV: Staffel wechselt nur durch Auswahl im Menü, nie durch Fokus. Auswahl setzt Folgenfokus auf Folge 1. Vorauswahl = Staffel der zuletzt gesehenen Folge (unverändert).
- PC-Auszug `maxLines = 2` (wie TV).

## Review Focus

- Viele Staffeln (≥ 15) im TV-Menü: Liste muss scrollen, die fokussierte (aktuelle) Staffel sichtbar sein → Test in Task 3.
- Zurück im TV-Menü schließt ohne Staffelwechsel, Fokus kehrt auf den Staffel-Knopf zurück → Test in Task 3.
- Handlung nur aus Leerzeichen in `plot`, echte in `description` → `description` gewinnt → Test in Task 1.
- Erneutes Öffnen nach Wechsel zeigt Haken/Fokus auf der neuen Staffel, nicht auf Staffel 1 → Test in Task 3 (`focus`-Index).
- PC: Klick außerhalb schließt das Dropdown ohne Wechsel → Test in Task 2.

---

### Task 1: shared – Handlung-Ersatzfelder und Staffel-Beschriftung

**Files:**
- Modify: `shared/src/commonMain/kotlin/de/vincentsberger/iptvplayer/shared/data/XtreamClient.kt:211`
- Modify: `shared/src/commonMain/kotlin/de/vincentsberger/iptvplayer/shared/MovieDetails.kt` (neue Funktion am Ende)
- Test: `shared/src/commonTest/kotlin/de/vincentsberger/iptvplayer/shared/data/XtreamClientTest.kt`, `shared/src/commonTest/kotlin/de/vincentsberger/iptvplayer/shared/MovieDetailsTest.kt`

**Interfaces:**
- Produces: `fun seasonLabel(season: Season, withCount: Boolean): String` in Paket `de.vincentsberger.iptvplayer.shared`.

- [ ] **Step 1: Failing tests**

```kotlin
// XtreamClientTest, Abschnitt „Folgen-Details“
@Test
fun episodePlotFallsBackToDescriptionAndOverview() = runTest {
    val (c, _) = client("get_series_info" to """{"episodes":{"1":[
        {"id":"1","episode_num":1,"title":"A","info":{"plot":"  ","description":" Aus description. "}},
        {"id":"2","episode_num":2,"title":"B","info":{"overview":"Aus overview."}},
        {"id":"3","episode_num":3,"title":"C","info":{"plot":"P","description":"D","overview":"O"}}
    ]}}""")
    val season = c.seasons(series).single()
    assertEquals(listOf("Aus description.", "Aus overview.", "P"), season.episodes.map { season.details[it.url]?.plot })
}

// MovieDetailsTest
@Test
fun seasonLabelWithAndWithoutCount() {
    val ep = { id: String -> Item(id, id, null, "s", "u$id", Section.SERIES) }
    assertEquals("Staffel 2", seasonLabel(Season("2", listOf(ep("a"))), withCount = false))
    assertEquals("Staffel 2 · 1 Folge", seasonLabel(Season("2", listOf(ep("a"))), withCount = true))
    assertEquals("Staffel 1 · 2 Folgen", seasonLabel(Season("1", listOf(ep("a"), ep("b"))), withCount = true))
}
```

- [ ] **Step 2: Fehlschlag prüfen** – `./gradlew :shared:desktopTest --tests '*XtreamClientTest*' --tests '*MovieDetailsTest*' > /tmp/t.log 2>&1; tail -30 /tmp/t.log` → FAIL (`seasonLabel` unbekannt, Plot `null`).
- [ ] **Step 3: Implementieren** – in `XtreamClient` die drei Felder in Reihenfolge `plot`, `description`, `overview` prüfen, erstes nicht-leeres (getrimmt) nehmen. `seasonLabel` in `MovieDetails.kt` mit KDoc.
- [ ] **Step 4: Grün prüfen** – gleicher Befehl → PASS.
- [ ] **Step 5: Commit** – `git commit -m "Read episode plot from description or overview and add season label"`

### Task 2: PC – Staffel-Dropdown, Auszug 2 Zeilen

**Files:**
- Modify: `desktopApp/src/main/kotlin/de/vincentsberger/iptvplayer/desktop/ui/DetailModal.kt:319-372`
- Test: `desktopApp/src/test/kotlin/de/vincentsberger/iptvplayer/desktop/ui/SeriesDetailTest.kt`

**Interfaces:**
- Consumes: `seasonLabel(season, withCount)` (Task 1).
- Produces: private `@Composable fun SeasonPicker(seasons: List<Season>, index: Int, onSelect: (Int) -> Unit)` in `DetailModal.kt`.

- [ ] **Step 1: Tests anpassen/ergänzen** (Testdaten: Staffel 1 = Pilot, Der Zug; Staffel 2 = Neue Spur)
  - `showsSeasonsAndEpisodesOfTheFirstSeason`: `button("Staffel 1")` existiert, `Staffel 2` ist **nicht** sichtbar (zugeklappt).
  - `switchingSeasonShowsItsEpisodes`: `button("Staffel 1").performClick()` → Einträge `Staffel 1 · 2 Folgen` und `Staffel 2 · 1 Folge` sichtbar → Klick auf `Staffel 2 · 1 Folge` → „Neue Spur“ sichtbar, „Pilot“ nicht, Knopf heißt `Staffel 2`.
  - neu `dismissingDropdownKeepsSeason`: aufklappen, `Escape` drücken (bzw. `pressKey(Key.Escape)` auf dem Fenster) → `Staffel 2 · 1 Folge` weg, „Pilot“ weiter sichtbar.
  - neu `singleSeasonShowsPlainLabel`: Serie mit einer Staffel → Text `Staffel 1` vorhanden, `rule.onAllNodes(hasText("Staffel 1") and hasClickAction())` leer.
- [ ] **Step 2: Fehlschlag prüfen** – `./gradlew :desktopApp:test --tests '*SeriesDetailTest*' > /tmp/t.log 2>&1; tail -30 /tmp/t.log` → FAIL.
- [ ] **Step 3: Implementieren** – `FlowRow` mit `FilterChip`s durch `SeasonPicker` ersetzen: bei `seasons.size == 1` nur `Text(seasonLabel(s, false))`; sonst `OutlinedButton`/Chip im Stil der bisherigen Chips mit `Icons.Rounded.ArrowDropDown` und `handCursor()`, darunter `DropdownMenu` mit `DropdownMenuItem(text = seasonLabel(s, true))`, aktuelle mit `leadingIcon = Check`. Muster: `PlayerScreen.kt:590`. In `EpisodeRow` `maxLines = 3` → `2`.
- [ ] **Step 4: Grün prüfen** – `./gradlew :desktopApp:test > /tmp/t.log 2>&1; tail -30 /tmp/t.log` → PASS (ganze Suite, andere Tests nutzen die Serienansicht evtl. mit).
- [ ] **Step 5: Commit** – `git commit -m "Desktop: pick season from a dropdown"`

### Task 3: TV – Staffel-Knopf mit Optionsmenü

**Files:**
- Modify: `androidApp/src/main/java/de/vincentsberger/iptvplayer/app/ui/TvChrome.kt:177-179, 247-279` (`MenuAction.icon` nullable, `OptionsMenu.focus`, scrollbare Liste)
- Modify: `androidApp/src/main/java/de/vincentsberger/iptvplayer/app/ui/SeriesScreen.kt:103-115, 176-192` (`SeasonChip` entfällt)
- Test: `androidApp/src/androidTest/java/de/vincentsberger/iptvplayer/app/SeriesScreenTest.kt`

**Interfaces:**
- Consumes: `seasonLabel(season, withCount)` (Task 1).
- Produces: `data class MenuAction(val label: String, val icon: ImageVector?, val danger: Boolean = false, val onClick: () -> Unit)`;
  `data class OptionsMenu(val title: String, val subtitle: String? = null, val actions: List<MenuAction>, val focus: Int = 0)`.

- [ ] **Step 1: Tests anpassen/ergänzen** – `show()` rendert künftig `AppTheme { TvChrome { SeriesScreen(vm, series) } }` (sonst erscheint das Menü nicht).
  - `choosingAnotherSeasonSwitchesEpisodes`: Knopf `Staffel 1` per OK öffnen → `Staffel 2 · 1 Folge` wählen (OK) → „Neue Spur“ sichtbar, „Pilot“ nicht.
  - neu `focusOnSeasonButtonDoesNotSwitch`: Fokus auf Knopf `Staffel 1` bringen (▲ von der ersten Folge), nicht drücken → „Pilot“ weiter sichtbar.
  - neu `backClosesSeasonMenuWithoutSwitching`: Menü öffnen, `Key.Back` → kein `menu:`-Knoten mehr, „Pilot“ sichtbar, fokussierter Knoten hat Text `Staffel 1`.
  - neu `reopeningFocusesCurrentSeason`: nach Wechsel auf Staffel 2 erneut öffnen → fokussierter Knoten hat Text `Staffel 2 · 1 Folge`.
  - neu `longSeasonListScrollsToCurrent`: `testAppState()` mit 15 Staffeln je 1 Folge (Hilfsfunktion im Test), Vorauswahl Staffel 15 über `show { it.saveProgress(folgeAusStaffel15, 120_000, 600_000) }` wie im bestehenden Test `jumpsToLastWatchedEpisodeAndResumesThere` → Menü öffnen → `Staffel 15 · 1 Folge` ist `assertIsDisplayed()` und fokussiert.
  - neu `singleSeasonShowsPlainLabel`: wie PC.
- [ ] **Step 2: Kompilieren** – `./gradlew :androidApp:compileDebugAndroidTestKotlin > /tmp/t.log 2>&1; tail -30 /tmp/t.log` → Kompilierfehler bzw. Tests wären rot (Emulator-Lauf erst in Task 4).
- [ ] **Step 3: Implementieren**
  - `TvChrome.kt`: `MenuAction.icon` nullable; `OptionsMenu.focus`; `OptionsDialog` setzt den `FocusRequester` auf Eintrag `menu.focus` und legt die Einträge in eine `Column(Modifier.heightIn(max = 520.dp).verticalScroll(...))`, Kopf und „Zurück“-Hinweis bleiben fest.
  - `SeriesScreen.kt`: `LazyRow` mit `SeasonChip`s → `Row` aus Staffel-Knopf (`TvButton(seasonLabel(season, false), icon = Icons.Rounded.ArrowDropDown, style = Secondary)`, testTag `season:picker`) und bestehendem Download-Knopf. OK setzt `LocalMenu.current.current = OptionsMenu("Staffel wählen", series.name, actions, focus = seasonIndex)`; Einträge `MenuAction(seasonLabel(s, true), if (i == seasonIndex) Icons.Rounded.Check else null) { seasonIndex = i; focusEpisode = 0 }`. Eine Staffel → `Text(seasonLabel(s, false))`. `SeasonChip` löschen.
- [ ] **Step 4: Kompilieren** – `./gradlew :androidApp:compileDebugKotlin :androidApp:compileDebugAndroidTestKotlin > /tmp/t.log 2>&1; tail -30 /tmp/t.log` → BUILD SUCCESSFUL.
- [ ] **Step 5: Commit** – `git commit -m "TV: pick season from the options menu"`

### Task 4: Doku und Gesamtprüfung

**Files:**
- Modify: `docs/PLATTFORMEN.md` (Zeile(n) zur Serienseite/Staffelwahl), `docs/ROADMAP.md` (Punkt streichen, falls vorhanden), Spec-Kopf `**Stand:** … · umgesetzt`.

- [ ] **Step 1: Doku anpassen** – PLATTFORMEN: Staffel-Dropdown TV ✅ PC ✅ iPhone ➖ (Reiter).
- [ ] **Step 2: Gesamtprüfung**
  - `./gradlew :shared:desktopTest :desktopApp:test detekt > /tmp/t.log 2>&1; tail -30 /tmp/t.log` → BUILD SUCCESSFUL.
  - `./gradlew :androidApp:compileDebugKotlin :androidApp:compileDebugAndroidTestKotlin :desktopApp:compileKotlin :iosUi:compileKotlinIosSimulatorArm64 > /tmp/t.log 2>&1; tail -30 /tmp/t.log` → BUILD SUCCESSFUL.
  - Emulator starten, dann `./gradlew :androidApp:connectedDebugAndroidTest > /tmp/t.log 2>&1; tail -40 /tmp/t.log` → alle grün (einmalig, ~3 Min).
- [ ] **Step 3: Commit** – `git commit -m "Document season dropdown"`
