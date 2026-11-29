# Farbthemen – Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Vier Farbthemen (Standard „Anthrazit & Bernstein“), je Profil gespeichert, auf TV und PC umschaltbar ohne Neustart.

**Architecture:** `shared` bekommt eine `data class Palette` mit vier Instanzen hinter `enum class ColorTheme`; das gewählte Theme
liegt je Person in `Storage` und als Compose-State in `SettingsStore`. TV und PC stellen die aktive Palette über ein
`staticCompositionLocalOf` bereit; die bisherigen Farbnamen (`Bg`, `Signal`, …) werden `@Composable`-Getter. iPhone bleibt fest auf Anthrazit.

**Tech Stack:** Kotlin Multiplatform, Compose (androidx/tv-material, Compose Desktop), kotlin.test, Compose UI Tests.

**Spec:** `docs/superpowers/specs/2026-11-29-color-themes-design.md`

## Global Constraints

- Branch `feat/color-themes` von `master`. Commits englisch, **ohne Co-Authored-By**. Bezeichner englisch, KDoc deutsch, Zeilen bis 160.
- Theme-Labels exakt: „Anthrazit & Bernstein“, „Schiefer & Eisblau“, „Nachtblau & Petrol“, „OLED-Schwarz“.
- Farbwerte exakt aus der Tabelle der Spec; Feinjustieren nur, wenn `PaletteTest` sonst rot wäre.
- Standard und Rückfall bei leerem/unbekanntem Wert: `ColorTheme.ANTHRAZIT`.
- Speicherschlüssel `p:<profileId>:theme`, Wert = Enum-Name. **Nicht** in `PER_PROFILE_KEYS` (die hängen am Anbieter).
- App-Icon, Android-`themes.xml`, Logo-Animation, `Shade` über Video und das iPhone bleiben Anthrazit.
- detekt: neue Befunde beheben, nicht in die Baseline.

## Review Focus

- **Profil-ID wird wiederverwendet:** Anna (id 2) gelöscht, neues Profil bekommt wieder id 2 → muss mit Anthrazit starten, nicht Annas Theme erben. → Task 2, `newProfileWithReusedIdStartsWithDefault`.
- **Anbieter wechseln/löschen:** Theme bleibt stehen. → Task 2, `themeSurvivesAccountSwitch`.
- **Kaputter/alter Wert im Speicher** (Enum später umbenannt): kein Absturz, Anthrazit. → Task 2, `unknownStoredValueFallsBackToDefault`.
- **Start mit offener „Wer schaut?“-Frage:** Theme des zuletzt aktiven Profils, kein Sprung. → Task 2, `themeOfLastActiveProfileAppliesBeforeChoice`.
- **TV: Fokus nach dem Umschalten** bleibt auf dem gewählten Knopf (kein Neuaufbau der Navigation). → Task 3, `choosingThemeKeepsFocus`.

---

### Task 1: Palette als Daten, vier Themes, Kontrasttest über alle

**Files:**
- Modify: `shared/src/commonMain/kotlin/de/vincentsberger/iptvplayer/shared/Palette.kt`
- Modify: `shared/src/commonTest/kotlin/de/vincentsberger/iptvplayer/shared/PaletteTest.kt`
- Modify (nur Umbenennung der Zugriffe, Verhalten gleich): `androidApp/…/app/ui/Components.kt:156-170`, `iosUi/…/ios/ui/Theme.kt`,
  `iosUi/…/ios/ui/design/Logo.kt:59`, `desktopApp/…/desktop/ui/{Components,Logo,StatsOverlay,LoginScreen,HomeScreen}.kt`,
  `desktopApp/src/test/…/desktop/ui/KeyboardUiTest.kt:75`
- Modify: `tools/brand/make_icons.py:18-21`

**Interfaces:**
- Produces:
  - `data class Palette(val bgDeep: Long, val bg: Long, val surface0: Long, val surface1: Long, val surface2: Long, val line: Long, val text: Long, val textSoft: Long, val muted: Long, val signal: Long, val onSignal: Long, val danger: Long, val focusBg: Long, val focusFg: Long, val shade: Long)`
    mit `companion object { val Anthrazit: Palette; val Schiefer: Palette; val Nachtblau: Palette; val Oled: Palette }`
  - `enum class ColorTheme(val label: String, val palette: Palette) { ANTHRAZIT, SCHIEFER, NACHTBLAU, OLED; companion object { fun fromName(name: String?): ColorTheme } }`
    (`fromName`: unbekannt/null → `ANTHRAZIT`)

