# Sparsames Laden bei Filmen und Serien – Design

**Stand:** 2026-11-29 · Projekt · freigegeben
**Plattformen:** TV ✅ · PC ✅ · iPhone ➖ (wird separat angeglichen; AVPlayer regelt seinen Puffer selbst)

## Warum

Vincent schaut in einem Haushalt mit mehreren Personen an einer 50-Mbit/s-Leitung. Heute lädt der TV-Player
(ExoPlayer mit Media3-Vorgaben, min = max = 50 s) beim Start und nach jedem Spulen mit voller Leitungsgeschwindigkeit,
bis 50 s Vorlauf voll sind – bei einem 8-Mbit/s-Film rund 8 s volle Leitung; danach lädt er bereits in kleinen
Stücken etwa im Abspieltempo. In diesen Spitzen fehlt den anderen die Leitung. Am PC liest VLC mit einem
Vorlesepuffer von bis zu 16 MB ebenfalls stoßweise.

- **Ziel A – Glätten (immer an):** Der volle Ladestoß nach Start und Spulen wird kurz; danach lädt der Player im
  Mittel nur so schnell, wie er abspielt, in kleinen Stücken. Start und Spulen bleiben schnell.
  **Messbar:** bei einem ~8-Mbit/s-Film an 50 Mbit/s höchstens ~5 s volle Leitung nach Start/Spulen, danach im Mittel
  ≤ 1,5 × Bitrate (Statistik bzw. Messung am Demo-Server).
- **Ziel B – Obergrenze (Einstellung):** „Bandbreite begrenzen“: Aus / 10 / 20 / 30 Mbit/s, je Gerät. Gilt für
  **Filme, Serien und Downloads**, nicht für Live TV.
- **Nicht-Ziel:** Live TV drosseln (kommt in Echtzeit; eine Grenze unter der Senderbitrate brächte nur Ruckeln);
  Qualitätswahl/Bitratenumschaltung; iPhone; Datenvolumen-Zähler.
- **Anti-Ziel:** spürbar langsamerer Start oder mehr Hänger bei Anbietern mit wackligen Servern.

## Ansätze

- **Gewählt (Vincent): 1 – Glätten über kleinere Puffer, Obergrenze über einen Engpass im Datenweg.** Nutzt, was die
  Player selbst können; neu ist nur der Engpass.
- *Verworfen:* 2 – immer auf ein Vielfaches der gemessenen Bitrate drosseln (am glattesten, aber Bitrate erst messen,
  langsamer Start/Spulen, viel mehr Logik). 3 – Obergrenze nur am TV (PC bekäme nur das Glätten).
- Umfang der Obergrenze (mein Vorschlag, von Vincent angenommen): Filme, Serien, Downloads – nicht Live TV.

## Verhalten

### A – Glätten

- **TV:** eigener `DefaultLoadControl` mit **min = max** (kein Abstand – sonst lüde ExoPlayer stoßweise in Blöcken
  von „max − min“): **25 s** statt 50 s; Start nach 2,5 s, nach Hänger 5 s wie bisher. Der Ladestoß nach Start und
  Spulen halbiert sich, danach füllt ExoPlayer laufend in kleinen Stücken nach. Gilt für alles, Live eingeschlossen.
- **PC:** VLC-Option `:prefetch-buffer-size=4096` (KiB; Vorgabe 16384, heute nicht gesetzt) bei Filmen und Serien,
  `:network-caching` bleibt 1500 ms. Vorher messen, ob der Prefetch-Filter bei HTTP greift; wenn nicht, im PR
  festhalten und VLCs übrige Lesepuffer prüfen.
- Die genauen Werte darf der Umsetzende nach Messung am Demo-Server und an einem echten Anbieter anpassen (Rahmen:
  Puffer 20–30 s mit min = max, Prefetch 2–8 MB); die gewählten Werte und die Messung stehen im PR.

### B – Obergrenze

- **Einstellung** im Abschnitt Wiedergabe: „Bandbreite begrenzen“ – Aus (Standard) / 10 / 20 / 30 Mbit/s, mit
  Hinweis „Gilt für Filme, Serien und Downloads. Liegt die Grenze unter der Bitrate eines Films, ruckelt er.“
  Gespeichert **je Gerät** (nicht je Profil – die Leitung gehört dem Haushalt).
