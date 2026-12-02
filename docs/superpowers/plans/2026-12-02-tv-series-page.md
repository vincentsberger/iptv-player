# Serien-Seite TV: kompakter Kopf und ganze Beschreibung – Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Auf der TV-Serien-Seite sind knapp drei Folgen gleichzeitig sichtbar, und die ganze Serienbeschreibung lässt sich in einer Ebene lesen.

**Architecture:** `SeriesScreen.kt` bekommt einen Kopf mit zwei Zuständen (kompakt / groß), gesteuert allein davon, ob die
fokussierbare Beschreibung den Fokus hat. OK auf der Beschreibung öffnet ein neues Dialogfenster `SeriesInfoOverlay`
nach dem Muster von `ReleaseNotesOverlay` (Fokus auf „Schließen“, ▲▼ scrollen). Die Folgenkarten werden über einen neuen
Größen-Parameter von `PosterCard` kleiner.

**Tech Stack:** Kotlin, androidx Compose + tv-material, Compose-UI-Tests (`createComposeRule`, Emulator).

**Spec:** `docs/superpowers/specs/2026-12-02-tv-series-page-design.md`

## Global Constraints

- Nur `androidApp` (TV). PC (`desktopApp`) und iPhone (`iosUi`) bleiben unverändert.
- Bezeichner englisch, KDoc/Kommentare deutsch, Zeilen bis 160 Zeichen.
- Commits englisch, **ohne** Co-Authored-By. Nicht pushen.
- Farben nur aus `Palette`/Theme (`Signal`, `Muted`, `TextColor`, `BgDeep` …), keine Hex-Werte.
- Sparmodus: Animationen nur, wenn `LocalLowEndDevice.current == false`.
- Werte aus der Spec: Vorschaubild **180 × 101 dp**, Folgenabstand **12 dp**, kompakter Titel **28 sp** einzeilig,
  Abstand oben kompakt **34 dp** / groß **56 dp**, großer Titel **42 sp** (wie heute), Beschreibung groß **3 Zeilen**.

## Review Focus

- Serie **ohne Beschreibung** (`plot` leer/null): nichts Fokussierbares oben, Kopf bleibt kompakt, ▲ aus der Staffel-Reihe
  bleibt dort. → Test in Task 2.
- **Eine Staffel ohne Downloads** (Staffel-Reihe hat nichts Fokussierbares): ▲ aus der ersten Folge muss direkt auf die
  Beschreibung gehen, nicht ins Leere. → Test in Task 2.
- **Zurück in der Ebene**: schließt nur die Ebene, nicht die Serien-Seite; Fokus wieder auf der Beschreibung. → Test in Task 3.
- **Sehr langer Text** in der Ebene: „Schließen“ bleibt sichtbar, ▲▼ scrollt. → Test in Task 3.
- **Sprung zur zuletzt gesehenen Folge** (z. B. Folge 5 von 6) beim Öffnen: Liste scrollt dorthin, Kopf ist kompakt.
  → Test in Task 2.

---

### Task 1: Kompaktere Folgenzeilen

**Files:**
- Modify: `androidApp/src/main/java/de/vincentsberger/iptvplayer/app/ui/Cards.kt:89-110` (`PosterCard`)
- Modify: `androidApp/src/main/java/de/vincentsberger/iptvplayer/app/ui/SeriesScreen.kt:166-214` (`LazyColumn`, `EpisodeRow`)
- Test: `androidApp/src/androidTest/java/de/vincentsberger/iptvplayer/app/SeriesScreenTest.kt`

**Interfaces:**
- Produces: `PosterCard(…, size: DpSize? = null)` – wenn gesetzt, ersetzt es die feste Größe (260 × 146 bzw. 150 × 222);
  `fillCell` hat weiter Vorrang.

- [ ] **Step 1: Failing test** `episodeCardsAreCompact`:
  ```kotlin
  show()
  rule.onNodeWithTag("episode:0").assertWidthIsEqualTo(180.dp).assertHeightIsEqualTo(101.dp)
  ```
