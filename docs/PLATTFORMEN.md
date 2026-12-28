# Plattform-Stand

Welche Oberfläche was kann. Die drei Oberflächen teilen nur die Logik (`shared`), nicht die UI – eine Funktion gilt
erst als vorhanden, wenn die jeweilige Oberfläche sie anbietet.

**Stand:** 30.11.2026, `master` nach #66 + iPhone-Angleichung (aus dem Code erhoben). Offene PRs stehen unter [In Arbeit](#in-arbeit).

✅ vorhanden · 🟡 teilweise (Notiz) · ❌ fehlt · ➖ bewusst nicht / passt nicht zur Plattform

**Pflege:** Jeder PR aktualisiert die Zeilen, die er ändert, und bekommt ein Label `platform:tv|pc|ios|mehrere`.
Neue Specs nennen im Kopf `**Plattformen:**` (siehe CLAUDE.md). ❌ heißt „noch nicht entschieden“ – wird etwas
bewusst weggelassen, wird es ➖ mit Grund.

## Anmeldung & Anbieter

| Funktion | TV | PC | iPhone | Notiz |
|---|:-:|:-:|:-:|---|
| Xtream- und M3U-Login | ✅ | ✅ | ✅ | PC: eingefügter Xtream-Link füllt alle Felder |
| Login per QR-Code vom Handy | ✅ | ➖ | ➖ | nur dort sinnvoll, wo Tippen mühsam ist |
| Kopplung mit IPTV Manager | ✅ | 🟡 | 🟡 | eigener Geräte-Zugang per Code (RFC 8628); TV über den Handy-QR, PC/iPhone: Adresse eintippen, Code am Handy bestätigen; entzogener Zugang wird gemeldet |
| Mehrere Anbieter, Wechsel | ✅ | ✅ | ✅ | |
| Anbieter entfernen mit Sicherheitsabfrage | ✅ | ✅ | ✅ | TV: zweiter Druck statt Dialog |
| Zugangsdaten ändern (Favoriten, Verlauf bleiben) | ✅ | ✅ | ✅ | Einstellungen → Anbieter; nicht bei IPTV-Manager-Kopplung |
| Abgelehnter Zugang beim Start → vorbefüllte Anmeldung | ✅ | ✅ | ✅ | statt leerer Listen; Anmeldung gibt nach 10 s je Adresse auf |
| Profile (eigener Verlauf, Favoriten, Suchen je Person) | ✅ | ➖ | ➖ | „Wer schaut?“ beim Start und nach > 30 Min. Pause; PC/iPhone meist persönliche Geräte, Logik liegt in shared |
| Hinweis bei unsicherem http-Server | ✅ | ✅ | ✅ | `insecureServerHint` liegt in shared; iPhone auch unter dem M3U-Link |

## Laden & Start

| Funktion | TV | PC | iPhone | Notiz |
|---|:-:|:-:|:-:|---|
| Zwischenspeicher (1×/Tag neu) | ✅ | ✅ | ✅ | |
| Ladebildschirm: Gesamtbalken, je Bereich Schritt und Zähler („12.400 Einträge empfangen …“) | ✅ | ✅ | ✅ | iPhone: eigene Fassung, Zwischenstand als Unterzeile je Bereich |
| Text unter jedem Lade-Kreisel („Stream wird geladen …“, „Puffert …“) | ✅ | ✅ | ➖ | iPhone: eigene Ladeanzeigen, nicht Teil dieses Pakets |
| Lade-Übersicht nach Login / bei Warnungen | ✅ | ✅ | ✅ | |
| Start ohne Übersicht aus dem Zwischenspeicher | ✅ | ✅ | ✅ | |
| Rückkehr nach > 1 h: geladene Listen behalten, solange jünger als 24 h | ✅ | ➖ | ➖ | nur TV kennt den Neustart nach langer Pause |
| Beim Start letzten Sender abspielen | ✅ | ✅ | ✅ | |
| Sparmodus für schwache Geräte (< 1,5 GB RAM oder Android < 7): Fokus ohne Vergrößerung, ruhiger Hintergrund, keine Dauer-Animationen, gedrosseltes Laden und Bilddekodieren | ✅ | ➖ | ➖ | automatisch, kein Schalter · PC/iPhone: starke Hardware, kein Anlass |

