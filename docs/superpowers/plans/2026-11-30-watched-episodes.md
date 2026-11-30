# Gesehene Folgen markieren – Umsetzungsplan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Gesehene Serienfolgen tragen auf TV, PC und iPhone einen Haken – automatisch ab 95 %, von Hand je Folge oder Staffel umschaltbar, getrennt je Profil × Anbieter.

**Architecture:** Neuer Speicherwert `watched` (Menge von Schlüsseln `<Serien-ID>:<Folgen-ID>`) in `Storage.PER_PROFILE_KEYS`, gehalten vom `HistoryStore` hinter der Fassade `Favorites`/`AppState`. Menüeinträge und „nächste ungesehene Folge“ als reine Funktionen in `shared`, die drei Oberflächen zeigen nur Haken und Menü.

**Tech Stack:** Kotlin Multiplatform, Compose (androidx/tv-material, Desktop, MP für iOS), kotlin.test, Compose-UI-Tests (Desktop).

**Spec:** `docs/superpowers/specs/2026-11-30-watched-episodes-design.md`

## Global Constraints

- Branch `feat/watched-episodes` von `master`; Commits englisch, **ohne Co-Authored-By**; PR deutsch, Label `platform:mehrere`.
- Bezeichner englisch, KDoc/Kommentare deutsch, Zeilen bis 160.
- Farben nur aus `Palette.kt`, Gestaltung nach `.tastemaker/style-lock.md` – keine neuen Farben.
- Schlüssel einer Folge: `"${item.categoryId}:${item.id}"` – nie die URL (enthält Zugangsdaten).
- Schwelle „fertig“ unverändert: `duration > 0 && position > duration * 0.95`.
- Nur Folgen (`section == SERIES && !isSeriesFolder`) bekommen Haken; Filme und Sender nie.
- Menütexte exakt: „Als gesehen markieren“, „Als ungesehen markieren“, „Staffel als gesehen markieren“, „Staffel als ungesehen markieren“; Anzeige „Gesehen“.
- Nach jeder Aufgabe `./gradlew detekt` sauber (neue Befunde beheben, nicht in die Baseline).

## Review Focus

- **Passwortwechsel beim Anbieter:** URLs der Folgen ändern sich, Haken müssen bleiben → Test `watchedSurvivesUrlChange` (Task 2).
- **Viel Zappen:** Verlauf hält 50 Einträge inkl. Sender; Haken dürfen dadurch nicht verschwinden → Test `watchedSurvivesHistoryCap` (Task 2).
- **„Ungesehen“ auf einer angefangenen Folge:** Fortschrittsbalken und „Weiterschauen“ müssen mit weg → Test `markingUnwatchedDropsProgress` (Task 2).
- **Profil-/Anbieterwechsel:** Haken des anderen Profils dürfen nicht durchscheinen → Test `watchedIsPerProfile` (Task 2), Aufräumen → `removeProfileClearsWatched` (Task 1).
- **Serie komplett gesehen:** „Nächste ungesehene“ darf nicht ins Leere zeigen → Test `nextUpStaysOnLastWhenEverythingWatched` (Task 3).

---

### Task 1: Speicher `watched` je Profil × Anbieter

**Files:**
- Modify: `shared/src/commonMain/kotlin/de/vincentsberger/iptvplayer/shared/data/Storage.kt` (`PER_PROFILE_KEYS` Z. 60; neue Funktionen neben `favorites()`/`saveFavorites()` Z. 258–264)
- Test: `shared/src/commonTest/kotlin/de/vincentsberger/iptvplayer/shared/data/ProfileStorageTest.kt`

**Interfaces:**
- Produces: `Storage.watched(): Set<String>`, `Storage.saveWatched(keys: Set<String>)` (Schlüssel `pk("watched")`, JSON-Array wie Favoriten)

- [ ] **Step 0: Branch anlegen und Spec + Plan committen**

```bash
git switch -c feat/watched-episodes
git add docs/superpowers/specs/2026-11-30-watched-episodes-design.md docs/superpowers/plans/2026-11-30-watched-episodes.md
git commit -m "Add the watched episodes design and plan"
```

- [ ] **Step 1: Failing tests schreiben** in `ProfileStorageTest`