- [ ] **Step 2:** `./gradlew :androidApp:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=de.vincentsberger.iptvplayer.app.SeriesScreenTest`
  → FAIL (Breite 260 dp).
- [ ] **Step 3:** `PosterCard` um `size: DpSize? = null` erweitern. In `EpisodeRow`: `size = DpSize(180.dp, 101.dp)`,
  `Row(Modifier.fillMaxWidth())` statt `width(1150.dp)`, Textspalte `padding(start = 24.dp)`. Zeilen „Folge 01“, Titel und
  Dauer-/Restzeit-Zeile bleiben wie heute (der Test `jumpsToLastWatchedEpisodeAndResumesThere` prüft „45 min · noch 36 min“),
  Handlung der Folge `maxLines = 1` statt 2. `LazyColumn`: `spacedBy(12.dp)`, `top = 12.dp`.
- [ ] **Step 4:** Testklasse erneut → PASS (alle Tests der Klasse).
- [ ] **Step 5:** `git commit -m "TV series page: smaller episode cards that fit the screen width"`

### Task 2: Kopf mit zwei Zuständen, fokussierbare Beschreibung

**Files:**
- Modify: `androidApp/src/main/java/de/vincentsberger/iptvplayer/app/ui/SeriesScreen.kt:80-98`
- Test: `androidApp/src/androidTest/java/de/vincentsberger/iptvplayer/app/SeriesScreenTest.kt`

**Interfaces:**
- Produces: Testtag `series:plot` auf der fokussierbaren Beschreibung; Zustand
  `var infoOpen by rememberSaveable(series.id) { mutableStateOf(false) }` in `SeriesScreen`, den OK auf `true` setzt –
  angezeigt wird die Ebene erst in Task 3.
- Produces: `internal fun seriesFacts(seasons: List<Season>, info: MediaInfo?): String` in `SeriesScreen.kt` –
  „2 Staffeln · 6 Folgen · 2017 · Krimi · ★ 8,4“: Staffel/Folgen wie heute, dann `info.year`, `info.genresLabel`,
  `info.ratingLabel?.let { "★ $it" }`, nur vorhandene Teile, Trenner `" · "` (wie `PauseInfoView.kt:49`).

- [ ] **Step 1: Testdaten** – im Test eine Hilfsfunktion `seriesState(plot: String, episodes: Int = 6, seasons: Int = 2)`,
  die `testAppState(http = SampleData.http(mapOf("get_series_info" to …)))` liefert: JSON wie `SampleData` `get_series_info`,
  aber `"plot":"$plot"`, `"genre":"Krimi"`, Staffel 1 mit `episodes` Folgen (Titel „Folge 1“ … „Folge N“, IDs 3001…),
  Staffel 2 mit einer Folge, falls `seasons == 2`. Parameter `downloadable: Boolean = true` – bei `false`
  `"container_extension":"m3u8"`, dann gilt `DownloadRules.canDownload` nicht (`.m3u8`) und die Staffel-Reihe hat keinen Knopf.
- [ ] **Step 2: Failing tests**
  ```kotlin
  @Test fun compactHeaderShowsThreeEpisodes() {
      show(seriesState(LONG_PLOT))
      rule.onNodeWithTag("episode:0").assertIsFocused()
      rule.onNodeWithTag("episode:2").assertIsDisplayed()
      assertFalse(rule.hasText("Mehr"))
  }
  @Test fun upFromSeasonRowFocusesPlotAndExpandsHeader() {
      show(seriesState(LONG_PLOT))
      press(Key.DirectionUp); rule.onNodeWithTag("season:picker").assertIsFocused()
      press(Key.DirectionUp); rule.onNodeWithTag("series:plot").assertIsFocused()
      assertTrue(rule.hasText("Mehr"))
      press(Key.DirectionDown); rule.onNodeWithTag("season:picker").assertIsFocused()
      assertFalse(rule.hasText("Mehr"))
  }
  @Test fun singleSeasonWithoutDownloadsReachesPlotFromFirstEpisode() {
      show(seriesState(LONG_PLOT, seasons = 1, downloadable = false)) // Staffel-Reihe ohne Fokusziel
      press(Key.DirectionUp); rule.onNodeWithTag("series:plot").assertIsFocused()
  }
  @Test fun withoutPlotNothingAboveSeasonRow() {
      show(seriesState(plot = ""))
      press(Key.DirectionUp); press(Key.DirectionUp)
      rule.onNodeWithTag("season:picker").assertIsFocused()
      rule.onAllNodesWithTag("series:plot").assertCountEquals(0)
  }
  @Test fun jumpToLastWatchedEpisodeKeepsHeaderCompact() {
      val ep5 = Item("3005", "Folge 5", null, "200", "http://tv.example/series/user/pass/3005.mkv", Section.SERIES)
      show(seriesState(LONG_PLOT)) { it.saveProgress(ep5, 120_000, 600_000) }
      rule.onNodeWithTag("episode:4").assertIsFocused().assertIsDisplayed()
      assertFalse(rule.hasText("Mehr"))
  }
  ```
  `LONG_PLOT`: Konstante mit ≥ 600 Zeichen deutschem Fließtext.
