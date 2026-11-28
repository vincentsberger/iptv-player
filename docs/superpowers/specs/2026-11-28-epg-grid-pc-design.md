# Programmführer als Raster auf der Live-TV-Seite (PC) – Design

**Stand:** 2026-11-28 · Projekt · freigegeben
**Plattformen:** TV ➖ hat das Raster schon ([TV-Spec](2026-11-28-epg-grid-design.md)), unverändert · PC ✅ (diese Spec) ·
iPhone ❌ später, eigene Spec

## Warum

Auf dem TV ist die Senderliste im Player zum Raster geworden (PR #51). Am PC gibt es Programm bisher nur je Sender als
Liste in der Info-Spalte der Live-TV-Seite. Roadmap-Punkt „Programmführer als Raster für PC und iPhone“ – hier der
PC-Teil.

- **Ziel:** Auf der Live-TV-Seite lässt sich die Senderliste auf ein Raster umschalten – Sender untereinander,
  Sendungen auf einer Zeitleiste, mit Maus, Touchpad und Tastatur bedienbar.
- **Nicht-Ziele:** Raster im Player (am PC gibt es dort keine Senderliste; Video ist nativ, alles darüber braucht ein
  eigenes Fenster – `PlayerOverlayWindow`); iPhone; Erinnerungen (nächster Roadmap-Punkt – nur Platz lassen);
  EPG für M3U.
- **Anti-Ziele:** Die Live-TV-Seite wird für bestehende Nutzer anders, ohne dass sie umschalten; Ruckeln beim
  Scrollen mit dem Touchpad; Anfragen-Flut an den Anbieter (32 294 Sender bei Vincents Anbieter).

## Ansätze

- **Ort** (Vincent): **Live-TV-Seite** mit Umschalter „Liste | Raster“. *Verworfen:* im Player wie auf dem TV – erste
  Senderliste im PC-Player plus Overlay-Fenster, deutlich mehr Aufwand; *beides* – später möglich, eigener Schritt.
- **Zeitleiste** (Vincent): **fließend** – feste Breite je Minute, sichtbare Spanne hängt von der Fensterbreite ab,
  Mausrad/Touchpad verschieben stufenlos. *Verworfen:* in halben Stunden springen mit festen 2 Stunden wie auf dem
  TV – hakelig mit dem Touchpad, verschenkt Platz auf breiten Bildschirmen.
- **Umsetzung:** eigene Oberfläche in `desktopApp`, Logik aus `shared` (`EpgGrid`, Warteschlange im `EpgStore`).
  *Verworfen:* TV-Code teilen – `GuideGrid` hängt an tv-material, eine gemeinsame Compose-Oberfläche gibt es nicht.

## Verhalten

### Aufbau

```
┌ Kategorien ┐ ┌ Nachrichten · 24 Sender   [Liste|Raster] [Jetzt] [Sender suchen] ┐
│ Favoriten  │ │              20:00      20:30 │    21:00      21:30               │
│ Alle       │ │ 01 Das Erste │Tagessch│Krimi ─────────────────│ Talk            │
│▌Nachrichten│ │ 02 ZDF       │Show ───────────│ Film ──────────────────          │
│ Sport      │ │ 03 Drei      │Alt│ Neu ──────────────│ Doku ───────────          │
│ …          │ ├──────────────────────────────────────────────────────────────────┤
│            │ │ Krimi · Das Erste · Sa 20:15–21:45                               │
│            │ │ Beschreibung …                     [Ansehen]                     │
└────────────┘ └──────────────────────────────────────────────────────────────────┘
```

- **Umschalter „Liste | Raster“** im Kopf der Senderspalte neben dem Suchfeld. Die Wahl wird gespeichert; ohne
  gespeicherte Wahl gilt **Liste** (bestehende Nutzer sehen nichts Neues, bis sie umschalten).
- Im Raster-Modus ersetzt das Raster **Senderliste und Info-Spalte**; die Kategorien-Spalte bleibt. Die Info-Spalte
  wird zur **Info-Leiste unter dem Raster** (volle Breite für die Zeit).
- **Zeilen:** die Sender der gewählten Kategorie, gefiltert durch das Suchfeld – dieselbe Liste wie im Listen-Modus.
  Je Zeile links ein fester Sender-Kopf (Nummer, Logo, Name, Favoriten-Stern), rechts die Sendungen; Kopfzeile mit
  Uhrzeiten (halbstündlich), senkrechte „Jetzt“-Linie.
- **Zeitleiste:** feste Breite je Minute; wie viel sichtbar ist, ergibt sich aus der Breite. Start beim Öffnen und bei
  Kategoriewechsel: letzte volle oder halbe Stunde vor „jetzt“ (`EpgGrid.openingStart`).
- **Grenzen** wie auf dem TV, eine Zeitachse für alle Zeilen: links `jetzt − max(archiveDays)` der Kategorie bzw. der
  Öffnungsbeginn ohne Archiv (`EpgGrid.leftLimit`), rechts das späteste Datenende (`EpgGrid.rightLimit`).
- Zustände je Zeile wie auf dem TV: „Programm wird geladen …“, „Keine Programmdaten“, Lücken als leere Zellen,
  vergangene Sendungen ohne Archiv abgedunkelt, der Fokus/die Auswahl sichtbar markiert.

### Maus und Touchpad

- **Mausrad ↕** blättert durch die Sender. **Shift+Mausrad** und **seitliches Wischen** auf dem Touchpad verschieben
  die Zeit stufenlos, begrenzt auf die Grenzen.
- **Zeigen** (nach kurzem Verweilen, wie heute in der Liste): Die Info-Leiste zeigt diese Sendung, ohne die Auswahl zu
  ändern. Nach Tastatur-Blättern zählt erst echte Mausbewegung (wie heute `keyboardLast`).
- **Klick** auf eine Zelle wählt sie aus und:
  - läuft gerade → Sender abspielen (`app.open(channels, i)`, wie Klick in der Liste);
  - vergangen und `canCatchUp` → nachträglich abspielen (`app.playCatchup`);
  - Lücke oder „Keine Programmdaten“ → Sender abspielen (wie auf dem TV „OK schaltet um“; sonst wären Sender ohne
    EPG im Raster nur über den Sender-Kopf abspielbar);
  - künftig oder vergangen ohne Archiv → nur auswählen (Info-Leiste zeigt sie).
- **Klick auf den Sender-Kopf** spielt den Sender ab; Stern schaltet Favorit; Rechtsklick wie in der Liste
  (Kontextmenü „Ansehen“ / Favorit).
- **Knopf „Jetzt“** springt zurück auf den Öffnungsbeginn (nur im Raster-Modus sichtbar).

### Tastatur

- **▲▼** Sender, Zeitstelle bleibt (`EpgGrid.verticalAnchor`). **◀▶** Sendung für Sendung; die Zeitleiste rückt nur so
  weit nach, dass die Zelle sichtbar ist (`EpgGrid.scrollTo` mit der sichtbaren Breite). **◀ an der linken Grenze**
  → Kategorien (wie heute `column = 0`), **▶** aus den Kategorien zurück ins Raster.
- **Bild ▲▼** zehn Sender. **Enter** wie Klick. **F** Favorit des Senders der Auswahl. Das Suchfeld verhält sich wie
  heute (↓/Enter springen ins Raster).
- Auswahl beim Wechsel in den Raster-Modus und bei Kategoriewechsel: laufende Sendung der ersten Zeile.
- *(Entscheidung beim Schreiben)* Maus/Touchpad verschieben nur die Ansicht, nicht die Auswahl – wie heute in der Liste.
  Ist die Auswahl aus dem Bild gerollt, geht die nächste Pfeiltaste von ihr aus, und die Ansicht rückt zurück zu ihr.
  Die Zeitstelle für ▲▼ ist deshalb ein eigener Zustand neben dem Fensterbeginn.

### Info-Leiste

Titel, Sender, Tag und Uhrzeit, Beschreibung (gekürzt), je nach Sendung Knopf **„Ansehen“** (läuft) oder
**„Nachträglich ansehen“** (Archiv). Ohne Sendung: Hinweis zur Bedienung (wie heute in der leeren Info-Spalte).
Platz für einen späteren Knopf „Erinnern“.

## Daten und Logik

- **Laden:** je sichtbarer Zeile plus Vorrat `requestProgramme(item)`, beim Verlassen `releaseProgramme(item)`;
  Anzeige über `gridProgramme(item)` (voll → Kurz-EPG → leer, `null` = lädt). Warteschlange (höchstens 4 parallel,
  LIFO) besteht schon – keine Änderung am `EpgStore`.
- **`EpgGrid.scrollTo`** bekommt die sichtbare Breite als Parameter mit Vorgabe `VISIBLE_S` – der TV ruft unverändert
  auf. Die Rasterung des neuen Fensterbeginns auf halbe Stunden gilt nur für Tastatur-Sprünge; Maus/Touchpad setzen
  den Fensterbeginn frei (begrenzt auf `[left, right − sichtbar]`).
- **Gespeicherte Ansicht:** neuer Wert in `Settings`/`Storage` (z. B. `liveGrid: Boolean`), Vorgabe `false`.
- Zeiten im Maßstab `startAt`/`endAt` gegen `localNow()` über `epgSeconds` – wie auf dem TV.

## Tests

- **`shared`:** `scrollTo` mit eigener sichtbarer Breite (rechter Rand, Begrenzung rechts); Vorgabe unverändert
  (bestehende Tests grün). Gespeicherte Ansicht: Vorgabe Liste, Wert bleibt nach Neustart.
- **`desktopApp` (Compose-UI-Test, `createComposeRule`):** Umschalter wechselt auf Raster und bleibt gespeichert;
  Klick auf laufende Sendung spielt ab; Klick auf künftige Sendung zeigt sie in der Info-Leiste und spielt nicht ab;
  ▼ hält die Zeitstelle; ◀ an der Grenze führt in die Kategorien; Suchfeld filtert die Zeilen.
- **Von Hand** mit dem Demo-Server (`tools/demo-server`, liefert schon 3 Tage Programm mit Archiv): Touchpad-Scrollen
  flüssig, kleines und großes Fenster, Kategoriewechsel.

## Abschluss

- `docs/PLATTFORMEN.md`: „Programmführer als Raster“ PC → ✅ (Bemerkung: auf der Live-TV-Seite); Roadmap-Punkt auf
  „iPhone“ kürzen.
- PR mit Label `platform:pc`.

## Dem Umsetzenden überlassen

Pixelmaße (Breite je Minute, Zeilenhöhe, Höhe der Info-Leiste), Verweildauer, Größe des Vorrats, Gestalt des
Umschalters, Aufteilung in Composables (neue Datei, `HomeScreen.kt` ist schon lang), Animationen. Farben nur aus
`Palette.kt`, Gestaltung nach `.tastemaker/style-lock.md`.
