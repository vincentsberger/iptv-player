# Große Anbieterlisten stückweise einlesen – Design

**Stand:** 2026-11-29 · Projekt · freigegeben
**Plattformen:** TV ✅ · PC ✅ · iPhone 🟡 (nutzt die gemeinsame Logik, liest aber vorerst weiter am Stück – iOS-Apps haben
deutlich mehr Speicher; eigener Datenstrom später)

## Warum

Die TV-App 2.5.0 stürzte bei großen Xtream-Anbietern beim Laden ab (`OutOfMemoryError`). Hotfix 2.5.1 setzt
`largeHeap` (192 → 512 MB) – nachgewiesen reicht das für eine 46-MB-Filmliste, für 110 MB nicht. Heute liegt die Liste
als ganzer Text im Speicher (`httpGetText` baut ihn über `lineSequence().joinToString` – kurzzeitig doppelt) und
zusätzlich als kompletter JSON-Baum (`parseJson`, eine Map je Film); der Start aus dem Zwischenspeicher liest ebenfalls
den ganzen Text (`readText`).

- **Ziel:** Listen werden als Datenstrom gelesen und Eintrag für Eintrag in `Item`s verwandelt; im Speicher bleibt im
  Wesentlichen nur die fertige Liste. **Messbar:** im Emulator lädt die 110-MB-Testliste (300 000 Filme) mit `largeHeap`,
  die 46-MB-Liste (125 000 Filme) auch **ohne** `largeHeap`.
- **Ziel:** Zwischenspeicher wird beim Lesen mitgeschrieben (gepackt) und beim Start ebenso stückweise gelesen.
- **Nicht-Ziel:** Laden je Kategorie, Änderungen an der Oberfläche, M3U (liest schon zeilenweise), EPG.
- **Anti-Ziel:** Langsameres Laden als heute (Messung im PR), andere Ergebnisse als heute (gleiche `Item`s).

## Ansätze

- **Gewählt (Vincent): A – stückweise einlesen.** *Verworfen:* B – Text behalten, ohne Baum (Text bleibt 50–90 MB);
  C – je Kategorie laden (Hunderte Abrufe, Suche/„Neues“/„Alle“ brauchen trotzdem alles).
- **Umsetzung (meine Wahl):** eigener kleiner **Array-Scanner in `shared`** statt kotlinx `decodeToSequence` (das gibt es
  nur auf der JVM): liest Zeichen-Blöcke, schneidet je Element der obersten JSON-Liste nur dieses Objekt heraus
  (Klammertiefe, Zeichenketten und Escapes beachten) und parst nur das kleine Stück. Läuft überall gleich und ist in
  `shared` testbar.

## Verhalten und Technik

- **Datenstrom-Schnittstelle (common):** ein schlichter Zeichenleser (`read(CharArray): Int`, −1 am Ende).
  `HttpSource` bekommt „Antwort als Zeichenleser verarbeiten“; Android und PC (beide OkHttp, `charStream`) liefern
  echt gestreamt, iOS vorerst über den ganzen Text (wie heute).
- **Scanner:** liefert die Elemente der obersten Liste nacheinander als kleines JSON-Objekt.
  - Antwort ist keine Liste (Fehlerobjekt `{"user_info":…}`, leer): leere Liste – wie heute.
  - Element ist gültiges JSON, aber kein Objekt: übersprungen – wie heute.
  - **Abgeschnittene Antwort oder kaputtes Element** (meine Wahl): **Fehler werfen** (Ausnahme wie bei
    Netzfehlern) → `loadSection` meldet „Laden fehlgeschlagen“ (`OverviewWarning.FAILED`) statt einer stillen Teil- oder
    Leerliste; der Zwischenspeicher behält den alten Stand. (Heute wird daraus still eine leere Liste – die
    Fehlermeldung ist eine gewollte Verbesserung.)
- **XtreamClient:** `parseItems`/`parseCategories` arbeiten auf dem Scanner statt auf dem ganzen Baum; die Umwandlung je
  Eintrag (Felder, IDs, Adressen) bleibt unverändert.
- **Zwischenspeicher** (Android/PC schon gzip; neu ist nur das Mitschreiben): beim Laden der Einträge aus dem Netz
  fließen die Zeichen gleichzeitig in die gepackte Datei (temporäre Datei, nur bei Erfolg umbenennen – wie `teeLines`
  bei M3U). Lesen: Datei entpacken und stückweise scannen. PC: verschlüsselt, wird als Ganzes entschlüsselt (gepackt,
  also klein), danach stückweise entpackt.
- **Kategorien und Einträge bleiben ein Paar** (meine Wahl): Kategorien (klein) werden wie heute als Text geholt;
  geschrieben werden sie erst, nachdem das Mitschreiben der Einträge erfolgreich und nicht leer war – wie heute nur
  zusammen.
- **iOS** (meine Wahl): Zwischenspeicher bleibt Klartext (`.txt`) und wird am Stück gelesen; die neue Schnittstelle
  bekommt dort eine einfache Umsetzung über den ganzen Text.
- **„Gleiche Items“ gilt wörtlich** (meine Wahl): Die Speicherform der `Item`s ändert sich in diesem Projekt nicht.
  Verfehlt die 110-MB-Liste trotz Datenstrom das Ziel (z. B. weil 300 000 `Item`s mit langen Adressen selbst zu viel
  sind), wird das im PR gemessen und als eigener Folgepunkt aufgeschrieben.

## Tests

- `shared`: Scanner – mehrere Objekte, verschachtelte Objekte/Listen, Zeichenketten mit `]`, `}`, `"`, `\\`, Unicode-
  Escapes, Blockgrenzen mitten in einem Element (Blockgröße 1, 7, 8192), leere Liste, Nicht-Liste, abgeschnittene
  Antwort, kaputtes Element. `XtreamClient`: dieselben `Item`s wie bisher für die vorhandenen Testantworten
  (`XtreamClientTest`, `RepositoryTest`, `RepositoryCacheTest` bleiben grün). Zwischenspeicher: geschrieben beim Laden,
  stückweise gelesen, Teilantwort überschreibt alten Stand nicht.
- Android/PC: Plattform-HTTP liefert gestreamt (vorhandene `PlatformHttpTest` erweitern).
- Von Hand im Emulator mit dem Test-Anbieter (Demo-Server + große VOD-Liste): 110 MB mit `largeHeap` lädt; 46 MB ohne
  `largeHeap` lädt; Ladezeit vorher/nachher im PR.

## Abschluss

PR-Label `platform:mehrere`. `ROADMAP.md`: nichts zu streichen (war kein Roadmap-Punkt); Technik-Notiz entfällt.

## Dem Umsetzenden überlassen

Namen, Blockgröße, Aufteilung in Dateien, ob Kategorien den Scanner nutzen, wie der Test-Anbieter für die Handmessung
gebaut wird (Wegwerf-Skript, nicht ins Repo).