## Startseite

| Funktion | TV | PC | iPhone | Notiz |
|---|:-:|:-:|:-:|---|
| Weiterschauen | ✅ | ✅ | ✅ | |
| Weiterschauen: Titel und Folge/Restzeit unter der Karte | ✅ | ✅ | ✅ | |
| Neues der letzten 7 Tage aus gewählten Kategorien | ✅ | ✅ | ✅ | nur Xtream (`supportsDashboard`) |
| Favoriten-Reihen (Live, Filme, Serien) | ✅ | ✅ | ✅ | |
| Zuletzt gesehene Sender, Offline-Reihe | ✅ | 🟡 | ✅ | PC: ohne Offline-Reihe (keine Downloads) |
| Reihen ein-/ausblenden und sortieren | ✅ | ✅ | ✅ | |
| Kategorienauswahl einklappbar | ✅ | ✅ | ✅ | |
| Abo-Laufzeit, Verbindungen, Ablauf-Warnung | ✅ | ✅ | ✅ | |
| Waagerechte Reihen mit der Maus blättern | ➖ | ✅ | ➖ | |

## Live TV

| Funktion | TV | PC | iPhone | Notiz |
|---|:-:|:-:|:-:|---|
| Kategorien inkl. Zuletzt gesehen / Favoriten / Alle | ✅ | ✅ | ✅ | |
| Landesflaggen | ✅ | ✅ | ✅ | |
| Jetzt/Danach + Fortschritt | ✅ | ✅ | ✅ | iPhone: in der Liste nur „Jetzt“ |
| Filterfeld über der Senderliste | ✅ | ✅ | ✅ | sucht in der gewählten Kategorie |
| Länderfilter | ✅ | ✅ | ✅ | |
| Programm des Senders, „Sendung verpasst“ | ✅ | ✅ | ✅ | |
| Programm für M3U-Playlisten (XMLTV) | ❌ | ❌ | ❌ | nur Xtream liefert EPG; `tvg-id`/`url-tvg` werden nicht gelesen |
| Programmführer als Raster | ✅ | ✅ | ❌ | TV: in der Senderliste im Player (OK) · PC: im Player über dem unteren Bild (Enter/G, Maus) · iPhone: nur je Sender als Liste |
| Senderliste im Player | ✅ | ✅ | ✅ | TV/PC: als Raster mit Kategorien |
| Zappen | ✅ | ✅ | ✅ | TV/PC ▲▼, iPhone Wischen |
| Senderwahl per Ziffern | ✅ | ✅ | 🟡 | iPhone: Nummern sichtbar, keine Eingabe |
| Letzter Sender | ✅ | ✅ | ✅ | TV: nur per Taste, kein sichtbarer Knopf |
| Zapp-Karte beim Umschalten | ✅ | ✅ | ✅ | |
| Favorit per Wischen in der Liste | ➖ | ➖ | ✅ | |

## Filme & Serien

