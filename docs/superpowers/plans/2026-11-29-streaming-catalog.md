# Große Anbieterlisten stückweise einlesen – Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Xtream-Listen (Netz und Zwischenspeicher) werden als Datenstrom gelesen und Eintrag für Eintrag zu `Item`s – ohne ganzen Text und ohne ganzen JSON-Baum im Speicher.

**Architecture:** `CharReader` + `JsonArrayScanner` in `shared` (common). `HttpSource.readChars` und `PlaylistCacheStore.readChars/teeChars` mit Standard-Umsetzung über den ganzen Text (Attrappen, iOS); Android und PC überschreiben echt gestreamt. `XtreamClient`/`Repository` nutzen nur noch den Scanner.

**Tech Stack:** Kotlin MP, kotlinx-serialization-json (nur für einzelne Elemente), OkHttp (Android/PC), gzip.

**Spec:** `docs/superpowers/specs/2026-11-29-streaming-catalog-design.md`

## Global Constraints

- Bezeichner englisch, Kommentare deutsch, Zeilen ≤ 160; Commits englisch **ohne** Co-Authored-By; Branch `feat/streaming-catalog`.
- Gleiche `Item`s wie heute (Umwandlung je Eintrag unverändert). Keine Änderung der Speicherform von `Item`.
- Keine Liste → leer; Element ohne Objekt → übersprungen; **abgeschnitten oder kaputtes Element → `TvException(HttpErrors.INVALID_DATA)`**, Zwischenspeicher behält alten Stand.
- Kategorien und Einträge werden nur zusammen gespeichert, und nur wenn Einträge nicht leer.
- iOS: Standard-Umsetzungen (ganzer Text), Zwischenspeicher bleibt `.txt`.
- Schnelle Läufe: `./gradlew :shared:desktopTest`; zum Schluss zusätzlich Kompilieren aller Ziele.

## Review Focus

- **Blockgrenze mitten in `\"` oder `ä`:** Scanner verliert keinen Zustand. → Test `escapesAcrossChunkBoundaries` (Task 1, Blockgröße 1).
- **Fehlerobjekt statt Liste** (`{"user_info":{"auth":0}}`): leere Liste, kein Fehler. → Test `nonArrayGivesEmpty` (Task 1).
- **Abbruch während des Mitschreibens:** alte Zwischenspeicher-Datei bleibt unverändert, keine `.tmp`-Reste. → Test `failedTeeKeepsOldCache` (Task 2).
- **Abgeschnittene Netzantwort:** Laden meldet Fehler statt Teilliste. → Test `truncatedItemsThrowAndKeepCache` (Task 3).
- **Leere Einträge, gültige Kategorien:** nichts wird gespeichert (Paar-Regel). → Test `emptyItemsWriteNothing` (Task 3).

---

### Task 1: `CharReader` und `JsonArrayScanner`

**Files:**
- Create: `shared/src/commonMain/kotlin/de/vincentsberger/iptvplayer/shared/data/JsonArrayScanner.kt`
- Modify: `shared/src/commonMain/kotlin/de/vincentsberger/iptvplayer/shared/data/HttpErrors.kt` (`INVALID_DATA = "Die Antwort des Servers ist unvollständig oder beschädigt."`)
- Test: `shared/src/commonTest/kotlin/de/vincentsberger/iptvplayer/shared/data/JsonArrayScannerTest.kt`

