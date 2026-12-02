# Flüssigere Menüs auf schwachen Fire TV Sticks – Umsetzungsplan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Weniger CPU-/GPU-Arbeit pro Fokusschritt und beim Laden. Auf schwachen Geräten kommt ein automatischer Sparmodus dazu. Die Suche läuft verzögert im Hintergrund.

**Architecture:** Eine reine Regel (`isLowEndDevice`) in `shared` entscheidet über den Sparmodus. Die TV-App erkennt das Gerät einmal in einer neuen `Application`-Klasse. Von dort kommen ein gedrosselter Arbeits-Dispatcher und ein eigener Coil-`ImageLoader`. Compose bekommt das Ergebnis über `LocalLowEndDevice`. Die Suche wandert aus einem `derivedStateOf` in einen `snapshotFlow` mit Verzögerung im `AppState`. Grundlage dafür ist ein `SearchIndex` mit vorab kleingeschriebenen Namen.

**Tech Stack:** Kotlin Multiplatform, Compose (androidx + tv-material 1.0.0), Coil 2.7.0, kotlinx-coroutines 1.11.0 (inkl. `-test`).

**Spec:** `docs/superpowers/specs/2026-12-02-low-end-performance-design.md`

## Global Constraints

- **Sparmodus-Regel:** `isLowRamDevice()` **oder** Gesamt-RAM < 1,5 GB (`1_536L * 1024 * 1024` Bytes) **oder** `SDK_INT < 24`.
- **Nicht-Sparmodus:** Neue Geräte sehen exakt aus wie heute. Keine Einstellung, kein Schalter.
- **Suchverzögerung:** 300 ms. Höchstens 60 Treffer je Bereich. Ab 2 Zeichen (nach `trim`). Das ist dasselbe Verhalten wie heute.
- **Sparmodus-Parallelität:** `Dispatchers.Default.limitedParallelism(2)` für Repository und Vorberechnen. Coil-`decoderDispatcher` ebenso auf 2.
- **Bild-Festplattencache:** 100 MB für alle Geräte, Verzeichnis `cacheDir/image_cache` (Coil-Standardname, damit der vorhandene Cache weiterlebt). Im Sparmodus zusätzlich `allowRgb565(true)`.
- **Konventionen:** Bezeichner englisch, KDoc deutsch, Zeilen bis 160. Commits englisch ohne Co-Authored-By. Neue Befunde aus detekt beheben, nicht in die Baseline einfrieren.
- **AppState bleibt Fassade.** Ein asynchrones Ergebnis wird nur übernommen, wenn `session.repo === r` noch gilt.
- **Baseline Profile** sind **nicht** Teil dieses Plans. Sie bekommen einen eigenen Plan.

## PR-Schnitt

- **PR 1** `feat/low-end-performance` (dieser Branch, Spec ist schon committet): Tasks 1–5, Label `platform:tv`.
- **PR 2** `feat/background-search`, neu von `master` abgezweigt: Tasks 6–7, Label `platform:mehrere`.
- PR-Titel und -Text auf Deutsch. **Nicht selbst mergen.**

## Review Focus

- **1. Suche während der Katalog noch lädt:** Der Suchtext steht schon, die Filmliste kommt erst danach. Die Treffer müssen sich von selbst aktualisieren, ohne weiteren Tastendruck. → Test in Task 6
- **2. Anbieterwechsel mit laufender Suche:** Es dürfen keine Treffer des alten Anbieters stehen bleiben. → Test in Task 6
- **3. Suchtext löschen oder auf 1 Zeichen kürzen:** Die Treffer verschwinden sofort, ohne die 300 ms abzuwarten. → Test in Task 6
- **4. Schnelles Tippen:** Nur das Ergebnis des letzten Textes erscheint, kein Zwischenstand flackert auf. → Test in Task 6
- **5. Sparmodus mit Fernbedienung:** Der Fokus muss ohne Vergrößerung trotzdem sichtbar sein (Rahmen/Farbe) und sich mit ◀▶ bewegen lassen. → UI-Test in Task 5

