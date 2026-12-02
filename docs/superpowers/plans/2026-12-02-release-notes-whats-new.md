# Release-Notizen, „Was ist neu“ und „Über VistoPlayer“ – Umsetzungsplan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Release-Notizen je Gerät aus einer gepflegten `CHANGELOG.md`, dieselben Texte in allen drei Apps („Was ist neu“,
Versionsverlauf, Update-Vorschau) und ein Abschnitt „Über VistoPlayer“ in Einstellungen → App.

**Architecture:** `CHANGELOG.md` ist die einzige Quelle. Ein Gradle-Task in `shared` erzeugt daraus eine Kotlin-Quelle
(gilt für TV, PC, iPhone ohne Ressourcen je Plattform); ein Parser in `commonMain` liefert Modelle, `AppState` die
Entscheidung „Dialog / kurzer Hinweis / nichts“. `tools/release/release-notes.py` erzeugt den GitHub-Release-Text aus
derselben Datei und prüft sie im Release- und CI-Lauf.

**Tech Stack:** Kotlin Multiplatform (commonMain/commonTest), Compose (androidx TV, Compose Desktop, Compose MP iOS),
Gradle Kotlin DSL, GitHub Actions, Python 3 (Standardbibliothek, `unittest`).

**Spec:** `docs/superpowers/specs/2026-12-02-release-notes-whats-new-design.md`

## Global Constraints

- Bezeichner englisch, KDoc/Kommentare deutsch, Zeilen bis 160. Commits englisch, **ohne Co-Authored-By**.
- AppState bleibt Fassade: neuer Zustand in `SettingsStore`, über Interface-Delegation sichtbar.
- Farben nur aus `Palette`, Gestaltung nach `.tastemaker/style-lock.md`.
- Name nur aus `brand/AppName.kt` (`APP_NAME`); Entwickler „Vincent Simonsberger“, Copyright „© 2026 Vincent Simonsberger“.
- Geräte-Überschriften exakt: `Fire TV / Android TV`, `PC (Windows/Linux)`, `iPhone`; Unterabschnitte `Neu`, `Verbessert`,
  `Behoben`; weitere Abschnitte `Bekannte Probleme`, `Danke`.
- Release-Text für neu gebautes Gerät ohne Abschnitt: `Wartung und kleinere Verbesserungen.`; übernommenes Gerät:
  `Keine Änderungen – es bleibt bei Version <alt>.`
- Kurzer Hinweis (App): `Aktualisiert auf <X.Y.Z> – Details unter Einstellungen → App`.
- JVM-String-Literal ≤ 65 535 Byte → Generator teilt in Stücke zu höchstens 16 000 Zeichen.
- `iosUi` muss unter Linux kompilieren (`:iosUi:compileKotlinIosSimulatorArm64`).
- Nach jedem Task: `./gradlew detekt` sauber (neue Befunde beheben, nicht einfrieren).

## Review Focus

- **1. Bestandsnutzer beim ersten Start mit dieser Funktion** (kein `lastSeenVersion`, Anbieter gespeichert) → bekommt genau
  die aktuelle Version gezeigt, nicht die ganze Historie und nicht nichts. Test in Task 5.
- **2. Kaputte oder ungewöhnliche `CHANGELOG.md`** (Tippfehler in Überschrift, `## Unveröffentlicht` oben, Leerzeilen in
  Listen, `$`/`"""`/Backslash im Text) → Parser wirft nie, Generator erzeugt kompilierbaren Code, Text kommt unverändert an.
  Tests in Task 1 und 2.
- **3. App-Version ohne Eintrag** (lokaler Dev-Build, Version höher als jeder Eintrag) → kein Dialog, kein Absturz,
  `lastSeen` wird gesetzt. Test in Task 5.
- **4. Release-Text alter Releases / GitHub nicht erreichbar** → Update-Vorschau entfällt still, Update-Hinweis bleibt. Test in Task 6.
- **5. iOS-Nachlauf** (`platforms=ios` am selben Tag) → Release-Text vollständig neu, TV/PC gelten als „neu gebaut“
  (stammen aus dem Release dieses Tags), keine Abbruch-Prüfung „übernommen mit Abschnitt“. Test in Task 3.

---

## Teil A – Quelle, Parser, Release-Lauf (erster PR, Label `platform:mehrere`)

### Task 1: Changelog-Modell und Parser

**Files:**
- Create: `shared/src/commonMain/kotlin/de/vincentsberger/iptvplayer/shared/Changelog.kt`
- Test: `shared/src/commonTest/kotlin/de/vincentsberger/iptvplayer/shared/ChangelogTest.kt`

