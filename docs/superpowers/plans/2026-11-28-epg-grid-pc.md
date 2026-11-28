# Programmführer als Raster am PC – Umsetzungsplan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Die Live-TV-Seite der PC-App lässt sich von der Senderliste auf ein EPG-Raster umschalten, bedienbar mit Maus, Touchpad und Tastatur.

**Architecture:** Neue Datei `desktopApp/…/ui/LiveGrid.kt` rendert das Raster über die vorhandene Logik `shared/…/EpgGrid.kt`
und die Warteschlange im `EpgStore` (`requestProgramme`/`releaseProgramme`/`gridProgramme`). `LiveScreen` in
`HomeScreen.kt` bekommt den Umschalter und tauscht im Raster-Modus Senderliste + Info-Spalte gegen `LiveGrid`. Die
Zeitleiste scrollt fließend (feste dp je Minute); Tastatur-Sprünge nutzen `EpgGrid.scrollTo` mit der sichtbaren Breite.

**Tech Stack:** Kotlin Multiplatform, Compose Desktop, kotlin.test, `createComposeRule` (desktop UI-Tests).

**Spec:** `docs/superpowers/specs/2026-11-28-epg-grid-pc-design.md` (TV-Vorbild: `2026-11-28-epg-grid-design.md`, Code `androidApp/…/ui/GuideGrid.kt`)

## Global Constraints

- Bezeichner englisch, KDoc/Kommentare deutsch, Zeilen bis 160. Commits englisch, ohne Co-Authored-By.
- Farben nur aus `shared/…/Palette.kt` (in desktopApp über die vorhandenen Aliase wie `Surface1`, `Surface2`, `Muted`, `Signal`, `TextColor`); Bernstein (`Signal`) nur für Auswahl/„Live“/Fortschritt.
- Zeiten nur über `epgSeconds`/`EpgGrid.seconds(app.localNow())` – nie über Timestamps.
- Keine Änderung am Verhalten des TV: `EpgGrid.scrollTo` bleibt ohne neuen Parameter aufrufbar mit identischem Ergebnis.
- Ohne gespeicherte Wahl zeigt die Live-TV-Seite die **Liste**.
- detekt: neue Befunde beheben, nicht in die Baseline.

## Review Focus

- **„Alle Sender“ mit sehr vielen Sendern:** nur sichtbare Zeilen + Vorrat fordern Programm an; verlassene Zeilen geben frei → Test `onlyVisibleRowsLoadProgramme` (Task 2).
- **Fenster wird schmaler/breiter:** Fensterbeginn bleibt in `[left, right − sichtbar]` → `EpgGrid.clampWindow` + Tests (Task 1).
- **Kategoriewechsel im Raster:** Fenster springt auf den Öffnungsbeginn, Auswahl auf die laufende Sendung der ersten Zeile → Test `categorySwitchResetsToNow` (Task 2).
- **Auswahl aus dem Bild gescrollt, dann Pfeiltaste:** geht von der Auswahl aus, Ansicht rückt zurück → Test `keyAfterScrollingAwayStartsAtSelection` (Task 3).
- **Leere Kategorie / Filter ohne Treffer im Raster-Modus:** derselbe Leerzustand wie in der Liste, kein Absturz → Test `emptyCategoryShowsEmptyView` (Task 2).

---

### Task 1: Gemeinsame Logik – sichtbare Breite und gespeicherte Ansicht

**Files:**
- Modify: `shared/src/commonMain/kotlin/de/vincentsberger/iptvplayer/shared/EpgGrid.kt`
- Modify: `shared/src/commonMain/kotlin/de/vincentsberger/iptvplayer/shared/data/Storage.kt` (neben `sortAz`, ~Z. 160)
- Modify: `shared/src/commonMain/kotlin/de/vincentsberger/iptvplayer/shared/state/SettingsStore.kt` (Interface `Settings` + `SettingsStore`)
- Test: `shared/src/commonTest/kotlin/de/vincentsberger/iptvplayer/shared/EpgGridTest.kt`, neu `shared/src/commonTest/kotlin/de/vincentsberger/iptvplayer/shared/LiveGridSettingTest.kt`

**Interfaces:**
- Produces: `EpgGrid.scrollTo(windowStart: Long, cell: GridCell, left: Long, right: Long, visible: Long = VISIBLE_S): Long`
- Produces: `EpgGrid.clampWindow(start: Long, left: Long, right: Long, visible: Long): Long` = `start.coerceIn(left, maxOf(left, right - visible))`; `scrollTo` nutzt es intern.
- Produces: `Settings.liveGrid: Boolean` (Storage-Schlüssel `"liveGrid"`, `"1"`/null wie `sortAz`), über `AppState` erreichbar (Delegation `Settings by settings` – prüfen, dass es ohne weitere Änderung durchgereicht wird).