```kotlin
@Test
fun watchedIsKeptPerProfile() {
    storage.saveAccount(accountA)
    storage.saveWatched(setOf("200:1"))
    val anna = storage.addProfile("Anna")!!
    storage.activeProfileId = anna.id
    assertEquals(emptySet(), storage.watched())
    storage.activeProfileId = "1"
    assertEquals(setOf("200:1"), storage.watched())
}

@Test
fun removeProfileClearsWatched() {
    val a = storage.saveAccount(accountA)
    val anna = storage.addProfile("Anna")!!
    storage.activeProfileId = anna.id
    storage.saveWatched(setOf("200:1"))
    storage.activeProfileId = "1"
    storage.removeProfile(anna.id)
    assertTrue(kv.values.keys.none { it == "a:$a:p:${anna.id}:watched" })
}
```

- [ ] **Step 2: Laufen lassen, muss scheitern**

Run: `./gradlew :shared:desktopTest --tests '*ProfileStorageTest*' > /tmp/t.log 2>&1; tail -20 /tmp/t.log`
Expected: Kompilierfehler `Unresolved reference: saveWatched`

- [ ] **Step 3: Umsetzen** – `"watched"` an `PER_PROFILE_KEYS` anhängen; `watched()`/`saveWatched()` als Kopie des Favoriten-Musters.

- [ ] **Step 4: Tests grün**

Run: wie Step 2 · Expected: `BUILD SUCCESSFUL`

- [ ] **Step 5: Commit** – `git commit -am "Store watched episodes per profile"`

---

### Task 2: `HistoryStore` kennt gesehene Folgen

**Files:**
- Modify: `shared/src/commonMain/kotlin/de/vincentsberger/iptvplayer/shared/state/HistoryStore.kt` (Interface `Favorites` Z. 12–32, `saveProgress` Z. 69–80, `reloadForAccount` Z. 124)
- Modify: `shared/src/commonMain/kotlin/de/vincentsberger/iptvplayer/shared/data/Models.kt` (Extension neben `favKey` Z. 84)
- Modify: jede Klasse/Attrappe, die `Favorites` implementiert oder delegiert (per Kompilierfehler finden; `AppState` delegiert)
- Test: `shared/src/commonTest/kotlin/de/vincentsberger/iptvplayer/shared/state/HistoryStoreTest.kt`

**Interfaces:**
- Consumes: `Storage.watched()`, `Storage.saveWatched()` (Task 1)
- Produces:
  - `val Item.watchKey: String` = `"$categoryId:$id"` (Models.kt)
  - `val Item.isEpisode: Boolean` = `section == Section.SERIES && !isSeriesFolder` (Models.kt, falls nicht schon vorhanden)
  - in `Favorites`: `val watched: Set<String>`, `fun isWatched(item: Item): Boolean`, `fun setWatched(items: List<Item>, watched: Boolean)`

- [ ] **Step 1: Failing tests schreiben** in `HistoryStoreTest` (Helfer `episode(id, url = "http://srv/series/u/p/$id.mkv") = Item(id, "Folge $id", null, "200", url, Section.SERIES)`)

```kotlin
@Test fun finishedEpisodeIsMarkedWatched() {
    val s = store(); s.saveProgress(episode("1"), 580_000, 600_000)
    assertTrue(s.isWatched(episode("1"))); assertTrue(store().isWatched(episode("1")))
}
@Test fun unfinishedEpisodeAndFinishedMovieAreNotMarked() {
    val s = store(); s.saveProgress(episode("1"), 300_000, 600_000); s.saveProgress(movie("9"), 600_000, 600_000)
    assertFalse(s.isWatched(episode("1"))); assertFalse(s.isWatched(movie("9")))
}
@Test fun watchedSurvivesUrlChange() {
    val s = store(); s.setWatched(listOf(episode("1")), true)
    assertTrue(s.isWatched(episode("1", url = "http://srv/series/u/NEWPASS/1.mkv")))
}
@Test fun watchedSurvivesHistoryCap() {
    val s = store(); s.saveProgress(episode("1"), 590_000, 600_000)
    repeat(60) { s.saveProgress(movie("m$it"), 60_000, 600_000) }
    assertTrue(s.isWatched(episode("1")))
}
@Test fun markingWatchedAddsNoHistoryEntry() {
    val s = store(); s.setWatched(listOf(episode("1"), episode("2")), true)
    assertTrue(s.history.isEmpty())
}
@Test fun markingWatchedDropsResumeProgress() {
    val s = store(); s.saveProgress(episode("1"), 300_000, 600_000)
    s.setWatched(listOf(episode("1")), true)
    assertEquals(0f, s.progressOf(episode("1"))); assertTrue(s.continueWatchingAll.isEmpty())
}
@Test fun markingUnwatchedDropsProgress() {
    val s = store(); s.saveProgress(episode("1"), 300_000, 600_000); s.setWatched(listOf(episode("1")), true)
    s.saveProgress(episode("1"), 300_000, 600_000)
    s.setWatched(listOf(episode("1")), false)
    assertFalse(s.isWatched(episode("1"))); assertEquals(0f, s.progressOf(episode("1")))
}
@Test fun watchedIsPerProfile() {
    val s = store(); s.setWatched(listOf(episode("1")), true)
    storage.activeProfileId = storage.addProfile("Anna")!!.id; s.reloadForAccount()
    assertFalse(s.isWatched(episode("1")))
}
```

