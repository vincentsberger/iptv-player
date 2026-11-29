# Programmführer als Raster im PC-Player – Design

**Stand:** 2026-11-29 · Projekt · freigegeben
**Plattformen:** PC ✅ (diese Spec) · TV ➖ (hat es schon, [TV-Spec](2026-11-28-epg-grid-design.md)) · iPhone ❌ (wird separat
angeglichen) – Logik und Laden liegen in `shared`, neu ist die PC-Oberfläche.

## Warum

Vor dem nächsten Release sollen TV und PC denselben Funktionsstand haben. Am PC fehlen laut `PLATTFORMEN.md` noch
„Senderliste im Player“ und „Programmführer als Raster“. Auf dem TV ist beides **ein** Ort: die Senderliste im Player
ist das Raster. Der PC bekommt dasselbe, bedienbar mit Maus und Tastatur.

- **Ziel:** Im Player bei Live TV ein Raster mit Kategorien links, Sendern als Zeilen und Sendungen als Zellen;
  umschalten, verpasste Sendungen abspielen, Infos ansehen – wie am TV.
- **Ziel:** Beide Zeilen in `PLATTFORMEN.md` (PC) werden ✅.
- **Nicht-Ziel:** Raster auf der Live-TV-Seite (Variante 2/3 verworfen, siehe Ansätze); Erinnerungen (eigener
  Roadmap-Punkt, nur Platz lassen wie am TV); EPG für M3U; iPhone; Umbau der TV-Oberfläche.
- **Anti-Ziel:** ein zweiter Logik-Stand – Zuschnitt, Zeitanker, Grenzen und Laden kommen aus `shared`, nicht aus
  einer Kopie in `desktopApp`.

## Ansätze

- **Ort** (Vincent): **1 – im Player wie am TV.** Schließt beide Lücken auf einmal und folgt der Vorlage.
  *Verworfen:* 2 – Umschalter Liste/Programm auf der Live-TV-Seite (nutzt das große Fenster besser, aber „Senderliste
  im Player“ bliebe ❌). 3 – beides (doppelte Oberflächenarbeit).
- **Bauweise** (meine Wahl): eigene Compose-Desktop-Oberfläche nach dem Vorbild von
  `androidApp/…/ui/GuideGrid.kt`, auf `EpgGrid` und der Abruf-Warteschlange im `EpgStore`. *Verworfen:* TV-Oberfläche
  gemeinsam nutzen (Projekt trennt Oberflächen bewusst; tv-material/Fokus vs. material3/Maus); Raster aus der
  PC-Senderliste ableiten (Liste, kein Raster).

## Verhalten

Was hier nicht steht, gilt wie in der [TV-Spec](2026-11-28-epg-grid-design.md), Abschnitte „Öffnen und Aufbau“,
„Bedienung“, „Infos zu einer Sendung“ und „Daten und Logik“: Fenster ≈ 2 Stunden ab der letzten halben Stunde vor
„jetzt“, Kopfzeile mit Uhrzeiten, „Jetzt“-Linie, laufender Sender mit ▶ markiert, Breite proportional zur Dauer,
abgeschnittene Ränder, Lücken und „Keine Programmdaten“ als Zellen, gemeinsame Zeitachse mit linker Grenze
(Archivtiefe) und rechter Grenze (Datenende), vergangene Sendungen ohne Archiv abgedunkelt, „Programm wird geladen …“,
Laden nur sichtbarer Zeilen plus Vorrat.

### Öffnen, Schließen, Platz

- **Nur bei Live TV.** Öffnen mit **Enter** (bei Live bisher ohne Funktion), **G** oder einem neuen Knopf
  „Programm“ in der Bedienleiste (Tastenhinweis „G“, neben „Ton & Untertitel“).
- **Schließen** mit Esc oder Backspace (schließt nur das Raster, nicht den Player und nicht den Vollbildmodus), mit
  G, mit dem Knopf oder per Klick aufs freie Video oberhalb des Rasters. Nach dem Umschalten auf einen anderen Sender
  schließt das Raster.
- **Platz:** Das Raster liegt über den unteren **zwei Dritteln** des Bildes, volle Breite; oben bleibt das Video
  sichtbar. Hintergrund halbdurchsichtig dunkel wie die übrigen Player-Einblendungen. Solange es offen ist: keine
  Bedienleiste, keine Zapp-Karte, keine Pause-Info; der Mauszeiger verschwindet nicht.
- **Kategorien-Spalte** links (feste Breite), vorausgewählt die Kategorie des laufenden Senders, sonst `liveCategory`
  (wie `ChannelGuide.kt`); Klick oder ▲▼ in der Spalte wählt die Kategorie. Die Wahl im Raster ändert `liveCategory`
  nicht. Anders als am TV klappt die Spalte nicht ein (genug Platz).
- **Umschalten in eine andere Kategorie** ersetzt die Zapp-Liste des Players durch die Senderliste dieser Kategorie
  (wie am TV: `openList(newList, i)`, in derselben Liste `switchTo(i)`).