- [ ] **Step 3:** Testklasse → FAIL (`episode:2` nicht sichtbar, `series:plot` fehlt).
- [ ] **Step 4: Umsetzen** – `var plotFocused by remember { mutableStateOf(false) }`; Kopf ist groß genau dann, wenn
  `plotFocused`. Kompakt: `padding(top = 34.dp)`, `Kicker`, `Headline(series.name, 28.sp, maxLines = 1)`, darunter **eine**
  Zeile `seriesFacts(…) + " · " + plot` (`maxLines = 1`, Ellipsis, `Muted`). Groß: wie heute (56 dp, 42 sp, Facts-Zeile,
  Beschreibung 3 Zeilen) plus „Mehr“ in `Signal` (`SemiBold`) unter dem Text. Fokussierbar ist in beiden Zuständen
  derselbe Knoten (die Text-Spalte unter dem Titel) – nur wenn `plot` nicht leer ist:
  `onFocusChanged { plotFocused = it.isFocused }`, `clickable(interactionSource, indication = null) { infoOpen = true }`,
  Rahmen 2 dp `Signal` bei Fokus (wie `MovieScreen.kt:141`), `keyHints(KeyHint(RemoteKey.OK, "Ganze Beschreibung"))`,
  `testTag("series:plot")`. Größenwechsel des Kopfs mit `animateContentSize()` nur ohne Sparmodus.
- [ ] **Step 5:** Testklasse → PASS.
- [ ] **Step 6:** `git commit -m "TV series page: compact header while browsing episodes, focusable description"`

### Task 3: Ebene mit der ganzen Beschreibung

**Files:**
- Create: `androidApp/src/main/java/de/vincentsberger/iptvplayer/app/ui/SeriesInfoOverlay.kt`
- Modify: `androidApp/src/main/java/de/vincentsberger/iptvplayer/app/ui/ReleaseNotesOverlay.kt:61,118` (`ScrollStep`,
  `scrollByKey` von `private` auf `internal`, unverändert)
- Modify: `androidApp/src/main/java/de/vincentsberger/iptvplayer/app/ui/SeriesScreen.kt` (Ebene anzeigen)
- Modify: `docs/PLATTFORMEN.md` (Abschnitt „Filme & Serien“)
- Test: `androidApp/src/androidTest/java/de/vincentsberger/iptvplayer/app/SeriesScreenTest.kt`

**Interfaces:**
- Consumes: `seriesFacts(seasons, info)`, `infoOpen` aus Task 2; `scrollByKey`, `ScrollStep` aus `ReleaseNotesOverlay.kt`.
- Produces: `@Composable fun SeriesInfoOverlay(title: String, facts: String, info: MediaInfo, onClose: () -> Unit)`;
  Testtags `seriesinfo:close`, `seriesinfo:text`.