- [ ] **Step 2: Laufen lassen, muss scheitern**

Run: `./gradlew :shared:desktopTest --tests '*HistoryStoreTest*' > /tmp/t.log 2>&1; tail -20 /tmp/t.log`
Expected: Kompilierfehler `Unresolved reference: isWatched`

- [ ] **Step 3: Umsetzen**
  - `watched` als `mutableStateOf(store.watched())`, in `reloadForAccount()` neu laden.
  - `saveProgress`: ist die Folge `finished` und `item.isEpisode`, `watchKey` aufnehmen und speichern (unverändertes Verhalten für den Verlauf).
  - `setWatched`: nur `isEpisode`-Items; Schlüssel hinzufügen bzw. entfernen; in **beiden** Richtungen die Verlaufseinträge dieser Folgen (Vergleich über `watchKey`, nicht URL) entfernen und `saveHistory` – damit verschwinden Balken und „Weiterschauen“.
  - `isWatched(item) = item.watchKey in watched`.

- [ ] **Step 4: Tests grün** – Run wie Step 2, dann `./gradlew :shared:desktopTest > /tmp/t.log 2>&1; tail -5 /tmp/t.log` · Expected: `BUILD SUCCESSFUL`

- [ ] **Step 5: Commit** – `git commit -am "Mark finished episodes as watched and let users toggle them"`

---

### Task 3: Gemeinsame Helfer – nächste ungesehene Folge, Menüeinträge, Meta-Zeile

**Files:**
- Modify: `shared/src/commonMain/kotlin/de/vincentsberger/iptvplayer/shared/MovieDetails.kt` (`episodeMeta` Z. 21, neben `episodePosition` Z. 32)
- Create: `shared/src/commonMain/kotlin/de/vincentsberger/iptvplayer/shared/WatchedActions.kt`
- Test: `shared/src/commonTest/kotlin/de/vincentsberger/iptvplayer/shared/MovieDetailsTest.kt`, Create `.../shared/WatchedActionsTest.kt`

**Interfaces:**
- Consumes: `Favorites.isWatched/setWatched`, `Item.isEpisode` (Task 2); `Season`, `EpisodePosition`
- Produces:
  - `fun nextUpPosition(seasons: List<Season>, lastUrl: String?, isWatched: (Item) -> Boolean): EpisodePosition?`
  - `fun episodeMeta(durationSecs: Int?, progress: Float, watched: Boolean = false): String?`
  - `data class WatchedAction(val label: String, val watched: Boolean, val run: () -> Unit)` und
    `fun watchedActions(state: Favorites, seasons: List<Season>, episode: Item): List<WatchedAction>`

- [ ] **Step 1: Failing tests schreiben**

`MovieDetailsTest` (Staffeln aus zwei Seasons mit je 2 Folgen, IDs 1–4):

```kotlin
@Test fun nextUpIsLastWhenNotWatched() = assertEquals(EpisodePosition(0, 1), nextUpPosition(seasons, url("2")) { false })
@Test fun nextUpSkipsWatchedAcrossSeasons() =
    assertEquals(EpisodePosition(1, 0), nextUpPosition(seasons, url("2")) { it.id in setOf("2") })
@Test fun nextUpWithoutHistoryIsFirstUnwatchedIfAnyWatched() {
    assertEquals(EpisodePosition(0, 1), nextUpPosition(seasons, null) { it.id == "1" })
    assertNull(nextUpPosition(seasons, null) { false })
}
@Test fun nextUpStaysOnLastWhenEverythingWatched() = assertEquals(EpisodePosition(1, 1), nextUpPosition(seasons, url("4")) { true })
@Test fun episodeMetaShowsWatched() {
    assertEquals("45 min · Gesehen", episodeMeta(2700, 0f, watched = true))
    assertEquals("Gesehen", episodeMeta(null, 0f, watched = true))
    assertEquals("45 min · noch 23 min", episodeMeta(2700, 0.5f, watched = true)) // erneut angefangen: Fortschritt gewinnt
}
```

`WatchedActionsTest` (mit `HistoryStore` wie in `HistoryStoreTest`):