**Interfaces:**
- Produces:
  ```kotlin
  /** Liest Zeichen in [buf]; Anzahl oder −1 am Ende. */
  fun interface CharReader { fun read(buf: CharArray): Int }
  class StringCharReader(text: String, chunk: Int = 8192) : CharReader     // chunk für Tests (1, 7)
  object JsonArrayScanner {
      /** Ruft [onObject] für jedes Objekt der obersten Liste. Keine Liste → kein Aufruf. Abgeschnitten/kaputt → TvException(INVALID_DATA). */
      fun forEachObject(reader: CharReader, onObject: (JsonObject) -> Unit)
  }
  ```
  Algorithmus: führende Leerzeichen überspringen; erstes Zeichen ≠ `[` → (Rest ignorieren) fertig. In der Liste je Element Zeichen in einen `StringBuilder` sammeln und Tiefe (`{[` +1, `}]` −1) außerhalb von Zeichenketten zählen; Zeichenketten mit Escape-Zustand (`\` schaltet das nächste Zeichen frei) über Blockgrenzen hinweg; Element endet bei `,` oder schließendem `]` auf Tiefe 0. Element mit `lenientJson.parseToJsonElement` parsen: Fehler → `INVALID_DATA`; `JsonObject` → `onObject`, sonst überspringen. Ende des Stroms vor dem schließenden `]` → `INVALID_DATA`.

- [ ] **Step 1: Failing tests:** `readsAllObjects` (3 Objekte → 3 Aufrufe, Felder stimmen); `nestedStructures` (Objekt mit Liste und Unterobjekt); `stringsWithBracketsAndQuotes` (`{"n":"a]b}c\"d\\\\"}`); `escapesAcrossChunkBoundaries` (gleiche Eingabe mit `StringCharReader(text, chunk = 1)` und `7` → gleiche Ergebnisse, inkl. `ä`); `emptyArray`; `nonArrayGivesEmpty` (`{"user_info":{"auth":0}}`, `""`); `nonObjectElementsSkipped` (`[1,"x",{"a":1}]` → 1 Aufruf); `truncatedThrows` (`[{"a":1},{"b":` → `TvException`, Meldung `INVALID_DATA`); `brokenElementThrows` (`[{"a":1},{"b":}]`).
- [ ] **Step 2:** `./gradlew :shared:desktopTest --tests '*JsonArrayScannerTest*'` → FAIL.
- [ ] **Step 3:** Implementieren.
- [ ] **Step 4:** Test erneut → PASS.
- [ ] **Step 5: Commit** `Add a streaming scanner for top-level JSON arrays`

### Task 2: Zeichenleser für HTTP und Zwischenspeicher

**Files:**
- Modify: `shared/src/commonMain/kotlin/de/vincentsberger/iptvplayer/shared/data/Platform.kt` (neues `expect suspend fun <T> httpReadChars(url: String, block: (CharReader) -> T): T`; `HttpSource.readChars` mit Standard `block(StringCharReader(getText(url)))`; `PlatformHttp` überschreibt mit `httpReadChars`)
- Modify: `shared/src/androidMain/.../data/Platform.android.kt`, `shared/src/desktopMain/.../data/Platform.desktop.kt` (`actual httpReadChars` über OkHttp `body.charStream()`, Fehlerbehandlung wie `httpReadLines`; `AndroidPlaylistCache`/`FilePlaylistCache` überschreiben `readChars`/`teeChars` gestreamt über gzip), `shared/src/iosMain/.../data/Platform.ios.kt` (`actual httpReadChars` = `block(StringCharReader(httpGetText(url)))`)
- Modify: `shared/src/commonMain/kotlin/de/vincentsberger/iptvplayer/shared/data/PlaylistCache.kt`
- Test: `shared/src/desktopTest/kotlin/de/vincentsberger/iptvplayer/shared/data/FilePlaylistCacheTest.kt`, `…/PlatformHttpTest.kt`, `shared/src/commonTest/.../data/PlaylistCacheDefaultsTest.kt` (neu)

**Interfaces:**
- Consumes: `CharReader`, `StringCharReader` (Task 1).
- Produces (in `PlaylistCacheStore`, mit Standard-Umsetzung über `readText`/`writeText`):
  ```kotlin
  fun <T> readChars(key: String, block: (CharReader) -> T): T?              // null, wenn kein Eintrag
  /** Liest [reader] durch [parse] und schreibt die Zeichen mit; behalten nur, wenn parse ohne Ausnahme endet und [keep] zustimmt. */
  fun <T> teeChars(key: String, reader: CharReader, parse: (CharReader) -> T, keep: (T) -> Boolean): T
  ```
  `teeChars` wirft weiter, was `parse` wirft (nach Verwerfen der temporären Datei). Speicherfehler beim Schreiben verschluckt die Umsetzung (wie `teeLines`).

- [ ] **Step 1: Failing tests:** `PlaylistCacheDefaultsTest` (mit `InMemoryPlaylistCache`): `teeKeepsWhenAccepted`, `teeDiscardsWhenRejected`, `teeRethrowsAndKeepsOld` (alter Eintrag bleibt, Ausnahme kommt an). `FilePlaylistCacheTest`: `streamedTeeRoundTrip` (1 MB Text mitgeschrieben, `readChars` liefert identische Zeichen), `failedTeeKeepsOldCache` (alter Stand bleibt, kein `.tmp` im Ordner). `PlatformHttpTest`: `readCharsStreamsBody` (lokaler Testserver wie in den vorhandenen Tests, 2 MB Antwort → alle Zeichen gelesen; Fehlerstatus → `TvException` wie `readLines`).
- [ ] **Step 2:** `./gradlew :shared:desktopTest` → FAIL (fehlende Symbole).
- [ ] **Step 3:** Implementieren (Android und PC teilen den OkHttp-Code jeweils in ihrer Datei; PC-Cache: ganze Datei entschlüsseln, dann `GZIPInputStream(...).reader()` stückweise; Schreiben: Zeichen in `GZIPOutputStream`-Writer der temporären Datei, PC verschlüsselt am Ende das Ganze wie bisher).
- [ ] **Step 4:** `./gradlew :shared:desktopTest :shared:compileKotlinIosSimulatorArm64 :androidApp:compileDebugKotlin` → BUILD SUCCESSFUL.
- [ ] **Step 5: Commit** `Read HTTP responses and cache entries as character streams`

### Task 3: XtreamClient und Repository auf den Scanner umstellen

**Files:**
- Modify: `shared/src/commonMain/kotlin/de/vincentsberger/iptvplayer/shared/data/XtreamClient.kt:92-119` (Umwandlung je Objekt in private Funktionen `liveItem(o)`, `movieItem(o)`, `seriesItem(o)`, `category(o)`; neue `fun parseItems(section, reader: CharReader): List<Item>` und `fun parseCategories(reader: CharReader): List<Category>` über `JsonArrayScanner`; die String-Varianten bleiben als dünne Hülle `parseItems(section, StringCharReader(text))`)
- Modify: `shared/src/commonMain/kotlin/de/vincentsberger/iptvplayer/shared/data/Repository.kt:120-148` (`loadXtream`, `readXtreamCache`)
- Test: `shared/src/commonTest/.../data/XtreamClientTest.kt`, `…/RepositoryCacheTest.kt`

**Interfaces:**
- Consumes: `JsonArrayScanner`, `CharReader` (Task 1), `HttpSource.readChars`, `PlaylistCacheStore.readChars/teeChars` (Task 2).
- Ablauf `loadXtream` (aus dem Netz): Kategorien wie bisher als Text (`client.fetch(catAction)`, klein); Einträge über `http.readChars(api(itemAction)) { r -> playlistCache.teeChars(itemKey, r, { client.parseItems(section, it) }, keep = { it.isNotEmpty() }) }`; danach – nur wenn Einträge nicht leer – `writeText(catKey, catText)`. Speicherfehler beim Schreiben bleiben verschluckt. `readXtreamCache`: Kategorien `readText`, Einträge `readChars(itemKey) { client.parseItems(section, it) }`; Ausnahme → null wie bisher.

- [ ] **Step 1: Failing tests:** `XtreamClientTest`: `streamedParsingGivesSameItems` (für jede vorhandene Testantwort: `parseItems(section, StringCharReader(text, chunk = 7))` == bisheriges Ergebnis). `RepositoryCacheTest`: `truncatedItemsThrowAndKeepCache` (Zwischenspeicher mit altem Stand; Netz liefert `[{"stream_id":1,"name":"A"},{"str` → Laden wirft `TvException`, `readText`/`readChars` liefern alten Stand); `emptyItemsWriteNothing` (Einträge `[]`, Kategorien gültig → kein Eintrag für beide Schlüssel); `streamedLoadWritesBoth` (gültig → beide Schlüssel geschrieben, Start aus dem Zwischenspeicher liefert dieselben Items).
- [ ] **Step 2:** `./gradlew :shared:desktopTest` → FAIL.
- [ ] **Step 3:** Implementieren (`FakeHttp` braucht nichts – Standard von `readChars`).
- [ ] **Step 4:** `./gradlew :shared:desktopTest :desktopApp:test` → alle grün (inkl. `RepositoryTest`, `XtreamClientTest` bisher).
- [ ] **Step 5: Commit** `Parse Xtream catalogs from streams and cache while reading`

### Task 4: Messen und Abschluss

- [ ] **Step 1: Messung** im Emulator mit Wegwerf-Test-Anbieter (Demo-Server + große VOD-Liste, Skript außerhalb des Repos): Debug-Build mit `largeHeap` → 300 000 Filme (110 MB) laden; Debug-Build **ohne** `largeHeap` (nur lokal, nicht committen) → 125 000 Filme (46 MB) laden; je Ladezeit und `dumpsys meminfo` (Dalvik Heap) notieren, vorher/nachher. Verfehlt die 110-MB-Liste das Ziel: Messwerte als Folgepunkt in `docs/ROADMAP.md` unter „Technik (intern)“ und als Ruling.
- [ ] **Step 2:** `./gradlew :shared:desktopTest :desktopApp:test detekt :androidApp:compileDebugKotlin :androidApp:compileDebugAndroidTestKotlin :iosUi:compileKotlinIosSimulatorArm64` → BUILD SUCCESSFUL.
- [ ] **Step 3:** Spec-Stand → umgesetzt. **Commit** `Document streaming provider catalogs`
