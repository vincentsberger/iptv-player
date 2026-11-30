# UI-Dateien aufteilen – Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Die drei größten UI-Sammeldateien (`desktop/ui/HomeScreen.kt` 1.536 Z., `desktop/ui/Components.kt` 796 Z., `app/ui/Components.kt` 806 Z.) nach Zuständigkeit in Dateien mit je ≤ 10 Funktionen aufteilen – ohne Verhaltensänderung.

**Architecture:** Reines Verschieben von Top-Level-Deklarationen innerhalb **desselben Pakets**. Aufrufer ändern sich dadurch nicht (gleiches Paket, keine Imports nötig). Einzige Code-Änderung: `private` → `internal`, wo eine Deklaration nach dem Schnitt aus einer anderen Datei genutzt wird.

**Tech Stack:** Kotlin, Compose Desktop (`desktopApp`), androidx Compose + tv-material (`androidApp`), detekt.

**Spec:** keine – Auslöser war die Analyse „viele Imports“ (Ø 27 Imports/Datei; Spitzenreiter sind diese drei Dateien mit 156–169 Imports, ~80 % davon Compose).

## Global Constraints

- Paketnamen bleiben: `de.vincentsberger.iptvplayer.desktop.ui` bzw. `de.vincentsberger.iptvplayer.app.ui`.
- Keine Umbenennung von Deklarationen, keine Signaturänderung, keine Logikänderung. Nur `private` → `internal`, wo nötig.
- Jede neue Datei: **≤ 10 Top-Level-Funktionen**. detekt `TooManyFunctions` hat den Default `thresholdInFiles: 11` (keine Überschreibung in `config/detekt/detekt.yml`).
- Jede Datei mit genau einer öffentlichen Top-Level-Klasse heißt wie die Klasse (detekt `MatchingDeclarationName`).
- Ein vorhandenes `@file:`-Annotation-Präfix (z. B. `@file:OptIn(...)`) wird in jede neue Datei übernommen, die es braucht.
- KDoc/Kommentare deutsch, Zeilen bis 160, Commits englisch ohne Co-Authored-By.
- Branch `refactor/split-ui-files` von `master`, **erst nachdem `feat/watched-episodes` gemergt ist** (der Branch ändert `app/ui/Components.kt`, u. a. `WatchedBadge`).
- PR-Label `platform:mehrere`. `docs/PLATTFORMEN.md` bleibt unverändert (keine Funktionsänderung).

## Review Focus

- **`private` → `internal` übersehen:** führt zu „Unresolved reference“. Fällt beim Kompilieren auf, deshalb kompiliert jeder Task.
- **Namenskollision durch `internal`:** Ein bisher privater Name (z. B. `ConfirmDialog`, `Smooth`) kann im Paket schon in einer anderen Datei existieren und kollidiert dann als `internal`. Prüfung: `git grep -nw <Name> -- <ui-Verzeichnis>` vor dem Hochstufen. Bei Kollision bleibt er `private` in der Datei, die ihn nutzt.
- **Fehlende `@file:OptIn`:** Compose-Material3- oder Animation-APIs liefern dann eine Warnung bzw. einen Fehler. Kompilieren und detekt zeigen das.
- **Stille Verhaltensänderung durch Neuschreiben statt Verschieben:** Code wird blockweise kopiert, nie umformuliert. Prüfung pro Task: `git diff --stat` zeigt ungefähr gleich viele eingefügte wie gelöschte Zeilen (Differenz nur durch Imports und Dateiköpfe).
- **detekt-Baseline verliert Altbefunde:** Baseline-IDs enthalten den Dateinamen (`MaxLineLength:HomeScreen.kt$…`). Nach dem Verschieben tauchen 38 Altbefunde als „neu“ auf. Sie werden in Task 4 per `detektBaseline` umgezogen, und der Diff darf nur umbenannte Einträge plus weggefallene `TooManyFunctions` zeigen.

## Vorgehen je Datei (gilt für Task 1–3)

- **1. Kopieren:** Jede Zielgruppe (Tabelle im Task) mit Dateikopf (Lizenz/Paket/`@file:`) und dem vollständigen Import-Block der Quelldatei in die neue Datei kopieren. Deklarationen samt KDoc und Annotationen blockweise übernehmen.
- **2. Imports ausdünnen:** Ein Import bleibt, wenn sein letztes Segment (bzw. sein `as`-Alias) im Rumpf der neuen Datei als ganzes Wort vorkommt. Gilt auch für Extension-Imports wie `dp`, `sp`, `getValue`/`setValue` (die stehen als `by` im Code → `getValue`/`setValue` behalten, sobald `by remember`/`by …collectAsState` vorkommt).
- **3. Sichtbarkeit:** `private` → `internal` nur für Deklarationen, die die Spalte „wird genutzt von“ nennt.
- **4. Quelle leeren:** Die verschobenen Blöcke aus der Quelldatei löschen. Ist sie leer, wird sie gelöscht (`git rm`).