**Interfaces:**
- Produces:
  ```kotlin
  enum class Device(val heading: String) { TV("Fire TV / Android TV"), PC("PC (Windows/Linux)"), IPHONE("iPhone") }
  fun UpdatePlatform.device(): Device   // ANDROID → TV, LINUX/WINDOWS → PC
  data class DeviceNotes(val new: List<String>, val improved: List<String>, val fixed: List<String>) {
      val isEmpty: Boolean          // alle drei leer
      val isBugfixOnly: Boolean     // new und improved leer
  }
  data class ReleaseNotes(
      val version: String, val date: String?, val summary: String,
      val devices: Map<Device, DeviceNotes>, val knownIssues: List<String>, val thanks: List<String>,
  ) { fun forDevice(d: Device): DeviceNotes  /* fehlt → leere DeviceNotes */ }
  object Changelog {
      fun parse(markdown: String): List<ReleaseNotes>                 // neueste zuerst, wie in der Datei
      fun parseRelease(body: String, version: String): ReleaseNotes   // GitHub-Release-Text (ohne Versionsüberschrift)
      fun plain(line: String): String                                 // Markup raus
      fun between(all: List<ReleaseNotes>, after: String, upTo: String): List<ReleaseNotes> // after < v <= upTo, neueste zuerst
  }
  ```

- [ ] **Step 1: Tests schreiben** – `ChangelogTest` mit einem Beispieltext (zwei Versionen, `## Unveröffentlicht` ganz oben):
  - `parsesVersionsNewestFirst`: `parse(sample).map { it.version } == listOf("2.7.0", "2.6.4")`; `date == "2026-12-10"`.
  - `ignoresNonVersionHeadings`: „Unveröffentlicht“ erzeugt keinen Eintrag.
  - `readsSummaryAndDeviceSections`: Kurzfassung = Absatz vor der ersten Unterüberschrift; `forDevice(TV).new == listOf("Was ist neu nach dem Update")`.
  - `missingDeviceIsEmpty`: `forDevice(IPHONE).isEmpty`.
  - `headingLevelDoesNotMatter`: `### Fire TV / Android TV` und `## Fire TV / Android TV` liefern dasselbe.
  - `unknownSectionsAreIgnored` und `neverThrows` (Müll-Eingabe, leerer String → leere Liste).
  - `plainStripsMarkup`: `plain("**Neu:** [Hilfe](https://x) für #12") == "Neu: Hilfe für #12"`.
  - `betweenSkipsAndOrders`: `between(all, after = "2.5.0", upTo = "2.7.0")` enthält 2.7.0 und 2.6.4, neueste zuerst; `after == upTo` → leer.
  - `parseReleaseReadsBody`: Release-Text mit `### PC (Windows/Linux)` + Zeile „Keine Änderungen – …“ → `forDevice(PC).isEmpty`.
  - `bugfixOnly`: nur `Behoben` → `isBugfixOnly`.
- [ ] **Step 2:** `./gradlew :shared:desktopTest --tests '*ChangelogTest*'` → FAIL (nicht kompiliert).
- [ ] **Step 3: Implementieren** – zeilenweiser Parser; Versionsüberschrift `^#{1,6}\s+(\d+\.\d+\.\d+)(?:\s*[–-]\s*(\S+))?`;
  Abschnitte am getrimmten Überschriftentext erkannt (Ebene egal); Listenpunkte `- ` / `* `; Fortsetzungszeilen (eingerückt)
  an den vorigen Punkt hängen; Punkte durch `plain` geben. Versionsvergleich über `Updates.isNewer`.
- [ ] **Step 4:** Test erneut → PASS.
- [ ] **Step 5: Commit** `Add changelog model and parser`.

### Task 2: `CHANGELOG.md` und Generator für die App

**Files:**
- Create: `CHANGELOG.md` (Repo-Wurzel)
- Modify: `shared/build.gradle.kts` (Task `generateChangelog`, `commonMain.kotlin.srcDir(...)`)
- Create (generiert, nicht eingecheckt): `shared/build/generated/changelog/kotlin/de/vincentsberger/iptvplayer/shared/ChangelogText.kt`
- Test: `shared/src/commonTest/kotlin/de/vincentsberger/iptvplayer/shared/ChangelogTextTest.kt`

**Interfaces:**
- Consumes: `Changelog.parse` (Task 1).
- Produces:
  ```kotlin
  internal object ChangelogText { val markdown: String; const val COMMIT: String }   // generiert
  object BundledChangelog { val entries: List<ReleaseNotes> }                         // lazy: Changelog.parse(ChangelogText.markdown)
  ```