```kotlin
@Test fun unwatchedEpisodeOffersMarkWatchedForEpisodeAndSeason() =
    assertEquals(listOf("Als gesehen markieren", "Staffel als gesehen markieren"), watchedActions(s, seasons, ep1).map { it.label })
@Test fun fullyWatchedSeasonOffersUnwatched() {
    s.setWatched(seasons[0].episodes, true)
    assertEquals(listOf("Als ungesehen markieren", "Staffel als ungesehen markieren"), watchedActions(s, seasons, ep1).map { it.label })
}
@Test fun seasonActionMarksAllEpisodesOfThatSeasonOnly() {
    watchedActions(s, seasons, ep1)[1].run()
    assertTrue(seasons[0].episodes.all(s::isWatched)); assertFalse(seasons[1].episodes.any(s::isWatched))
}
@Test fun singleEpisodeSeasonAndMoviesGetNoSeasonAction() {
    assertEquals(1, watchedActions(s, listOf(Season("1", listOf(ep1))), ep1).size)
    assertTrue(watchedActions(s, seasons, movie).isEmpty())
}
```

- [ ] **Step 2: Laufen lassen, muss scheitern** – `./gradlew :shared:desktopTest --tests '*MovieDetailsTest*' --tests '*WatchedActionsTest*' > /tmp/t.log 2>&1; tail -20 /tmp/t.log` · Expected: `Unresolved reference: nextUpPosition`

- [ ] **Step 3: Umsetzen**
  - `nextUpPosition`: Startpunkt = `episodePosition(seasons, lastUrl)`. Ohne Startpunkt: erste ungesehene Folge, aber nur wenn irgendeine Folge gesehen ist, sonst `null`. Mit Startpunkt: ist er ungesehen → Startpunkt; sonst erste ungesehene danach (Staffeln flach durchlaufen); gibt es keine → Startpunkt.
  - `watchedActions`: leer, wenn `!episode.isEpisode`. Eintrag 1 schaltet die Folge um. Eintrag 2 nur, wenn die Staffel der Folge (über `episodePosition`) > 1 Folge hat; „ungesehen“, wenn alle Folgen der Staffel gesehen sind, sonst „gesehen“.

- [ ] **Step 4: Tests grün** – Run wie Step 2 · Expected: `BUILD SUCCESSFUL`

- [ ] **Step 5: Commit** – `git commit -am "Add next-up episode and watched menu actions to shared"`

---

### Task 4: TV – Haken, Menü, Sprung zur nächsten ungesehenen Folge

**Files:**
- Modify: `androidApp/src/main/java/de/vincentsberger/iptvplayer/app/ui/SeriesScreen.kt` (Sprung Z. 63–79, `EpisodeRow` Z. 176–200)
- Modify: `androidApp/src/main/java/de/vincentsberger/iptvplayer/app/ui/TvChrome.kt` (`itemMenu` Z. 193)

**Interfaces:**
- Consumes: `nextUpPosition`, `episodeMeta(…, watched)`, `watchedActions`, `AppState.isWatched`, `AppState.seasons` (Task 2/3)

- [ ] **Step 1: Sprung** – die eigene Suchschleife durch `nextUpPosition(seasons, vm.lastEpisodeOf(series)?.item?.url, vm::isWatched)` ersetzen.
- [ ] **Step 2: `EpisodeRow`** bekommt `watched: Boolean`: Häkchen-Plakette (`Icons.Rounded.CheckCircle`) oben rechts auf dem Vorschaubild, Meta-Zeile über `episodeMeta(…, watched)`. Farben/Formen nach Style-Lock.
- [ ] **Step 3: `itemMenu`** hängt für Folgen `watchedActions(vm, vm.seasons, item)` als `MenuAction` an (Icon `CheckCircle` bzw. `RemoveCircleOutline`), mit `Feedback.show("Als gesehen markiert" / "Als ungesehen markiert")`.
- [ ] **Step 4: Kompilieren + detekt** – `./gradlew :androidApp:compileDebugKotlin detekt > /tmp/t.log 2>&1; tail -15 /tmp/t.log` · Expected: `BUILD SUCCESSFUL`
- [ ] **Step 5: Im Emulator prüfen** (Demo-Server, s. CLAUDE.md): Folge bis zum Ende spulen → Haken; *OK halten* auf Folge → „Als ungesehen markieren“ → Haken weg; Serie neu öffnen → Fokus auf nächster ungesehener Folge.
- [ ] **Step 6: Commit** – `git commit -am "Show and toggle watched episodes on the TV"`

---

### Task 5: PC – Haken, Rechtsklick-Menü, Weiterschauen-Ziel

