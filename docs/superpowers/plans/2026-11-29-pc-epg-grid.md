# Programmführer-Raster im PC-Player – Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Der PC-Player bekommt bei Live TV ein Programm-Raster (Kategorien + Sender × Sendungen) zum Umschalten, Nachholen und Ansehen von Infos – per Tastatur und Maus.

**Architecture:** Navigationszustand ohne Compose in `shared` (`EpgGridCursor`, auf `EpgGrid`). Darüber ein PC-Zustand (`PlayerGuideState`, Kategorien/Info/Wirkungen, ohne UI testbar) und ein Composable (`PlayerGuide`). `PlayerScreen` leitet Tasten an den Zustand (das Overlay-Fenster bekommt keinen Tastaturfokus), die Maus wirkt direkt im Composable.

**Tech Stack:** Kotlin Multiplatform, Compose Desktop (material3), Compose-Runtime-State in `shared`, JUnit + `createComposeRule` in `desktopApp/src/test`.

**Spec:** `docs/superpowers/specs/2026-11-29-pc-epg-grid-design.md` (verweist auf `docs/superpowers/specs/2026-11-28-epg-grid-design.md`)

## Global Constraints

- Bezeichner englisch, KDoc/Kommentare deutsch, Zeilen bis 160. Commits englisch, **ohne** Co-Authored-By. Branch `feat/pc-epg-grid` (existiert).
- Farben nur aus der PC-Palette/Theme (`Muted`, `Signal`, `Surface1` …), keine neuen `Color(0x…)` außer den vorhandenen Overlay-Schwarztönen.
- Kein zweiter Logik-Stand: Zuschnitt/Zeitanker/Grenzen nur über `EpgGrid`; Laden nur über `requestProgramme`/`releaseProgramme`/`gridProgramme`.
- Raster nur bei Live TV. Fenster 2 h (`EpgGrid.VISIBLE_S`), Zeitverschiebung in halben Stunden (`EpgGrid.SLOT_S`).
- TV-Oberfläche (`androidApp`) bleibt unverändert.
- Schnelle Läufe: `./gradlew :shared:desktopTest :desktopApp:test` (Ausgabe in Datei, Tail lesen).

## Review Focus

- **Esc im Vollbild bei offenem Raster:** schließt nur das Raster; erst das nächste Esc verlässt den Vollbildmodus. → Test in Task 2.
- **Kategorie ohne Sender / Sender ohne Programm:** leere Kategorie zeigt „Keine Sender“ und stürzt nicht ab (Cursor mit 0 Zeilen); Zeile ohne Programm ist eine Zelle „Keine Programmdaten“, Enter schaltet um. → Tests in Task 1 und 3.
- **Laufender Sender nicht in der gewählten Kategorie:** Cursor startet in Zeile 0, nicht bei −1. → Test in Task 1.
- **Programm lädt nach, während die Auswahl steht:** Auswahl bleibt an der Zeitstelle (Anker), springt nicht auf Zelle 0. → Test in Task 1.
- **Ziffern/L bei offenem Raster:** wirken weiter (Senderwahl, letzter Sender) und schließen das Raster nach dem Umschalten nicht ungewollt offen. → Test in Task 2 (Zuordnung) + Handprobe in Task 4.

---

### Task 1: Navigationszustand `EpgGridCursor` in `shared`

**Files:**
- Create: `shared/src/commonMain/kotlin/de/vincentsberger/iptvplayer/shared/EpgGridCursor.kt`
- Modify: `shared/src/commonMain/kotlin/de/vincentsberger/iptvplayer/shared/EpgGrid.kt` (`scrollTo` bekommt `span: Long = VISIBLE_S`)
- Test: `shared/src/commonTest/kotlin/de/vincentsberger/iptvplayer/shared/EpgGridCursorTest.kt`

