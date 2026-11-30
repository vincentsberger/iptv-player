# Gesehene Folgen markieren – Design

**Stand:** 2026-11-30 · klein · entworfen
**Plattformen:** TV ✅ · PC ✅ · iPhone ✅ – Speicher und Logik in `shared`, Haken und Menüeintrag auf allen drei
Oberflächen. Filme bekommen keinen Haken (Nicht-Ziel, s. u.).

## Warum

In der Folgenliste sieht man heute nur angefangene Folgen (Fortschrittsbalken). Eine zu Ende geschaute Folge setzt
`saveProgress` auf Position 0 zurück – danach sieht sie aus wie nie gesehen. Wie bei Prime/Netflix soll man auf einen
Blick sehen, wo man in einer Serie steht.

- **Ziel:** Gesehene Folgen tragen einen Haken – automatisch ab 95 %, zusätzlich von Hand setzbar und entfernbar.
- **Ziel:** Je Profil und Anbieter getrennt, wie Favoriten und Verlauf.
- **Nicht-Ziel:** Haken für Filme; Abgleich zwischen Geräten; Übernahme alter Verlaufseinträge (fertige Einträge sind
  von „bei 0 gestartet“ nicht sicher zu unterscheiden – die Liste beginnt leer).
- **Anti-Ziel:** Haken verschwinden mit der Zeit wieder (der Verlauf hält nur 50 Einträge inkl. Sender).
- **Anti-Ziel:** Von Hand markierte Folgen tauchen unter „Zuletzt gesehen“/„Weiterschauen“ auf.

## Ansätze

- **A. Eigene Liste `watched` je Profil × Anbieter (gewählt):** neuer Wert neben `favorites`, `history`,
  `recentSearches` in `Storage.PER_PROFILE_KEYS` – Aufräumen bei Profil- und Anbieterlöschung kommt damit gratis.
  Preis: zwei Quellen; „ungesehen“ muss auch den Fortschritt im Verlauf zurücksetzen.
- **B. Verlauf erweitern (verworfen):** fertige Folgen blieben mit Kennzeichen im Verlauf, ohne 50er-Grenze. Jeder Leser
  des Verlaufs (Weiterschauen, zuletzt gesehene Sender, Watch Next) müsste filtern; manuelles Markieren hieße
  erfundene Verlaufseinträge.
- **Beim Anbieter speichern:** entfällt – Xtream/M3U speichern nichts.

## Entschieden

- **Speicher:** `a:<accountId>:p:<profileId>:watched` als JSON-Liste von Schlüsseln, ohne Obergrenze.
  Schlüssel = `<Serien-ID>:<Folgen-ID>` (`Item.categoryId`, `Item.id`), **nicht** die URL – Xtream-URLs enthalten
  die Zugangsdaten und ändern sich mit dem Passwort.
- **Automatisch:** `saveProgress` trägt eine Serienfolge ein, sobald sie als fertig gilt (> 95 %, dieselbe Schwelle
  wie heute).
- **Von Hand** (je Folge im Optionsmenü): „Als gesehen markieren“ bzw. „Als ungesehen markieren“, dazu
  „Staffel als gesehen markieren“ / „Staffel als ungesehen markieren“ (setzt alle Folgen der angezeigten Staffel).
  Beide Richtungen entfernen einen angefangenen Stand dieser Folge(n) aus dem Verlauf (kein Balken, kein
  „Weiterschauen“ mehr); „Gesehen“ legt keinen Verlaufseintrag an.
- **Menü je Oberfläche:** TV *OK halten* (`itemMenu`), PC Rechtsklick (`ContextMenuArea` wie in `Components.kt`),
  iPhone langes Drücken auf die Folgenzeile.
- **Anfangen statt weiterschauen:** Beim Öffnen einer Serie springt der Fokus heute auf die zuletzt gesehene Folge.
  Ist sie gesehen, springt er auf die **nächste ungesehene** (auch in der nächsten Staffel); dasselbe gilt für den
  „Weiterschauen“-Knopf auf PC/iPhone (`lastEpisodeOf`).
- **AppState bleibt Fassade:** `isWatched(item)`, `setWatched(items, watched)` im `HistoryStore`; Laden beim
  Anbieter-/Profilwechsel in `reloadForAccount()`.

## Dem Umsetzenden überlassen

- **Aussehen des Hakens:** innerhalb von `.tastemaker/style-lock.md` und `Palette.kt` (keine neuen Farben). Vorschlag:
  Häkchen-Plakette auf dem Vorschaubild plus „Gesehen“ in der Meta-Zeile; angefangene Folgen behalten den Balken.
- Wie M3U-Serien (ohne Xtream-Folgen-ID) geschlüsselt werden.
- `PLATTFORMEN.md`-Zeile und README-Funktionsliste beim PR ergänzen.