---

### Task 1: Sparmodus-Erkennung und Bereitstellung

**Files:**
- Create: `shared/src/commonMain/kotlin/de/vincentsberger/iptvplayer/shared/DeviceTier.kt`
- Test: `shared/src/commonTest/kotlin/de/vincentsberger/iptvplayer/shared/DeviceTierTest.kt`
- Create: `androidApp/src/main/java/de/vincentsberger/iptvplayer/app/IptvApplication.kt`
- Modify: `androidApp/src/main/AndroidManifest.xml` (`<application android:name=".IptvApplication"`)
- Create: `androidApp/src/main/java/de/vincentsberger/iptvplayer/app/ui/LowEnd.kt`
- Modify: `androidApp/src/main/java/de/vincentsberger/iptvplayer/app/MainActivity.kt:47-50` (AppHolder), `:100-101` (setContent)

**Interfaces:**
- Produces: `fun isLowEndDevice(lowRamFlag: Boolean, totalRamBytes: Long, sdkInt: Int): Boolean` (shared)
- Produces: `class IptvApplication : Application()` mit `val lowEnd: Boolean` (lazy: `ActivityManager.isLowRamDevice`, `MemoryInfo.totalMem`, `Build.VERSION.SDK_INT`) und `val work: CoroutineDispatcher` (Sparmodus: `Dispatchers.Default.limitedParallelism(2)`, sonst `Dispatchers.Default`)
- Produces: `val LocalLowEndDevice = staticCompositionLocalOf { false }` in `ui/LowEnd.kt`

- [ ] **Step 1: Failing test** `DeviceTierTest`:
  - `isLowEndDevice(lowRamFlag = true, totalRamBytes = 4 GB, sdkInt = 34)` ist `true`.
  - `isLowEndDevice(false, 1_024L*1024*1024, 34)` ist `true`.
  - `isLowEndDevice(false, 2L*1024*1024*1024, 23)` ist `true`.
  - `isLowEndDevice(false, 1_536L*1024*1024, 24)` ist `false` (Grenze exklusiv).
  - `isLowEndDevice(false, 2L*1024*1024*1024, 28)` ist `false`.
- [ ] **Step 2:** `./gradlew :shared:desktopTest --tests '*DeviceTierTest*'` → FAIL (nicht definiert)
- [ ] **Step 3:** Die Regel implementieren, danach `IptvApplication` und den Manifest-Eintrag.
  - AppHolder liest `(app as IptvApplication)` und reicht `work` weiter: an `newRepository = { a, c -> Repository(a, playlistCache = c, work = work) }` und an `prewarm = work`.
  - `setContent` legt `CompositionLocalProvider(LocalLowEndDevice provides app.lowEnd)` um `AppTheme`.
- [ ] **Step 4:** Den Test aus Step 2 erneut ausführen → PASS. Dann `./gradlew :androidApp:compileDebugKotlin` → BUILD SUCCESSFUL.
- [ ] **Step 5: Commit** `Detect low-end devices and throttle background work there`

### Task 2: Eigener Coil-ImageLoader

**Files:**
- Modify: `androidApp/src/main/java/de/vincentsberger/iptvplayer/app/IptvApplication.kt`

**Interfaces:**
- Consumes: `IptvApplication.lowEnd` (Task 1)
- Produces: `IptvApplication : coil.ImageLoaderFactory`, `override fun newImageLoader(): ImageLoader`

- [ ] **Step 1:** `newImageLoader()` implementieren, Werte aus den Global Constraints:
  - `diskCache { DiskCache.Builder().directory(cacheDir.resolve("image_cache")).maxSizeBytes(100L * 1024 * 1024) }`
  - Im Sparmodus zusätzlich `allowRgb565(true)`, `decoderDispatcher(Dispatchers.IO.limitedParallelism(2))` und `memoryCache { MemoryCache.Builder(this).maxSizePercent(0.15) }`.
  - KDoc-Hinweis: Coil verkleinert seinen Speicher-Cache bei `onTrimMemory` schon selbst.