**Interfaces:**
- Consumes: `EpgGrid.openingStart/leftLimit/rightLimit/cellAt/verticalAnchor/scrollTo`, `GridCell`, `EpgEntry`.
- Produces (Zustand über Compose `mutableStateOf`, damit die UI neu zeichnet):
  ```kotlin
  class EpgGridCursor(now: Long, rowCount: Int, startRow: Int, maxArchiveDays: Int, val span: Long = EpgGrid.VISIBLE_S) {
      val now: Long; val opening: Long; val left: Long
      val right: Long; val row: Int; val anchor: Long; val windowStart: Long   // lesbar, private set
      fun extendRight(programme: List<EpgEntry>)                    // right = max(right, rightLimit)
      fun focusedIndex(cells: List<GridCell>): Int                  // EpgGrid.cellAt(cells, anchor)
      fun moveRow(delta: Int, currentCells: List<GridCell>)         // ▲▼/Seite; klemmt auf 0..rowCount-1, hält Zeitstelle
      fun next(cells: List<GridCell>): Boolean                      // ▶; false = keine weitere Zelle
      fun previous(cells: List<GridCell>): Boolean                  // ◀; false = linke Grenze → Kategorien
      fun shiftTime(slots: Int)                                      // Mausrad: windowStart ± slots·SLOT_S, in [left, right−span]; Anker ins Fenster ziehen
      fun select(row: Int, cell: GridCell)                           // Mausklick
  }
  ```
  `startRow < 0` → 0; `rowCount == 0` → alle Bewegungen tun nichts.

- [ ] **Step 1: Failing tests** (Einträge wie `e(…)` in `EpgGridTest.kt:12`, Ortszeit-Strings):
  - `startsAtPlayingRowAndNow` – `row == startRow`, `anchor == now`, `windowStart == EpgGrid.openingStart(now)`.
  - `negativeStartRowStartsAtZero`, `emptyGridIgnoresMoves` (`rowCount = 0`: `moveRow(1, …)` → `row == 0`, kein Absturz).
  - `moveRowKeepsTimeAnchor` – Zeile 0 Zelle 20:00–21:00 ausgewählt, Zeile 1 hat 19:30–20:30 und 20:30–21:30 → nach `moveRow(1, row0Cells)` liefert `focusedIndex(row1Cells)` die 19:30-Zelle.
  - `nextScrollsWindowAtRightEdge` – Zelle endet hinter `windowStart + span` → `windowStart` rückt vor.
  - `previousAtLeftLimitReturnsFalse` – ohne Archiv, erste Zelle → `false`, Zustand unverändert.
  - `pageMoveClamps` – `moveRow(+10)` bei 5 Zeilen → `row == 4`.
  - `shiftTimeClampsToLimits` – `shiftTime(-5)` ohne Archiv → `windowStart == left`; `shiftTime(+100)` → `windowStart == right - span`.
  - `anchorSurvivesLateProgramme` – Anker 20:15 gesetzt, Zellen der Zeile erst leer (eine Lückenzelle), dann mit Sendungen → `focusedIndex` zeigt die Sendung, die 20:15 überdeckt.
- [ ] **Step 2:** `./gradlew :shared:desktopTest --tests '*EpgGridCursorTest*' > /tmp/claude-1000/c1.log 2>&1; tail -15 /tmp/claude-1000/c1.log` → FAIL (Klasse fehlt).
- [ ] **Step 3:** Implementieren; Logik 1:1 wie `keepTime`/`moveTo` in `androidApp/…/ui/GuideGrid.kt:130-138`. `scrollTo(…, span)` ersetzt intern `VISIBLE_S` durch `span` (bestehende Aufrufer unverändert).
- [ ] **Step 4:** `./gradlew :shared:desktopTest` → alle grün (inkl. `EpgGridTest`).
- [ ] **Step 5: Commit** `Add a shared navigation state for the EPG grid`

### Task 2: Tastenzuordnung (Öffnen + Raster-Tasten)

**Files:**
- Modify: `desktopApp/src/main/kotlin/de/vincentsberger/iptvplayer/desktop/ui/PlayerScreen.kt:621-650` (`PlayerAction`, `playerActionFor`)
- Test: `desktopApp/src/test/kotlin/de/vincentsberger/iptvplayer/desktop/ui/PlayerLogicTest.kt`

**Interfaces:**
- Produces:
  ```kotlin
  // PlayerAction bekommt: Guide
  internal enum class GuideAction { Up, Down, Left, Right, PageUp, PageDown, Ok, Close }
  /** Tasten bei offenem Raster; null = an playerActionFor weiterreichen (Ziffern, L, S, T, I, F, M). */
  internal fun guideActionFor(key: Key): GuideAction?
  ```
  `playerActionFor`: `Key.Enter`/`NumPadEnter` bei Live → `Guide` (statt `Ignore`), `Key.G` bei Live → `Guide`, sonst `null`. `guideActionFor`: Pfeile, PageUp/Down, Enter/NumPadEnter → `Ok`, Escape/Backspace/G → `Close`.

