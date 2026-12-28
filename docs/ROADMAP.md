# Roadmap

Was als Nächstes kommt – **ohne Termine**, die Reihenfolge kann sich ändern. Was die App heute auf welcher Plattform
kann und wo es noch Lücken gibt, steht in [PLATTFORMEN.md](PLATTFORMEN.md).

**Stand:** 30.11.2026 (Umbenennung in VistoPlayer) · Plattformen: TV = Fire TV / Android TV, PC = Windows/Linux. Hat ein Punkt ein verlinktes
Issue, ist Rückmeldung dort willkommen.

## Jetzt

- **Microsoft Store** (PC, Windows) – die PC-App kommt als „VistoPlayer“ in den Microsoft Store; das Paket steht, der
  Name ist im Partner Center zusätzlich zu reservieren, dann steht die Einreichung an.
  → [Spec](superpowers/specs/2026-11-26-microsoft-store-msix-design.md)

## Als Nächstes

Reihenfolge und Begründung: [Feature-Review](ideen/2026-11-28-feature-review.md).

- **Programmführer als Raster für das iPhone** (iPhone) – TV und PC haben das Raster im Player schon; das iPhone bekommt
  es mit eigener Spec, Logik und Navigationszustand in `shared` (`EpgGrid`, `EpgGridCursor`) stehen.
- **Erinnerungen an Sendungen** (TV · PC · iPhone) – aus dem Programm „Erinnern“ wählen, kurz vor Beginn ein Hinweis,
  auf Wunsch schaltet die App um.
- **Gepufferter Bereich in der Zeitleiste** (TV · PC · iPhone) – bei Filmen und Serien zeigt ein heller Balken, wie weit
  schon geladen ist (wie bei YouTube). TV: `bufferedPosition` von ExoPlayer; PC: VLC meldet nur den Cache-Füllstand –
  vorher prüfen, ob sich daraus eine Position ableiten lässt.

## Später

- **Englische Oberfläche** (TV · PC · iPhone) – die App spricht die Sprache des Geräts, zunächst Deutsch und Englisch.
  Entschieden, zurückgestellt.
- **„Diagnose kopieren“** (TV · PC · iPhone) – ein lokales Protokoll, das man bei Problemen mit einem Knopf in den
  Einstellungen kopieren und mitschicken kann.
- **Programm auch für M3U-Playlisten** (TV · PC · iPhone) – Sendungsdaten (XMLTV) aus der Playlist oder von einer
  eigenen Adresse; bisher zeigen nur Xtream-Anbieter ein Programm. Zurückgestellt (28.11.): kein konkreter Bedarf;
  wird kleiner, sobald es einen XMLTV-Parser gibt.
- **Sender verwalten** (TV · PC · iPhone) – Sender umbenennen, sortieren, ausblenden und in eigene Gruppen legen.
- **Einstellungen übertragen und sichern** (TV · PC · iPhone) – als Datei oder per QR-Code vom Handy auf den Fernseher,
  ohne Konto und ohne Server.
- **Kindersicherung per PIN** (TV · PC · iPhone) – Erwachsenen-Kategorien nur nach PIN-Eingabe sichtbar und abspielbar.
- **Ähnliche Filme und Serien** (TV · PC · iPhone) – auf der Detailseite eine Reihe „Das könnte dir auch gefallen“,
  ermittelt aus Genre, Kategorie und Bewertung der Liste (ohne Abruf je Titel; Filme haben selten ein Genre).
- **Empfehlungen auf der Startseite** (TV · PC · iPhone) – Reihen wie „Weil du X geschaut hast“, abgeleitet aus Verlauf
  und Favoriten – lokal berechnet, ohne Server.
- **Bildwiederholrate anpassen** (TV) – der Fernseher schaltet auf die Bildrate des Films, damit nichts ruckelt.

## Ideen

Noch nicht entschieden. Größere Vorhaben warten auf Bedarf (Rückmeldung gern per Issue).

- **Web-App** (Web) – VistoPlayer im Browser über eine kleine Brücke im eigenen Netz, die Formate passend macht.
  → [Konzept](superpowers/specs/2026-12-28-web-app-design.md)
- **Live-TV pausieren und zurückspulen** (TV · PC) – ein Zwischenspeicher für den laufenden Sender.
- **Bild-in-Bild** (TV · PC · iPhone) – Sender in einem kleinen Fenster weiterlaufen lassen.
- **Aufnahme** (TV · PC) – Sendungen aus dem Programm aufnehmen und später ansehen.
- **Testversionen** (TV · PC · iPhone) – ein Vorab-Kanal für Tester, die neue Versionen vor allen anderen bekommen.
- **Mehrere Sender gleichzeitig** (TV · PC) – z. B. vier Spiele nebeneinander; hängt an der Verbindungszahl des Anbieters.
- **AirPlay** (iPhone) – Wiedergabe auf Apple TV oder AirPlay-Fernseher.
- **„Verbindung prüfen“** (TV · PC) – im Statistik-Panel: Leitung (Vergleich mit neutralem CDN, nur auf Knopfdruck),
  Durchsatz gegen Bitrate des Senders und Xtream-Verbindungslimit (`active_cons`/`max_connections`) → ein Satz, ob es
  an der eigenen Leitung oder am Anbieter liegt.

- **Bereich „Verpasst“** (TV · PC · iPhone) – Sendungen der letzten Tage gesammelt an einer Stelle statt nur im
  Programm einzelner Sender. → [Idee](ideen/2026-11-27-catch-up-bereich.md)
- **Zusammenspiel mit dem IPTV Manager** (TV · PC · iPhone) – ~~Kopplung per Code~~ erledigt; offen: Qualitätsauswahl über
  `variants` und Sync von Verlauf/Weiterschauen. → [Idee](ideen/2026-11-27-manager-schnittstelle.md)

**Bewusst nicht:** eingebautes VPN, DRM, Reseller-Konten, Plex/Jellyfin/HDHomeRun als Quelle.

## Technik (intern)

Aufräumen ohne sichtbare Wirkung, dazu der Umsetzungsweg für Punkte oben.

- TV-Raster (`GuideGrid.kt`) auf den gemeinsamen Navigationszustand `EpgGridCursor` umstellen (PC nutzt ihn schon).
- Weg zur englischen Oberfläche: `interface Strings` + `object De`/`En` in `shared/i18n`, Auswahl per
  `expect fun deviceLanguage()`; Stufen 1) shared + TV, 2) PC, 3) iPhone, 4) Englisch; ~490 Texte; Vergleiche mit Text
  (z. B. `title == "Weiterschauen"`) auf Schlüssel umstellen.
- Guards in `fetchEpg`/`loadSeasons` (aus dem AppState-Review).
- Mehr Asserts in `AccountSwitchTest`.
- Benennung `Favorites` ↔ `HistoryStore` vereinheitlichen.
- Arbeitsvorrat für „Diagnose kopieren“: `TooGenericExceptionCaught`/`SwallowedException` in der detekt-Baseline.

## Pflege

Weg eines Punkts: **Idee** (eine Zeile unter „Ideen“, eine Detailseite in `ideen/` nur bei Substanz) → **entschieden**
(„Als Nächstes“ oder „Später“) → **Spec** → **Jetzt** (offener PR oder laufende Aufgabe) → beim Merge hier streichen; der Stand steht dann in
[PLATTFORMEN.md](PLATTFORMEN.md). Soll ein Punkt Rückmeldung bekommen, bekommt er ein Issue, verlinkt in seiner Zeile.
