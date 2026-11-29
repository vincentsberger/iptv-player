# Profile auf einem Gerät – Design

**Stand:** 2026-11-29 · mittel · freigegeben
**Plattformen:** TV ✅ · PC ➖ · iPhone ➖ – Logik in `shared`, Oberfläche nur auf dem TV. PC und iPhone sind meist
persönliche Geräte; Profilauswahl dort erst auf Nachfrage (die gemeinsame Logik steht dann schon bereit).

## Warum

Mehrere Personen teilen sich einen Fernseher und damit einen Anbieter-Login. Heute gibt es pro Login genau einen
Verlauf: schaut die eine Person eine Folge, überschreibt das den Fortschritt und das „Weiterschauen“ der anderen.
Wunsch aus dem Bekanntenkreis: wie bei Netflix Profile, damit jeder da weiterschaut, wo er war.

- **Ziel:** Jedes Profil hat eigenen Verlauf/Fortschritt, eigene Favoriten und eigene letzte Suchen.
- **Ziel:** Wer allein schaut, merkt nichts – ohne zweites Profil keine Auswahl, kein zusätzlicher Klick.
- **Nicht-Ziel:** PIN, Kinderprofil, Altersfreigaben (eigenes Thema; Anbieter liefern Freigaben kaum verlässlich).
- **Nicht-Ziel:** Profile zwischen Geräten abgleichen – Fortschritt liegt nur lokal, Xtream/M3U speichern nichts.
- **Anti-Ziel:** Bestehende Nutzer verlieren beim Update Verlauf oder Favoriten.
- **Anti-Ziel:** Profilwechsel lädt Senderlisten neu oder dauert spürbar.

## Was zum Profil gehört

| Pro Profil | Gemeinsam für das Gerät |
|---|---|
| Verlauf/Fortschritt (Weiterschauen, zuletzt gesehene Sender) | Anbieter-Logins, aktiver Anbieter |
| Favoriten | ausgeblendete Kategorien, Länderfilter |
| letzte Suchen | Startseiten-Reihen (Reihenfolge, ausgeblendet), Dashboard-Kategorien |
| | Einstellungen (Lautstärke, Untertitel, Sortierung …), Caches |

Entschieden: Variante „nur das Persönliche“. Einer richtet die App einmal ein, neue Profile sind sofort fertig.

## Ansätze

- **Profil als zweite Ebene im Speicherschlüssel (gewählt):** `a:<accountId>:favorites` → `a:<accountId>:p:<profileId>:favorites`
  (ebenso `history`, `recentSearches`). Profilwechsel = nur `HistoryStore.reloadForAccount()` – genau diese drei Werte,
  kein Netz. Nutzt das vorhandene Muster des Anbieterwechsels (`AppState.switchAccount`).
- **Profil als eigener „Anbieter“ (verworfen):** Wechsel wäre fast geschenkt, aber Kategorien, Länderfilter und Cache
  wären pro Person getrennt (widerspricht der Tabelle) und Senderlisten würden pro Person geladen.
- **Eigener Speicher je Profil (verworfen):** gleiche Trennung zu viel; gemeinsame Werte müssten herausgefischt werden.

## Entschieden

- **Profilliste gerätweit**, nicht pro Anbieter: Profile gelten für alle Logins; Daten liegen pro Login × Profil.
  Gespeichert ungescoped (`profiles` als JSON-Liste mit `id`, `name`; `activeProfile`).
- **Migration:** Beim ersten Start nach dem Update entsteht ein Profil (Name „Ich“, umbenennbar), und die vorhandenen
  Werte `a:<id>:favorites|history|recentSearches` jedes gespeicherten Logins werden auf dessen Schlüssel umgezogen.
  Einmalig, idempotent (wie `migrateSingleAccount`).
- **Wann die Auswahl erscheint:** Bei ≥ 2 Profilen beim Kaltstart **und** wenn die App länger als 30 Minuten im
  Hintergrund war (Android TV hält die Activity oft am Leben – sonst landet die nächste Person im fremden Profil).
  Kürzere Unterbrechungen fragen nicht erneut. Fokus auf dem zuletzt aktiven Profil. Bei 1 Profil nie.
- **Aussehen:** Kacheln mit großem Anfangsbuchstaben und Namen auf Anthrazit-Flächen; das fokussierte Profil bekommt
  den Bernstein-Rahmen wie überall. **Keine Profilfarben** – `Palette.kt` und Style-Lock kennen bewusst keine
  Schmuckfarben, daher weder neue Farben noch Farbwahl.
- **Wechseln:** „Profil wechseln“ in der Seitenleiste/Einstellungen öffnet dieselbe Auswahl.
- **Verwalten:** anlegen, umbenennen, löschen. Das letzte Profil lässt sich nicht löschen. Löschen
  entfernt dessen Daten bei allen Logins und fragt vorher nach.
- **Watch Next (Android TV):** zeigt die Einträge des aktiven Profils; beim Profilwechsel wird die Zeile neu
  aufgebaut (`WatchNext.sync` mit dem Verlauf des neuen Profils). Ein Klick auf einen Watch-Next-Eintrag spielt **sofort**
  im aktiven Profil, ohne Profilauswahl dazwischen (auch nach > 30 Minuten) – die Zeile zeigt ohnehin dessen Folgen.
- **Anbieter entfernen** (`Storage.removeAccount`) räumt die Profil-Schlüssel dieses Logins mit ab.
- **AppState bleibt Fassade:** Profilzustand (`profiles`, `activeProfile`, `switchProfile`, `addProfile`, …) in einen
  passenden Store (neuer `ProfileStore` oder `SettingsStore`), `AppState` delegiert.

## Dem Umsetzenden überlassen

- Ob ein eigener `ProfileStore` oder Erweiterung von `SettingsStore`.
- Genaues Layout der Auswahl- und Verwaltungsbildschirme im Rahmen von `.tastemaker/style-lock.md`.
- Wo „Profil wechseln“ genau in der Seitenleiste sitzt.
- Teststrategie im Detail; mindestens: Migration, Schlüsseltrennung, Löschen, Wechsel ohne Netzladen.

## Doku

- `docs/PLATTFORMEN.md`: Zeile „Profile“ – TV ✅, PC ➖, iPhone ➖.
- `docs/ROADMAP.md`: Eintrag ergänzen bzw. streichen, sobald umgesetzt.
