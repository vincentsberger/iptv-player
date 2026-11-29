# Sortieren und Filtern – Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans. Steps use checkbox (`- [ ]`) syntax.

**Goal:** Leiste über der Titel-Liste (TV/PC) zum Sortieren und Filtern, Logik in shared.
**Spec:** `docs/superpowers/specs/2026-11-29-browse-sort-filter-design.md`

## Global Constraints
- Texte: „Sortieren: <X>“, „Genre: alle|<G>“, „Jahr: alle|2010er“, „Bewertung: alle|ab 7“, „✕ zurücksetzen“, Listeneinträge Genre „Drama (312)“.
- Sortier-Namen: „Standard“, „A–Z“, „Jahr“, „Bewertung“, „Zuletzt hinzugefügt“. Jahrzehnte „2020er“, „2010er“, „2000er“, „1990er“, „Älter“.
- Genre-Schwelle 20 %. Speicherschlüssel `p:<profil>:browse:<SECTION>`.

## Review Focus
- Gespeichertes Genre gibt es in der neuen Kategorie nicht → Liste nicht leer „verriegeln“: Genre-Filter, das in der Kategorie nicht vorkommt, wird ignoriert → Test Task 1.
- Profilwechsel → Optionen des anderen Profils → Test Task 1.
- Kaputter gespeicherter Wert → Standard → Test Task 1.
- Kategorie „Weiterschauen“: Standard-Sortierung behält die Verlaufsreihenfolge → Test Task 1.

### Task 1: shared
**Files:** neu `shared/…/BrowseOptions.kt` (Modell, `applyBrowseOptions`, `genreChoices`, Texte, Kodierung), `Storage.kt` (`browseOptions`), `state/CatalogStore.kt` (`browseOptions/setBrowseOptions/genresOf`), `AppState`-Fassade; Test `shared/src/commonTest/…/BrowseOptionsTest.kt`.
**Produces:** `enum class BrowseSort { DEFAULT, AZ, YEAR, RATING, ADDED }`, `enum class Decade(val label: String) { D2020, D2010, D2000, D1990, OLDER }`, `data class BrowseOptions(sort, genre: String?, decade: Decade?, minRating: Int?) { val active: Boolean }`, `fun applyBrowseOptions(items: List<Item>, o: BrowseOptions, genresOf: (Item) -> List<String>?): List<Item>`, `fun genreChoices(items, genresOf): List<Pair<String, Int>>`, `Catalog.browseOptions(s)`, `setBrowseOptions(s, o)`, `genresOf(item)`; Labels `sortLabel`, `genreButtonLabel`, `decadeButtonLabel`, `ratingButtonLabel`.
- [ ] Tests → RED → umsetzen → GREEN → Commit `Sort and filter movies and series in shared`.

### Task 2: PC – Leiste
**Files:** `desktopApp/…/ui/HomeScreen.kt:~824` (Liste + Leiste), neu `desktopApp/…/ui/BrowseOptionsBar.kt`, Einstellungen `HomeScreen.kt:1293` (Schalter weg); Test `desktopApp/src/test/…/ui/BrowseOptionsBarTest.kt`.
- [ ] Test: Sortieren auf Bewertung ändert Reihenfolge; Bewertung ab 7 ändert „N Titel“; zurücksetzen; Genre-Knopf fehlt ohne Genres → umsetzen → Commit `Desktop: sort and filter bar for movies and series`.

### Task 3: TV – Leiste
**Files:** `androidApp/…/ui/BrowseScreens.kt:~166` (Liste + Leiste), Einstellungen `BrowseScreens.kt:503`; Test `androidApp/src/androidTest/…/BrowseOptionsBarTest.kt`.
- [ ] wie PC, Auswahl über das Optionsmenü → Commit `TV: sort and filter bar for movies and series`.

### Task 4: Doku + Gesamtprüfung
- [ ] PLATTFORMEN, Spec `umgesetzt`, ROADMAP prüfen; alle Prüfungen inkl. iOS und TV-Suite → Commit `Document sort and filter`.
