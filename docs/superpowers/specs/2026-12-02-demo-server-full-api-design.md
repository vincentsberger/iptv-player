# Demo-Server wie ein echter Anbieter – und eine App, die Lücken verträgt

**Plattformen:** TV ✅ · PC ✅ · iPhone ✅ – der Parser (`shared`) ist gemeinsam; Sichtprüfung auf TV und PC, iPhone nur über Kompilierung und gemeinsame Tests

## Warum

Der Demo-Server (`tools/demo-server/demo_server.py`) liefert je Antwort nur die Felder, die die App gerade braucht, sauber
getypt und vollständig. Echte Xtream-Codes-Anbieter liefern deutlich mehr Felder und sind unordentlich: Zahlen als Text,
leere Felder als `""` oder `null`, mal Liste, mal Text, Einträge ohne Inhalt. Genau daran stolpert die App bei echten
Anbietern, ohne dass es beim Testen auffällt. Vincent will so akkurat wie möglich testen können.

- **Ziele:** Jede Aktion liefert alle üblichen Felder im allgemein bekannten Xtream-Codes-Format, mit den typischen
  Eigenheiten und Lücken. Die App geht mit fehlenden, leeren und falsch getypten Feldern und Einträgen vernünftig um.
  Ein automatischer Test hält das dauerhaft fest.
- **Nicht-Ziele:** Format eines bestimmten Anbieters nachbauen (Vincent hat Variante „allgemeines Format“ gewählt).
  M3U (`get.php`) und `xmltv.php` – eigenes Thema. Neue Funktionen in der App, die neue Felder anzeigen.
- **Anti-Ziele:** Zufällige Antworten (Tests und Screenshots würden unzuverlässig). Echte Titel, Marken, Logos.

## Ansätze

- **1. Feste Eigenheiten im Demo-Server + automatischer Parser-Test über Dateien** (gewählt) – der Demo-Server legt mit
  `--dump` jede Antwort als JSON-Datei ab, ein Kotlin-Test schickt alle durch den echten Parser. Läuft in `make check` und CI.
- **2. Nur Demo-Server erweitern, Prüfung von Hand am Emulator** – schneller, findet aber nur, was man anklickt, kein
  Schutz vor Rückfällen. Verworfen.
- **Dazu verworfen:** Struktur beim echten Anbieter abgreifen (Vincent wählte das allgemeine Format); zufällig verteilte
  Lücken (nicht reproduzierbar).

## Entwurf

**Demo-Server – Felder** (alle Aktionen, die die App nutzt):

- Anmeldung (`player_api.php` ohne `action`): `user_info` mit `username`, `password`, `message`, `auth`, `status`,
  `exp_date`, `is_trial`, `active_cons`, `created_at`, `max_connections`, `allowed_output_formats`; `server_info` mit
  `url`, `port`, `https_port`, `server_protocol`, `rtmp_port`, `timezone`, `timestamp_now`, `time_now`.
- Kategorien: `category_id`, `category_name`, `parent_id`.
- `get_live_streams`: `num`, `name`, `stream_type`, `stream_id`, `stream_icon`, `epg_channel_id`, `added`, `is_adult`,
  `category_id`, `category_ids`, `custom_sid`, `tv_archive`, `direct_source`, `tv_archive_duration`.
- `get_vod_streams`: zusätzlich `rating`, `rating_5based`, `tmdb`, `trailer`, `container_extension`.
- `get_series`: `num`, `name`, `series_id`, `cover`, `plot`, `cast`, `director`, `genre`, `releaseDate`, `release_date`,
  `last_modified`, `rating`, `rating_5based`, `backdrop_path`, `youtube_trailer`, `tmdb`, `episode_run_time`,
  `category_id`, `category_ids`.
- `get_vod_info`: `info` (u. a. `tmdb_id`, `name`, `o_name`, `cover_big`, `movie_image`, `releasedate`, `youtube_trailer`,
  `director`, `actors`, `cast`, `description`, `plot`, `age`, `mpaa_rating`, `country`, `genre`, `backdrop_path`,
  `duration_secs`, `duration`, `video`, `audio`, `bitrate`, `rating`) und `movie_data` (`stream_id`, `name`, `added`,
  `category_id`, `category_ids`, `container_extension`, `custom_sid`, `direct_source`).