- [ ] **Step 1: Branch anlegen** – `git switch -c feat/color-themes`; Spec und Plan als ersten Commit („Add the color themes design and plan“).
- [ ] **Step 2: PaletteTest auf alle Themes umstellen (schlägt beim Kompilieren fehl)**

```kotlin
@Test fun textIsReadableOnEverySurface() = ColorTheme.entries.forEach { t -> with(t.palette) {
    listOf(bgDeep, bg, surface0, surface1, surface2).forEach { s ->
        assertContrast("${t.name} Text", text, s); assertContrast("${t.name} TextSoft", textSoft, s); assertContrast("${t.name} Muted", muted, s)
    } } }
// accentAndErrorsStayReadableAsText, focusStandsOutFromTheListAndCarriesText: gleiche Regeln wie heute, je Theme, Theme-Name im Text.
@Test fun defaultIsAnthrazitAndLabelsAreUnique() {
    assertEquals(ColorTheme.ANTHRAZIT, ColorTheme.fromName(null))
    assertEquals(ColorTheme.ANTHRAZIT, ColorTheme.fromName("GIBTSNICHT"))
    assertEquals(ColorTheme.SCHIEFER, ColorTheme.fromName("SCHIEFER"))
    assertEquals(ColorTheme.entries.size, ColorTheme.entries.map { it.label }.toSet().size)
}
```

- [ ] **Step 3: Run** `./gradlew :shared:desktopTest --tests '*PaletteTest*' > /tmp/…/t1.log 2>&1; tail -20` → FAIL (unresolved `ColorTheme`).
- [ ] **Step 4: `Palette.kt` umbauen** – Werte aus der Spec-Tabelle. KDoc der Klasse bleibt sinngemäß, je Instanz eine Zeile Charakter.
  Alle bisherigen `Palette.X`/`Tokens.X`-Zugriffe mechanisch auf `Palette.Anthrazit.x` umstellen (noch kein Umschalten).
  `make_icons.py`: nur den `Anthrazit = Palette(`-Block bis zur schließenden Klammer lesen, `name = 0xAARRGGBB` parsen und die Schlüssel
  auf die bisherigen Namen abbilden (`bg` → `Bg`, `focusBg` → `FocusBg`, also erster Buchstabe groß).
- [ ] **Step 5: Run** `./gradlew :shared:desktopTest :desktopApp:test` und
  `./gradlew :androidApp:compileDebugKotlin :androidApp:compileDebugAndroidTestKotlin :iosUi:compileKotlinIosSimulatorArm64` → alles grün;
  `python3 tools/brand/make_icons.py --help` oder Trockenlauf ohne Traceback; `git status` zeigt keine veränderten Icon-Dateien nach einem Lauf.
- [ ] **Step 6: Commit** – „Turn the palette into data with four color themes“.

---

### Task 2: Theme je Person speichern

**Files:**
- Modify: `shared/src/commonMain/kotlin/de/vincentsberger/iptvplayer/shared/data/Storage.kt` (bei `activeProfileId`/`removeProfile`, ~165-200)
- Modify: `shared/src/commonMain/kotlin/de/vincentsberger/iptvplayer/shared/state/SettingsStore.kt`
- Modify: `shared/src/commonMain/kotlin/de/vincentsberger/iptvplayer/shared/state/ProfileStore.kt`
- Modify: `shared/src/commonMain/kotlin/de/vincentsberger/iptvplayer/shared/AppState.kt:151` (Verdrahtung)
- Test: `shared/src/commonTest/kotlin/de/vincentsberger/iptvplayer/shared/ColorThemeSettingTest.kt`

**Interfaces:**
- Consumes: `ColorTheme`, `ColorTheme.fromName` (Task 1)
- Produces:
  - `Storage.colorTheme: String?` (get/set für das **aktive** Profil, Schlüssel `p:<activeProfileId>:theme`); `Storage.removeProfile` löscht `p:<id>:theme`.
  - `Settings.colorTheme: ColorTheme` (var, Compose-State; damit auch `AppState.colorTheme`)
  - `SettingsStore.reloadColorTheme()` – liest neu aus `Storage`; `ProfileStore` ruft es nach `switchProfile` und nach `removeProfile` des aktiven Profils
    (Konstruktor `ProfileStore(store, favs, settings)`).