- [ ] **Step 1: Failing tests:** `enterOpensGuideOnlyLive` (live → `Guide`, Film → `TogglePause`), `gOpensGuideOnlyLive` (Film → `null`), `guideKeysMapToGuideActions` (Escape, Backspace, G → `Close`; Enter → `Ok`; PageDown → `PageDown`), `escapeInGuideIsCloseEvenInFullscreen` (`guideActionFor(Key.Escape) == Close` – der Handler fragt `guideActionFor` vor `playerActionFor`), `otherKeysFallThrough` (`Key.S`, `Key.L`, `Key.One` → `null`).
- [ ] **Step 2:** `./gradlew :desktopApp:test --tests '*PlayerLogicTest*'` → FAIL.
- [ ] **Step 3:** Implementieren (nur Zuordnung; `PlayerAction.Guide` im `when` von `PlayerScreen` vorerst `-> Unit`, Verdrahtung in Task 4).
- [ ] **Step 4:** `./gradlew :desktopApp:test --tests '*PlayerLogicTest*'` → PASS.
- [ ] **Step 5: Commit** `Map keys for opening and driving the PC EPG grid`

### Task 3: `PlayerGuideState` und Composable `PlayerGuide`

**Files:**
- Create: `desktopApp/src/main/kotlin/de/vincentsberger/iptvplayer/desktop/ui/PlayerGuideState.kt`
- Create: `desktopApp/src/main/kotlin/de/vincentsberger/iptvplayer/desktop/ui/PlayerGuide.kt`
- Test: `desktopApp/src/test/kotlin/de/vincentsberger/iptvplayer/desktop/ui/PlayerGuideStateTest.kt`, `…/PlayerGuideTest.kt`

**Interfaces:**
- Consumes: `EpgGridCursor` (Task 1), `GuideAction` (Task 2), `AppState.liveChannelsOf/gridProgramme/requestProgramme/releaseProgramme/requestEpg/canCatchUp/toggleFavorite/localNow`, `EpgGrid.cells/airing/seconds/timeLabel`, `WithContextMenu`, `favoriteMenuLabel`.
- Produces:
  ```kotlin
  sealed interface GuideEffect {
      data class Switch(val list: List<Item>, val index: Int) : GuideEffect
      data class CatchUp(val channel: Item, val entry: EpgEntry) : GuideEffect
      data object Close : GuideEffect
  }
  class PlayerGuideState(app: AppState, playing: Item, startCategory: String) {
      val categories: List<Category>        // Zuletzt gesehen (falls Live-Verlauf) / Favoriten / Alle Sender + Anbieter-Kategorien
      val category: String                   // Start: playing.categoryId falls vorhanden, sonst startCategory
      val channels: List<Item>               // app.liveChannelsOf(category)
      val cursor: EpgGridCursor              // neu bei Kategoriewechsel; startRow = Index des laufenden Senders
      val inCategories: Boolean
      val info: Pair<Item, EpgEntry>?
      fun cellsOf(row: Int): List<GridCell>  // EpgGrid.cells(gridProgramme(ch).orEmpty(), cursor.left, cursor.right)
      fun selectCategory(id: String)
      fun onKey(action: GuideAction): GuideEffect?
      fun clickCell(row: Int, cell: GridCell): GuideEffect?
      fun clickHead(row: Int): GuideEffect   // Switch
      fun okLabel(): String                  // „Umschalten“ / „Abspielen“ / „Infos“
  }
  @Composable fun PlayerGuide(state: PlayerGuideState, app: AppState, playing: Item, onEffect: (GuideEffect) -> Unit, modifier: Modifier = Modifier)
  ```
  Regeln für `onKey` (wie TV `ok()`/`infoOk()` in `GuideGrid.kt:140-158`): Info offen → `Close` schließt nur die Karte, `Ok` führt die Karten-Aktion aus, Pfeile ruhen. In den Kategorien: ▲▼ wechselt die Kategorie, ▶/`Ok` zurück ins Raster. Im Raster: ◀ an der linken Grenze → `inCategories = true`; `PageUp/Down` = `moveRow(∓ 8)`; `Ok`: läuft/keine Sendung → `Switch(channels, row)`, vergangen + `canCatchUp` → `CatchUp`, sonst Info. `Close` ohne Info → `GuideEffect.Close`.
  Composable: Kopfzeile Uhrzeiten (halbstündlich, `EpgGrid.timeLabel`), „Jetzt“-Linie, Senderkopf (Nummer, Name, Stern, ▶ beim laufenden), Zellen proportional, abgedunkelt wenn vergangen ohne Archiv, „Programm wird geladen …“ / „Keine Programmdaten“, Info-Karte mittig. Maus: Klick Zelle → `clickCell`, Klick Kopf → `clickHead`, Rechtsklick → `WithContextMenu(listOf("Umschalten", favoriteMenuLabel(fav)))`, Mausrad → `moveRow(±1)`, Shift+Rad/waagerecht → `shiftTime(±1)`, Hover = Hand-Cursor + Hervorhebung ohne Auswahl. Laden wie `GuideGrid.kt:197-205` (`request`/`release` je Zeile, `extendRight`, leer → `requestEpg`). Test-Tags: `guide`, `guide:category:<id>`, `guide:row:<i>`, `guide:head:<i>`, `guide:cell:<row>:<i>`, `guide:info`.

