# Release-Notizen, „Was ist neu“ und „Über VistoPlayer“

**Plattformen:** TV ✅ · PC ✅ · iPhone 🟡 – „Was ist neu“, Versionsverlauf und „Über“ überall; die Vorschau im
Update-Hinweis nur TV und PC, weil das iPhone sich nicht selbst aktualisiert (Sideloading, kein Update-Abruf).

## Warum

Die Release-Notizen auf GitHub wirken heute wie ein Bauprotokoll: oben ein fester Installationsblock, darunter
PR-Titel in Entwicklersprache, die GitHub nach dem ersten passenden `platform:`-Label einsortiert – ein PR mit
`platform:mehrere` erscheint nie unter „TV“ oder „PC“, PRs ohne Label landen unter „Sonstiges“, beim zweiten Lauf
(iOS-Nachlieferung, am Handy angelegtes Release) fehlt die Liste ganz. Nutzer erfahren in der App gar nicht, was
sich geändert hat. Ziel: Notizen, die ein Nutzer versteht, je Gerät vollständig, und dieselben Texte in der App.

## Ziele

- **1.** Release-Notizen gegliedert nach Gerät (Fire TV / Android TV · PC · iPhone), darin Neu · Verbessert · Behoben;
  eine Änderung, die mehrere Geräte betrifft, steht bei jedem davon.
- **2.** Kurzfassung (2–3 Sätze) oben; optional „Bekannte Probleme“ und „Danke“ (Melder mit Issue-Link).
- **3.** Keine Installationsanleitung im Release – nur ein Satz mit Link aufs README.
- **4.** SHA-256-Prüfsummen aller Release-Dateien im Release.
- **5.** In der App: einmal nach dem Update „Was ist neu“ fürs eigene Gerät; übersprungene Versionen zusammengefasst;
  reine Fehlerbehebungen nur als kurzer Hinweis statt Dialog.
- **6.** Versionsverlauf unter Einstellungen → App, jederzeit nachlesbar.
- **7.** Vorschau im Update-Hinweis: was die angebotene Version bringt (TV, PC).
- **8.** Einstellungen → App bekommt einen Abschnitt „Über VistoPlayer“ wie in vergleichbaren Apps (siehe unten).
- **9.** Der Release-Lauf bricht ab, wenn für die Version keine Notizen vorliegen.

## Nicht-Ziele

- Übersetzungen (die App ist deutsch).
- Push-Benachrichtigungen, Store-Texte (Microsoft Store „Neuerungen“) automatisch befüllen.
- Vollwertiger Markdown-Renderer in der App.
- Testversionen/Vorab-Kanal – nur als Zeile in `docs/ROADMAP.md` (Ideen).

## Anti-Ziele (wäre ein Fehlschlag, auch wenn es technisch läuft)

- Dialog bei jedem Start, nach einer Neuinstallation oder ohne Inhalt fürs eigene Gerät.
- Entwicklersprache („Refactor …“, „Detekt …“, Klassennamen) in den Notizen.
- „Was ist neu“ braucht Internet.
- Der iOS-Nachlauf überschreibt oder verdoppelt die Notizen falsch.

## Ansätze

- **a) Gewählt: kuratierte Notizen im Repo.** Eine Datei, aus der Release-Text und App-Inhalt entstehen. Kostet pro
  Release einige Minuten Prüfung; Claude entwirft den Eintrag aus den PRs.
- **b) Verworfen: Abschnitt „Release-Notiz“ in jedem PR, vom Workflow eingesammelt.** Keine Arbeit beim Release,
  aber Qualität hängt an jedem PR, und die App müsste den Text online holen.
- **c) Verworfen: GitHub-Notizen beibehalten, nur Labels umsortieren.** Löst weder Entwicklersprache noch die
  „erste passende Überschrift“-Regel.

## Entwurf

### Quelle: `CHANGELOG.md` im Repo-Wurzelverzeichnis

Eine Datei, neueste Version oben (Konvention „Keep a Changelog“, deutsch). Damit ist das gesammelte Änderungsprotokoll
gleich mit erledigt. Festes Format – der Parser erkennt Abschnitte am Überschriftentext, nicht an der Ebene:

```markdown
# Änderungen

## 2.7.0 – 2026-12-10

Zwei, drei Sätze Kurzfassung in Nutzersprache.

### Fire TV / Android TV
#### Neu
- …
#### Verbessert
- …
#### Behoben
- …

### PC (Windows/Linux)
#### Behoben
- …

### iPhone
…

### Bekannte Probleme
- …

### Danke
- Name für den Hinweis in #123
```