---

### Task 1: Desktop `Components.kt` aufteilen

**Files** (alle unter `desktopApp/src/main/kotlin/de/vincentsberger/iptvplayer/desktop/ui/`):

| Neue Datei | Deklarationen (Quelle `Components.kt`) | private → internal |
|---|---|---|
| `Palette.kt` | `data class Palette`, `desktopPalette`, `Anthrazit`, `LocalPalette`, `LocalCompact`, Farb-Getter `BgDeep` … `Danger`, `FocusRing` | – |
| `Theme.kt` | `archivo`, `ArchivoFamily`, `MonoFamily`, `Mono`, `appTypography`, `AppTheme`, `DepthBackground`, `Modifier.panel`, `Corner`, `SmallCorner`, `Modifier.focusRing`, `Modifier.handCursor` | – |
| `Headings.kt` | `Headline`, `Kicker`, `Rule`, `Masthead`, `PageHeader`, `TitleWithIcon`, `sectionIcon`, `SelectionMark`, `fieldColors` | – |
| `Buttons.kt` | `PrimaryButton`, `SecondaryButton`, `DangerButton` | – |
| `StatusViews.kt` | `ProgressBar`, `Loading`, `ErrorView`, `EmptyView` | – |
| `PlaylistLoading.kt` | `PlaylistLoadingScreen`, `PlaylistLoadingView`, `PlaylistOverviewScreen`, `OverviewLine`, `LoadingStep` | – |
| `Cards.kt` | `ChannelLogo`, `BoxScope.FavoriteToggle`, `MediaCard`, `WithContextMenu`, `favoriteMenuLabel`, `PosterWidth`, `WideWidth`, `cardSize`, `cardColumns`, `HOVER_RING` | `HOVER_RING`, falls `ItemsRow` es nutzt |
| `ItemsRow.kt` | `ItemsRow`, `SCROLLBAR_SPACE`, `RowPager` | – |
| `MediaBadges.kt` (vorhanden, 24 Z.) | **anhängen:** `LiveDot`, `KeyCap`, `TagChip`, `FlagFont`, `FlagOrTag`, `LiveBadge` | – |
| `Transitions.kt` | `Smooth`, `screenTransition`, `tabTransition` | – |

`Components.kt` wird danach gelöscht. Damit fällt auch der Baseline-Eintrag `MatchingDeclarationName:Components.kt` weg.

**Interfaces:** Produces: alle oben genannten Namen unverändert im Paket `…desktop.ui`, sichtbar wie bisher.

- [ ] **Step 1:** Dateien laut Tabelle nach „Vorgehen je Datei“ anlegen und `Components.kt` löschen.
- [ ] **Step 2: Kompilieren**
  Run: `./gradlew :desktopApp:compileKotlin > build/split.log 2>&1; tail -20 build/split.log`
  Expected: `BUILD SUCCESSFUL`. Bei „Unresolved reference X“: X in der Quelldatei auf `internal` setzen (Kollision vorher prüfen, siehe Review Focus).
- [ ] **Step 3: Tests**
  Run: `./gradlew :desktopApp:test > build/split.log 2>&1; tail -5 build/split.log`
  Expected: `BUILD SUCCESSFUL`.
- [ ] **Step 4: Größen prüfen**
  Run: `for f in Palette Theme Headings Buttons StatusViews PlaylistLoading Cards ItemsRow MediaBadges Transitions; do grep -cE '^\s*(private |internal )?fun ' desktopApp/src/main/kotlin/de/vincentsberger/iptvplayer/desktop/ui/$f.kt; done`
  Expected: jede Zahl ≤ 10.
- [ ] **Step 5: Commit**
  ```bash
  git add -A desktopApp/src/main/kotlin/de/vincentsberger/iptvplayer/desktop/ui/
  git commit -m "Split desktop Components.kt by responsibility"
  ```

---

### Task 2: Desktop `HomeScreen.kt` aufteilen

**Files** (gleiches Verzeichnis):