**Files:**
- Modify: `desktopApp/src/main/kotlin/de/vincentsberger/iptvplayer/desktop/ui/DetailModal.kt` (`SeriesDetail` Z. 275–325, `EpisodeRow` Z. 329)
- Test: `desktopApp/src/test/kotlin/de/vincentsberger/iptvplayer/desktop/ui/SeriesDetailTest.kt`

**Interfaces:**
- Consumes: wie Task 4; `WithContextMenu(items, content)` aus `Components.kt:526`

- [ ] **Step 1: Failing tests schreiben**

```kotlin
@Test fun watchedEpisodeShowsGesehen() {
    val app = testAppState(); app.setWatched(listOf(/* erste Folge aus SampleData, Serie 200 */), true)
    show(app); assertTrue(shown("Gesehen"))
}
@Test fun continueTargetsNextUnwatchedEpisode() {
    // erste Folge gesehen + im Verlauf als zuletzt gesehen → „Weiterschauen“ öffnet Folge 2
}
```

- [ ] **Step 2: Laufen lassen, muss scheitern** – `./gradlew :desktopApp:test --tests '*SeriesDetailTest*' > /tmp/t.log 2>&1; tail -20 /tmp/t.log`
- [ ] **Step 3: Umsetzen** – `target` und Staffelsprung über `nextUpPosition`; `EpisodeRow` mit `watched` (Plakette + `episodeMeta`), umschlossen von `WithContextMenu(watchedActions(app, seasons, ep).map { ContextMenuItem(it.label, it.run) })`.
- [ ] **Step 4: Tests grün** – Run wie Step 2, dann `./gradlew :desktopApp:test detekt > /tmp/t.log 2>&1; tail -5 /tmp/t.log`
- [ ] **Step 5: Commit** – `git commit -am "Show and toggle watched episodes on the desktop"`

---

### Task 6: iPhone – Haken, langes Drücken, Weiterschauen-Ziel

**Files:**
- Modify: `iosUi/src/iosMain/kotlin/de/vincentsberger/iptvplayer/ios/ui/DetailScreens.kt` (Ziel Z. 209–214, Liste Z. 297–303, `EpisodeRow` Z. 321)
- Modify: `iosUi/src/iosMain/kotlin/de/vincentsberger/iptvplayer/ios/ui/ContextMenu.kt` (Einträge für Folgen)

- [ ] **Step 1:** `target` über `nextUpPosition`; `current` markiert weiter die zuletzt gesehene Folge.
- [ ] **Step 2:** `EpisodeRow` mit `watched` (Plakette + `episodeMeta`); langes Drücken (`combinedClickable` wie `SearchTab.kt:220`) → `ContextMenu.show(ep)`.
- [ ] **Step 3:** `ContextMenuHost` zeigt für Folgen zusätzlich `watchedActions(app, app.seasons, item)`.
- [ ] **Step 4: Kompilieren** – `./gradlew :iosUi:compileKotlinIosSimulatorArm64 detekt > /tmp/t.log 2>&1; tail -15 /tmp/t.log` · Expected: `BUILD SUCCESSFUL`
- [ ] **Step 5: Commit** – `git commit -am "Show and toggle watched episodes on the iPhone"`

---

### Task 7: Doku und Abschluss

**Files:**
- Modify: `docs/PLATTFORMEN.md` (neue Zeile „Gesehene Folgen (Haken, von Hand umschaltbar)“ | ✅ | ✅ | ✅ |, bei den Serien-Zeilen)
- Modify: `README.md` (Abschnitt **Filme und Serien**: „**Gesehene Folgen** mit Haken – automatisch oder von Hand, auch für ganze Staffeln“)
- Modify: `docs/superpowers/specs/2026-11-30-watched-episodes-design.md` (Stand → „umgesetzt“)
- Modify: `docs/ROADMAP.md` nur, falls dort ein passender Punkt steht (streichen)

- [ ] **Step 1:** Doku anpassen wie oben.
- [ ] **Step 2: Gesamtlauf** – `./gradlew :shared:desktopTest :desktopApp:test detekt :androidApp:compileDebugAndroidTestKotlin :iosUi:compileKotlinIosSimulatorArm64 > /tmp/t.log 2>&1; tail -10 /tmp/t.log` · Expected: `BUILD SUCCESSFUL`
- [ ] **Step 3: TV-UI-Tests einmal am Ende** – `./gradlew :androidApp:connectedDebugAndroidTest > /tmp/t.log 2>&1; tail -10 /tmp/t.log` (Emulator nötig)
- [ ] **Step 4: Commit** – `git commit -am "Document watched episodes"`
