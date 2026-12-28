# Web-App – Konzept

**Stand:** 2026-12-28 · groß · Entwurf, noch nicht entschieden
**Plattformen:** Web neu (Chrome, Edge, Firefox, Safari; Desktop und Handy) · TV ➖ · PC 🟡 (kann die Brücke mitbringen, Stufe 3) · iPhone ➖ –
die Apps bleiben, wie sie sind; sie spielen mehr Formate und brauchen keine Brücke.

## Warum

VistoPlayer läuft dort, wo man ihn installiert. Am Arbeits-Laptop, am Tablet oder auf einem fremden Rechner geht das oft
nicht. Eine Web-App öffnet man per Adresse.

- **Ziel:** Was in den Apps läuft, läuft auch im Browser: Live-TV, Filme, Serien, die üblichen Formate, mehrere Tonspuren, Untertitel.
- **Ziel:** Fühlt sich sofort an, auch mit 20 000 Filmen und auf einem älteren Laptop.
- **Nicht-Ziel:** ein öffentlicher Dienst, der Streams für andere weiterleitet (Kosten, Haftung, fremde Zugangsdaten).
- **Anti-Ziel:** Zugangsdaten landen im Browser, in Adressen oder in Protokollen.

## Die wichtigste Erkenntnis: Ohne Gegenstelle geht es nicht

Eine reine Webseite scheitert an drei Dingen, die sich im Browser nicht umgehen lassen:

1. **Fremde Server (CORS).** Der Browser liest Antworten anderer Server nur, wenn diese es erlauben. Auf IPTV-Anbieter kann
   man sich dabei nicht verlassen.
2. **http in https.** Viele Anbieter liefern nur `http://`. Eine `https://`-Seite darf solche Streams nicht laden.
3. **Formate.** MKV, rohes MPEG-TS und Dolby-Ton spielt nicht jeder Browser.

Deshalb gibt es die **Brücke**: ein kleines Programm bei dir zu Hause (PC, NAS, Raspberry Pi). Sie spricht mit dem Anbieter,
liefert die Oberfläche aus und gibt den Stream so weiter, wie der Browser ihn braucht.

| Ansatz | Urteil |
|---|---|
| **Brücke im eigenen Netz (gewählt)** | alle Anbieter, alle Formate, Zugangsdaten bleiben zu Hause; dafür einmal etwas starten |
| Nur Webseite, kein Server | wenig Aufwand, spielt aber nur bei Anbietern mit https, CORS und passenden Formaten |
| Gehosteter Dienst für alle | bequemste Nutzung; Verkehr, Haftung und fremde Passwörter bei uns – ausgeschlossen |

## Wiedergabe

Die Brücke fragt nicht den Browsernamen ab. Der Browser meldet beim Start, was er kann (`MediaSource.isTypeSupported`,
`mediaCapabilities.decodingInfo`), die Brücke liest den Stream mit `ffprobe` und nimmt den **kleinsten Eingriff**:

| Stufe | Wann | Was passiert | Last |
|---|---|---|---|
| 1 Durchreichen | MP4 mit H.264/AAC | Bytes unverändert, Springen per `Range` | keine |
| 2 Umpacken | MKV oder TS, Bild und Ton passen | neuer Behälter (HLS mit fMP4), Bild und Ton original | sehr klein |
| 3 Ton wandeln | AC-3, E-AC-3, DTS, MP2 | Bild original, Ton zu AAC | klein |
| 4 Bild wandeln | MPEG-2, HEVC ohne Browser-Unterstützung | H.264, möglichst per Grafikchip | hoch, nur auf Nachfrage |

**Gemessen** (ffmpeg, Entwickler-Laptop, nebenbei liefen Tests, Werte also eher zu hoch):

- Stufe 3: 20 Minuten 1080p, MKV mit AC-3, in 68 s bei 66 s Rechenzeit. Das sind rund 6 % eines Kerns je Zuschauer, dazu 95 MB RAM.
- Stufe 4: 20 Sekunden 1080p brauchten 27 s Rechenzeit, also etwa 1,3 Kerne je Zuschauer und 580 MB RAM.
- Folge: Stufen 1 bis 3 sind auch für kleine Geräte realistisch, Stufe 4 nicht ohne Grafikchip. Auf einem Raspberry Pi ist
  noch nichts gemessen.

**Übliche Formate**

| Format | Weg |
|---|---|
| Live als MPEG-TS (H.264/AAC) | Stufe 2; beim Kopieren braucht der Ton `-bsf:a aac_adtstoasc`, sonst bricht ffmpeg ab (mit `live.ts` geprüft) |
| HLS vom Anbieter | Abspielliste umschreiben, Segmente über die Brücke |
| MP4, MKV, AVI, TS | Stufe 1 bis 4 je nach Inhalt |
| HEVC/4K, HDR | original, wenn der Browser es meldet; sonst Stufe 4. HDR ohne Umrechnung wirkt flau → eigener Schritt |
| Untertitel als Text (SRT, ASS, mov_text) | als WebVTT |
| Untertitel als Bild (PGS, DVB) | nur eingebrannt (Stufe 4), in Stufe 1 der Umsetzung nicht dabei |

Ein Ausgabeformat für alle Browser: **HLS mit fMP4**. Safari spielt es selbst, sonst übernimmt `hls.js`. Beide brauchen keine
eigene Sonderbehandlung in der Oberfläche.

**Regeln, die sonst wehtun**