| Neue Datei | Deklarationen (Quelle `HomeScreen.kt`) | private → internal |
|---|---|---|
| `HomeScreen.kt` (bleibt) | `Tab.icon`, `HomeScreen` | – |
| `Sidebar.kt` | `Sidebar`, `clockText`, `SidebarHeader`, `SidebarItem`, `ShortcutCap`, `AccountBlock`, `accountHostOf` | `Sidebar` |
| `CategoryList.kt` | `NavRow`, `CategoryHeading`, `CategoryList`, `categoryIcon` | `CategoryHeading`, `CategoryList` (genutzt von Live + Browse) |
| `LiveScreen.kt` | `liveSubtitle`, `LiveScreen`, `ChannelRow`, `LiveInfo`, `LiveInfoContent`, `ProgrammeList` | `LiveScreen` |
| `BrowseScreen.kt` | `BrowseScreen`, `FavoritesScreen` | beide |
| `Updates.kt` | `appVersion`, `isStoreBuild`, `openInBrowser`, `DesktopUpdates`, `UpdateSettings`, `UpdateHint` | `DesktopUpdates`, `UpdateSettings`, `UpdateHint` |
| `StartScreen.kt` | `StartScreen`, `greeting`, `AccountLine`, `ChooseCategoriesCard`, `StartScreenContent`, `EMPTY_START_HEIGHT` | `StartScreen` |
| `SearchScreen.kt` | `SearchScreen`, `SearchSection`, `RecentSearches` | `SearchScreen` |
| `SettingsScreen.kt` | `SettingsPart`, `currentSettingsPart`, `SettingsTocMinWidth`, `SettingsScreen`, `SettingsToc`, `SettingsPanel`, `SettingsSubheading`, `SettingSwitch`, `ConfirmDialog` | `SettingsScreen`, `SettingsSubheading`, `SettingSwitch`, `ConfirmDialog` |
| `SettingsSections.kt` | `AccountSettings`, `PlaybackSettings`, `FilterSettings`, `AppSettings`, `BandwidthChoice`, `ColorThemeChoice`, `ShortcutList` | `AccountSettings`, `PlaybackSettings`, `FilterSettings`, `AppSettings` |
| `SettingsHome.kt` | `DashboardSettings`, `CountrySettings`, `CountryChip`, `HomeRowSettings` | `DashboardSettings`, `CountrySettings`, `HomeRowSettings` |

Die Spalte „private → internal“ beruht auf der Nutzungsanalyse (z. B. `CategoryList` in Z. 520 und 836, `DesktopUpdates` in Z. 964 und 1037). Welche Settings-Abschnitte `SettingsPanel` aufruft, entscheidet der Compiler: Was dort „Unresolved“ meldet, wird `internal`.

**Interfaces:** Consumes: Task 1 (Namen unverändert, daher keine Wirkung). Produces: keine neuen Namen.

- [ ] **Step 1:** Dateien laut Tabelle anlegen und die Blöcke aus `HomeScreen.kt` entfernen.
- [ ] **Step 2: Kompilieren** – wie Task 1 Step 2.
- [ ] **Step 3: Tests** – wie Task 1 Step 3.
- [ ] **Step 4: Größen prüfen** – wie Task 1 Step 4 mit den elf Dateien dieses Tasks. Expected: jede Zahl ≤ 10.
- [ ] **Step 5: Sichtprüfung am PC**
  Run: `./gradlew :desktopApp:run` und Start, Live (Kategorie wechseln), Filme, Suche und Einstellungen (jeden Abschnitt im Inhaltsverzeichnis) einmal öffnen.
  Expected: alles sieht aus und reagiert wie vorher.
- [ ] **Step 6: Commit**
  ```bash
  git add -A desktopApp/src/main/kotlin/de/vincentsberger/iptvplayer/desktop/ui/
  git commit -m "Split desktop HomeScreen.kt into one file per screen"
  ```

---

### Task 3: TV `Components.kt` aufteilen

**Files** (alle unter `androidApp/src/main/java/de/vincentsberger/iptvplayer/app/ui/`):

| Neue Datei | Deklarationen (Quelle `Components.kt`) | private → internal |
|---|---|---|
| `Theme.kt` | `LocalPalette`, Farb-Getter `BgDeep` … `FocusFg`, `Shade`, `DepthBackground`, `Modifier.panel`, `Corner`, `SmallCorner`, `Archivo`, `Mono`, `AppTypography`, `AppTheme` | – |
| `Headings.kt` | `Icon`, `Headline`, `TitleWithIcon`, `Kicker`, `Rule`, `Masthead`, `sectionIcon`, `SectionTitle`, `SelectionMark` | – |
| `Controls.kt` | `ButtonStyle`, `TvButton`, `TvTextField`, `dpadDirection` | – |
| `StatusViews.kt` | `Shimmer`, `Spinner`, `ProgressBar`, `ErrorView`, `EmptyView` | – |
| `Cards.kt` | `Modifier.onFocused`, `cardColors`, `cardBorder`, `FavoriteBadge`, `WatchedBadge`, `OfflineBadge`, `PosterCard`, `LogoCard`, `ChannelLogo` | `Modifier.onFocused`, falls andernorts genutzt |
| `ContentRow.kt` | `PosterHeightForShowAll`, `ContentRow` | – |
| `MediaBadges.kt` (vorhanden, 24 Z.) | **anhängen:** `LiveDot`, `Clock`, `FlagOrTag`, `TagChip`, `LiveBadge` | – |
| `Transitions.kt` | `Smooth`, `screenTransition`, `tabTransition` | – |
| `PlaylistLoading.kt` | `PlaylistOverviewScreen`, `PlaylistLoadingScreen`, `LoadingStep` | – |