- [ ] **Step 1: Failing tests** in `ColorThemeSettingTest` (Hilfen wie in `ProfileSwitchTest`: `InMemoryKeyValueStore`, `Storage(kv).addProfile("Anna")`, `testAppState(kv = kv)`):
  - `defaultIsAnthrazit` – frische App → `ColorTheme.ANTHRAZIT`.
  - `choiceIsKeptAfterRestart` – `colorTheme = SCHIEFER`, neue `testAppState(kv = kv)` → `SCHIEFER`.
  - `eachProfileHasItsOwnTheme` – Profil 1 `NACHTBLAU`, `switchProfile(anna)` → `ANTHRAZIT`; Anna `OLED`; zurück zu 1 → `NACHTBLAU`.
  - `themeSurvivesAccountSwitch` – Theme setzen, Anbieter wechseln (Vorgehen wie `AccountSwitchTest`) und zurück, sowie anderen Anbieter löschen → unverändert.
  - `newProfileWithReusedIdStartsWithDefault` – Anna `OLED`, Anna löschen, `addProfile("Ben")` (bekommt id 2) → nach Wechsel zu Ben `ANTHRAZIT`.
  - `unknownStoredValueFallsBackToDefault` – `kv.putString("p:1:theme", "LILA")` → `ANTHRAZIT`.
  - `themeOfLastActiveProfileAppliesBeforeChoice` – Anna aktiv mit `SCHIEFER`, neue App mit offener Profilauswahl (`profileChoicePending == true`) → `SCHIEFER`.
- [ ] **Step 2: Run** `./gradlew :shared:desktopTest --tests '*ColorThemeSettingTest*'` → FAIL (unresolved `colorTheme`).
- [ ] **Step 3: Implementieren** nach den Interfaces oben; `colorTheme`-Setter schreibt `theme.name` in `Storage` und setzt den State.
- [ ] **Step 4: Run** `./gradlew :shared:desktopTest :desktopApp:test` → alles grün (inkl. `ProfileSwitchTest`).
- [ ] **Step 5: Commit** – „Remember the color theme per profile“.

---

### Task 3: TV schaltet um

**Files:**
- Modify: `androidApp/src/main/java/de/vincentsberger/iptvplayer/app/ui/Components.kt:156-170, 213-226` (Farben, `AppTheme`)
- Modify: `androidApp/src/main/java/de/vincentsberger/iptvplayer/app/MainActivity.kt:99`
- Modify: `androidApp/src/main/java/de/vincentsberger/iptvplayer/app/ui/BrowseScreens.kt` (Einstellungen, vor `SettingsPanel("Wiedergabe")` bei ~427)
- Modify: alle TV-Dateien, die danach nicht mehr kompilieren (Farben außerhalb von Composables)
- Test: `androidApp/src/androidTest/java/de/vincentsberger/iptvplayer/app/ColorThemeSettingsTest.kt`

**Interfaces:**
- Consumes: `Palette`, `ColorTheme`, `AppState.colorTheme` (Task 1, 2)
- Produces: `val LocalPalette = staticCompositionLocalOf { Palette.Anthrazit }` (shared-Typ); `fun AppTheme(palette: Palette, content: @Composable () -> Unit)`;
  Testtags `setting:theme:<ENUM_NAME>`.

- [ ] **Step 1: Failing UI-Test** (Aufbau wie `ProfileSettingsTest`):
  - `choosingThemeAppliesIt` – Knopf `setting:theme:SCHIEFER` klicken → `vm.colorTheme == SCHIEFER`, Knopf zeigt „✓“ im Text.
  - `choosingThemeKeepsFocus` – nach dem Klick ist `setting:theme:SCHIEFER` weiterhin fokussiert (`assertIsFocused()`).
- [ ] **Step 2: Run** `./gradlew :androidApp:compileDebugAndroidTestKotlin` → FAIL (Tags/State fehlen).
- [ ] **Step 3: Umbauen** – Farben in `Components.kt` werden `val Bg: Color @Composable @ReadOnlyComposable get() = Color(LocalPalette.current.bg)` usw. (alle 14 außer `Shade`,
  das bleibt fest `Color(Palette.Anthrazit.shade)`). `AppTheme(palette)` stellt `LocalPalette` bereit; `MainActivity` übergibt `vm.colorTheme.palette`.
  Kompilierfehler außerhalb von Composables: Farbe im umgebenden Composable in eine `val` holen bzw. `Modifier`-Fabriken auf `composed {}` (wie PC-`panel()`).
  Einstellungen: `SettingsPanel("Farben")` mit einem `TvButton` je `ColorTheme` (Label = `label`, „✓“ wie bei der Länderauswahl, kleine Farbprobe aus `bg` + `signal`).
