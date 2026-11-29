# Ladebildschirm mit Zwischenständen, Texte unter allen Spinnern – Design

**Stand:** 2026-11-29 · mittel · freigegeben
**Plattformen:** TV ✅ · PC ✅ · iPhone ➖ (eigener Ladebildschirm „2a“ vorhanden; kann die Zwischenstände aus `shared` später übernehmen)

## Warum

Beim Start zeigen TV und PC nur „Einträge werden geladen …“ und je Bereich einen Spinner. Bei großen Playlists steht
das minutenlang still – man weiß nicht, ob noch etwas passiert. Spinner ohne Text gibt es auch an anderen Stellen.

## Ziele / Nicht-Ziele

- Ziel: je Bereich der aktuelle Schritt mit Zähler; Gesamtbalken; Text unter jedem Spinner (Pflicht).
- Nicht-Ziel: iPhone; „Live TV öffnen“/„Abbrechen“ auf TV/PC; Prozentangabe je Bereich (Gesamtgröße unbekannt).
- Anti-Ziel: spürbar langsameres Laden durch zu häufige Aktualisierung (gedrosselt auf ~250 ms).

## Wege

- **Gewählt (Weg 2):** echte Zwischenstände aus `Repository.load` (Parser zählen beim Einlesen mit).
- Verworfen: nur Oberfläche (Text steht bei großen Bereichen still); Protokoll-Ticker (auf dem TV unruhig).

## Entwurf

- `LoadPhase`: `Categories` → `Receiving(count, wholePlaylist)` → `Preparing`; aus dem Zwischenspeicher `FromCache` → `Preparing`.
  `wholePlaylist` = M3U (ein Abruf für alle Bereiche; gemeldet am Bereich, der den Abruf ausgelöst hat).
- `SectionState.progress: LoadPhase?`; `AppState` drosselt (Phasenwechsel sofort, Zähler höchstens alle 250 ms) und
  schreibt nur, solange der Anbieter derselbe ist und der Bereich noch lädt.
- Texte (shared): „Kategorien werden abgerufen …“, „12.400 Einträge empfangen …“ / „Playlist wird empfangen · 34.000
  Einträge …“, „Aus dem Zwischenspeicher …“, „Wird aufbereitet …“; wartend „wartet“; fertig „8.214 Sender“; Fehler „Fehler“.
- Ladebildschirm TV/PC: Logo, Überschrift (`loadingHeadline`), Gesamtbalken mit Prozent (`startupProgress`), je Bereich
  Symbol · Titel · Zustandstext · Haken/Spinner.
- Spinner: `Spinner`/`LogoLoader`/`Loading` bekommen einen Text ohne Vorgabe (`label: String?` muss bewusst gesetzt
  werden; `null` nur für Inline-Spinner neben eigenem Text). Player: „Stream wird geladen …“, Nachpuffern „Puffert …“,
  Serien „Folgen werden geladen …“, Suche „Suche läuft …“, Anmeldung „Melde an …“.

## Tests

- shared: Phasenfolge Xtream/M3U/Zwischenspeicher, Zähler = Anzahl Einträge, Drossel, Texte.
- PC/TV: Ladebildschirm zeigt Zwischenstand und fertigen Bereich; Player-Spinner mit Text.