`Components.kt` wird danach gelöscht. `ButtonStyle` ist eine Enum neben `TvButton` und `TvTextField`, also kein Fall für `MatchingDeclarationName`. Meldet detekt es doch, bekommt `ButtonStyle` eine eigene Datei `ButtonStyle.kt`.

**Interfaces:** unverändert (gleiches Paket, gleiche Namen).

- [ ] **Step 1:** Dateien laut Tabelle anlegen und `Components.kt` löschen.
- [ ] **Step 2: Kompilieren**
  Run: `./gradlew :androidApp:compileDebugKotlin :androidApp:compileDebugAndroidTestKotlin > build/split.log 2>&1; tail -20 build/split.log`
  Expected: `BUILD SUCCESSFUL`.
- [ ] **Step 3: Größen prüfen** – wie Task 1 Step 4 für die neun Dateien dieses Tasks. Expected: jede Zahl ≤ 10.
- [ ] **Step 4: Commit**
  ```bash
  git add -A androidApp/src/main/java/de/vincentsberger/iptvplayer/app/ui/
  git commit -m "Split TV Components.kt by responsibility"
  ```

---

### Task 4: detekt-Baseline umziehen, Gesamtprüfung, PR

**Files:** Modify: `config/detekt/baseline.xml`

- [ ] **Step 1: detekt ohne Baseline-Anpassung laufen lassen**
  Run: `./gradlew detekt > build/split.log 2>&1; grep -E '^\S+ - ' build/split.log | sed -E 's/ - .*//' | sort | uniq -c`
  Expected: nur Regeln, die schon in der Baseline für die alten Dateien stehen (`MaxLineLength`, `LongParameterList`, `EmptyElseBlock`), jetzt mit neuen Dateinamen. Jede **andere** Regel ist ein neuer Befund und wird im Code behoben, nicht eingefroren.
- [ ] **Step 2: Baseline neu erzeugen**
  Run: `./gradlew detektBaseline && git diff --stat config/detekt/baseline.xml`
- [ ] **Step 3: Baseline-Diff prüfen**
  Run: `git diff config/detekt/baseline.xml | grep -E '^[+-]\s*<ID>' | sed -E 's/^([+-])\s*<ID>([A-Za-z]+):.*/\1 \2/' | sort | uniq -c`
  Expected: `+`/`-` von `MaxLineLength` gleichen sich aus (gleiche Anzahl). `TooManyFunctions` hat genau drei `-` (app/Components, desktop/Components, desktop/HomeScreen; der iOS-Eintrag bleibt), `MatchingDeclarationName` genau ein `-`, und es gibt keine neue Regel mit `+`.
- [ ] **Step 4: Gesamtlauf**
  Run: `./gradlew :shared:desktopTest :desktopApp:test detekt > build/split.log 2>&1; tail -5 build/split.log` und anschließend den Kompilierlauf aus CLAUDE.md (`:androidApp:compileDebugKotlin … :iosUi:compileKotlinIosSimulatorArm64`).
  Expected: `BUILD SUCCESSFUL`.
- [ ] **Step 5: TV-Sichtprüfung im Emulator** (statt `connectedDebugAndroidTest`, da keine Logik geändert wurde)
  Start, eine Reihe, eine Kachel mit Fokus, die Suche und den Ladebildschirm nach dem Login einmal ansehen. Expected: unverändert.
- [ ] **Step 6: Commit**
  ```bash
  git add config/detekt/baseline.xml
  git commit -m "Move detekt baseline entries to the split UI files"
  ```
- [ ] **Step 7:** Branch pushen und PR anlegen (Titel deutsch: „UI-Sammeldateien nach Zuständigkeit aufteilen“, Label `platform:mehrere`). Steht in `docs/ROADMAP.md` unter „Technik intern“ ein passender Punkt, wird er gestrichen.