- [ ] **Step 2:** `./gradlew :androidApp:compileDebugKotlin` → BUILD SUCCESSFUL. Dann `make tv DEVICE=fireos5` starten und mit `make tv-login` anmelden: Die Cover auf der Startseite erscheinen.
- [ ] **Step 3: Commit** `Configure Coil: capped disk cache, RGB565 and fewer decoders on low-end devices`

### Task 3: Animationen und Hintergrund nur noch in der Zeichenphase

Keine sichtbare Änderung. Ziel ist: kein Neuaufbau (Recomposition) pro Animationsbild und eine einzige Zeichenfläche für den Hintergrund.

**Files:**
- Modify: `androidApp/src/main/java/de/vincentsberger/iptvplayer/app/ui/Theme.kt` (`DepthBackground`)
- Modify: `androidApp/src/main/java/de/vincentsberger/iptvplayer/app/ui/StatusViews.kt` (`Shimmer`, `Spinner`)
- Modify: `androidApp/src/main/java/de/vincentsberger/iptvplayer/app/ui/Logo.kt` (`LogoLoader`)

- [ ] **Step 1:** `DepthBackground` neu bauen:
  - Ein `Modifier.fillMaxSize().drawWithCache { … onDrawBehind { drawRect(Bg); drawRect(radial); drawRect(vertical) } }`.
  - Gleiche Farben, Mittelpunkt `Offset.Zero`, Radius `1400f`, gleiche Alphas wie heute.
  - Die beiden inneren `Box`en entfallen.
- [ ] **Step 2:** Animationswerte erst im Zeichen-Lambda lesen:
  - `Shimmer`: Den Wert `a` als `State<Float>` behalten (nicht per `by`) und in `drawBehind` mit `drawRoundRect(Color.White.copy(alpha = a.value), cornerRadius = …)` zeichnen. Die Ecke kommt von `Corner` (über `Corner.createOutline` oder einen gleichwertigen Radius).
  - `Spinner`: `angle.value` im `Canvas`-Lambda lesen.
  - `LogoLoader`: `t` als `State<Float>?` halten, `brandMarkFrame(t.value)` im `Canvas`-Lambda berechnen.
  - `LiveDot` liest seinen Wert schon im `graphicsLayer`-Lambda. Dort ändert sich nichts.
- [ ] **Step 3:** `./gradlew :androidApp:compileDebugKotlin :androidApp:compileDebugAndroidTestKotlin` → BUILD SUCCESSFUL. Auf dem Emulator Ladebildschirm und Startseite ansehen: Sie sehen aus wie vorher.
- [ ] **Step 4: Commit** `Read animation values in the draw phase and draw the background in one pass`

### Task 4: `keyHints` ohne `composed`

**Files:**
- Modify: `androidApp/src/main/java/de/vincentsberger/iptvplayer/app/ui/TvChrome.kt:93-97`

**Interfaces:**
- Produces: `fun Modifier.keyHints(vararg hints: KeyHint): Modifier`. Die Signatur bleibt gleich, darunter steckt jetzt ein `ModifierNodeElement`.

- [ ] **Step 1:** Eine `private data class KeyHintsElement(val hints: List<KeyHint>) : ModifierNodeElement<KeyHintsNode>()` anlegen.
  - `KeyHintsNode : Modifier.Node(), FocusEventModifierNode, CompositionLocalConsumerModifierNode`.
  - In `onFocusEvent` gilt: Wenn `isFocused`, dann `currentValueOf(LocalKeyHints).hints = hints`.
  - `update()` übernimmt neue `hints`.