- [ ] **Step 1: Failing tests `PlayerGuideStateTest`** (`testAppState(http = SampleData.http(mapOf("get_simple_data_table" to …)))`, Format wie in `shared/…/state/EpgStoreTest.kt`; `now` per `testAppState(now = …, localTime = …)` passend zu den Sendungen):
  - `startsInPlayingChannelsCategory` – laufend „Sport1“ (Kategorie „2“) → `category == "2"`, `cursor.row == 0`.
  - `playingOutsideCategoryStartsAtRowZero` – `startCategory = LIVE_FAV`, laufender Sender ohne gültige Kategorie → `cursor.row == 0`.
  - `okOnNowCellSwitches` → `GuideEffect.Switch(channels, row)`.
  - `okOnFutureCellOpensInfoAndCloseClosesOnlyInfo` – `Ok` → `info != null`, Effekt `null`; `Close` → `info == null`, Effekt `null`; nochmal `Close` → `GuideEffect.Close`.
  - `okOnRowWithoutProgrammeSwitches` – Sender ohne Programm → `Switch`.
  - `leftAtLimitEntersCategoriesAndDownChangesCategory` – `Left` → `inCategories`; `Down` → nächste Kategorie, Cursor neu; `Right` → zurück ins Raster.
  - `emptyCategoryDoesNotCrash` – `selectCategory(LIVE_FAV)` ohne Favoriten → `channels` leer, `onKey(Ok) == null`.
  - `clickHeadSwitches` – `clickHead(1) == Switch(channels, 1)`.
- [ ] **Step 2:** `./gradlew :desktopApp:test --tests '*PlayerGuideStateTest*'` → FAIL.
- [ ] **Step 3:** `PlayerGuideState` implementieren.
- [ ] **Step 4:** `./gradlew :desktopApp:test --tests '*PlayerGuideStateTest*'` → PASS.
- [ ] **Step 5: Failing tests `PlayerGuideTest`** (`createComposeRule`, Stil wie `LiveListTest`): `clickOnCellOfOtherChannelSwitches` (Klick `guide:cell:1:0` bei laufender Sendung → `onEffect` bekommt `Switch(_, 1)`), `clickOnHeadSwitches`, `noProgrammeRowShowsPlaceholder` (Text „Keine Programmdaten“), `emptyCategoryShowsKeineSender`, `clickOnCategorySelectsIt`.
- [ ] **Step 6:** FAIL prüfen, `PlayerGuide` implementieren, `./gradlew :desktopApp:test` → alle grün.
- [ ] **Step 7: Commit** `Add the PC EPG grid view and its state`

### Task 4: Im Player verdrahten

**Files:**
- Modify: `desktopApp/src/main/kotlin/de/vincentsberger/iptvplayer/desktop/ui/PlayerScreen.kt` (Zustand ~Zeile 163, Tasten-Handler ~472-500, Overlays ~276-330, Bedienleiste ~442)

**Interfaces:**
- Consumes: `PlayerGuideState`, `PlayerGuide`, `GuideEffect` (Task 3), `guideActionFor`, `PlayerAction.Guide` (Task 2), `c.switchTo/openList`, `app.playCatchup`.