- [ ] **Step 1: Failing tests in `EpgGridTest`** (Helfer `s()` vorhanden)

```kotlin
@Test fun scrollToUsesGivenVisibleWidth() =   // 4 h sichtbar: Zelle bis 23:00 passt ab 20:00 schon
    assertEquals(s("20:00"), EpgGrid.scrollTo(s("20:00"), GridCell(null, s("22:15"), s("23:00")), s("20:00"), s("23:30"), visible = 4 * 3600))

@Test fun scrollToFollowsCellPastRightEdgeOfGivenWidth() =   // 1 h sichtbar
    assertEquals(s("21:30"), EpgGrid.scrollTo(s("20:00"), GridCell(null, s("21:45"), s("22:15")), s("20:00"), s("23:30"), visible = 3600))

@Test fun clampWindowKeepsInsideLimits() {
    assertEquals(s("20:00"), EpgGrid.clampWindow(s("19:00"), s("20:00"), s("23:00"), 3600))
    assertEquals(s("22:00"), EpgGrid.clampWindow(s("22:40"), s("20:00"), s("23:00"), 3600))
    assertEquals(s("20:00"), EpgGrid.clampWindow(s("21:00"), s("20:00"), s("21:00"), 4 * 3600)) // breiter als Daten
}
```

`LiveGridSettingTest.offByDefaultAndRemembered` im Stil von `CompatibleVideoSettingTest`: Vorgabe `false`, nach `= true` in neuem `SettingsStore(Storage(kv), …)` `true`.

- [ ] **Step 2: Rot sehen** – `./gradlew :shared:desktopTest --tests '*EpgGridTest' --tests '*LiveGridSettingTest'` → Kompilierfehler (`visible`, `clampWindow`, `liveGrid` fehlen).
- [ ] **Step 3: Implementieren** – Parameter `visible` in `scrollTo` statt `VISIBLE_S` an beiden Stellen; `clampWindow`; `Storage.liveGrid`, `Settings.liveGrid` mit `mutableStateOf` wie `sortAz`. KDoc deutsch.
- [ ] **Step 4: Grün** – `./gradlew :shared:desktopTest` → alle grün (bestehende `scrollTo`-Tests unverändert).
- [ ] **Step 5: Commit** – `git commit -m "Let the EPG grid scroll for any visible width and remember the live view choice"`

### Task 2: Raster auf der Live-TV-Seite (Anzeige, Maus, Umschalter, Info-Leiste)

**Files:**
- Create: `desktopApp/src/main/kotlin/de/vincentsberger/iptvplayer/desktop/ui/LiveGrid.kt`
- Modify: `desktopApp/src/main/kotlin/de/vincentsberger/iptvplayer/desktop/ui/HomeScreen.kt` (`LiveScreen`, ~Z. 426–580)
- Test: neu `desktopApp/src/test/kotlin/de/vincentsberger/iptvplayer/desktop/ui/LiveGridTest.kt`

**Interfaces:**
- Consumes: Task 1 (`scrollTo(…, visible)`, `clampWindow`, `app.liveGrid`); `app.requestProgramme/releaseProgramme/gridProgramme/canCatchUp/playCatchup/open/localNow`, `EpgGrid.*`.
- Produces:
  ```kotlin
  @Composable
  internal fun LiveGrid(
      app: AppState, channels: List<Item>, all: List<Item>,   // all = für channelNumberOf
      state: LiveGridState, onPlay: (Int) -> Unit, modifier: Modifier = Modifier,
  )
  /** Zustand des Rasters, von LiveScreen gehalten, damit dessen Tastatur-Handler (Task 3) ihn bewegen kann. */
  @Stable internal class LiveGridState { var row: Int; var anchor: Long; var windowStart: Long; var visibleS: Long; var preview: Pair<Int, GridCell>? }
  @Composable internal fun rememberLiveGridState(categoryKey: Any, now: Long): LiveGridState  // neu bei Kategoriewechsel
  ```
- Test-Tags: `live-view-toggle`, `grid-cell:<Sendertitel>:<Sendungstitel>` (z. B. `grid-cell:ZDF:Film`), `grid-selected` (zusätzliche Semantik der ausgewählten Zelle oder als Tag), `grid-info`, `grid-now`.