- [ ] **Step 1: `CHANGELOG.md` anlegen** – Kopf `# Änderungen` + ein Satz (Format, neueste oben, Verweis auf die Spec).
  Einträge `2.6.4`, `2.6.3`, `2.6.2` aus den GitHub-Releases/PRs dieser Versionen (`gh release view v2.6.x`,
  `gh pr list --state merged --search "merged:<datum>..<datum>"`), in Nutzersprache, je Gerät Neu/Verbessert/Behoben.
  Datum = Veröffentlichungsdatum des Release.
- [ ] **Step 2: Test schreiben** – `ChangelogTextTest`:
  - `bundledEqualsFile`: Test liest `../CHANGELOG.md` per `java.io.File` → steht im **desktopTest** (`shared/src/desktopTest/…/ChangelogTextTest.kt`), `assertEquals(file, ChangelogText.markdown)`.
  - `bundledParses`: `BundledChangelog.entries.first().version == "2.6.4"` (commonTest).
- [ ] **Step 3: Generator** in `shared/build.gradle.kts`: Task `generateChangelog` (Input: `rootProject.file("CHANGELOG.md")`,
  Input-Property `commit = System.getenv("GITHUB_SHA")?.take(7) ?: "dev"`, Output-Verzeichnis oben). Schreibt Stücke zu
  höchstens 16 000 Zeichen als normale String-Literale (escapen: `\\`, `"`, `$`, `\n`, `\r`, `\t`) und
  `val markdown = listOf(…).joinToString("")`. Lokal bleibt `COMMIT = "dev"`, damit der Gradle-Cache nicht bei jedem
  Commit verfällt. `srcDir(generateChangelog)` am `commonMain`-Kotlin-Quellsatz, damit alle Compile-Tasks davon abhängen.
- [ ] **Step 4: Escape- und Größenprüfung** – kurzzeitig ans Ende von `CHANGELOG.md` eine Zeile `Test $HOME """ \\ ` und 70 000 × `x`
  anhängen, `./gradlew :shared:desktopTest --tests '*ChangelogText*' :iosUi:compileKotlinIosSimulatorArm64` → PASS;
  Zeile wieder entfernen, erneut → PASS.
- [ ] **Step 5:** `tools/release/plan-platforms.sh`: Kommentar ergänzen, dass `CHANGELOG.md` bewusst **nicht** unter
  `common` fällt (ein neuer Eintrag soll keine unveränderte Plattform neu bauen; übernommene Apps tragen den alten Stand).
- [ ] **Step 6: Commit** `Bundle CHANGELOG.md into the apps`.

### Task 3: Release-Text-Skript

**Files:**
- Create: `tools/release/release-notes.py`, `tools/release/test_release_notes.py`, `tools/release/draft-changelog.sh`

**Interfaces:**
- Produces (CLI):
  - `release-notes.py check <version> [--plan android=..,desktop=..,ios=..]` → Exit 1 mit `::error::`-Zeile, wenn
    `## <version>` fehlt; mit `--plan`: Exit 1, wenn ein Gerät `false` ist **und** einen Abschnitt mit Punkten hat
    (`android`→TV, `desktop`→PC, `ios`→iPhone; `ios_pending=true` zählt als gebaut).
  - `release-notes.py render <version> --built built.txt --kept kept.txt --ios ios.md --assets assets/` → Markdown auf stdout.
  - `draft-changelog.sh [<voriger Tag>]` → gemergte PRs seit dem Tag: Nummer, Titel, Labels, Text (für Claudes Entwurf).

- [ ] **Step 1: Tests schreiben** (`python3 -m unittest tools/release/test_release_notes.py`, Beispiel-Changelog als String):
  - `test_check_missing_version_fails`, `test_check_present_passes`.
  - `test_check_kept_with_section_fails`: `--plan android=false,desktop=true,ios=false` und TV-Abschnitt → Exit 1.
  - `test_check_pending_ios_ok`: `ios=false,ios_pending=true` mit iPhone-Abschnitt → Exit 0.
  - `test_render_layout`: Reihenfolge Kurzfassung → `### Fire TV / Android TV` (`#### Neu` …) → `### PC (Windows/Linux)` →
    `### iPhone` → `### Bekannte Probleme` → `### Danke` → `---` → `Installation und Systemvoraussetzungen: [README](https://github.com/vincentsberger/iptv-player#installation)` → `<details><summary>Prüfsummen (SHA-256)</summary>` mit Tabelle `| Datei | SHA-256 |`.
  - `test_render_kept_device`: kept.txt-Zeile `Linux (vistoplayer_2.6.3-1_amd64.deb)` + `Windows (VistoPlayer-2.6.3.msi)` → PC-Abschnitt = `Keine Änderungen – es bleibt bei Version 2.6.3.`
  - `test_render_built_without_section`: TV gebaut, kein TV-Abschnitt → `Wartung und kleinere Verbesserungen.`
  - `test_render_ios_line`: Inhalt von `ios.md` (ohne führendes `**iPhone:** `) steht im iPhone-Abschnitt unter den Punkten.
  - `test_render_second_run`: built.txt enthält alle Geräte (iOS-Nachlauf) → keine „Keine Änderungen“-Zeile.
