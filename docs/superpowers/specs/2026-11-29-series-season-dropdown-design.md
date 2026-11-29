# Serienseite: Staffel-Dropdown und Handlungs-Auszug – Design

**Stand:** 2026-11-29 · klein · freigegeben
**Plattformen:** TV ✅ · PC ✅ · iPhone ➖ (bleibt bei Reitern – auf dem Handy die übliche Form, wenig Platz für ein Menü)

## Warum

Die Staffeln stehen heute als Reiterleiste nebeneinander. Bei vielen Staffeln wird das breit und unruhig, auf dem TV
wechselt die Staffel schon beim bloßen Durchfahren mit dem Fokus. Gewünscht: eine Staffelwahl als Dropdown und unter
jeder Folge ein kurzer Auszug der Handlung wie bei Netflix.

Teil 1 von drei Paketen (B → A → C): danach Lade-Rückmeldung (A), dann Filter & Sortierung (C).

## Ziele / Nicht-Ziele

- Ziel: Staffelwahl als ein Knopf „Staffel N ▾“ mit Liste; Handlungs-Auszug unter jeder Folge, wo der Anbieter einen liefert.
- Nicht-Ziel: iPhone; neue Datenabrufe je Folge (die Handlung kommt weiter nur aus `get_series_info`).
- Anti-Ziel: Fokussprünge auf dem TV – die Folgenliste darf beim Öffnen/Schließen der Liste nicht springen.

## Wege

- **Gewählt: vorhandene Menüs wiederverwenden.** TV: das Optionsmenü (`OptionsMenu`/`LocalMenu`, wie bei „OK halten“)
  zeigt die Staffeln. PC: Material-`DropdownMenu`, am Knopf verankert.
- Verworfen: eigene, eingebettet aufklappende Liste auf dem TV – verschiebt Fokus und Folgenliste, fehleranfällig.

## Entwurf

- Reiterleiste → Knopf „Staffel 2 ▾“. OK/Klick öffnet die Liste „Staffel 1 · 10 Folgen“, „Staffel 2 · 8 Folgen“ …;
  die aktuelle ist markiert (TV: hat beim Öffnen den Fokus). Auswahl setzt die Staffel und den Folgenfokus auf Folge 1.
- Nur eine Staffel: statt Knopf ein schlichtes Label „Staffel 1“ (kein Menü). *(eigene Entscheidung)*
- TV: „Staffel herunterladen“ bleibt rechts neben dem Knopf.
- TV: Die Staffel wechselt erst nach Auswahl, nicht mehr beim Fokuswechsel.
- Vorauswahl unverändert: Staffel der zuletzt gesehenen Folge.
- Handlung: `XtreamClient` liest je Folge `info.plot`, ersatzweise `info.description`, dann `info.overview`. *(eigene Entscheidung)*
- PC kürzt den Auszug auf 2 Zeilen (wie TV). *(eigene Entscheidung)*

## Tests

- shared: Ausweich-Feldnamen der Handlung (`description`, `overview`).
- Desktop: `SeriesDetailTest` – Dropdown öffnen, Staffel wählen, Folgen der Staffel sichtbar; eine Staffel → kein Menü.
- TV (androidTest): Staffel über das Menü wählen.

## Dem Umsetzer überlassen

- Genaue Optik des Knopfs im Rahmen von `.tastemaker/style-lock.md`; Haken-Icon für die aktuelle Staffel.
