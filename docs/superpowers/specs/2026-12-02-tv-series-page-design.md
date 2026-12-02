# Serien-Seite auf dem Fernseher: mehr Folgen sichtbar, Beschreibung ganz lesbar

**Plattformen:** TV ✅ · PC ➖ eigenes Layout mit mehr Platz, nicht betroffen · iPhone ➖ Seite scrollt als Ganzes, nicht betroffen

## Warum

Auf einem 1080p-Fernseher (960 × 540 dp) belegt der Kopf der Serien-Seite (Titel, Zusatzzeile, drei Zeilen Beschreibung,
Staffel-Reihe) rund 340 dp. Für die Folgen bleiben gut 200 dp, unten verdeckt die Tastenleiste noch einen Teil – man sieht
**eine** Folge. Die Beschreibung ist dabei nur reiner Text mit drei Zeilen und mit der Fernbedienung nicht erreichbar; längere
Texte enden mit „…“.

- **Ziele:** knapp drei Folgen gleichzeitig sichtbar, solange man in den Folgen ist. Die ganze Beschreibung lässt sich lesen.
- **Nicht-Ziele:** PC- und iPhone-Oberfläche, neue Daten vom Anbieter, Umbau der Staffelwahl.
- **Anti-Ziele:** Die Seite springt beim Blättern durch die Folgen. Die Beschreibung ist schwerer zu finden als heute.

## Ansätze

- **A. Beschreibung an Ort und Stelle aufklappen** – Text im Zusammenhang der Seite, aber die Folgen rutschen aus dem Bild,
  die Seite springt, sehr lange Texte brauchen Scrollen im Text. Verworfen.
- **B. Ganzer Text in einer Ebene über der Seite** (gewählt) – die Seite darunter bleibt unverändert, ▲▼ blättert lange Texte,
  Platz für Jahr, Genre, Bewertung, Besetzung. Dazu ein **kompakter Kopf**, solange der Fokus nicht oben ist.
- **C. Zweispaltig (Infos links, Folgen rechts)** – die meisten sichtbaren Folgen, aber größter Umbau und weicht vom Aufbau der
  Film-Seite ab. Verworfen.

Vincent hat B mit kompaktem Kopf gewählt (Mockups: `.superpowers/brainstorm/…/serien-seite.html`).

## Entwurf

**Zwei Zustände des Kopfs** (`SeriesScreen.kt`):

- **Kompakt** – sobald der Fokus in der Staffel-Reihe oder in den Folgen steht, also auch beim Öffnen (Fokus springt auf die
  zuletzt gesehene Folge): Titel 28 sp in einer Zeile, darunter eine Zeile „1 Staffel · 6 Folgen · <Anfang der Beschreibung> …“.
  Abstand oben kleiner (≈ 34 statt 56 dp).
- **Groß** – wie heute (Titel 42 sp, Zusatzzeile, drei Zeilen Beschreibung), sobald die Beschreibung den Fokus hat.
- Erreichbar: aus der Staffel-Reihe ▲ → Beschreibung (fokussierbar, Fokusrahmen wie andere Elemente, am Ende „Mehr“ in Akzentfarbe).
  ▼ von dort zurück in die Staffel-Reihe → Kopf wird wieder kompakt.
- Wechsel zwischen den Zuständen animiert (Größe), im Sparmodus (`LocalLowEndDevice`) ohne Animation.
- Ohne Beschreibung: nichts Fokussierbares oben, Kopf bleibt kompakt.

**Ebene „Beschreibung“** – OK auf der Beschreibung:

- Abgedunkelte Seite, darüber eine Fläche mit Titel, Zusatzzeile (Staffeln · Folgen · Jahr · Genres · Bewertung, soweit
  vorhanden), ganzer Beschreibung und, falls geliefert, Besetzung (`MediaInfo`: `year`, `genres`, `rating`, `cast`, `country`).
- ▲▼ blättert, Zurück schließt; danach liegt der Fokus wieder auf der Beschreibung.
- Aufbau und Verhalten wie die vorhandene Ebene „Was ist neu“ (`ReleaseNotesOverlay.kt`).
- Tastenleiste in der Ebene: „▲▼ Blättern“, „Zurück schließt“; auf der fokussierten Beschreibung: „OK Ganze Beschreibung“.

**Folgenzeilen kompakter:**

- Vorschaubild 180 × 101 dp statt 260 × 146 dp, Abstand 12 statt 18 dp.
- Zeile füllt die verfügbare Breite statt fest 1150 dp (der Bildschirm hat nur 960 dp).
- Folgenzahl und Dauer in einer Zeile, Handlung der Folge eine Zeile statt zwei.

## Bewusst dem Umsetzer überlassen

- Genaue Abstände und Schriftgrößen innerhalb der genannten Größenordnung, solange knapp drei Folgen sichtbar sind.
- Ob die Ebene eine eigene Datei bekommt oder eine gemeinsame Komponente mit „Was ist neu“ entsteht.

## Testen

- TV-UI-Test: Seite öffnet mit Fokus in den Folgen, Folge 3 ist sichtbar; ▲ bis zur Beschreibung, OK öffnet die Ebene,
  Zurück schließt sie und der Fokus liegt wieder auf der Beschreibung.
- Sichtprüfung im Emulator (API 34 und Sparmodus auf API 22), Serie mit langer und ohne Beschreibung.
- `PLATTFORMEN.md`: Zeile „Serienbeschreibung ganz lesen“ (TV ✅, PC/iPhone wie bisher).
