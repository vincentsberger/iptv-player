# Änderungen

Was sich je Version für Fire TV / Android TV, PC und iPhone geändert hat – neueste Version oben. Aus dieser Datei entstehen
die Release-Notizen auf GitHub und die Anzeige „Was ist neu“ in der App (Format: `docs/superpowers/specs/2026-12-02-release-notes-whats-new-design.md`).

## 2.8.0 – 2026-12-03

Ändern sich Passwort oder Abo, führt die App gleich zur Anmeldung – Favoriten und Verlauf bleiben. Auf dem Fernseher zeigt die Serien-Seite mehr Folgen.

### Fire TV / Android TV
#### Neu
- Zugangsdaten ändern unter Einstellungen: Der Anbieter bleibt derselbe, Favoriten, Verlauf und „Weiterschauen“ bleiben erhalten.
- Die ganze Serienbeschreibung lesen: ▲ bis zur Beschreibung, OK öffnet sie samt Jahr, Genre, Bewertung und Besetzung.
#### Verbessert
- Die Serien-Seite zeigt knapp drei Folgen statt einer: Beim Blättern durch die Folgen wird der Kopf kleiner.
- Lehnt der Anbieter die gespeicherten Zugangsdaten ab (Passwort geändert, Abo abgelaufen), öffnet die App gleich die ausgefüllte Anmeldung statt leerer Listen.
- Antwortet ein Anbieter nicht, meldet die Anmeldung das nach höchstens 10 Sekunden statt nach einer Minute.
- Lückenhafte Angaben des Anbieters werden besser aufgefangen: keine Bewertung „0,0“ mehr, kein doppelter Originaltitel.
#### Behoben
- Filme ohne Infos vom Anbieter zeigen nicht mehr endlos „Infos werden geladen …“.

### PC (Windows/Linux)
#### Neu
- Zugangsdaten ändern unter Einstellungen: Der Anbieter bleibt derselbe, Favoriten, Verlauf und „Weiterschauen“ bleiben erhalten.
#### Verbessert
- Lehnt der Anbieter die gespeicherten Zugangsdaten ab (Passwort geändert, Abo abgelaufen), öffnet die App gleich die ausgefüllte Anmeldung statt leerer Listen.
- Antwortet ein Anbieter nicht, meldet die Anmeldung das nach höchstens 10 Sekunden statt nach einer Minute.
- Lückenhafte Angaben des Anbieters werden besser aufgefangen: keine Bewertung „0,0“ mehr, kein doppelter Originaltitel.

### iPhone
#### Neu
- Zugangsdaten ändern unter Einstellungen: Der Anbieter bleibt derselbe, Favoriten und Verlauf bleiben erhalten.
#### Verbessert
- Lehnt der Anbieter die gespeicherten Zugangsdaten ab (Passwort geändert, Abo abgelaufen), öffnet die App gleich die ausgefüllte Anmeldung statt leerer Listen.
- Lückenhafte Angaben des Anbieters werden besser aufgefangen: keine Bewertung „0,0“ mehr, kein doppelter Originaltitel.

## 2.7.0 – 2026-12-02

Die App zeigt nach einem Update, was neu ist, und auf älteren Fire TV Sticks laufen die Menüs flüssiger.

### Fire TV / Android TV
#### Neu
- Nach einem Update zeigt die App einmal, was neu ist – nur die Änderungen für den Fernseher.
- Versionsverlauf unter Einstellungen → Über VistoPlayer.
- Der Update-Hinweis zeigt vorab, was die neue Version bringt.
- „Über VistoPlayer“ in den Einstellungen: Version, Entwickler, Lizenzen, Systeminfo und Links als QR-Code zum Scannen mit dem Handy.
#### Verbessert
- Flüssigere Menüs, vor allem auf älteren Fire TV Sticks: Schwache Geräte schalten von selbst in einen Sparmodus (Fokus ohne Vergrößerung, ruhiger Hintergrund, weniger Animationen).
- Die Suche startet nach einer kurzen Tipp-Pause im Hintergrund, die Eingabe ruckelt nicht mehr. Das gilt auch für den Senderfilter im Live-TV.
#### Behoben
- Nach „Jetzt nach Updates suchen“, „Anbieter entfernen“ und „Download löschen“ bleibt der Fokus auf dem Knopf, statt auf die Seitenleiste zu springen.