- [ ] **Step 1:** `var guide by remember { mutableStateOf<PlayerGuideState?>(null) }`; öffnen = `PlayerGuideState(app, item, app.liveCategory)`, schließen = `null`. Effekte: `Switch(list, i)` → `guide = null; if (list == c.items) c.switchTo(i) else c.openList(list, i)`; `CatchUp` → `guide = null; app.playCatchup(ch, entry)`; `Close` → `guide = null`. Beim Verlassen von Live (`!isLive`) schließen.
- [ ] **Step 2:** Tasten-Handler: ist `guide != null`, zuerst `guideActionFor(ev.key)` → `guide.onKey(…)` + Effekt ausführen, `true`; sonst normal weiter (Ziffern, L, S, T, I, F, M). `PlayerAction.Guide` → öffnen/schließen (umschalten).
- [ ] **Step 3:** Bedienleiste: `CtrlButton(Icons.Rounded.CalendarViewWeek, "Programm", "G")` nur bei Live, neben „Ton & Untertitel“. Overlays: bei offenem Raster `PlayerGuide(…)` unten, `Modifier.align(BottomCenter).fillMaxWidth().fillMaxHeight(2f / 3f)` mit `Color(0xCC000000)`-Hintergrund wie die übrigen Einblendungen; Klick auf die freie Fläche darüber → schließen; Leiste, Zapp-Karte, Pause-Info und Mauszeiger-Ausblenden ruhen, solange offen.
- [ ] **Step 4:** `./gradlew :desktopApp:test :desktopApp:compileKotlin > /tmp/claude-1000/c4.log 2>&1; tail -5 /tmp/claude-1000/c4.log` → BUILD SUCCESSFUL.
- [ ] **Step 5: Handprobe** mit Demo-Server (`cd tools/demo-server && python3 demo_server.py 8099`, `demo`/`demo`) und `./gradlew :desktopApp:run`, **beide Videomodi** (Einstellung „kompatibel“ an/aus): Enter/G/Knopf öffnen; ▲▼◀▶, Bild↑↓; Enter schaltet um und schließt; Archiv-Sendung spielt nach; Infokarte; Esc im Vollbild schließt erst das Raster; Ziffern + L wirken; Mausklick/-rad/Shift+Rad; **Rechtsklick-Menü im nativen Modus** (Overlay-Fenster ohne Fokus). Geht das Menü dort nicht: Ruling + Umbau auf `DropdownMenu` an der Klickstelle (sekundäre Maustaste über `onPointerEvent`). Die Handprobe braucht Bildschirm und Maus – ohne die User fragen.
- [ ] **Step 6: Commit** `Open the EPG grid in the PC player`

### Task 5: Doku und Abschluss

**Files:** `docs/PLATTFORMEN.md`, `docs/ROADMAP.md`, `docs/superpowers/specs/2026-11-29-pc-epg-grid-design.md`, `desktopApp/src/main/kotlin/de/vincentsberger/iptvplayer/desktop/ui/GlobalKeys.kt:66-85` (`shortcutHelp`, Gruppe Player: `"Enter / G" to "Programm (Live)"` ergänzen; `ShortcutHelpTest` ggf. anpassen).

- [ ] **Step 1:** `PLATTFORMEN.md`: „Programmführer als Raster“ PC ✅ (Notiz: „PC: im Player, Enter/G“), „Senderliste im Player“ PC ✅; Stand-Zeile. `ROADMAP.md`: Punkt „Programmführer als Raster für PC und iPhone“ → nur noch iPhone; unter „Technik (intern)“: „TV-Raster (`GuideGrid.kt`) auf `EpgGridCursor` umstellen“. Spec-Stand → „umgesetzt“.
- [ ] **Step 2:** `./gradlew :shared:desktopTest :desktopApp:test detekt > /tmp/claude-1000/c5.log 2>&1; tail -5 /tmp/claude-1000/c5.log` → BUILD SUCCESSFUL, keine neuen detekt-Befunde.
- [ ] **Step 3:** `./gradlew :androidApp:compileDebugKotlin :iosUi:compileKotlinIosSimulatorArm64 > /tmp/claude-1000/c6.log 2>&1; tail -3 /tmp/claude-1000/c6.log` → BUILD SUCCESSFUL (`shared`-Änderung bricht TV/iPhone nicht).
- [ ] **Step 4: Commit** `Document the PC EPG grid`