- Leere Unterabschnitte entfallen. Fehlt ein Gerät ganz, gilt: keine Änderungen für dieses Gerät.
- Erlaubt in Punkten: Klartext, `**fett**`, Links `[Text](url)`, `#123`. Die App zeigt nur Text (Markup entfernt,
  Links → Linktext, `#123` bleibt als Text).
- Rückwirkend: Einträge für die letzten drei Releases (2.6.x) kurz nachtragen, damit der Verlauf nicht leer startet.
- `tools/release/draft-changelog.sh` listet die seit dem letzten Tag gemergten PRs mit Label und Text – Grundlage für
  Claudes Entwurf. Die `platform:`-Labels bleiben dafür Pflicht.

### Parser (shared, commonMain)

`shared/…/Changelog.kt`:

- `Device` (`TV`, `PC`, `IPHONE`) mit Überschrift („Fire TV / Android TV“, „PC (Windows/Linux)“, „iPhone“).
- `ReleaseNotes(version, date, summary, devices: Map<Device, DeviceNotes>, knownIssues, thanks)`,
  `DeviceNotes(new, improved, fixed)` mit `isBugfixOnly = new.isEmpty() && improved.isEmpty()`.
- `Changelog.parse(markdown): List<ReleaseNotes>` – tolerant (unbekannte Abschnitte ignorieren, nie werfen).
- `Changelog.between(all, after = lastSeen, upTo = current, device)` – alle Versionen `> lastSeen` und `<= current`
  mit Inhalt fürs Gerät, neueste zuerst (`Updates.isNewer` zum Vergleich).
- Derselbe Parser liest den Release-Text von GitHub (Vorschau), deshalb nutzt der Release-Text dieselben Überschriften.

### In die App bringen

Gradle-Task in `shared` erzeugt aus `CHANGELOG.md` eine Kotlin-Quelle (`build/generated/changelog/…/ChangelogText.kt`),
eingehängt in `commonMain`. Damit gilt es für alle drei Oberflächen ohne Ressourcen-Mechanik je Plattform.
⚠️ Ein String-Literal darf im JVM-Classfile höchstens 65 535 Byte (UTF-8) groß sein – der Generator teilt den Text in
Stücke (z. B. je 16 000 Zeichen) und fügt sie zur Laufzeit zusammen.

### „Was ist neu“ – Logik (shared, mit Tests)

- `SettingsStore.lastSeenVersion: String?` – je Gerät, nicht je Profil.
- Beim Start (`AppState`): kein Wert gespeichert →
  - Bestandsnutzer (mindestens ein Anbieter gespeichert): so tun, als wäre die Vorversion gesehen – er bekommt die
    Notizen der aktuellen Version (betrifft einmalig das Update auf die erste Version mit dieser Funktion).
  - Neuinstallation: aktuelle Version als gesehen speichern, nichts anzeigen.
- Danach `between(lastSeen, current, device)`:
  - leer → nichts, `lastSeen = current`;
  - alle Einträge nur „Behoben“ → kurzer Hinweis „Aktualisiert auf X.Y.Z – Fehler behoben. Details unter
    Einstellungen → App“, `lastSeen = current`;
  - sonst → `AppState.pendingWhatsNew: WhatsNew?`; `dismissWhatsNew()` setzt `lastSeen = current`.
- Ein Downgrade (current < lastSeen) zeigt nichts und setzt `lastSeen = current`.
- *(Entscheidung Claude)* „Bekannte Probleme“ erscheinen im Dialog und im Versionsverlauf, machen aber allein keinen
  kurzen Hinweis zum Dialog. „Danke“ nur im Versionsverlauf.

### „Was ist neu“ – Oberfläche

- **TV:** Vollbild-Ebene über der Startseite: Titel „Neu in VistoPlayer 2.7.0“ (bei mehreren: „Neu seit 2.5.1“ und je
  Version ein Abschnitt), Kurzfassung, Neu/Verbessert/Behoben als Liste, mit ▲▼ scrollbar, Knopf „Verstanden“ hat den
  Fokus, Zurück schließt ebenfalls. Kurzer Hinweis über den vorhandenen `Feedback.show`.
- **PC:** Dialog mit derselben Gliederung, Esc/Knopf schließt; Hinweis über das vorhandene Toast-Muster.
- **iPhone:** Sheet mit derselben Gliederung.
- Gestaltung nach `.tastemaker/style-lock.md`, Farben nur aus `Palette`.