- [ ] **Step 2:** Tests laufen → FAIL.
- [ ] **Step 3: Implementieren** – Parser in Python spiegelt Task 1 (gleiche Überschriften, Ebene egal); Geräte aus
  built/kept über die Bezeichnungen des Workflows (`TV-App`→TV, `Linux`/`Windows`/`Windows (portabel)`→PC, `iPhone`→iPhone);
  alte Version aus `kept.txt` per Regex `\d+\.\d+\.\d+`; Prüfsummen mit `hashlib.sha256` über alle Dateien in `assets/`
  (alphabetisch). `draft-changelog.sh`: `gh pr list --state merged --search "merged:>=<Datum des Tags>" --json number,title,labels,body`.
- [ ] **Step 4:** Tests → PASS.
- [ ] **Step 5: Commit** `Add release notes renderer and checks`.

### Task 4: Release- und CI-Lauf umstellen, Doku

**Files:**
- Modify: `.github/workflows/release.yml` (Jobs `version`, `plan`, Schritt „GitHub-Release anlegen“, Kopfkommentar)
- Modify: `.github/workflows/ci.yml` (Schritt im Job `lint`), `Makefile` (Ziel `release-check`)
- Create: `LICENSE` (GPLv3-Volltext von https://www.gnu.org/licenses/gpl-3.0.txt – fehlt bisher im Repo)
- Modify: `README.md` (Installation, Releases), `CLAUDE.md` (Release Schritt 1), `docs/ROADMAP.md` (Ideen-Zeile
  „Testversionen (Vorab-Kanal für Tester)“), `.github/release.yml` (Kommentar: nur noch für den Web-Button/Entwurf)

- [ ] **Step 1: `version`-Job** – nach dem Tag-Vergleich `python3 tools/release/release-notes.py check "$version"`.
- [ ] **Step 2: `plan`-Job** – nur bei `GITHUB_EVENT_NAME == push`: `release-notes.py check "$VERSION" --plan "<android,desktop,ios,ios_pending aus $plan>"`.
- [ ] **Step 3: Release-Text** – den Heredoc-Block, `plan.md`, die `release-plan`-Marken und das Python-Zusammenführen
  ersetzen durch `release-notes.py render … > notes.md`; beide Zweige (`create`/`edit`) nutzen `--notes-file notes.md`,
  `--generate-notes` entfällt. Kommentar: ein von Hand geschriebener Text wird ersetzt; Korrekturen nach dem iOS-Nachlauf.
- [ ] **Step 4: CI** – im Job `lint` Schritt „Changelog prüfen“: liest `appVersion`, ruft `check`. Da `**/*.md` in
  `paths-ignore` steht, läuft er beim Versions-Commit (ändert `gradle.properties`) – genau dann, wenn es zählt. Zusätzlich
  `python3 -m unittest tools/release/test_release_notes.py`. `Makefile`: `release-check: ## CHANGELOG-Eintrag für appVersion prüfen`.
- [ ] **Step 5: Doku** – README-Installation gegen den bisherigen Release-Block abgleichen (Downloader-Adresse, Selbst-Update
  ab 1.4.0 unter Einstellungen → App, SmartScreen, portable ZIP, MSIX nur für den Store, `sudo apt install vlc ./vistoplayer_*_amd64.deb`,
  iPhone-Anleitung `docs/IOS.md`), Fehlendes ergänzen; README „Releases“ und `CLAUDE.md` Release Schritt 1: „Eintrag in
  `CHANGELOG.md` (Claude entwirft aus `tools/release/draft-changelog.sh`, Vincent gibt frei) im selben Commit wie `appVersion`“.
- [ ] **Step 6: Prüfen** – `make release-check` mit aktueller `appVersion` (2.6.4 hat Eintrag → OK); `actionlint` falls
  vorhanden, sonst `python3 -c "import yaml,sys; yaml.safe_load(open('.github/workflows/release.yml'))"`; lokaler
  Probelauf `release-notes.py render 2.6.4 --built <(echo TV-App) --kept <(printf 'Linux (vistoplayer_2.6.3-1_amd64.deb)\n') --ios /dev/null --assets <leerer Ordner>`.
- [ ] **Step 7: Commit** `Generate release notes from CHANGELOG.md`.

---

## Teil B – App (zweiter PR, Label `platform:mehrere`)

### Task 5: „Was ist neu“-Logik und Versionsverlauf-Zustand

**Files:**
- Modify: `shared/src/commonMain/kotlin/de/vincentsberger/iptvplayer/shared/data/Storage.kt` (Schlüssel `lastSeenVersion`)
- Modify: `shared/src/commonMain/kotlin/de/vincentsberger/iptvplayer/shared/state/SettingsStore.kt`
- Test: `shared/src/commonTest/kotlin/de/vincentsberger/iptvplayer/shared/WhatsNewTest.kt`

**Interfaces:**
- Consumes: `Changelog.between`, `BundledChangelog.entries`, `Device`.
- Produces (in `Settings`, damit über `AppState` sichtbar):
  ```kotlin
  sealed interface ReleaseNotesView {
      data class WhatsNew(val entries: List<ReleaseNotes>) : ReleaseNotesView   // Titel: 1 Eintrag „Neu in APP 2.7.0“, mehrere „Neu seit <lastSeen>“
      data class History(val entries: List<ReleaseNotes>) : ReleaseNotesView
  }
  val releaseNotesView: ReleaseNotesView?
  /** Einmal beim Start. Gibt den Text für den kurzen Hinweis zurück, wenn kein Dialog nötig ist, sonst null. */
  fun checkWhatsNew(currentVersion: String, device: Device, entries: List<ReleaseNotes> = BundledChangelog.entries): String?
  fun showVersionHistory(device: Device)
  fun dismissReleaseNotes()
  ```
  `SettingsStore` braucht für „Bestandsnutzer“ `store.accounts().isNotEmpty()`.

- [ ] **Step 1: Tests** mit `testAppState(loggedIn = …)` und eigenem Eintragssatz (2.5.0 nur Behoben, 2.6.0 Neu, 2.7.0 Neu):
  - `freshInstallShowsNothing` (`loggedIn = false`): `checkWhatsNew("2.7.0", TV) == null`, `releaseNotesView == null`; zweiter Aufruf ebenso.
  - `existingUserFirstTimeSeesCurrentOnly` (`loggedIn = true`, kein Schlüssel): `WhatsNew(entries = [2.7.0])`.
  - `skippedVersionsAreCombined`: lastSeen 2.5.0 → `[2.7.0, 2.6.0]`.
  - `bugfixOnlyGivesHint`: lastSeen 2.4.0, current 2.5.0 → Rückgabe `"Aktualisiert auf 2.5.0 – Details unter Einstellungen → App"`, kein Dialog, lastSeen = 2.5.0.
  - `updateWithoutEntryGivesHint` (current 2.7.1 ohne Eintrag, lastSeen 2.7.0) → Hinweis; `devBuildHigherThanAll` gleich.
  - `dismissStoresVersion`: nach `dismissReleaseNotes()` liefert ein neuer `checkWhatsNew` nichts.
  - `downgradeShowsNothing`: lastSeen 2.7.0, current 2.6.0 → null, lastSeen = 2.6.0.
  - `knownIssuesAloneNoDialog`: Eintrag mit nur „Bekannte Probleme“ fürs Gerät → Hinweis, kein Dialog.
  - `otherDeviceIgnored`: Eintrag nur mit iPhone-Abschnitt → für TV Hinweis.
  - `historyListsAll`: `showVersionHistory(TV)` → `History` mit allen Einträgen, neueste zuerst.
- [ ] **Step 2:** `./gradlew :shared:desktopTest --tests '*WhatsNewTest*'` → FAIL.
- [ ] **Step 3: Implementieren** – Regel: Dialog nur, wenn mindestens ein Eintrag fürs Gerät `new` oder `improved`
  enthält; sonst Hinweis, falls `isNewer(current, lastSeen)`; `lastSeen` in allen Fällen außer „Dialog offen“ sofort setzen,
  beim Dialog in `dismissReleaseNotes()`.
- [ ] **Step 4:** Test → PASS; `./gradlew :shared:desktopTest` komplett → PASS.
- [ ] **Step 5: Commit** `Decide what's new after an update`.

### Task 6: Update-Vorschau

**Files:**
- Modify: `shared/src/commonMain/kotlin/de/vincentsberger/iptvplayer/shared/Updates.kt`
- Test: `shared/src/commonTest/kotlin/de/vincentsberger/iptvplayer/shared/UpdatesTest.kt`

**Interfaces:**
- Produces: `LatestRelease(..., val notes: DeviceNotes? = null)`; `Updates.parse` füllt `notes` aus `body`, wenn
  `version == tag`; `newerThan` holt sonst `…/releases/tags/v<version>` (Konstante `TAG_API`) und füllt `notes` daraus.
  Ein Release-Text beschreibt nur seine eigene Version – die Vorschau zeigt also die angebotene Version (die
  Zwischenversionen sieht der Nutzer nach dem Update im „Was ist neu“-Dialog).

- [ ] **Step 1: Tests** (`FakeHttp`):
  - `notesFromBodyWhenOwnFileIsCurrent`: Body mit TV-Abschnitt → `notes.new` gefüllt.
  - `notesFromTagReleaseWhenOwnFileIsKept`: latest = 2.8.0, APK 2.7.0 → zweiter Abruf `…/tags/v2.7.0` → Notizen daraus.
  - `secondCallFailsKeepsUpdate`: Tag-Abruf wirft → `LatestRelease` mit `notes == null`, Version 2.7.0.
  - `oldBodyWithoutSectionsGivesNull`: bisheriger Release-Text (Installationsblock) → `notes == null` (leer = null).
- [ ] **Step 2:** FAIL. **Step 3:** implementieren. **Step 4:** PASS.
- [ ] **Step 5: Commit** `Show the changes of the offered update`.

### Task 7: App-Infos und Lizenzliste (shared)

**Files:**
- Create: `shared/src/commonMain/kotlin/de/vincentsberger/iptvplayer/shared/brand/AppInfo.kt`
- Create: `shared/src/commonMain/kotlin/de/vincentsberger/iptvplayer/shared/OpenSourceLicenses.kt`
- Test: `shared/src/commonTest/kotlin/de/vincentsberger/iptvplayer/shared/OpenSourceLicensesTest.kt`

**Interfaces:**
- Produces:
  ```kotlin
  object AppInfo {
      const val DEVELOPER = "Vincent Simonsberger"; const val COPYRIGHT = "© 2026 Vincent Simonsberger"
      const val SOURCE_URL = "https://github.com/vincentsberger/iptv-player"
      const val ISSUES_URL = "$SOURCE_URL/issues"; const val PRIVACY_URL = "$SOURCE_URL/blob/master/DATENSCHUTZ.md"
      const val LICENSE_NAME = "GNU GPL v3"; const val LICENSE_URL = "$SOURCE_URL/blob/master/LICENSE"
      const val PRIVACY_SHORT = "Keine Werbung, keine Analyse, kein Konto."
      val build: String   // ChangelogText.COMMIT
  }
  data class OssLicense(val name: String, val license: String, val url: String)
  object OpenSourceLicenses { fun forDevice(d: Device): List<OssLicense> }
  ```
  Liste (Entscheidung Plan: gepflegte Liste statt AboutLibraries – kein zusätzliches Gradle-Plugin über drei Targets für ~10 Einträge):
  alle: Kotlin + kotlinx.coroutines/serialization (Apache 2.0), Compose Runtime (Apache 2.0);
  TV: AndroidX/Compose for TV, Media3 ExoPlayer, OkHttp, Coil, ZXing (alle Apache 2.0);
  PC: Compose Multiplatform, OkHttp, Coil, JNA (Apache 2.0), vlcj (GPL 3.0), libVLC (LGPL 2.1+);
  iPhone: Compose Multiplatform, Coil, Ktor (Apache 2.0), MobileVLCKit/libVLC (LGPL 2.1+).
- [ ] **Step 1: Test** `everyDeviceHasVlcOrMedia3`: TV enthält „Media3 ExoPlayer“, PC und iPhone je einen Eintrag mit „LGPL“; keine leere URL.
- [ ] **Step 2–4:** FAIL → implementieren → PASS.
- [ ] **Step 5: Commit** `Add app info and open-source license list`.

### Task 8: TV – „Was ist neu“, Verlauf, Vorschau

**Files:**
- Create: `androidApp/src/main/java/de/vincentsberger/iptvplayer/app/ui/ReleaseNotesOverlay.kt`
- Modify: `androidApp/src/main/java/de/vincentsberger/iptvplayer/app/MainActivity.kt` (Start-Aufruf, Overlay im Wurzel-Box über den Screens)
- Modify: `androidApp/src/main/java/de/vincentsberger/iptvplayer/app/ui/BrowseScreens.kt` (`UpdateSettings`: Vorschau + Knopf „Versionsverlauf“)
- Test: `androidApp/src/androidTest/…/ReleaseNotesOverlayTest.kt`

**Interfaces:**
- Consumes: `vm.releaseNotesView`, `vm.checkWhatsNew(Updater.currentVersion(context), Device.TV)` (einmal in `MainActivity`
  neben `adoptThemeDefault`; Hinweis über `Feedback.show`), `vm.showVersionHistory(Device.TV)`, `vm.dismissReleaseNotes()`,
  `LatestRelease.notes`, `Changelog.plain`.

- [ ] **Step 1: UI-Test** (`connectedDebugAndroidTest`, erst am Ende laufen lassen): Overlay mit `WhatsNew([2.7.0])` zeigt
  „Neu in VistoPlayer 2.7.0“, Knopf `testTag("whatsnew:ok")` hat Fokus; OK schließt; Zurück schließt; `History` zeigt alle Versionen.
- [ ] **Step 2: `ReleaseNotesOverlay(view: ReleaseNotesView, device: Device, onClose: () -> Unit)`** – Vollbild-Ebene
  (Scrim `Palette`), Spalte max. ~60 % Breite, Titel, je Eintrag Version + Datum + Kurzfassung, `Neu`/`Verbessert`/`Behoben`
  als Listen, bei `WhatsNew` auch „Bekannte Probleme“, bei `History` zusätzlich „Danke“; Eintrag ohne Inhalt fürs Gerät
  im Verlauf einzeilig „Keine Änderungen für dieses Gerät“. Liste mit ▲▼ scrollbar (fokussierbare Zeilen oder
  `verticalScroll` mit Tasten), `BackHandler` → `onClose`.
- [ ] **Step 3: Vorschau** – in `UpdateSettings` unter dem Knopf „Auf Version … aktualisieren“: „Das ist neu:“ + höchstens 5
  Punkte aus `notes.new + notes.improved + notes.fixed`, danach „… und weitere“.
- [ ] **Step 4:** `./gradlew :androidApp:compileDebugKotlin :androidApp:compileDebugAndroidTestKotlin` → OK. Manuell:
  Debug-Build mit `./gradlew :androidApp:installDebug -PappVersion=2.6.3` installieren (gleiche Signatur wie
  der Arbeitsstand – ein Release-Build würde beim Wechsel deinstalliert und wäre dann eine Neuinstallation), `make tv-login`,
  dann `make tv` (Version 2.6.4 mit Eintrag) → Dialog erscheint einmal, nach Neustart nicht mehr.
- [ ] **Step 5: Commit** `TV: show what's new and version history`.

### Task 9: TV – „Über VistoPlayer“

**Files:**
- Create: `androidApp/src/main/java/de/vincentsberger/iptvplayer/app/ui/AboutSettings.kt`
- Modify: `BrowseScreens.kt` (Aufruf nach `UpdateSettings`; die bisherige Fußzeile `"$APP_NAME $version · Diese App …"` wandert hinein)

**Interfaces:** Consumes `AppInfo`, `OpenSourceLicenses.forDevice(Device.TV)`, `QrCode(text, size)`, `SettingsPanel`, `APP_NAME`.

- [ ] **Step 1:** `SettingsPanel("Über $APP_NAME")`: Logo + Name, „Version X · Build <AppInfo.build>“, „Entwickelt von
  Vincent Simonsberger“, `COPYRIGHT`, Lizenz-Zeile, `PRIVACY_SHORT`, „Enthält keine Inhalte“-Satz; drei Link-Kacheln
  (Quellcode, Fehler melden & Ideen, Datenschutz) als fokussierbare `TvButton`, OK zeigt QR-Code (`QrCode`, 180 dp) mit
  URL ohne `https://` darunter; Knopf „Open-Source-Lizenzen“ → Liste (Name · Lizenz · URL) als Unterpanel;
  „Systeminfo“: `Build.MANUFACTURER Build.MODEL`, `Android Build.VERSION.RELEASE (API SDK_INT)`, `Media3 <MediaLibraryInfo.VERSION>`.
- [ ] **Step 2:** UI-Test `aboutShowsDeveloper`: Text „Vincent Simonsberger“ vorhanden, Link-Knopf zeigt QR (`testTag("about:qr")`).
- [ ] **Step 3:** kompilieren (wie Task 8 Step 4).
- [ ] **Step 4: Commit** `TV: add about section`.

### Task 10: PC – „Was ist neu“, Verlauf, Vorschau, „Über“

**Files:**
- Create: `desktopApp/src/main/kotlin/de/vincentsberger/iptvplayer/desktop/ui/ReleaseNotesDialog.kt`, `…/ui/AboutSettings.kt`
- Modify: `desktopApp/src/main/kotlin/de/vincentsberger/iptvplayer/desktop/Main.kt` (Start-Aufruf neben `adoptThemeDefault`, Dialog im Fenster)
- Modify: `…/ui/Updates.kt` (`UpdateSettings`: Vorschau; `ReleaseHint(text, onOpen, onClose)` im Stil von `UpdateHint` für den kurzen Hinweis)
- Modify: `…/ui/SettingsSections.kt` (`AppSettings`: Unterüberschriften „Neuigkeiten“ mit Knopf „Versionsverlauf“ und „Über $APP_NAME“; bisherige Fußzeile hinein)
- Test: `desktopApp/src/test/kotlin/de/vincentsberger/iptvplayer/desktop/ui/ReleaseNotesDialogTest.kt`

**Interfaces:** wie Task 8/9 mit `Device.PC`, `appVersion` aus `ui/Updates.kt`, Links per `openInBrowser(url)`.
Systeminfo: `os.name os.version`, `Java <java.version>`, `libVLC <Version aus vlcj MediaPlayerFactory().application().version()>`
(wenn VLC nicht geladen: „libVLC nicht geladen“).

- [ ] **Step 1: Tests** (Compose-Desktop-UI-Test wie vorhandene in `desktopApp/src/test`): Dialog zeigt Titel und Punkte, Esc
  und Knopf schließen; `AppSettings` enthält „Vincent Simonsberger“; `ReleaseHint` erscheint bei Rückgabe ≠ null.
- [ ] **Step 2:** implementieren (Dialog als Overlay im Fenster, Breite max. 640 dp, scrollbar; Lizenzen als aufklappbare Liste).
- [ ] **Step 3:** `./gradlew :desktopApp:test :desktopApp:compileKotlin` → PASS.
- [ ] **Step 4: Commit** `PC: show what's new, version history and about`.

### Task 11: iPhone – „Was ist neu“, Verlauf, „Über“

**Files:**
- Create: `iosUi/src/iosMain/kotlin/de/vincentsberger/iptvplayer/ios/ui/ReleaseNotesSheet.kt`
- Modify: `iosUi/src/iosMain/kotlin/de/vincentsberger/iptvplayer/ios/ui/SettingsScreen.kt` (Gruppe „Über“: Entwickler,
  Copyright, Build, Links, `NavRow("Versionsverlauf")`, `NavRow("Open-Source-Lizenzen")` – bestehender `LicensesScreen`
  zeigt oben die Liste aus `OpenSourceLicenses.forDevice(Device.IPHONE)`, darunter wie bisher die Volltexte), Systeminfo
  (`UIDevice.currentDevice.model`, `systemVersion`)
- Modify: iOS-Einstieg, an dem `AppState` entsteht (dort `checkWhatsNew(appVersion(), Device.IPHONE)`; Hinweis über `Feedback` in `ios/ui/Feedback.kt`)

- [ ] **Step 1:** implementieren (Sheet mit derselben Gliederung wie TV; Links über `UIApplication.sharedApplication.openURL`).
- [ ] **Step 2:** `./gradlew :iosUi:compileKotlinIosSimulatorArm64` → OK.
- [ ] **Step 3: Commit** `iPhone: show what's new, version history and about`.

### Task 12: Plattform-Doku und Abschluss

**Files:** `docs/PLATTFORMEN.md` (Zeilen „Was ist neu nach dem Update“ TV ✅ PC ✅ iPhone ✅, „Versionsverlauf“ ✅✅✅,
„Update-Vorschau“ TV ✅ PC ✅ iPhone ➖, „Über / Open-Source-Lizenzen“ ✅✅✅), README „Funktionen“ (ein Punkt),
`CHANGELOG.md` (Eintrag `## Unveröffentlicht` für diese Funktion, damit er beim nächsten Release übernommen wird).

- [ ] **Step 1:** Doku anpassen.
- [ ] **Step 2:** `./gradlew :shared:desktopTest :desktopApp:test detekt` und die Compile-Zeile aus `CLAUDE.md` → alles grün;
  einmal `./gradlew :androidApp:connectedDebugAndroidTest` (Emulator, ~3 Min).
- [ ] **Step 3: Commit** `Document what's new and about in platform overview`.
