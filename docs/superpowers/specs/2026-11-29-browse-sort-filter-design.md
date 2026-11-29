# Filme & Serien: Sortieren und Filtern – Design

**Stand:** 2026-11-29 · mittel · freigegeben
**Plattformen:** TV ✅ · PC ✅ · iPhone ❌ (Logik liegt in `shared`; Oberfläche folgt; dort bleibt bis dahin „neueste zuerst“ in den Einstellungen)

## Warum

In Filmen und Serien lässt sich nur über zwei globale Schalter in den Einstellungen sortieren (A–Z, nach Jahr); filtern
nur über Genre-Einträge in der Seitenleiste. Gewünscht: mehr Filter (Genre usw.) und Sortieren nach Jahr, Bewertung usw.
direkt in der Liste.

## Ziele / Nicht-Ziele

- Ziel: Leiste über der Titel-Liste mit Sortieren, Genre, Jahrzehnt, Mindestbewertung, „✕ zurücksetzen“; gilt für die
  gewählte Kategorie; je Profil und Bereich gespeichert.
- Nicht-Ziel: Mehrfachauswahl, freie Jahreseingabe, Schauspieler/Regie (nur im Detailabruf), Leiste in der Suche, iPhone-Oberfläche.

## Wege

- **Gewählt:** Leiste über der Liste (Variante 1). Verworfen: nur Sortieren (zu wenig), eigene Seite „Entdecken“ (löst sich von den Kategorien des Anbieters).

## Entwurf

- `BrowseOptions(sort, genre, decade, minRating)`; Sortierung: Standard (Anbieter), A–Z, Jahr (neueste zuerst), Bewertung
  (beste zuerst), zuletzt hinzugefügt (`addedAt`). Titel ohne Wert ans Ende.
- Filter je Feld eine Auswahl. Genre: Genres der aktuellen Kategorie mit Anzahl („Drama (312)“), Knopf nur ab 20 % Titeln
  mit Genre. Jahrzehnt: 2020er, 2010er, 2000er, 1990er, älter (Jahr aus dem Titel; ohne Jahr fällt bei aktivem Filter
  heraus). Bewertung: ab 6, ab 7, ab 8 (ohne Bewertung fällt heraus).
- Titelzahl zeigt den gefilterten Stand. „✕ zurücksetzen“, sobald etwas aktiv ist.
- Gespeichert je Profil und Bereich (`p:<profil>:browse:<bereich>`).
- Einstellungen TV/PC: „neueste zuerst“ entfällt; war er an, startet der Bereich mit „Sortieren: Jahr“ und der Schalter
  wird ausgeschaltet (Übernahme beim ersten Lesen). „A–Z“ bleibt, gilt in der Leiste nur noch als Grundreihenfolge.
- TV: Knöpfe öffnen das Optionsmenü (Fokus auf der aktuellen Wahl). PC: Aufklapp-Menüs.

## Tests

- shared: jede Sortierung inkl. fehlender Werte, jeder Filter, Kombination, Genre-Auswahl mit Anzahl und 20-%-Schwelle,
  Speichern/Laden je Profil, Übernahme von „neueste zuerst“, Beschriftungen.
- PC/TV: Leiste ändert Liste und Titelzahl, Zurücksetzen, Genre-Knopf fehlt unter der Schwelle.