- Je Zuschauer genau **eine** Verbindung zum Anbieter. Beim Umschalten erst alte beenden, dann neue öffnen.
- Schließt jemand den Tab, endet ffmpeg nach 20 s ohne Abruf.
- Springen in Filmen startet ffmpeg an der neuen Stelle neu; alte Segmente werden gelöscht, nie der ganze Film gepuffert.
- Der Player zeigt, was passiert („Bild original, Ton umgewandelt“). Das erspart Rätselraten bei Problemen.

## Aufbau

```
Browser ── Oberfläche (TypeScript, SolidJS, hls.js)
   │  JSON + HLS, Anmeldung per Sitzungs-Cookie
Brücke ─── neues Modul `bridge` (Kotlin/JVM, Ktor) + ffmpeg als eigener Prozess
   │  nutzt `shared` (Ziel „desktop“): Xtream, M3U, Programm, Profile, Verlauf
Anbieter
```

- **Brücke in Kotlin:** Xtream-, M3U- und Programm-Logik samt Tests liegt in `shared` und läuft auf der JVM schon heute.
  Eine zweite Umsetzung in TypeScript liefe auseinander.
- **Oberfläche in echtem HTML, nicht Compose für Web:** Compose zeichnet auf eine Leinwand. Damit fehlen Textauswahl, die Suche des
  Browsers und das native Verhalten von Video und Rollen, und vor dem ersten Bild lädt eine große Laufzeit. SolidJS ändert
  nur, was sich geändert hat, und passt zu langen Listen.
- **Neu zu bauen:** `AppState` hält genau einen Nutzer im Speicher. Die Brücke braucht je Sitzung einen eigenen Zustand;
  sie setzt deshalb auf `XtreamClient`, `Repository` und `Storage` auf, nicht auf `AppState`.

**Verteilung:** Container-Abbild für NAS und Pi; später ein Schalter „Im Browser ansehen“ in der PC-App.

**Sicherheit**

- Beim ersten Start vergibt man ein Passwort. Ohne Passwort antwortet die Brücke nur auf `localhost`.
- Der Browser bekommt Kennungen (`/play/<Sitzung>/…`), nie Anbieter-Adressen. Die enthalten Benutzername und Passwort.
- Die Brücke ruft nur Adressen des eingerichteten Anbieters ab, sonst wäre sie ein offener Weiterleiter ins Heimnetz.
- Zugriff von unterwegs über das eigene VPN. Eine Freigabe ins Internet beschreiben wir nicht.
- `http` im Heimnetz reicht zum Ansehen. Installieren als App und Offline-Oberfläche verlangen im Browser `https`.

## Oberfläche: die Jetzt-Linie

Fernsehen hat eine Achse, die Filmportale nicht haben: Zeit. Eine Linie mit dem Antennen-V des Logos steht in jedem Bildschirm
für **jetzt**. Links davon liegt, was schon lief, rechts, was noch kommt.

- **Start** fragt „Was passt noch rein?“: Angefangenes, Laufendes und Neues auf einer Zeitachse, jede Zeile mit Uhrzeit des Endes.
  Mit dem Regler „Ich habe Zeit bis …“ treten zu lange Titel zurück.
- **Programm:** dieselbe Achse als Raster, die laufende Sendung beschriftet ab der Linie.
- **Player:** Die Linie bleibt stehen, der Filmstreifen läuft darunter durch. Dazu „zu Ende um 21:19“.
- **Filme:** Suche und Länge als Filter, jedes Plakat mit Endzeit.
- **Handy:** gleiche Achse, Regler unten am Daumen.

Gestaltung nach `.tastemaker/style-lock.md`: Nachtblau & Petrol, Archivo und IBM Plex Mono, Ecken 4 px, keine Verläufe, keine Kapseln.
Neu ist nur der schmale Schnitt von Archivo für große Titel. Vorschaubilder im Filmstreifen kosten eine zweite Verbindung
oder Rechenzeit; ohne sie zeigt der Streifen nur Zeitmarken.

**Bewegung:** nur `transform` und `opacity`; Plakat → Detailseite per View Transition, wo es sie gibt; „weniger Bewegung“ wird beachtet.

## Leistung

| Ziel (älterer Laptop, Heimnetz) | Grenze | Wie |
|---|---|---|
| Startseite sichtbar | < 1 s | Oberfläche ≤ 150 kB gepackt, `hls.js` erst beim Abspielen |
| Tippen → Suchergebnis | < 50 ms | Suche in einem Worker über einen kompakten Index |
| Rollen durch 20 000 Filme | keine langen Aufgaben > 50 ms | nur sichtbare Plakate im DOM, Bilder in passender Größe von der Brücke |
| Umschalten bis zum Bild | < 2 s ohne Wartezeit des Anbieters | kurze Segmente, Umpacken statt Wandeln |

Das sind Ziele, keine Messwerte. Sie werden Teil der automatischen Tests mit dem Demo-Server.

## Stufen

1. **Beweis (zuerst):** Brücke spielt Live und Film vom Demo-Server in Chrome, Firefox und Safari ab, samt MKV mit AC-3. Hält das nicht, endet es hier.
2. **Erste Version:** Anmeldung, Start, Live mit Programm, Filme, Serien, Suche, Verlauf, Profile, Container.
3. **Ausbau:** Schalter in der PC-App, Bild wandeln per Grafikchip, Bild-Untertitel, Installation als Web-App.

## Offen

- Reicht ein eigener Verlauf in der Brücke, oder erwarten Nutzer den Abgleich mit TV und PC? (Heute liegt Verlauf nur lokal.)
- Welche Geräte haben die Nutzer für die Brücke? Davon hängt ab, ob Stufe 3 mit der PC-App vorgezogen wird.
- Dolby-Ton und HEVC in den Browsern: im Beweis messen statt Tabellen glauben, die Quellen widersprechen sich.