Verhalten nach Spec, Abschnitte „Aufbau“, „Maus und Touchpad“, „Info-Leiste“. Festlegungen:
- Breite je Minute `GRID_DP_PER_MIN = 6.dp` (≈ 2,7 h bei 1000 dp Rasterbreite); `visibleS` aus der gemessenen Breite (`onSizeChanged`) minus Sender-Kopf; bei Änderung `windowStart = clampWindow(...)`.
- Zeilen als `LazyColumn`; je Zeile `DisposableEffect(ch.url) { app.requestProgramme(ch); onDispose { app.releaseProgramme(ch) } }`, Vorrat ±5 Zeilen über `listState.layoutInfo` wie in `GuideGrid`.
- Zellen: `remember(programme, left, right) { EpgGrid.cells(programme, left, right) }` einmal je Zeile über das ganze Raster, gezeichnet mit `offset` relativ zu `windowStart` und abgeschnitten (`clipToBounds`) – Scrollen ändert nur `windowStart`, keine neue Zellberechnung.
- Shift+Mausrad / horizontale Scroll-Delta: `onPointerEvent(PointerEventType.Scroll)` → `windowStart = clampWindow(windowStart + delta·Sekunden je dp, …)`; vertikal ohne Shift an die `LazyColumn` durchreichen.
- Klick-Regeln: laufend oder Lücke/keine Daten → `onPlay(i)`; vergangen + `canCatchUp` → `app.playCatchup(ch, entry)`; sonst nur auswählen.
- Info-Leiste zeigt `preview ?: Auswahl` (Verweilen `LIVE_PREVIEW_DELAY_MS`, `keyboardLast`-Regel wie in `LiveScreen`).
- Umschalter: zwei kleine Segmente „Liste“ / „Raster“ links vom Suchfeld, schreibt `app.liveGrid`; Knopf „Jetzt“ nur im Raster-Modus → `windowStart = openingStart(now)`.
- `rightLimit` nur über geladene Zeilen (wie `GuideGrid`); `leftLimit` über `channels.maxOf { archiveDays }`.
- „Jetzt“ neu lesen: `localNow()` einmal pro Minute (`LaunchedEffect` mit `delay(60_000)`), damit Jetzt-Linie und Einordnung mitlaufen.

- [ ] **Step 1: Failing tests in `LiveGridTest`** – Aufbau wie `ChannelGuideTest` (TV): `FakeHttp`-Lambda mit `get_live_streams` (3 Sender Kategorie „1“, `epg_channel_id` gesetzt, Sender 3 `tv_archive=1`, `tv_archive_duration=3`), `get_simple_data_table` je `stream_id` (Base64-Titel), `testAppState(http, localTime = { "2026-11-28 20:10:00" })`, `app.liveGrid = true`, `app.selectTab(Tab.LIVE)`, `rule.setContent { AppTheme { HomeScreen(app) } }`. Programme: 1 „Tagesschau“ 20:00–20:15, „Krimi“ 20:15–21:45 · 2 „Show“ 19:30–20:45, „Film“ 20:45–22:30 · 3 „Alt“ 19:00–20:00 (Archiv), „Neu“ 20:00–21:00 · 4. Sender ohne Programm.

```kotlin
@Test fun listIsDefaultAndToggleIsRemembered()    // ohne liveGrid=true: „Liste“ aktiv; Klick „Raster“ → app.liveGrid == true, grid-cell sichtbar
@Test fun clickOnRunningShowPlaysChannel()        // Klick grid-cell:Das Erste:Tagesschau → app.screen is Screen.Player
@Test fun clickOnFutureShowOnlyShowsInfo()        // Klick grid-cell:ZDF:Film → grid-info enthält „Film“, app.screen !is Screen.Player
@Test fun clickOnPastArchiveShowPlaysCatchup()    // Shift+Scroll nach links bis „Alt“ (Sender 3, Archiv) sichtbar, Klick → Screen.Player, Item mit catchup = true
@Test fun clickOnChannelWithoutDataPlays()        // Klick Zelle „Keine Programmdaten“ des 4. Senders → Screen.Player
@Test fun filterNarrowsGridRows()                 // live-filter "zd" → nur ZDF-Zeile
@Test fun onlyVisibleRowsLoadProgramme()          // 300 Sender in einer Kategorie, gezählte get_simple_data_table-Aufrufe < 60
@Test fun categorySwitchResetsToNow()             // Shift+Scroll nach rechts, Kategorie wechseln und zurück → Auswahl = laufende Sendung Zeile 1, Kopfzeile zeigt „20:00“
@Test fun emptyCategoryShowsEmptyView()           // Favoriten (leer) im Raster-Modus → „Keine Sender“
```