- [ ] **Step 2:** Die Tastenleisten-Tests unverändert laufen lassen. Dafür das Gesamtpaket am Ende (Task 5, Step 5) nutzen. Hier reicht `./gradlew :androidApp:compileDebugKotlin` → BUILD SUCCESSFUL.
- [ ] **Step 3: Commit** `Implement keyHints as a Modifier.Node instead of composed`

### Task 5: Sparmodus-Darstellung

**Files:**
- Modify: `androidApp/src/main/java/de/vincentsberger/iptvplayer/app/ui/LowEnd.kt`
- Modify: alle `ClickableSurfaceDefaults.scale(focusedScale = …)`: `Cards.kt:113,156`, `Controls.kt:75`, `ProfilePickerScreen.kt:52`, `LiveTvScreen.kt:279,320`. Wo schon `1f` steht (`HomeScreen.kt:213,239`, `GuideGrid.kt:192`), bleibt es.
- Modify: `HomeScreen.kt:153,156` (Breite + Abdunkelung), `ChannelGuide.kt:78`, `Headings.kt:114` → `animationSpec = motionSpec()`
- Modify: `Theme.kt` (`DepthBackground`: im Sparmodus nur `Bg`), `StatusViews.kt` (`Shimmer` statisch mit Alpha `0.08f`), `MediaBadges.kt` (`LiveDot` statisch), `Logo.kt` (`animationsDisabled()` → `reducedMotion()`), `Transitions.kt:20` (`screenTransition`: im Sparmodus `EnterTransition.None togetherWith ExitTransition.None`)
- Test: `androidApp/src/androidTest/java/de/vincentsberger/iptvplayer/app/LowEndModeTest.kt`

**Interfaces:**
- Consumes: `LocalLowEndDevice` (Task 1)
- Produces (`ui/LowEnd.kt`):
  - `@Composable fun tvScale(focused: Float): ClickableSurfaceScale` – im Sparmodus mit `focusedScale = 1f`
  - `@Composable fun <T> motionSpec(): AnimationSpec<T>` – im Sparmodus `snap()`, sonst `spring()` (heutiger Standard von `animate*AsState`)
  - `@Composable fun reducedMotion(): Boolean` – Sparmodus **oder** System-Animationen aus. Die heutige Logik `animationsDisabled()` zieht dafür aus `Logo.kt` hierher um.

- [ ] **Step 1: UI-Test als Absicherung** `LowEndModeTest`.
  - Aufbau wie in `HomeScreenTest.show()`, zusätzlich mit `CompositionLocalProvider(LocalLowEndDevice provides true)` drumherum.
  - Dieser Test ist ein Regressionsschutz, kein TDD-Rot: Die Navigation funktioniert heute schon. Er soll garantieren, dass sie im Sparmodus funktionsfähig bleibt.
  - `startScreenNavigatesWithRemote`: Tab `HOME`. `press(Key.DirectionRight)` setzt den Fokus von `card:<row>:0` auf `card:<row>:1` (Zeilenschlüssel aus `SampleData` übernehmen).
  - `liveTvListsChannelsInLowEndMode`: `channel:0..2` existieren.
- [ ] **Step 2:** `./gradlew :androidApp:compileDebugAndroidTestKotlin` → BUILD SUCCESSFUL. `LocalLowEndDevice` gibt es seit Task 1.
- [ ] **Step 3:** Die Helfer implementieren und alle oben genannten Stellen umstellen.
- [ ] **Step 4:** `./gradlew :androidApp:compileDebugKotlin :androidApp:compileDebugAndroidTestKotlin :desktopApp:compileKotlin detekt` → BUILD SUCCESSFUL, keine neuen detekt-Befunde.
- [ ] **Step 5:** Einmalig `./gradlew :androidApp:connectedDebugAndroidTest > build/at.log 2>&1; tail -30 build/at.log` → alle Tests grün, einschließlich `LowEndModeTest` und der bestehenden Tastenleisten-Tests (Task 4).
- [ ] **Step 6:** `make tv DEVICE=fireos5` + `make tv-login`: Bewegung mit ◀▶ zeigt den Fokus ohne Vergrößerung, Hintergrund einfarbig, Live-Punkt ruhig.
- [ ] **Step 7:** `docs/PLATTFORMEN.md` ergänzen, falls es dort eine Zeile zu Geräten oder Leistung gibt.
- [ ] **Step 8: Commit** `Low-end mode: no focus scaling, flat background, no idle animations`
- [ ] **Step 9:** PR 1 pushen und anlegen (deutsch, Label `platform:tv`). Nicht mergen.

