# Große Anbieterlisten stückweise einlesen – Design

**Stand:** 2026-11-29 · Projekt · Entwurf
**Plattformen:** TV ✅ · PC ✅ · iPhone 🟡 (nutzt die gemeinsame Logik, liest aber vorerst weiter am Stück – iOS-Apps haben
deutlich mehr Speicher; eigener Datenstrom später)

## Warum

Die TV-App 2.5.0 stürzte bei großen Xtream-Anbietern beim Laden ab (`OutOfMemoryError`). Hotfix 2.5.1 setzt
`largeHeap` (192 → 512 MB) – nachgewiesen reicht das für eine 46-MB-Filmliste, für 110 MB nicht. Heute liegt die Liste
dreifach im Speicher: als ganzer Text (`fetch` → String), als kompletter JSON-Baum (`parseJson`, eine Map je Film) und
für den Zwischenspeicher noch einmal als Text (`writeText`/`readText`).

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
  `HttpSource` bekommt „Antwort als Zeichenleser verarbeiten“; Android (OkHttp `charStream`) und PC (Java-HTTP) liefern
  echt gestreamt, iOS vorerst über den ganzen Text (wie heute).
- **Scanner:** liefert die Elemente der obersten Liste nacheinander als kleines JSON-Objekt. Fehlerverhalten wie heute:
  Ist die Antwort keine Liste (z. B. Fehlerobjekt `{"user_info":…}` oder leer), entsteht eine leere Liste; ein kaputtes
  einzelnes Element wird übersprungen; abgeschnittene Antwort → bis dahin gelesene Einträge, wie heute `parseJson`
  (heute: null → leer) – **neu wäre Teilliste**, deshalb: abgeschnittene Antwort gilt als Fehler (leer, Zwischenspeicher
  bleibt beim alten Stand).
- **XtreamClient:** `parseItems`/`parseCategories` arbeiten auf dem Scanner statt auf dem ganzen Baum; die Umwandlung je
  Eintrag (Felder, IDs, Adressen) bleibt unverändert.
- **Zwischenspeicher:** beim Laden aus dem Netz werden die Zeichen gleichzeitig gepackt in die Datei geschrieben
  (temporäre Datei, nur bei Erfolg umbenennen – wie `teeLines` bei M3U). Lesen aus dem Zwischenspeicher: Datei entpacken
  und stückweise scannen. PC: der Zwischenspeicher ist verschlüsselt und wird als Ganzes entschlüsselt (gepackt, also
  klein) – danach stückweise entpacken und scannen.
- **Kategorien** (klein) dürfen über denselben Weg laufen; kein Sonderweg nötig.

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
