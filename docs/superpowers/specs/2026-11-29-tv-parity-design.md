# TV holt zum PC auf – Design

**Stand:** 2026-11-29 · klein · entschieden
**Plattformen:** TV ✅ · PC ➖ (hat alles schon) · iPhone ➖ (wird separat angeglichen) – reine TV-Oberfläche, Logik liegt
bereits in `shared`.

## Warum

Vor dem nächsten Release (`v2.5.0`) sollen TV und PC denselben Funktionsstand haben. Dieses Paket schließt die
kleinen Lücken auf der TV-Seite; die PC-Seite (Senderliste im Player + Programmführer-Raster, Medientasten) folgt in
eigenen Paketen.

- **Ziel:** Filterfeld über der Senderliste, Verlauf löschen mit Rückfrage + Rückgängig, Übersicht der Fernbedienungstasten.
- **Nicht-Ziel:** Ton-Verzögerung auf dem TV – ExoPlayer hat dafür keine fertige Funktion, kein Bedarf → in
  `PLATTFORMEN.md` als ➖.
- **Anti-Ziel:** neue Bedienmuster erfinden – alles folgt Vorbildern, die es im Code schon gibt.

## Ansätze

Je Punkt gibt es einen naheliegenden Weg (vorhandenes Muster übernehmen); Alternativen wie ein Dialog statt zweitem
Druck oder eine Hilfe-Einblendung per Taste statt Einstellungsabschnitt passen nicht zur TV-App, die Dialoge meidet
und Hilfe bereits je Element zeigt.

## Entwurf

- **1. Filterfeld über der Senderliste** – `TvTextField` „Sender suchen“ mit Lupe über der Senderliste in Live TV,
  filtert wie am PC nur innerhalb der gewählten Kategorie (Vorbild `desktopApp/…/HomeScreen.kt:528`, Groß-/Kleinschreibung
  egal). OK öffnet die Bildschirmtastatur, ▼ springt in die Liste. Leerer Treffer → vorhandene Leer-Ansicht mit
  passendem Text. Kategoriewechsel leert den Filter.
- **2. Verlauf löschen** – erster Druck: Knopf wird zu „Wirklich löschen?“ (Muster `ProfileSettings.kt:73`);
  zweiter Druck löscht (`clearHistory`) und merkt sich den alten Verlauf; der Knopf wird zu „Rückgängig“
  (`restoreHistory`, Muster `HomeScreen.kt:1283`) und bleibt, bis der Bildschirm verlassen wird. Fokus verlassen
  ohne zweiten Druck setzt die Rückfrage zurück.
- **3. Tastenübersicht** – neuer Abschnitt „Fernbedienung“ in den Einstellungen, statische Liste der Tasten und
  ihrer Wirkung (▲▼ zappen, Ziffern = Senderwahl, OK halten = Kontextmenü, Zurück usw. – aus den tatsächlichen
  Tastenbelegungen im Code erhoben). Die Tastenleisten je Element bleiben.

## Dem Umsetzenden überlassen

Genaue Texte, Reihenfolge der Tastenliste, wo der Abschnitt in den Einstellungen steht, Tests (Compose-UI-Tests
im Stil der vorhandenen `androidTest`s für 1 und 2).

## Doku

`PLATTFORMEN.md`: Filterfeld TV ✅, Verlauf löschen TV ✅, Tastenkürzel sichtbar TV ✅, Ton-Verzögerung TV ➖.
PR-Label `platform:tv`.