### Versionsverlauf

Unter Einstellungen → App → „Versionsverlauf“: alle Versionen aus `CHANGELOG.md`, neueste zuerst, je Version Datum,
Kurzfassung und der Abschnitt fürs eigene Gerät (Versionen ohne Inhalt fürs Gerät: „Keine Änderungen für dieses
Gerät“ einzeilig oder ausgeblendet – Builder entscheidet nach Optik). TV: eigene Seite; PC: Unterseite/Dialog;
iPhone: `NavRow` wie „Lizenzen“.

### Vorschau im Update-Hinweis (TV, PC)

`Updates.parse` liest zusätzlich `body` und liefert `LatestRelease.notes: DeviceNotes?` fürs jeweilige Gerät.
Unter „Auf Version X aktualisieren“ steht „Das ist neu:“ mit höchstens fünf Punkten und „… und weitere“. Fehlt der
Abschnitt oder ist der Text alt (Releases vor diesem Umbau), entfällt die Vorschau still.

*(Entscheidung Claude)* Die angebotene Version kommt aus dem Dateinamen der eigenen Plattform, nicht aus dem Tag – war
die Datei nur übernommen (Release 2.8.0 liefert die TV-APK 2.7.0), beschreibt der Text von `/releases/latest` die falsche
Version. Dann holt `Updates` den Text per zweitem Abruf `/releases/tags/v<angebotene Version>`; schlägt der fehl, entfällt
die Vorschau. Gezeigt werden alle Einträge zwischen installierter und angebotener Version, die der Release-Text kennt –
mindestens der der angebotenen Version.

### „Über VistoPlayer“ (Einstellungen → App, alle drei)

Angelehnt an Kodi, TiviMate, VLC und Jellyfin:

- Logo, Name, Version **und Build** (Kurz-Hash des Commits, per Gradle-Property zur Bauzeit; lokal „dev“).
- **Entwickelt von Vincent Simonsberger** · © 2026 Vincent Simonsberger.
- **Lizenz:** GNU GPL v3 – Quellcode auf GitHub.
- **Fehler melden & Ideen:** GitHub Issues.
- **Datenschutz:** ein Satz („Keine Werbung, keine Analyse, kein Konto“) + Link auf `DATENSCHUTZ.md`.
- **Was ist neu / Versionsverlauf** (siehe oben).
- **Open-Source-Lizenzen:** TV und PC bekommen eine Lizenzseite wie das iPhone (libVLC LGPL auf PC/iPhone, Media3/
  AndroidX Apache 2.0 auf TV, Kotlin/Compose). Builder prüft zuerst das Gradle-Plugin AboutLibraries
  (Multiplatform); scheitert es an iOS/Build-Aufwand, gepflegte Liste der direkten Abhängigkeiten in `shared`.
- **Systeminfo** für Fehlermeldungen: Gerät/Modell, Android- bzw. OS-Version, Wiedergabe-Engine mit Version
  (ExoPlayer/Media3 bzw. libVLC).
- Bestehender Hinweis „Diese App ist ein reiner Player und enthält keine Inhalte.“ bleibt.
- **Links am TV:** Der Fernseher hat keinen Browser – Links erscheinen als QR-Code (vorhandenes `QrCode.kt`) mit
  Kurzadresse darunter. PC/iPhone: anklickbar.
- Name, Entwickler, Jahr und URLs als Konstanten in `shared/…/brand/` (neben `AppName.kt`), eine Quelle für alle.

### Release-Lauf (`.github/workflows/release.yml`)

- **Prüfung zuerst** (Job `version`): fehlt in `CHANGELOG.md` der Abschnitt `## X.Y.Z`, bricht der Lauf ab, bevor
  gebaut wird. *(Entscheidung Claude)* Weil der Commit `Version X.Y.Z` direkt auf master geht, läuft dieselbe Prüfung
  in `ci.yml` bei jedem Push auf master und in PRs – fällt also schon vor dem Tag auf. `make release-check` prüft lokal.
- **Abgleich mit dem Bauplan** *(Entscheidung Claude)*, ebenfalls vor dem Bauen:
  - Gerät wird **neu gebaut**, hat aber keinen Abschnitt (z. B. reiner Umbau in `shared/`) → Release-Text: „Wartung und
    kleinere Verbesserungen.“ Kein Abbruch – ein solches Update ist echt, nur ohne sichtbare Änderung; in der App
    zählt es wie „nur Fehlerbehebungen“ (kurzer Hinweis).
  - Gerät wird **übernommen** (`kept.txt`), hat aber einen Abschnitt → **Abbruch**: Die Notizen versprächen etwas,
    das nicht ausgeliefert wird.