- `get_series_info`: `seasons` (`air_date`, `episode_count`, `id`, `name`, `overview`, `season_number`, `cover`,
  `cover_big`), `info` wie bei `get_series`, `episodes` je Staffel mit `id`, `episode_num`, `title`, `container_extension`,
  `custom_sid`, `added`, `season`, `direct_source` und `info` (`tmdb_id`, `releasedate`, `plot`, `duration_secs`,
  `duration`, `movie_image`, `video`, `audio`, `bitrate`, `rating`).
- EPG (`get_short_epg`, `get_simple_data_table`): wie bisher Base64-Titel, dazu `id`, `epg_id`, `lang`, `start_timestamp`,
  `stop_timestamp`, `channel_id`, `now_playing`, `has_archive`.

**Demo-Server – Eigenheiten, fest nach Position verteilt** (jede Regel trifft reproduzierbar dieselben Einträge, mit
Kommentar im Code, welche):

- Zahlen mal als Zahl, mal als Text (`"rating": "7.4"` / `7.4` / `"7,4"`), Zeitstempel als Text.
- Leeres Feld in drei Formen: fehlt ganz, `""`, `null`. Bewertung zusätzlich `"0"`.
- `backdrop_path` als Liste, als Text, als leere Liste; `category_ids` fehlt bei manchen.
- `info` bei `get_vod_info` als leere Liste `[]` (so antworten echte Panels ohne Infos), `episodes` als `{}` und als `[]`.
- Einträge: Kategorie ohne Inhalte, Inhalt in nicht vorhandener Kategorie, Serie ohne Folgen, Folge ohne `info`,
  Sender ohne `epg_channel_id`, Name mit Sonderzeichen und Emoji.

**Schalter:**

- `--dump DIR`: schreibt die Antworten aller Aktionen (für feste IDs, darunter alle Sonderfälle) als `<action>[-<id>].json`
  und beendet sich.
- `--clean`: ohne Lücken (alle Felder gefüllt) – für README-Screenshots. Standard bleibt „wie ein echter Anbieter“.
  *(Mein Vorschlag, weil Screenshots sonst Lücken zeigen.)*

**Automatischer Test** (`shared/src/desktopTest/…/DemoServerResponsesTest.kt`):

- Liest die mit `--dump` erzeugten Dateien aus `shared/src/desktopTest/resources/demo-server/` (eingecheckt;
  `make demo-fixtures` erzeugt sie neu) und schickt sie über `FakeHttp` durch `XtreamClient`.
- Prüft je Aktion: kein Fehler; Lücken werden `null` bzw. leere Listen, nicht `""`; Zahlen in Textform ergeben dieselben
  Werte wie als Zahl; Sonderfälle (leere Kategorie, Serie ohne Folgen, `info: []`) ergeben leere Ergebnisse statt Fehler.
- CI (`lint`-Job): `make demo-fixtures` und `git diff --exit-code` – vergessene Neuerzeugung fällt auf.

**App robust machen:** Was der Test oder die Sichtprüfung findet, wird behoben – je Befund zuerst ein fehlschlagender
Test (gemeinsamer Parser in `shared`, Anzeige im jeweiligen UI-Modul). Leere Felder werden in der Oberfläche nicht als
leere Zeile, „null“ oder „0,0 ★“ gezeigt, sondern weggelassen.

## Bewusst dem Umsetzer überlassen

- Genaue Verteilung der Regeln (welcher Eintrag welche Eigenheit bekommt), solange jede Regel mindestens einmal vorkommt
  und das im Code dokumentiert ist.
- Ob die Sichtprüfung weitere Anzeige-Fehler findet – jeder wird ein eigener kleiner Commit mit Test.

## Testen

- `./gradlew :shared:desktopTest` mit dem neuen Test; `make check`.
- Sichtprüfung TV (`make demo` + `make tv-login`) und PC: Start, Filme, Serien, Detailseiten, Pause-Info, EPG – keine
  leeren Zeilen, kein „null“, keine Abstürze.
- `docs/PLATTFORMEN.md` nur, falls sich sichtbares Verhalten ändert.