### PC (Windows/Linux)
#### Neu
- Nach einem Update zeigt die App einmal, was neu ist – nur die Änderungen für den PC.
- Versionsverlauf unter Einstellungen → App.
- Der Update-Hinweis zeigt vorab, was die neue Version bringt.
- „Über VistoPlayer“ in den Einstellungen: Version, Entwickler, Open-Source-Lizenzen, Systeminfo und Links.
#### Verbessert
- Die Suche startet nach einer kurzen Tipp-Pause im Hintergrund. Die Eingabe bleibt flüssig, und es blitzt nicht mehr kurz „Keine Treffer“ auf.

### iPhone
#### Neu
- Nach einem Update zeigt die App einmal, was neu ist – nur die Änderungen fürs iPhone.
- Versionsverlauf, Links zu Quellcode, Fehlermeldungen und Datenschutz sowie eine Übersicht der Open-Source-Lizenzen unter Einstellungen → Über.
#### Verbessert
- Die Suche startet nach einer kurzen Tipp-Pause im Hintergrund. Die Eingabe bleibt flüssig, und es blitzt nicht mehr kurz „Keine Treffer“ auf.

## 2.6.4 – 2026-12-01

Die Leiste zum Sortieren und Filtern passt jetzt auch auf kleinere Fernseher.

### Fire TV / Android TV
#### Behoben
- Die Leiste mit Sortieren und Filtern in Filmen und Serien lässt sich seitlich verschieben, wenn sie nicht ganz auf den Bildschirm passt.

## 2.6.3 – 2026-12-01

Gesehene Folgen tragen jetzt einen Haken, die Fernbedienung führt verlässlicher dorthin, wo man hin will, und das iPhone
holt die Funktionen von TV und PC nach.

### Fire TV / Android TV
#### Neu
- Gesehene Folgen tragen einen Haken – ab 95 % automatisch, von Hand mit OK halten, für eine Folge oder eine ganze Staffel.
- Sprung zur nächsten ungesehenen Folge.
#### Verbessert
- Auf der Startseite liegt der Fokus auf der ersten Karte statt auf der Seitenleiste.
- Jede Kartenreihe merkt sich, wo man zuletzt war.
- Live TV: ◀ führt vom Sender zur gewählten Kategorie, ▶ zurück zum zuletzt gewählten Sender.
- Einstellungen: Beim Hochscrollen kommen Titel und Anbieterzeile wieder ins Bild.
#### Behoben
- Wiedergabe auf älteren Geräten mit Fire OS 5 (Android 5).

### PC (Windows/Linux)
#### Neu
- Gesehene Folgen tragen einen Haken – ab 95 % automatisch, von Hand per Rechtsklick, für eine Folge oder eine ganze Staffel.
- Sprung zur nächsten ungesehenen Folge.

### iPhone
#### Neu
- Gesehene Folgen tragen einen Haken – ab 95 % automatisch, von Hand durch langes Drücken.
- Alle vier Farbthemen unter Einstellungen → Darstellung.
- Sortieren und Filtern in Filmen und Serien (Genre, Jahr, Bewertung).
#### Verbessert
- Der Ladebildschirm zeigt den Fortschritt je Bereich.

## 2.6.2 – 2026-11-30

Das Linux-Paket heißt jetzt wie die App.

### PC (Windows/Linux)
#### Verbessert
- Linux: Das Paket heißt jetzt `vistoplayer` (vorher `freeiptvplayer`). Wer umsteigt, entfernt das alte mit `sudo apt remove freeiptvplayer` – Einstellungen und Anmeldung bleiben erhalten.