- **Maßgebliche Fassung** *(Entscheidung Claude)*: `CHANGELOG.md` am Tag – dieselbe, die in der App steckt. Auch der
  iOS-Nachlauf (läuft mit `--ref vX.Y.Z`) liest sie dort. Korrekturen am Release-Text danach von Hand auf GitHub,
  erst **nach** dem iOS-Nachlauf (der schreibt den Text neu); die Korrektur zusätzlich in `CHANGELOG.md` auf master
  nachziehen, damit die nächste App-Version sie mitbringt.
- **Release-Text** wird vollständig neu erzeugt (Skript `tools/release/release-notes.py`, aus dem Workflow aufgerufen
  statt Heredoc):
  ```markdown
  <Kurzfassung>

  ### Fire TV / Android TV
  #### Neu …            ← aus CHANGELOG.md
  ### PC (Windows/Linux)
  Keine Änderungen – es bleibt bei Version 2.6.3.     ← aus kept.txt, ersetzt „Unverändert übernommen“
  ### iPhone
  … + „Version X.Y.Z folgt in Kürze“ (ios.md), solange der Nachlauf aussteht
  ### Bekannte Probleme / ### Danke

  ---
  Installation und Systemvoraussetzungen: [README](…#installation)

  <details><summary>Prüfsummen (SHA-256)</summary> Tabelle Datei | SHA-256 </details>
  ```
- `--generate-notes` entfällt. Der zweite Lauf (iOS-Nachlieferung) erzeugt den Text ebenso komplett neu statt ihn
  zusammenzusetzen – die Marken `release-plan:start/end` und das Python-Zusammenführen entfallen. Folge: Ein am Handy
  von Hand geschriebener Release-Text wird ersetzt (Quelle ist ab jetzt `CHANGELOG.md`).
- `.github/release.yml` (Kategorien) bleibt für „Generate release notes“ im Web und `draft-changelog.sh`.

### Doku

- README: Abschnitt „Installation“ deckt alles ab, was bisher im Release stand (Downloader-Adresse, Selbst-Update ab
  1.4.0, SmartScreen, portable ZIP, MSIX nur für den Store, VLC unter Linux) – Builder gleicht ab. Abschnitt „Releases“
  um den Schritt `CHANGELOG.md` ergänzen.
- `CLAUDE.md` → Release, Schritt 1: Eintrag in `CHANGELOG.md` (Entwurf durch Claude aus `draft-changelog.sh`, Freigabe
  durch Vincent) im selben Commit wie `appVersion`.
- `docs/PLATTFORMEN.md`: Zeilen „Was ist neu“, „Versionsverlauf“, „Über/Lizenzen“, „Update-Vorschau“.
- `docs/ROADMAP.md`: Ideen-Zeile „Testversionen (Vorab-Kanal für Tester)“.
- PR-Label `platform:mehrere`.

## Tests

- `ChangelogTest` (commonTest): Parsen des Formats, fehlende/leere Abschnitte, Markup-Entfernung, `between` mit
  übersprungenen Versionen, Downgrade, Bugfix-only, Release-Text als Eingabe.
- `WhatsNew`-Logik mit `testAppState()`: Neuinstallation, Bestandsnutzer ohne `lastSeenVersion`, Update, Bugfix-only.
- `UpdatesTest`: `notes` aus `body`, alte Releases ohne Abschnitt.
- Generator: Text > 65 535 Byte kompiliert und ergibt wieder den Originaltext.
- TV-UI-Test: Dialog erscheint, Fokus auf „Verstanden“, schließt, erscheint beim nächsten Start nicht wieder.
- `release-notes.py`: kleiner Test mit Beispiel-`CHANGELOG.md`, `kept.txt`, `ios.md` (lokal lauffähig).

## Dem Builder überlassen

- Genaue Gestaltung der Dialoge/Seiten innerhalb der Style-Lock-Regeln.
- AboutLibraries vs. gepflegte Liste (siehe oben).
- Ob Versionen ohne Inhalt fürs Gerät im Verlauf ausgeblendet oder einzeilig gezeigt werden.
- Aufteilung in PRs (Vorschlag: 1. CHANGELOG + Parser + Release-Lauf, 2. App-Oberflächen).
