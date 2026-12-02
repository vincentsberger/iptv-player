# Flüssigere Menüs auf schwachen Fire TV Sticks

**Plattformen:** TV ✅ · PC 🟡 nur die schnellere Suche (gemeinsame Logik), keine Darstellungsänderung · iPhone 🟡 ebenso

## Warum

Auf einem Fire TV Stick Gen 2 (Fire OS 5 / API 22, 1 GB RAM, Mali-450) ist die Menüführung träge, FHD-Wiedergabe
läuft dagegen flüssig (Hardware-Decoder). Ziel: spürbar flüssigeres Navigieren mit der Fernbedienung auf alten Sticks,
ohne neue Geräte optisch schlechter zu stellen.

- **Ziele:** weniger Arbeit pro Fokusschritt (Neuaufbau, Zeichnen), weniger Speicherdruck durch Bilder.
- **Nicht-Ziele:** Wiedergabe-Optimierung, Darstellung auf PC/iPhone, neue Einstellungen.
- **Anti-Ziel:** Neue Geräte sehen anders aus als heute oder verlieren Funktionen.

## Rahmen

- Kein Messen auf dem echten Gerät (kein ADB-Zugang) → Umsetzung nach bewährten Regeln, Prüfung von Hand auf dem Stick.
- Der API-22-Emulator prüft nur Funktion/Kompatibilität, nicht Geschwindigkeit.

## Ansätze

- **1. Nur verschlanken (für alle):** ohne sichtbare Änderung – reicht womöglich nicht für Gen 2.
- **2. Verschlanken + automatischer Sparmodus für schwache Geräte – gewählt.** Holt die sicheren großen Gewinne
  ohne Messung, neue Geräte bleiben unverändert. Preis: zwei Darstellungen, Tests decken beide ab.
- **3. Wie 2 mit Schalter in den Einstellungen:** verworfen fürs Erste, später nachrüstbar.

## Design

### Teil A – für alle Geräte (unsichtbar)

- **Tastenhinweise:** `keyHints` nutzt `composed` – je Karte eigene Composition-Arbeit. Umbau auf `Modifier.Node`
  (`CompositionLocalConsumerModifierNode` liest `LocalKeyHints`), Verhalten gleich.
  *Geprüft und verworfen:* Gleichheitsprüfung vor dem Setzen – `mutableStateOf` vergleicht schon strukturell, gleiche
  Hinweise lösen keinen Neuaufbau aus. Keys für `ContentRow` – bei unveränderlichen Reihen ohne Wirkung.
- **Hintergrund** (`DepthBackground`): drei Vollbild-Ebenen → ein `drawBehind` mit gecachten Brushes
  (`drawWithCache`), optisch identisch.
- **Dauer-Animationen** (Live-Punkt, Schimmer, Spinner, Logo): Alpha/Rotation nur in der Zeichenphase lesen
  (`graphicsLayer {}`-Lambda / `drawBehind`), damit kein Neuaufbau pro Frame entsteht.
- **Bilder:** eigener Coil-`ImageLoader` in der Application: `allowRgb565(true)` auf schwachen Geräten,
  Speicher-Cache-Anteil dort kleiner. (Überblendung ist in Coil 2 standardmäßig aus – nichts zu tun.)
- **Baseline Profile** für Fire OS 6/7 (API 24+): Modul `:baselineprofile` mit Macrobenchmark, Profil auf dem
  API-34-Emulator erzeugt und eingecheckt, `profileinstaller` in der App. Auf Fire OS 5 wirkungslos (ART kompiliert dort
  bei der Installation vollständig vor). Eigener Plan nach den ersten beiden PRs (braucht Anmeldung am Demo-Server im
  Profil-Lauf).

### Teil B – Sparmodus (nur schwache Geräte)

- **Erkennung** einmal beim Start: `ActivityManager.isLowRamDevice()` **oder** Gesamt-RAM < 1,5 GB **oder**
  `SDK_INT < 24`. Ergebnis als `LocalLowEndDevice` (`staticCompositionLocalOf { false }`) bereitgestellt.