| Funktion | TV | PC | iPhone | Notiz |
|---|:-:|:-:|:-:|---|
| Raster mit Kategorien und Genres | ✅ | ✅ | ✅ | |
| Detailseite vor dem Abspielen | ✅ | ✅ | ✅ | PC als Detail-Fenster über der Seite |
| Detailseite scrollt (ganzer Text, ganze Besetzung) | ✅ | ✅ | ✅ | TV: ▼ von den Knöpfen in den Textblock, dort ▼/▲ |
| Altersfreigabe (FSK-Zahl oder Angabe wie „PG-13“) | ✅ | ✅ | ✅ | aus `age`, `mpaa_rating`, `certification`, `content_rating` |
| Info-Karte beim Überfahren | ➖ | ➖ | ➖ | PC: durch ruhigen Hover + Detail-Fenster ersetzt (#41) |
| Staffeln/Folgen, Sprung zur zuletzt gesehenen Folge | ✅ | ✅ | ✅ | |
| Serienbeschreibung ganz lesen | ✅ | ✅ | ✅ | TV: kompakter Kopf beim Blättern durch die Folgen, ▲ bis zur Beschreibung, OK öffnet sie ganz (mit Jahr, Genre, Bewertung, Besetzung) · PC: ganzer Text im Detail-Fenster · iPhone: Handlung zum Aufklappen |
| Gesehene Folgen (Haken, von Hand umschaltbar, auch je Staffel) | ✅ | ✅ | ✅ | automatisch ab 95 %, je Profil; TV *OK halten*, PC Rechtsklick, iPhone lange drücken · Sprung zur nächsten ungesehenen Folge |
| Staffelwahl als Menü, Handlungs-Auszug je Folge | ✅ | ✅ | 🟡 | iPhone: Staffeln als Reiter (auf dem Handy üblich) |
| Weiterschauen an Position, „Von vorn“ | ✅ | ✅ | ✅ | |
| Nächste Folge mit Countdown (abschaltbar) | ✅ | ✅ | ✅ | |
| Favoriten | ✅ | ✅ | ✅ | |
| Suche über alle Bereiche, zuletzt gesucht | ✅ | ✅ | ✅ | sucht nach einer Tipp-Pause (300 ms) im Hintergrund, Logik in shared |
| Kontextmenü | ✅ | ✅ | ✅ | TV: OK halten · PC: Rechtsklick · iPhone: lange drücken |
| Kategorien ausblenden | ✅ | ✅ | ✅ | |
| Sortierung A–Z / neueste zuerst | ✅ | ✅ | ✅ | „neueste zuerst“ ist in der Leiste über der Liste aufgegangen |
| Leiste über der Liste: Sortieren (A–Z, Jahr, Bewertung, zuletzt hinzugefügt), Filter Genre/Jahrzehnt/Bewertung | ✅ | ✅ | ✅ | iPhone: wischbare Chip-Reihe über dem Raster, Wahl als Blatt von unten |
| Trailer, „Ähnliche Titel“ | ❌ | ❌ | ✅ | |

## Player

| Funktion | TV | PC | iPhone | Notiz |
|---|:-:|:-:|:-:|---|
| Automatisch neu verbinden | ✅ | ✅ | ✅ | |
| Tonspur, Untertitel, Bildformat | ✅ | ✅ | ✅ | |
| Sprache für den nächsten Film merken | ✅ | ✅ | ✅ | |
| Quellenwahl bei mehreren Streams | ✅ | ✅ | ✅ | |
| Pause-Info | ✅ | ✅ | 🟡 | iPhone: nur stehende Bedienelemente |
| Spulen mit Ziel | ✅ | ✅ | ✅ | |
| Beschleunigtes Spulen | ✅ | ✅ | ❌ | iPhone: feste 10/30 s |
| Info-Abzeichen (Auflösung, Ton, Sprache, UT) | ✅ | ✅ | 🟡 | iPhone: nur HD/4K aus dem Namen |
| Verbindungsanzeige + Statistik | ✅ | ✅ | ✅ | |
| Statistik: liefernder Server nach Weiterleitung | ✅ | 🟡 | 🟡 | PC/iPhone (beide VLC): nur HTTP-Weiterleitungen beim Öffnen (nicht HLS-Segmente, nicht gedrosselte Filme) |
| Schlaf-Timer | ✅ | ✅ | ✅ | |
| Bandbreite begrenzen, sparsames Puffern | ✅ | ✅ | ➖ | Filme, Serien, Downloads (Aus/10/20/30 Mbit/s, je Gerät); Live nie · iPhone: AVPlayer regelt selbst |
| „endet um“ | ✅ | ✅ | ✅ | iPhone: hinter der Restzeit |
| Lautstärke in der App | ➖ | ✅ | ✅ | TV regelt die Fernbedienung · iPhone: Wischen rechts |
| Ton-Verzögerung | ➖ | ✅ | ❌ | TV: ExoPlayer ohne fertige Funktion, kein Bedarf |
| Vollbild umschalten | ➖ | ✅ | ✅ | |
| Touch-Gesten | ➖ | ➖ | ✅ | |
| Hoch-/Querformat | ➖ | ➖ | ✅ | |
| Bild-in-Bild | ❌ | ❌ | ❌ | iPhone: „später“ laut iOS-Spec |
| AirPlay / Cast | ❌ | ❌ | ❌ | iPhone: „später“ laut iOS-Spec |
| Systemsteuerung (Medientasten, Sperrbildschirm) | ✅ | ❌ | ✅ | PC: kein MPRIS/SMTC, Medientaste nur mit Fokus |
| Systemempfehlungen (Watch Next) | ✅ | ➖ | ➖ | nur Google TV, auf Fire TV ausgeblendet |
| Bildschirm bleibt beim Abspielen wach | ✅ | ✅ | ✅ | |

## Downloads

| Funktion | TV | PC | iPhone | Notiz |
|---|:-:|:-:|:-:|---|
| Filme und Staffeln laden, offline abspielen | ✅ | ➖ | ✅ | PC bewusst ohne Downloads |
| Downloads pausieren beim Schauen | ✅ | ➖ | ✅ | |

## App & Einstellungen

| Funktion | TV | PC | iPhone | Notiz |
|---|:-:|:-:|:-:|---|
| Updates aus der App | ✅ | 🟡 | ➖ | TV auch auf Fire OS 5/6 (Android < 7) · PC: Linux (.deb) lädt, prüft und installiert über die Paketverwaltung (Passwortabfrage des Systems); Windows öffnet die Download-Seite, Store-Fassung über den Store · iPhone: Sideloading |
| Update-Vorschau („Das ist neu“) | ✅ | ✅ | ➖ | Punkte der angebotenen Version fürs eigene Gerät, aus dem Release-Text · iPhone aktualisiert sich nicht selbst |
| „Was ist neu“ nach dem Update | ✅ | ✅ | ✅ | einmal, nur fürs eigene Gerät, übersprungene Versionen zusammengefasst · nur Fehlerbehebungen: kurzer Hinweis · Quelle `CHANGELOG.md` (in der App) |
| Versionsverlauf | ✅ | ✅ | ✅ | TV: Einstellungen → Über (auch in Store-Fassungen) · PC: Einstellungen → Neuigkeiten · iPhone: Einstellungen → Über |
| „Über“: Entwickler, Build, Links, Systeminfo | ✅ | ✅ | ✅ | TV: Links als QR-Code (kein Browser) · PC/iPhone: öffnen im Browser |
| Open-Source-Lizenzen | ✅ | ✅ | ✅ | TV/PC: Liste in „Über“ · iPhone: eigene Seite mit Liste und LGPL-Volltexten |
| Tastenkürzel sichtbar | ✅ | ✅ | ➖ | TV: Tastenleiste je Element + Abschnitt „Fernbedienung“ in den Einstellungen |
| Einstellungen in Abschnitten | ✅ | ✅ | ✅ | PC mit Inhaltsverzeichnis |
| Farbthemen (4, je Profil) | ✅ | ✅ | ✅ | Standard Nachtblau & Petrol (neue Installationen; Bestand behält Anthrazit). iPhone: Einstellungen → Darstellung (ohne Profile: gilt fürs Gerät) |
| Verlauf löschen: Rückfrage + Rückgängig | ✅ | ✅ | ✅ | TV: zweiter Druck statt Dialog · iPhone: Rückfrage, dann „Rückgängig“ in der Einblendung |
| App-Logo mit Einschalt-Animation | ✅ | ✅ | ✅ | Marke VistoPlayer (`Palette.Brand` = Nachtblau), Wortmarke „Visto“ + „Player“ in Akzentfarbe |
| Diagnose kopieren | ❌ | ❌ | ❌ | geplant, siehe [ROADMAP.md](ROADMAP.md) |

## Nur auf einer Plattform

- **TV:** Uhr in der Navigationsleiste, Toast-Einblendungen, Downloads-Tab öffnet sich ohne Internet.
- **PC:** Fenster merkt Größe/Lage/Maximiert, Fenstertitel zeigt Sender/Film, Strg 1–7 und Strg+F, Tastenkappen bei
  gehaltener Strg-Taste, Maus-Zurück-Taste, Doppelklick = Vollbild, Mauszeiger verschwindet im Player, Microsoft Store (MSIX).
- **iPhone:** Ziehen zum Neuladen, Vibration bei Rückmeldungen, LGPL-Volltexte auf der Lizenzen-Seite, Einstellung „immer quer“.

## In Arbeit

Derzeit nichts. Offene PRs mit Plattform und Inhalt hier eintragen, beim Merge in die Tabellen oben übernehmen.

## Geplant

Was kommt und welche Ideen offen sind: [ROADMAP.md](ROADMAP.md).
