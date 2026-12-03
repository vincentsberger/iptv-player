# VistoPlayer (Kotlin Multiplatform)

Werbefreier IPTV-Player (Xtream Codes / M3U) für **Fire TV & Android TV**, **Windows/Linux** und **iPhone** (Vorabversion).
GPLv3, Repo `vincentsberger/iptv-player`. Name nur aus `shared/…/brand/AppName.kt`; technische Kennungen (Paket
`de.vincentsberger.iptvplayer`, Datenordner `FreeIPTVPlayer`, User-Agent, MSIX-Identität,
iOS-`PRODUCT_NAME`) heißen bewusst weiter wie früher – sonst Abmeldung bzw. App doppelt nach dem Update. Enthält keine Inhalte; zum Ausprobieren gibt es den Demo-Server.

## Module

| Modul | Inhalt |
|---|---|
| `shared` | Gemeinsame Logik (commonMain) + Plattform-Teile (androidMain/desktopMain/iosMain): Daten, Speicher, Xtream/M3U, Zustand |
| `shared/…/state/` | Stores hinter der Fassade `AppState` (Interface-Delegation): Settings, Library, Epg+Session, MediaInfo, History, Dashboard, Catalog |
| `androidApp` | TV-App: androidx Compose + tv-material, Media3/ExoPlayer, Downloads, Watch Next, MediaSession |
| `desktopApp` | PC-App: Compose Desktop, Wiedergabe über VLC |
| `iosUi` / `iosApp` | iPhone-Oberfläche (Compose MP) / Xcode-Hülle |
| `testing` | Attrappen (`InMemoryKeyValueStore`, `FakeHttp`), `SampleData`, `testAppState()` |

- **Farben:** nur in `shared/…/Palette.kt` – vier Farbthemen (`ColorTheme`, je Profil wählbar; Standard und Marke `Palette.Brand` = „Nachtblau & Petrol“, Bestandsnutzer behalten Anthrazit); `PaletteTest` prüft WCAG-Kontraste aller Themes. Icons: `python3 tools/brand/make_icons.py [--ios …/icon-1024.png] [--launch-logo]` liest `Palette.Brand`. Gestaltungsregeln: `.tastemaker/style-lock.md`.
- **Pläne/Specs:** `docs/superpowers/plans|specs/`.

## Konventionen

- Bezeichner englisch, KDoc/Kommentare **deutsch**. Projekt nutzt bewusst lange Zeilen (bis 160).
- Commits englisch, **ohne Co-Authored-By**. PR-Titel/-Text deutsch. Branches `feat/…`, `fix/…`, `refactor/…` von `master`.
- **Nie selbst mergen** – nur auf ausdrückliche Anweisung (dann `gh pr merge N --merge`). PR-Konflikte per Rebase lösen, danach **nicht pushen** (User pusht mit `--force-with-lease`).
- **Plattform-Stand:** `docs/PLATTFORMEN.md` ist die Übersicht, welche Oberfläche was kann (✅ 🟡 ❌ ➖).
  Jede Spec nennt im Kopf `**Plattformen:** TV … · PC … · iPhone …` – auch, was **nicht** mitkommt und warum.
  Jeder PR bekommt genau ein Label `platform:tv|pc|ios|mehrere` (gliedert die Release-Notizen, `.github/release.yml`;
  reine CI-/Tooling-PRs ohne Wirkung auf eine Oberfläche bekommen keines → „Sonstiges“)
  und aktualisiert die betroffenen Zeilen in `PLATTFORMEN.md`. Erledigt er einen Punkt aus `docs/ROADMAP.md`, streicht er ihn dort.
- AppState-API ist von drei Oberflächen genutzt: neue Zustände in den passenden Store, AppState bleibt Fassade. Asynchrones Laden merkt sich das Repository und trägt nur ein, wenn `session.repo === r` (Anbieterwechsel).

## Bauen & Testen

```bash
./gradlew :shared:desktopTest :desktopApp:test      # Logik + PC (schnell, ohne Gerät)
./gradlew :androidApp:compileDebugKotlin :androidApp:compileDebugAndroidTestKotlin :desktopApp:compileKotlin :iosUi:compileKotlinIosSimulatorArm64
./gradlew detekt                                    # statische Analyse; Altlasten in config/detekt/baseline.xml
./gradlew :androidApp:connectedDebugAndroidTest     # TV-UI-Tests, Emulator nötig, ~3 Min – nur einmal am Ende laufen lassen
```

- `make` zeigt alle Aufgaben als Kurzbefehle (`make tv` startet Emulator + TV-App mit dem Arbeitsstand, `make tv RELEASE=2.5.2` eine veröffentlichte Version, `DEVICE=fireos5` (API 22) bzw. `fireos7` (API 28) statt API 34, `make check`, `make demo` …), Quelle: `Makefile`.
- Lange Gradle-Ausgaben in Datei umleiten und nur Fehler/Tail lesen. Testergebnisse: `shared/build/test-results/desktopTest/`, `androidApp/build/outputs/androidTest-results/`.
- detekt: neue Befunde beheben, nicht einfrieren. Baseline nur für verschobene Altbefunde neu erzeugen (`./gradlew detektBaseline`) und den Diff prüfen.
- CI (`.github/workflows/ci.yml`): Android, Desktop, `lint` (detekt), `compile-ios` (iosUi + iOS-Tests kompilieren, unter Linux), Windows auf master.
  `ios.yml` braucht einen macOS-Runner (wartet oft lange) → läuft nur in PRs mit iOS-relevanten Änderungen oder von Hand; iOS-Simulator-Tests nur bei Änderungen an `shared/src/ios*`.