- [ ] **Step 1: Failing tests**
  ```kotlin
  @Test fun okOnPlotOpensFullDescription() {
      show(seriesState(LONG_PLOT))
      press(Key.DirectionUp); press(Key.DirectionUp); press(Key.DirectionCenter)
      rule.onNodeWithTag("seriesinfo:close").assertIsFocused()
      rule.onNodeWithTag("seriesinfo:text").assert(hasText(LONG_PLOT, substring = false))
      assertTrue(rule.hasText("2 Staffeln · 7 Folgen · 2017 · Krimi"))
  }
  @Test fun backClosesOnlyTheLayer() {
      show(seriesState(LONG_PLOT))
      press(Key.DirectionUp); press(Key.DirectionUp); press(Key.DirectionCenter)
      InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
      rule.waitForIdle()
      rule.onAllNodesWithTag("seriesinfo:close").assertCountEquals(0)
      rule.onNodeWithTag("series:plot").assertIsFocused()
  }
  @Test fun longTextKeepsCloseVisible() {
      show(seriesState(LONG_PLOT.repeat(4)))
      press(Key.DirectionUp); press(Key.DirectionUp); press(Key.DirectionCenter)
      rule.onNodeWithTag("seriesinfo:close").assertIsDisplayed()
      assertTrue(rule.hasText("▲▼ blättern"))
  }
  ```
  (Folgenzahl im Facts-Text an die Testdaten aus Task 2 anpassen: 6 + 1.)
- [ ] **Step 2:** Testklasse → FAIL (`seriesinfo:close` fehlt).
- [ ] **Step 3: Umsetzen** – `SeriesInfoOverlay` wie `ReleaseNotesOverlay`/`ReleaseNotesContent` aufgebaut: `Dialog`
  (`usePlatformDefaultWidth = false`), Hintergrund `BgDeep.copy(alpha = 0.92f)`, `onPreviewKeyEvent` → `scrollByKey`,
  Fokus per `LocalWindowInfo.isWindowFocused` auf „Schließen“. Inhalt in `Column(Modifier.width(820.dp).panel().padding(36.dp))`:
  `Kicker("Serie", Signal)`, Titel 30 sp, `facts` in `Muted`, scrollbare Spalte (`heightIn(max = 520.dp)`, `testTag("seriesinfo:text")`)
  mit `info.plot` (18 sp / 27 sp Zeilenhöhe), danach „Besetzung“ aus `info.cast`, falls vorhanden (wie `Credit` in `MovieScreen`).
  Darunter `TvButton("Schließen", style = Primary)` + bei `scroll.maxValue > 0` „▲▼ blättern“ in `Muted`.
  In `SeriesScreen`: `if (infoOpen) vm.seriesInfoFor(series)?.let { SeriesInfoOverlay(series.name, seriesFacts(seasons, it), it) { infoOpen = false } }`.
  Fokus nach dem Schließen: falls er nicht von selbst auf `series:plot` zurückkehrt, `FocusRequester` an der Beschreibung
  und nach `infoOpen = false` anfordern.
- [ ] **Step 4:** Testklasse → PASS.
- [ ] **Step 5:** `PLATTFORMEN.md`, Abschnitt „Filme & Serien“: Zeile `| Serienbeschreibung ganz lesen | ✅ | | | |` –
  PC- und iPhone-Spalte vor dem Eintragen in `desktopApp`/`iosUi` nachsehen (ganze Beschreibung sichtbar → ✅, sonst ❌).
- [ ] **Step 6:** `git commit -m "TV series page: show the full description in a layer"`

### Task 4: Gesamtprüfung

- [ ] **Step 1:** `./gradlew detekt :androidApp:compileDebugKotlin :androidApp:compileDebugAndroidTestKotlin :desktopApp:compileKotlin`
  → BUILD SUCCESSFUL, keine neuen detekt-Befunde.
- [ ] **Step 2:** `./gradlew :androidApp:connectedDebugAndroidTest` (einmal, ~3 Min) → alle grün.
- [ ] **Step 3: Sichtprüfung** mit `make tv` + `make demo`/`make tv-login`: Serie öffnen – knapp drei Folgen sichtbar,
  ▲ bis zur Beschreibung, OK, ▲▼, Zurück. Dasselbe mit `make tv DEVICE=fireos5` (Sparmodus: Kopf wechselt ohne Animation).
  Screenshot je Zustand (kompakt, groß, Ebene) für den PR.