- [ ] **Step 4: Run** `./gradlew :androidApp:compileDebugKotlin :androidApp:compileDebugAndroidTestKotlin` → grün. (Der Geräte-Testlauf kommt einmal in Task 5.)
- [ ] **Step 5: Commit** – „Switch the color theme on the TV“.

---

### Task 4: PC schaltet um

**Files:**
- Modify: `desktopApp/src/main/kotlin/de/vincentsberger/iptvplayer/desktop/ui/Components.kt:164-180, 233-245, 298`
- Modify: `desktopApp/src/main/kotlin/de/vincentsberger/iptvplayer/desktop/Main.kt:110-116`
- Modify: `desktopApp/src/main/kotlin/de/vincentsberger/iptvplayer/desktop/ui/HomeScreen.kt:294, 1315` (`SidebarBg`, `AppSettings`)
- Modify: `desktopApp/src/main/kotlin/de/vincentsberger/iptvplayer/desktop/ui/LoginScreen.kt:260`
- Test: `desktopApp/src/test/kotlin/de/vincentsberger/iptvplayer/desktop/ui/ColorThemeSettingsTest.kt`

**Interfaces:**
- Consumes: `Palette`, `ColorTheme`, `AppState.colorTheme`
- Produces: `fun desktopPalette(p: de.vincentsberger.iptvplayer.shared.Palette): Palette` (ersetzt die feste `Anthrazit`-Instanz, Fonts einmalig);
  PC-`Palette` bekommt zusätzlich `bgDeep`, `textSoft`, `focusBg`; `SidebarBg`, `FocusRing`, der `TextSoft` im Login und der Fenstergrund lesen daraus.
  Testtags `setting:theme:<ENUM_NAME>`.

- [ ] **Step 1: Failing test** (Aufbau wie `DashboardSettingsTest`):
  - `choosingThemeAppliesIt` – Einstellungen öffnen, `setting:theme:NACHTBLAU` klicken → `app.colorTheme == NACHTBLAU`.
  - `paletteFollowsTheme` – `desktopPalette(ColorTheme.OLED.palette).bg == Color(0xFF000000)`.
- [ ] **Step 2: Run** `./gradlew :desktopApp:test --tests '*ColorThemeSettingsTest*'` → FAIL.
- [ ] **Step 3: Implementieren** – `AppTheme(palette = remember(app.colorTheme) { desktopPalette(app.colorTheme.palette) })` in `Main.kt`; Fenstergrund
  (`window.background`) bei Wechsel nachziehen (`LaunchedEffect(app.colorTheme)`). Auswahl als erster Unterpunkt „Farben“ in `AppSettings`
  (`SettingsSubheading("Farben", "theme", first = true)`, „Updates“ verliert `first`), Darstellung wie die übrigen Auswahl-Chips am PC plus Farbprobe.
- [ ] **Step 4: Run** `./gradlew :shared:desktopTest :desktopApp:test` → grün.
- [ ] **Step 5: Commit** – „Switch the color theme on the PC“.

---

### Task 5: Doku, Gesamtprüfung

**Files:**
- Modify: `docs/PLATTFORMEN.md` (Abschnitt „App & Einstellungen“: Zeile „Farbthemen (4, je Profil)“ ✅ · ✅ · ❌ „iPhone bleibt Anthrazit“)
- Modify: `.tastemaker/style-lock.md` (Abschnitt „Themes“ mit den drei neuen; aus „Verworfen“ Nachtblau/Petrol und OLED-Schwarz entfernen bzw. als jetzt umgesetzt vermerken)
- Modify: `docs/ROADMAP.md` (Punkt streichen, falls vorhanden), `CLAUDE.md` Zeile „Farben“ (`Palette.kt` enthält jetzt alle Themes)

- [ ] **Step 1:** Doku anpassen.
- [ ] **Step 2: Run** alle Befehle aus CLAUDE.md „Bauen & Testen“ inkl. `./gradlew detekt`, zuletzt einmal `./gradlew :androidApp:connectedDebugAndroidTest`
  (Emulator `AndroidTV_1080p_API34`, vorher `adb uninstall de.vincentsberger.iptvplayer`) → alles grün.
- [ ] **Step 3: Sichtprüfung** – Emulator mit Demo-Server, jedes Theme einmal wählen: Startseite, Liste mit Fokus, Player-Menü, Profilauswahl. Ein Screenshot je Theme für den PR.
- [ ] **Step 4: Commit** – „Document the color themes“. PR (deutsch) erst auf Anweisung, Label `platform:mehrere`.