## Emulator & Demo-Server (manuelle Tests, Screenshots)

- AVDs: `AndroidTV_1080p_API34` (Standard, `DEVICE=default`), `AndroidTV_1080p_API28` (wie Fire OS 7, `DEVICE=fireos7`), `AndroidTV_1080p_API22` (wie Fire OS 5, 1 GB RAM, `DEVICE=fireos5`; anlegen: `sdkmanager "system-images;android-22;android-tv;x86"` + `avdmanager create avd -n AndroidTV_1080p_API22 -k … -d tv_1080p`). Start: `make emulator`, Ende: `make emulator-stop` – läuft ein anderer Emulator, wird gewechselt (Kaltstart: `-no-snapshot-load -no-snapshot-save`)
- Debug-Build und Releases sind verschieden signiert: `make tv` / `make tv RELEASE=…` deinstallieren bei Ablehnung selbst (freigegeben, Login weg → `make tv-login`). `connectedDebugAndroidTest` deinstalliert die App danach.
- Emulator-Uhr stimmt nur nach Kaltstart (Snapshot-Laden setzt sie aufs Snapshot-Datum zurück, kein Root zum Stellen) – deshalb startet `make emulator` kalt.
- Demo-Server: `cd tools/demo-server && python3 demo_server.py 8099`, Login `demo`/`demo`, Server im Emulator `10.0.2.2:8099`. Antwortet wie ein echter Anbieter mit Lücken; `--clean` ohne Lücken (Screenshots), `make demo-fixtures` legt die Antworten für den Parser-Test ab.
- Anmelden ohne Tippen: `make tv-login` (Demo-Server, sonst `LOGIN_SERVER=… LOGIN_USER=… LOGIN_PASS=…`). Der QR-Code taugt im Emulator nicht (NAT-Adresse). Dahinter: Handy-Login-Server der App lauscht nur auf `10.0.2.15:8790/<token>` (Token per `uiautomator dump`) → `adb emu redir add tcp:8790:8790` leitet den PC-Port auf die Gast-Adresse, dann POST per `curl` vom PC (Felder `server`, `user`, `pass`) – geht auch auf API 22 (dort kein `nc`/`printf`, UI-Dump nach `/data/local/tmp`, nicht `/sdcard`).
- Navigation per `adb shell input keyevent` (21/22/19/20 = ◀▶▲▼, 23 = OK, 4 = Zurück, `--longpress 23` = OK halten). Seitenleiste wechselt den Bereich erst mit OK. Fokus prüfen statt raten: `uiautomator dump` → Knoten mit `focused="true"`.
- Screenshots fürs README: `docs/screenshots/android-tv/01…07`, 1280×720 (Emulator 1920×1080 verkleinern).

## Release

1. `appVersion` in `gradle.properties` anheben und Eintrag in `CHANGELOG.md` (Claude entwirft ihn in Nutzersprache aus
   `tools/release/draft-changelog.sh`, Vincent gibt frei), beides im Commit `Version X.Y.Z` auf master; `make release-check`.
   Die Release-Notizen entstehen daraus (`tools/release/release-notes.py`) – nie Installationsanleitung hineinschreiben, die steht im README.
2. `git tag vX.Y.Z && git push origin master vX.Y.Z` → `release.yml` baut **TV-App und PC** (nur was sich seit dem
   vorigen Tag geändert hat: APK, .deb, .msi), prüft das Signaturzertifikat, schreibt die Notizen aus `CHANGELOG.md`.
   **iOS baut der Tag-Lauf nie** (macOS-Runner wartet oft lange und hielte das Release auf) – bei geändertem
   iPhone-Code steht ein Hinweis im Lauf.
3. iPhone nachliefern, **erst wenn Lauf 2 fertig ist** (nie parallel – sonst legen zwei Läufe dasselbe Release an):
   `gh workflow run Release --ref vX.Y.Z -f platforms="ios"` (ergänzt das Release; bis dahin hängt die alte .ipa dran).
   Web: Actions → Release → Run workflow → „Use workflow from“ Reiter **Tags** → Tag wählen, Feld **platforms**.
   Werte für von Hand gestartete Läufe: `auto` (nach Änderungen, inkl. iOS), `all` oder Liste aus `android desktop ios`.
- Android-Updates: App lädt die APK vom GitHub-Release; Android installiert nur mit gleichem Signaturschlüssel (keine eigene Prüfung in der App, bewusst).

## Roadmap

Was kommt (Jetzt / Als Nächstes / Später / Ideen / Technik intern): `docs/ROADMAP.md`. Neue Ideen dort als eine Zeile,
Detailseite in `docs/ideen/` nur bei Substanz.