- **Welche Abrufe:** entschieden über den Bereich des laufenden Eintrags (`Section.MOVIES`/`SERIES` → gedrosselt,
  `LIVE` → nie), nicht über die URL (M3U-Adressen verraten den Typ nicht). Downloads sind immer gedrosselt.
  „Sendung verpasst“ (Archiv) zählt wie ein Film: `playCatchup` legt einen eigenen Titel (`Section.MOVIES`,
  `catchup = true`) mit Zeitleiste an, der wie ein Film puffert – also gedrosselt (meine Wahl).
- **Gemeinsam:** Die Grenze gilt für alle gedrosselten Abrufe eines Geräts zusammen (ein Topf), nicht je Verbindung –
  sonst verdoppelt ein Download während eines Films die Last.
- **Vorrang der Wiedergabe** (meine Wahl): Laufen Film und Download gleichzeitig (Einstellung „Downloads beim Schauen
  pausieren“ aus), bekommt der Download nur, was die Wiedergabe gerade nicht braucht – der Film soll wegen eines
  Downloads nicht ruckeln. Umsetzung z. B.: Downloads warten, solange in der letzten Sekunde ein Wiedergabe-Abruf auf
  Kontingent warten musste.
- Änderung der Einstellung wirkt sofort, ohne Neustart der Wiedergabe.

## Technik

- **`shared`: Drossel-Logik** als reine Klasse (Token-Bucket: Rate in Bit/s, kleiner Burst, Uhr injizierbar), die
  zu einer Byte-Anzahl sagt, wie lange zu warten ist; in `shared` getestet. TV und PC nutzen dieselbe Klasse.
- **TV:** Drosselung im Datenweg von Player und Downloads (`download/Downloads.kt`, OkHttp) – z. B. ein
  `DataSource`-Wrapper oder OkHttp-Interceptor, der den Antwort-Body gedrosselt liest. Ob ein Abruf gedrosselt wird,
  liest er aus einem Zustand, den der Player beim Öffnen eines Eintrags setzt (Bereich) bzw. der Download-Weg immer
  setzt.
- **PC:** VLC kennt keine Obergrenze. Ist die Grenze an **und** läuft ein Film/eine Serie, spielt VLC über einen
  **lokalen Zwischenserver** der App (`127.0.0.1`, zufälliger Port): reicht GET samt `Range` an den Anbieter weiter
  (Weiterleitungen folgen, User-Agent wie bisher), kopiert den Body gedrosselt zurück, beendet den Abruf zum Anbieter,
  sobald VLC die Verbindung schließt. Ist die Grenze aus oder läuft Live: direkte URL wie heute (kein neues Risiko).
- Die Statistik (TV und PC) zeigt bei aktiver Grenze „gedrosselt auf X Mbit/s“ (hilft beim Einordnen von Hängern).

## Tests

- `shared`: Drossel-Logik – Rate wird eingehalten (über simulierte Zeit), Burst, Rate 0 = aus, Ratenwechsel wirkt
  sofort, Wiedergabe hat Vorrang vor Downloads.
- `desktopApp`: Zwischenserver gegen einen lokalen Test-HTTP-Server – Datenrate unter Grenze (mit Toleranz),
  `Range` wird weitergereicht (206 + `Content-Range`), Abbruch durch den Client beendet den Abruf zum Ursprung.
- TV: Drosselung als reine Funktion/Klasse ohne Gerät testen, wo möglich; Verdrahtung kompiliert;
  Messung von Hand (Statistik) am Emulator mit dem Demo-Server (liefert `vod.mp4` mit `Range`).
- Von Hand: Film am TV und PC mit Grenze 10 Mbit/s – Statistik zeigt ≤ 10 Mbit/s, Start < 3 s, Spulen funktioniert;
  Live unverändert.

## Abschluss

`PLATTFORMEN.md`: neue Zeile „Bandbreite begrenzen / sparsames Puffern“ (TV ✅ PC ✅ iPhone ➖ mit Grund).
PR-Label `platform:mehrere`.

## Dem Umsetzenden überlassen

Genaue Puffer-/Prefetch-Werte im Rahmen oben, Burst-Größe, Klassen- und Dateinamen, Wrapper vs. Interceptor am TV,
Texte bis auf den Hinweis oben, Lage der Einstellung innerhalb von „Wiedergabe“.
