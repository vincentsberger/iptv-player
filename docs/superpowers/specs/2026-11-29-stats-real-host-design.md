# Statistik: tatsächlicher Stream-Server – Design

**Stand:** 2026-11-29 · klein · umgesetzt
**Plattformen:** TV ✅ · PC 🟡 (nur echte HTTP-Weiterleitungen beim Öffnen, siehe Grenzen) · iPhone ❌ (ginge über das AVPlayer-Zugriffsprotokoll – eigener Schritt)

## Warum

Die Statistik zeigt als „Server“ Host und Port der Stream-Adresse des Anbieters. Viele Anbieter leiten von dort auf
einen anderen Server oder ein CDN weiter; welcher Server den Stream wirklich liefert, sieht man nicht. Gerade bei
Rucklern ist das die interessante Angabe.

## Ziele / Nicht-Ziele

- Ziel: „Server“ = Host nach allen Weiterleitungen; bei Weiterleitung darunter „weitergeleitet von <Anbieter-Host>“.
- Nicht-Ziel: IP-Adressen, iPhone.
- Anti-Ziel: eine zusätzliche Anfrage an den Anbieter – bei Anbietern mit nur einer erlaubten Verbindung würgte sie
  den laufenden Stream ab. Zugangsdaten oder Token in der Anzeige.

## Wege

- **Gewählt:** die Adresse dort abgreifen, wo die Engine sie ohnehin kennt. TV: `TransferListener.onTransferStart`
  liefert `source.uri` (nach Weiterleitungen; bei HLS der Host der Segmente). PC: libvlc-Protokoll, Zeile
  `redirecting to: <url>` (Modul `main`, Debug-Stufe).
- Verworfen: eigene Probe-Anfrage (Anti-Ziel), Abfrage über libvlc-API (liefert nur die ursprüngliche Adresse).

## Entwurf

- `EngineStats.deliveredUrl: String?` – letzte tatsächliche Adresse, `null` = unbekannt.
- `PlaybackStats.server` = `hostAndPort(deliveredUrl ?: url)`; neu `redirectedFrom: String?` = Host der
  Anbieter-Adresse, wenn er sich vom gelieferten unterscheidet (sonst `null`).
- Anzeige TV und PC: Zeile „Server“ wie bisher, bei `redirectedFrom` zweite Zeile „weitergeleitet von …“.
- Zurücksetzen bei jedem neuen Titel/jeder neuen Quelle (wie die Byte-Zähler).

## Tests

- shared: Statistik mit/ohne Weiterleitung, gleicher Host → keine Weiterleitungszeile, Zugangsdaten nie im Text.
- PC: Auslesen der Protokollzeile (nur `redirecting to:`, sonst nichts).
- TV: `TransferCounter` merkt sich die letzte Netzwerk-Adresse, Cache-Lesen zählt nicht, `reset` leert sie.

## Grenzen (nach Review)

- PC: VLC protokolliert nur echte HTTP-Weiterleitungen, und mitgehört wird nur beim Öffnen. HLS mit Segmenten auf einem
  CDN ohne Weiterleitung, Weiterleitungen einzelner Segmente und gedrosselte Filme (laufen über den lokalen Proxy) zeigen
  den Anbieter-Host. Bewusst so gelassen – ein dauerhaftes Debug-Protokoll wäre unnötige Last.
- TV: neu geladene HLS-Playlists zählen nicht, damit die Anzeige bei Live-HLS nicht zwischen Playlist- und Segment-Server springt.