- [ ] **Step 2: Rot sehen** – `./gradlew :desktopApp:test --tests '*LiveGridTest'` → Kompilierfehler / Tags fehlen.
- [ ] **Step 3: `LiveGrid.kt` und Umschalter in `LiveScreen` implementieren** (Listen-Modus bleibt unverändert; `LiveListTest` muss grün bleiben).
- [ ] **Step 4: Grün** – `./gradlew :desktopApp:test` → alle grün, inkl. `LiveListTest`, `HomeScreenTest`.
- [ ] **Step 5: detekt** – `./gradlew detekt` → keine neuen Befunde.
- [ ] **Step 6: Commit** – `git commit -m "Add an EPG grid view to the PC live TV page"`

### Task 3: Tastatur im Raster

**Files:**
- Modify: `desktopApp/src/main/kotlin/de/vincentsberger/iptvplayer/desktop/ui/LiveGrid.kt`, `HomeScreen.kt` (`onPreviewKeyEvent` in `LiveScreen`)
- Test: `desktopApp/src/test/kotlin/de/vincentsberger/iptvplayer/desktop/ui/LiveGridTest.kt`

**Interfaces:**
- Consumes: `LiveGridState` (Task 2), `EpgGrid.verticalAnchor/cellAt/scrollTo(…, visible)`.
- Produces: `internal fun LiveGridState.move(dRow: Int, dCell: Int, ctx: GridContext): Boolean` – `false`, wenn ◀ an der linken Grenze (Aufrufer setzt dann `column = 0`). `GridContext` bündelt `cellsOf(row)`, `rowCount`, `left`, `right`, `now`. Danach scrollt die `LazyColumn` zur Zeile.

Belegung im Raster-Modus (`column == 1`): ▲▼ `move(±1, 0)`, ◀▶ `move(0, ±1)`, Bild ▲▼ `move(±10, 0)`, Enter = Klick-Regel aus Task 2 auf die Auswahl, F = Favorit des Senders der Auswahl. Ist die Auswahl aus dem Bild gerollt, wird sie vor der Bewegung nicht verändert – `scrollTo` holt das Fenster zurück (Spec „Entscheidung beim Schreiben“).

- [ ] **Step 1: Failing tests**

```kotlin
@Test fun downKeepsTimePosition()                 // ▶ (Krimi 20:15) dann ▼ → grid-selected = „Show“
@Test fun downFromRunningShowStaysInThePresent()  // ▼▼ → „Neu“, nicht „Alt“
@Test fun enterOnRunningShowPlays()               // Enter → Screen.Player
@Test fun leftAtLimitGoesToCategories()           // eigene Streams ohne tv_archive (linke Grenze = 20:00): ◀◀ von „Tagesschau“ → nächstes ▼ wechselt die Kategorie (app.liveCategory ändert sich)
@Test fun keyAfterScrollingAwayStartsAtSelection()// Shift+Scroll weit nach rechts, ▶ → grid-selected = „Krimi“, Kopfzeile wieder bei „20:00“
```

- [ ] **Step 2: Rot sehen** – `./gradlew :desktopApp:test --tests '*LiveGridTest'`.
- [ ] **Step 3: Implementieren.**
- [ ] **Step 4: Grün** – `./gradlew :shared:desktopTest :desktopApp:test` und `./gradlew detekt`.
- [ ] **Step 5: Commit** – `git commit -m "Navigate the PC EPG grid with the keyboard"`

### Task 4: Abschluss – Doku, Kompilieren aller Ziele, Handprüfung

**Files:**
- Modify: `docs/PLATTFORMEN.md` (Zeile „Programmführer als Raster“: PC ✅, Bemerkung „PC: auf der Live-TV-Seite, umschaltbar“), `docs/ROADMAP.md` (Punkt auf „iPhone“ kürzen), Spec-Kopf `**Plattformen:**` unverändert lassen.

- [ ] **Step 1:** `./gradlew :androidApp:compileDebugKotlin :androidApp:compileDebugAndroidTestKotlin :desktopApp:compileKotlin :iosUi:compileKotlinIosSimulatorArm64` → BUILD SUCCESSFUL (Task 1 ändert `Settings`, das alle Oberflächen nutzen).
- [ ] **Step 2:** Handprüfung: `cd tools/demo-server && python3 demo_server.py 8099`, `./gradlew :desktopApp:run`, Login `http://localhost:8099` `demo`/`demo` → Raster umschalten, Touchpad seitlich, Fenster verkleinern, Kategorie wechseln, Archiv-Sendung abspielen. Ergebnis im Ledger notieren.
- [ ] **Step 3: Commit** – `git commit -m "Mark the PC EPG grid as done in the platform matrix and roadmap"`