### Tastatur

Wie am TV: **▲▼** Sender (Zeitstelle bleibt), **◀▶** Sendung für Sendung, ◀ an der linken Grenze in die
Kategorien-Spalte, ▶ aus der Spalte zurück ins Raster. **Enter** je nach Sendung: läuft → umschalten; vergangen mit
Archiv → nachträglich abspielen; sonst → Infos. **Bild↑/Bild↓** blättern eine Seite Sender. Ziffern-Senderwahl und
L (letzter Sender) bleiben auch bei offenem Raster aktiv; S, T, I, F, M wirken wie sonst.

### Maus

- **Klick auf eine Zelle** = Zelle wählen + Enter-Wirkung. **Klick auf den Senderkopf** = umschalten.
- **Rechtsklick** auf Zelle oder Senderkopf = Kontextmenü des Senders (wie in der PC-Senderliste).
- **Mausrad** blättert die Sender; **Shift + Mausrad** und waagerechtes Wischen auf dem Touchpad verschieben die Zeit
  (in halben Stunden, innerhalb der Grenzen).
- Überfahren hebt eine Zelle hervor (Hand-Cursor), ändert aber die Tastaturauswahl nicht.

### Infos zu einer Sendung

Kleine Karte über dem Raster wie am TV (Titel, Sender, Tag/Uhrzeit, Beschreibung; „Abspielen“ bei Archiv,
„Umschalten“ bei laufender Sendung; Platz für „Erinnern“). Esc oder Klick daneben schließt nur die Karte.

## Technik

- **Eingabe:** Im nativen Videomodus liegen Einblendungen in `PlayerOverlayWindow`, das **keinen Tastaturfokus**
  bekommt (`focusableWindowState = false`), aber Mausereignisse. Deshalb steuert der Tasten-Handler in
  `PlayerScreen` das Raster über einen **Zustand**, nicht über Compose-Fokus; die Maus wirkt direkt im Raster. Im
  kompatiblen Modus liegt das Raster wie die übrigen Einblendungen direkt im Player.
- **Navigationszustand in `shared`** (neu, ohne Compose): Auswahl (Zeile, Zeitanker), Fensterbeginn, rechte Grenze
  sowie die Schritte ▲▼◀▶/Seite/Zeit verschieben – auf `EpgGrid` aufgebaut und in `shared` getestet. Der TV behält
  vorerst seine eigene Fassung in `GuideGrid.kt`; die Umstellung darauf kommt als Punkt unter „Technik (intern)“ in
  die Roadmap.
- **Laden:** `requestProgramme`/`releaseProgramme` je sichtbarer Zeile plus Vorrat, wie am TV (höchstens 4 Abrufe,
  Warteschlange, Anbieterwechsel-Schutz bleiben im `EpgStore`).
- **Abspielen verpasster Sendungen** über denselben Weg wie die PC-Programmliste auf der Live-TV-Seite
  (`canCatchUp`, `playCatchup` legt einen eigenen Player auf den Stapel; Zurück führt in den Live-Player).
- **Zeitspanne** als Parameter des Navigationszustands, Start mit 2 Stunden (meine Wahl – in großen Vollbildfenstern
  später ggf. mehr).
- **Risiko zuerst prüfen:** Kontextmenü (`ContextMenuArea`) im nicht fokussierbaren Overlay-Fenster des nativen
  Videomodus – früh mit einem kleinen Probe-Code klären; geht es nicht, Menü über einen eigenen Popup-Weg.

## Tests

- `shared`: Navigationszustand – ▲▼ hält die Zeitstelle, ◀▶ an den Grenzen, Seite blättern, Zeit verschieben per
  Mausrad, Verhalten bei nachladenden Programmen.
- `desktopApp`: `PlayerScreen` braucht VLC und läuft nicht im Test. Deshalb wie bei `playerActionFor`
  (`PlayerLogicTest`) die Tastenzuordnung als reine Funktion testen (Enter/G öffnet nur bei Live, Esc schließt nur
  das Raster) und das Raster-Composable für sich mit Compose-Desktop-Tests (Enter auf laufender Sendung meldet
  Umschalten, Klick auf Zelle/Senderkopf, Kategorie wechseln).
- Von Hand mit dem Demo-Server (liefert Programm über mehrere Tage und Archiv-Sender) in beiden Videomodi.

## Abschluss

`PLATTFORMEN.md`: „Programmführer als Raster“ PC ✅, „Senderliste im Player“ PC ✅ (Notizen anpassen).
`ROADMAP.md`: „Programmführer als Raster für PC und iPhone“ auf iPhone kürzen; Technik-Punkt „TV-Raster auf
gemeinsamen Navigationszustand umstellen“. PR-Label `platform:pc`.

## Dem Umsetzenden überlassen

Maße und Farben (aus der PC-Palette), Zeilenhöhe, genaue Texte, wie viele Zeilen Vorrat, Animationen, Name und
Schnitt des Navigationszustands, Aufteilung in Dateien unter `desktopApp/…/ui/`.