### Task 6: Suche im Hintergrund (Branch `feat/background-search` von `master`)

**Files:**
- Create: `shared/src/commonMain/kotlin/de/vincentsberger/iptvplayer/shared/SearchIndex.kt`
- Test: `shared/src/commonTest/kotlin/de/vincentsberger/iptvplayer/shared/SearchIndexTest.kt`
- Modify: `shared/src/commonMain/kotlin/de/vincentsberger/iptvplayer/shared/AppState.kt` (Konstruktor `:137-160`, `query`/`searchResults` `:189`, `:634-640`, `prewarmViews` `:307`)
- Modify: `testing/src/commonMain/kotlin/de/vincentsberger/iptvplayer/shared/testing/SampleData.kt:70-86`
- Test: `shared/src/commonTest/kotlin/de/vincentsberger/iptvplayer/shared/SearchTest.kt`. Bestehende Suchtests in `AppStateTest`, `ComfortFeaturesTest` und `CountryFilterTest` anpassen.

**Interfaces:**
- Produces: `class SearchIndex(val items: List<Item>)`
  - `fun find(query: String, limit: Int = Int.MAX_VALUE): List<Item>` – `query` wird kleingeschrieben, die Namen per `by lazy` (thread-sicher) einmal.
  - `fun warm()` – erzwingt das Vorbereiten der Namen.
- Produces: AppState-Konstruktor bekommt `searchWork: CoroutineDispatcher = Dispatchers.Default` und `searchDelayMs: Long = 300`.
  - `searchResults: Map<Section, List<Item>>` wird `by mutableStateOf(emptyMap()); private set` (gleicher Name und Typ, alle drei Oberflächen bleiben unverändert).
- Produces (testing): `fun AppState.awaitSearch()` = `Snapshot.sendApplyNotifications()`

- [ ] **Step 1: Failing test** `SearchIndexTest`:
  - `findsIgnoringCase`: Bei Namen `["ARD HD", "Sport1"]` liefert `find("ard")` genau `"ARD HD"`.
  - `findsUmlauts`: `find("über")` findet `"ÜBER UNS"`.
  - `respectsLimit`: 100 Einträge mit „a“, `find("a", 60).size == 60`.
  - `keepsListOrder`.
- [ ] **Step 2:** `./gradlew :shared:desktopTest --tests '*SearchIndexTest*'` → FAIL
- [ ] **Step 3:** `SearchIndex` implementieren.
- [ ] **Step 4:** Den Test aus Step 2 erneut → PASS
- [ ] **Step 5: Failing test** `SearchTest`. Alle Fälle laufen mit `runTest`, `testAppState(scope = backgroundScope, searchWork = StandardTestDispatcher(testScheduler), searchDelayMs = 300)` und `advanceUntilIdle()`.
  - `resultsAppearAfterDelay`: `query = "ar"`. Nach `advanceTimeBy(299)` ist das Ergebnis leer, nach `advanceUntilIdle()` enthält es die Treffer von heute.
  - `onlyLastQueryWins`: `"ar"`, dann nach 100 ms `"sp"`. Nach `advanceUntilIdle()` gibt es nur die Treffer für „sp“.
  - `shortQueryClearsImmediately`: Nach einem Ergebnis `query = "a"` setzen, dann `runCurrent()`. Das Ergebnis ist sofort leer.
  - `resultsFollowLateCatalog`: Suchen, bevor die Filme geladen sind (`FakeHttp` mit verzögerter Filmliste). Ist die Liste da, steht der Film im Ergebnis, ohne neue Eingabe (Review Focus 1).
  - `providerSwitchDropsOldResults`: Anbieter wechseln. Es dürfen keine Treffer des alten Anbieters übrig bleiben (Review Focus 2).