- **Bei Sparmodus:**
  - Karten/Flächen mit Fokus: `focusedScale = 1f` (nur Rahmen/Farbwechsel zeigt den Fokus).
  - `DepthBackground`: einfarbig `Bg`.
  - Live-Punkt statisch, Lade-Schimmer statisch (gleiche Fläche, keine Bewegung), Logo-Animation aus.
  - Animierte Breiten (Seitenleiste, Kategorienspalte, Abdunkelung) springen ohne Animation.
  - Bildschirmwechsel (`screenTransition`) ohne Übergang.
- Zentraler Helfer statt verstreuter `if`s, z. B. `tvScale()` für alle `ClickableSurfaceDefaults.scale(...)`.

### Teil C – Daten und Laden entlasten

Anlass: echte Anbieter haben ~60.000 Filme; was pro Tastendruck über alle Einträge läuft, ruckelt auf dem Stick.

- **Suche** (`AppState.searchResults`, heute `derivedStateOf` auf dem UI-Thread): erst 300 ms nach der letzten
  Eingabe, auf dem Arbeits-Dispatcher; Namen dafür einmal vorab normalisiert (kleingeschrieben) je Bereich ablegen.
  Ergebnis bleibt ein beobachtbarer Zustand in AppState (Fassade) – gilt damit auch für PC und iPhone (Logik in `shared`).
  Verspätete Ergebnisse verwerfen, wenn sich Suchtext oder Anbieter inzwischen geändert haben (`session.repo === r`).
- **Senderfilter Live-TV** (`LiveTvScreen.kt:113`): gleiche Behandlung (verzögert, im Hintergrund, Normalform
  wiederverwenden).
- **Parsen drosseln:** Im Sparmodus bekommen `Repository`/AppState-Hintergrundarbeit
  `Dispatchers.Default.limitedParallelism(2)` statt aller Kerne – Laden etwas langsamer, Oberfläche bleibt bedienbar.
  Die Plattform reicht den Dispatcher hinein; PC/iPhone unverändert.
- **Bilder:** im eigenen Coil-`ImageLoader` (Teil A) bei Sparmodus `decoderDispatcher` auf 2 parallel begrenzen;
  Bild-Festplattencache für alle ausdrücklich deckeln (z. B. 100 MB – alte Sticks haben 8 GB).
- *Geprüft und verworfen:* `onTrimMemory` selbst behandeln – Coil 2 meldet sich schon selbst als
  `ComponentCallbacks2` an und verkleinert seinen Speicher-Cache bei Speichermangel.
- **Nicht aufgenommen:** TMDB-Cover-Adressen auf kleinere Größe umschreiben – erst prüfen, welche Adressen Anbieter
  tatsächlich liefern.

### Tests

- Bestehende UI-Tests laufen unverändert (Normalmodus).
- Ein neuer UI-Test setzt `LocalLowEndDevice = true` und prüft, dass Startseite und Navigation funktionieren.
- Unit-Test der Erkennungsregel (reine Funktion aus RAM/SDK/LowRam-Flag).
- Suche: bestehende Tests auf das verzögerte Ergebnis umstellen (Test-Uhr/Dispatcher aus `testAppState()`), neu:
  veraltetes Ergebnis nach Textänderung bzw. Anbieterwechsel wird verworfen.
- Funktion auf `DEVICE=fireos5` im Emulator prüfen; Geschwindigkeit prüft Vincent auf dem Gen-2-Stick.

## Dem Umsetzer überlassen

- Genaue Form des `keyHints`-Umbaus und welche Flächen den Skalierungs-Helfer bekommen.
- Schnitt der PRs. Empfehlung: (1) Teil A + B, Label `platform:tv`; (2) Suche/Filter aus Teil C, Label
  `platform:mehrere` (berührt `shared`); (3) Baseline Profile, `platform:tv`. Parsen und Bilder aus Teil C
  gehen mit in (1).
- `PLATTFORMEN.md`: Zeile ergänzen, falls es dort eine Rubrik für Geräteunterstützung gibt.