- [ ] **Step 6:** `./gradlew :shared:desktopTest --tests '*SearchTest*'` → FAIL
- [ ] **Step 7:** Die AppState-Suche umbauen.
  - Im `init` startet `scope.launch { snapshotFlow { query.trim() to Section.entries.map { section(it).items } }.collectLatest { … } }`.
  - Unter 2 Zeichen gilt sofort `emptyMap()`. Sonst zuerst `delay(searchDelayMs)`, dann `withContext(searchWork)` mit `SearchIndex.find(q, 60)` je Bereich.
  - Übernommen wird nur, wenn `repo === r` beim Start und beim Ende gilt.
  - Den Index je Bereich auf dem Main-Thread cachen (`HashMap<Section, SearchIndex>`, neu bauen, wenn `index.items !== section(s).items`). `prewarmViews` ruft `warm()` auf.
  - `testAppState` reicht `searchWork` und `searchDelayMs` durch. Standard ist `Dispatchers.Unconfined` und `0`, damit bestehende Tests nur `awaitSearch()` nach dem Setzen von `query` brauchen.
- [ ] **Step 8:** Bestehende Suchtests um `app.awaitSearch()` nach `query = …` ergänzen.
  - `./gradlew :shared:desktopTest :desktopApp:test > build/t.log 2>&1; tail -20 build/t.log` → alle grün.
  - Bleibt ein bestehender Test trotz `awaitSearch()` leer, das Ergebnis also nicht synchron, dann diesen Test wie in Step 5 auf `runTest` + `advanceUntilIdle()` umstellen.
- [ ] **Step 9:** `./gradlew detekt :iosUi:compileKotlinIosSimulatorArm64 :desktopApp:compileKotlin :androidApp:compileDebugKotlin` → BUILD SUCCESSFUL
- [ ] **Step 10: Commit** `Run search debounced on a background dispatcher with a prepared name index`

### Task 7: Senderfilter in Live-TV im Hintergrund

**Files:**
- Modify: `androidApp/src/main/java/de/vincentsberger/iptvplayer/app/ui/LiveTvScreen.kt:113`

**Interfaces:**
- Consumes: `SearchIndex` (Task 6)

- [ ] **Step 1:** Die heutige Zeile `remember(channels, filter) { … }` ersetzen.
  - Neu: `val index = remember(channels) { SearchIndex(channels) }` und `val shown by produceState(channels, index, filter) { … }`.
  - Bei leerem Filter `channels` sofort. Sonst `delay(300)`, dann `withContext(Dispatchers.Default) { index.find(filter.trim()) }`.
  - Abhängige Werte (`channelKeys` usw.) lesen `shown` wie bisher.
- [ ] **Step 2:** `./gradlew :androidApp:compileDebugKotlin :androidApp:compileDebugAndroidTestKotlin` → BUILD SUCCESSFUL.
  - Dann einmalig `connectedDebugAndroidTest`. `LiveFilterTest` muss grün bleiben. Falls er direkt nach der Eingabe prüft, ein `rule.waitUntil { … }` auf das Ergebnis einfügen.
- [ ] **Step 3: Commit** `Filter live channels debounced in the background`
- [ ] **Step 4:** PR 2 pushen und anlegen (deutsch, Label `platform:mehrere`, `PLATTFORMEN.md` falls betroffen). Nicht mergen.
