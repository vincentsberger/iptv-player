# Demo-Server wie ein echter Anbieter – Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Der Demo-Server antwortet mit allen üblichen Xtream-Codes-Feldern samt typischer Eigenheiten und Lücken, und ein automatischer Test hält fest, dass die App damit sauber umgeht.

**Architecture:** `demo_server.py` bekommt eine einstellbare Uhr, Hilfsfunktionen für Eigenheiten (fehlt / `""` / `null`, Zahl als Text …)
und die Schalter `--dump DIR` und `--clean`. Die gedumpten Antworten liegen eingecheckt unter
`shared/src/desktopTest/resources/demo-server/`; `DemoServerResponsesTest` schickt sie über eine `FakeHttp` durch `XtreamClient`.
Was dabei bricht, wird im Parser bzw. in der Anzeige behoben.

**Tech Stack:** Python 3 (Standardbibliothek, `unittest`), Kotlin/JVM (`:shared:desktopTest`, kotlin.test), GitHub Actions.

**Spec:** `docs/superpowers/specs/2026-12-02-demo-server-full-api-design.md`

## Global Constraints

- Nur Standardbibliothek in Python (der Server läuft heute ohne `pip install`; Pillow nur wie bisher für Bilder).
- Deterministisch: dieselbe Eingabe → dieselbe Antwort. **Keine** Zufallswerte; Zeitbezug nur über `now()`.
- Keine echten Titel, Marken, Logos.
- Standard = „wie ein echter Anbieter“ (mit Lücken); `--clean` = alle Felder gefüllt.
- Kotlin: Bezeichner englisch, Kommentare deutsch, Zeilen ≤ 160. Commits englisch, ohne Co-Authored-By. Nicht pushen.
- Leere Werte in der Oberfläche: weglassen – nie leere Zeile, „null“ oder „0,0 ★“.

## Review Focus

- `get_vod_info` mit `"info": []` → `MediaInfo` = null, Detailseite ohne Infos statt Absturz. → Test in Task 3.
- `"episodes": []` (Liste statt Objekt) → keine Staffeln, Meldung „keine Folgen“ statt Fehler. → Test in Task 3.
- Bewertung `"0"`, `""`, `null` → kein „0,0 ★“ (`ratingLabel` null). → Test in Task 3.
- `added`/`exp_date` als `""`/`null` → Eintrag nicht „neu“, `AccountInfo.expiresAt` null. → Test in Task 3.
- Name mit Emoji/Sonderzeichen und Eintrag in nicht vorhandener Kategorie → Eintrag bleibt erhalten, Name unverändert. → Test in Task 3.

---

### Task 1: Feste Uhr, `--dump`, `--clean`

**Files:**
- Modify: `tools/demo-server/demo_server.py` (Kopf: `PORT`/Argumente; `added`, `programme`, `epg`, `api` – alle `time.time()`/`datetime.now()`)
- Create: `tools/demo-server/test_demo_server.py`
- Modify: `Makefile` (Ziel `demo-fixtures`), `CLAUDE.md` (Abschnitt Emulator & Demo-Server: eine Zeile zu `--dump`/`--clean`)

**Interfaces:**
- Produces: `now() -> datetime.datetime` (fest `2026-01-01 12:00:00` im Dump-Modus, sonst `datetime.now()` ohne Sekunden);
  `now_ts() -> int`; globales `CLEAN: bool`; `dump(directory: str, host: str = "http://demo.local:8099") -> list[str]`
  (schreibt Dateien, gibt die Dateinamen zurück). Dateinamen: `login.json`, `<action>.json` für Listen,
  `<action>-<id>.json` für `get_vod_info`, `get_series_info`, `get_short_epg`, `get_simple_data_table`.
- Produces: `DUMP_IDS: dict[str, list[int]]` – je ID-Aktion die IDs, die gedumpt werden (Task 2 ergänzt die Sonderfälle).
- Argumente: `demo_server.py [PORT] [--clean] [--dump DIR]` (`argparse`; Port bleibt erstes Positionsargument, Standard 8099).

- [ ] **Step 1: Failing test** `test_demo_server.py`:
  ```python
  class DumpTest(unittest.TestCase):
      def test_dump_is_deterministic(self):
          with tempfile.TemporaryDirectory() as a, tempfile.TemporaryDirectory() as b:
              names = demo_server.dump(a); demo_server.dump(b)
              self.assertIn("login.json", names); self.assertIn("get_series.json", names)
              for n in names:
                  self.assertEqual(Path(a, n).read_bytes(), Path(b, n).read_bytes(), n)
  ```
  Import über `sys.path.insert(0, os.path.dirname(__file__))`.
- [ ] **Step 2:** `python3 -m unittest discover -s tools/demo-server -v` → FAIL (`dump` fehlt).
- [ ] **Step 3:** `now()`/`now_ts()` einführen und alle Zeitquellen darauf umstellen; `argparse`; `dump()` ruft `api(host, action, q)`
  für jede Aktion bzw. ID und schreibt `json.dumps(…, ensure_ascii=False, indent=1, sort_keys=True)`. Mit `--dump` beendet
  sich der Server nach dem Schreiben. Makefile: `demo-fixtures: ## Demo-Antworten für DemoServerResponsesTest neu erzeugen`
  → `python3 tools/demo-server/demo_server.py --dump shared/src/desktopTest/resources/demo-server`.
- [ ] **Step 4:** Test → PASS; `make demo` startet weiter (kurz `curl …player_api.php?username=demo&password=demo` → JSON).
- [ ] **Step 5:** `git commit -m "Demo server: fixed clock, --dump and --clean"`

### Task 2: Alle Felder, Eigenheiten und Sonderfälle

**Files:**
- Modify: `tools/demo-server/demo_server.py` (`api` und Datenlisten)
- Test: `tools/demo-server/test_demo_server.py`

**Interfaces:**
- Consumes: `now()`, `now_ts()`, `CLEAN`, `dump`, `DUMP_IDS` (Task 1).
- Produces: `MISSING` (Sentinel) und `gap(k: int, value)` – Rest von `k % 5`: 1 → `MISSING`, 2 → `""`, 3 → `None`, sonst `value`;
  bei `CLEAN` immer `value`. `num(k: int, value: float)` – `k % 3`: 0 → `"7.4"`, 1 → `7.4`, 2 → `"7,4"`; bei `CLEAN` immer Zahl.
  `obj(**fields) -> dict` lässt `MISSING`-Werte weg. Sonder-IDs als Konstanten: `VOD_INFO_EMPTY` (Film, dessen `get_vod_info`
  `"info": []` liefert), `SERIES_NO_EPISODES_OBJ` (`"episodes": {}`), `SERIES_NO_EPISODES_LIST` (`"episodes": []`),
  `EMPTY_LIVE_CAT`/`EMPTY_VOD_CAT` (Kategorien ohne Inhalt), `ORPHAN_CATEGORY = "999"`.
- Felder je Aktion: exakt die Listen der Spec, Abschnitt „Demo-Server – Felder“.

- [ ] **Step 1: Failing tests** (lesen das Ergebnis von `dump()` in ein Temp-Verzeichnis):
  ```python
  def test_all_spec_fields_present_somewhere(self):  # je Aktion: jedes Spec-Feld kommt in mind. einem Eintrag vor
      for action, fields in SPEC_FIELDS.items(): ...assertTrue(fields <= keys_seen(action), action)
  def test_every_quirk_occurs(self):
      vod = load("get_vod_streams.json")
      ratings = [v.get("rating", MISSING_MARK) for v in vod]
      self.assertTrue(any(isinstance(r, str) and "." in r for r in ratings))
      self.assertTrue(any(isinstance(r, (int, float)) for r in ratings))
      self.assertTrue(any(isinstance(r, str) and "," in r for r in ratings))
      self.assertTrue(any(r == "" for r in ratings)); self.assertTrue(any(r is None for r in ratings))
      self.assertTrue(any(r is MISSING_MARK for r in ratings)); self.assertTrue(any(r == "0" for r in ratings))
      series = load("get_series.json")
      kinds = {type(s.get("backdrop_path")).__name__ for s in series}
      self.assertTrue({"list", "str"} <= kinds); self.assertTrue(any(s.get("backdrop_path") == [] for s in series))
      self.assertTrue(any("category_ids" not in s for s in series))
      self.assertEqual(load(f"get_vod_info-{VOD_INFO_EMPTY}.json")["info"], [])
      self.assertEqual(load(f"get_series_info-{SERIES_NO_EPISODES_OBJ}.json")["episodes"], {})
      self.assertEqual(load(f"get_series_info-{SERIES_NO_EPISODES_LIST}.json")["episodes"], [])
      live = load("get_live_streams.json")
      self.assertTrue(any("epg_channel_id" not in c or not c["epg_channel_id"] for c in live))
      self.assertTrue(any(c["category_id"] == ORPHAN_CATEGORY for c in live))
      self.assertFalse(any(c["category_id"] == EMPTY_LIVE_CAT for c in live))
      self.assertTrue(any(re.search(r"[^\x00-ɏ]", c["name"]) for c in live))  # Emoji/Sonderzeichen
      eps = [e for f in glob("get_series_info-*.json") for s in (load(f)["episodes"] or {}).values() for e in s] if …
      self.assertTrue(any("info" not in e for e in eps))
  def test_clean_has_no_gaps(self):  # dump mit CLEAN=True: kein "", None, kein Zahl-als-Text bei rating
  ```
  `SPEC_FIELDS` im Test aus der Spec abschreiben (Listen „Demo-Server – Felder“); `MISSING_MARK = object()`.
- [ ] **Step 2:** `python3 -m unittest discover -s tools/demo-server -v` → FAIL.
- [ ] **Step 3:** `api()` auf `obj(…)`/`gap`/`num` umbauen, Sonderfälle anlegen, `DUMP_IDS` um die Sonder-IDs und je eine
  normale ID ergänzen. Neben jeder Regel ein Kommentar, welche Einträge sie trifft (Spec: „mit Kommentar im Code“).
  Bestehende Darstellung (Bilder, EPG-Base64, `tv_archive` je `has_archive`) bleibt.
- [ ] **Step 4:** Python-Tests → PASS. `make demo` + `make tv-login` am Emulator: App startet, Listen laden (Grobprüfung).
- [ ] **Step 5:** `git commit -m "Demo server: all Xtream fields with real-world quirks and gaps"`

### Task 3: Parser-Test über die Demo-Antworten (+ Korrekturen)

**Files:**
- Create: `shared/src/desktopTest/resources/demo-server/*.json` (über `make demo-fixtures`)
- Create: `shared/src/desktopTest/kotlin/de/vincentsberger/iptvplayer/shared/data/DemoServerResponsesTest.kt`
- Modify (je Befund): `shared/src/commonMain/kotlin/de/vincentsberger/iptvplayer/shared/data/XtreamClient.kt`, ggf. `Models.kt`
- Test (je Befund): `shared/src/commonTest/kotlin/de/vincentsberger/iptvplayer/shared/data/XtreamClientTest.kt`
- Modify: `.github/workflows/ci.yml` (Job `lint`)

**Interfaces:**
- Consumes: Dateinamen-Schema aus Task 1; Sonder-IDs aus Task 2 (im Kotlin-Test als Konstanten gespiegelt, mit Kommentar
  „muss zu demo_server.py passen“).
- Produces: `private fun fixture(name: String): String` (liest `/demo-server/$name` als Ressource) und
  `private fun client(): XtreamClient` mit `FakeHttp { url -> fixture(fileFor(url)) }`, `fileFor` = Aktion (+ `-<id>` aus
  `vod_id`/`series_id`/`stream_id`), ohne Aktion `login.json`.

- [ ] **Step 1: Tests** in `DemoServerResponsesTest` (alle `runTest`):
  - `everyResponseParses` – `categories`/`items` für LIVE, MOVIES, SERIES; `vodInfo`, `seasonsAndInfo`, `shortEpg`, `fullEpg`
    für jede gedumpte ID; `fetchAccountInfo()` – kein Fehler.
  - `blankFieldsBecomeNullNotEmpty` – für alle `Item` und `MediaInfo`: jedes `String?`-Feld (`icon`, `plot`, `trailer`,
    `year`, `director`, `country`, `originalTitle`, `backdrop`) ist `null` oder nicht leer; `genres`/`cast` ohne leere Einträge.
  - `ratingAsTextEqualsRatingAsNumber` – je Film: Erwartung aus dem rohen JSON (`"7,4"` → 7.4, `""`/`null`/fehlt/`"0"` → null bzw.
    `ratingLabel == null`), Vergleich mit `Item.rating`.
  - `specialEntriesGiveEmptyResultsNotErrors` – `VOD_INFO_EMPTY` → `vodInfo` null; beide Serien ohne Folgen → leere Staffeln;
    Sender in `ORPHAN_CATEGORY` und Name mit Emoji in `items(LIVE)` enthalten, Name unverändert.
  - `missingDatesMeanUnknown` – Einträge mit `added` `""`/`null`/fehlt → `Item.added` null; `exp_date` leer → `expiresAt` null
    (Feldnamen an `Item`/`AccountInfo` in `Models.kt` anpassen, falls sie anders heißen).
- [ ] **Step 2:** `make demo-fixtures && ./gradlew :shared:desktopTest --tests '*DemoServerResponsesTest*'` → Ergebnis notieren.
  Jeder rote Test ist ein Befund.
- [ ] **Step 3: Je Befund:** kleinster Test in `XtreamClientTest` mit genau dem rohen JSON-Schnipsel (rot), Korrektur im Parser
  (grün), Commit `Parser: <was> (<Feld>)`. Kein Befund → Schritt entfällt, im Ledger vermerken.
- [ ] **Step 4:** `./gradlew :shared:desktopTest` → alle grün.
- [ ] **Step 5: CI** – im Job `lint` nach detekt:
  ```yaml
  - name: Demo-Server-Antworten aktuell
    run: |
      python3 -m unittest discover -s tools/demo-server
      python3 tools/demo-server/demo_server.py --dump shared/src/desktopTest/resources/demo-server
      git diff --exit-code -- shared/src/desktopTest/resources/demo-server
  ```
  Prüfen, ob der Job Pillow hat; falls der Import beim `--dump` scheitert, Bild-Import in `demo_server.py` erst beim Ausliefern
  von Bildern (lazy) laden.
- [ ] **Step 6:** `git commit -m "Test the Xtream parser against all demo server responses"`

### Task 4: Anzeige mit Lücken (TV, PC) und Abschluss

**Files:**
- Modify (je Befund): Anzeige-Stellen in `androidApp/…/ui/` bzw. `desktopApp/…/ui/` (z. B. `MovieScreen.kt`, `PauseInfoView.kt`,
  `DetailModal.kt`), Test im jeweiligen Modul (`androidTest` bzw. `desktopApp` `test`)
- Modify: `docs/PLATTFORMEN.md` nur bei sichtbarer Verhaltensänderung

- [ ] **Step 1: Sichtprüfung** mit `make demo` (ohne `--clean`) – TV (`make tv`, `make tv-login`) und PC (`make desktop`):
  Start, Live (Sender ohne EPG, Emoji-Name), Filme (ohne Bewertung, `info: []`), Serien (ohne Folgen, ohne Beschreibung),
  Detailseiten, Pause-Info. Gesucht: leere Zeilen, „null“, „0,0 ★“, leere Klammern/Trenner („ · · “), Absturz.
- [ ] **Step 2: Je Befund:** UI-Test, der den Fehler zeigt (rot) → Korrektur → grün → Commit `TV|PC: hide empty <Feld>`.
- [ ] **Step 3:** `./gradlew detekt :shared:desktopTest :desktopApp:test :androidApp:compileDebugKotlin :androidApp:compileDebugAndroidTestKotlin :iosUi:compileKotlinIosSimulatorArm64`
  → grün; bei TV-Korrekturen zusätzlich einmal `./gradlew :androidApp:connectedDebugAndroidTest`.
- [ ] **Step 4:** `make demo --clean`-Pfad prüfen: `python3 tools/demo-server/demo_server.py 8099 --clean` → Startseite ohne Lücken
  (für README-Screenshots).

### Task 5: Falsche Zugangsdaten erkennen statt leerer Listen

Nachtrag (Vincent, 1a): Beim Start mit gespeichertem Konto meldet sich die App nicht neu an, sondern lädt direkt Listen.
Antwortet der Anbieter auf eine Listen-Aktion mit `{"user_info":{"auth":0}}`, wertet `JsonArrayScanner.forEachObject`
(„kein `[`“ → `return`) das still als leer aus – der Nutzer sieht leere Listen ohne Hinweis.

**Files:**
- Modify: `tools/demo-server/demo_server.py` (Zugangsprüfung), `tools/demo-server/test_demo_server.py`
- Modify: `shared/src/commonMain/kotlin/de/vincentsberger/iptvplayer/shared/data/JsonArrayScanner.kt`, `XtreamClient.kt`
- Test: `shared/src/commonTest/kotlin/de/vincentsberger/iptvplayer/shared/data/XtreamClientTest.kt`, AppState-Test zum Start
  (Datei der bestehenden Start-/Lade-Tests in `shared/src/commonTest/…/`)

**Interfaces:**
- Consumes: `api(host, action, q)`, `dump()` (Task 1); `fixture()`/`client()` (Task 3).
- Produces: Demo-Server: falscher `username`/`password` (≠ `demo`/`demo`) → auf **jede** Aktion `{"user_info": {"auth": 0}}`;
  `dump()` schreibt zusätzlich `auth-failed.json` (Antwort auf `get_live_categories` mit falschem Passwort).
- Produces: `JsonArrayScanner.forEachObject(reader, onObject, onNonArray: (String) -> Unit = {})` – beginnt die Antwort mit `{`,
  wird sie ganz gelesen und an `onNonArray` gegeben (statt still `return`). `XtreamClient` übergibt einen Prüfer, der bei
  `user_info.auth != 1` dieselbe `TvException` wirft wie `checkLogin` (`"Benutzername oder Passwort falsch"`, gekoppelt: `REVOKED`);
  jedes andere Objekt (z. B. `{}`) bleibt eine leere Liste.
- Produces: `XtreamClient.login()` – je Adresse höchstens `LOGIN_TIMEOUT_MS = 10_000` (`withTimeout`), danach nächste Adresse
  bzw. `"Server nicht erreichbar"`.

- [ ] **Step 1: Failing tests**
  - Python: `test_wrong_password_is_rejected` – `api(host, "get_live_streams", {"username": ["demo"], "password": ["x"]})`
    == `{"user_info": {"auth": 0}}`; dasselbe ohne Aktion.
  - `XtreamClientTest.authFailureOnListIsAnError` – `parseCategories("""{"user_info":{"auth":0}}""")` bzw. `items(LIVE)` über
    `FakeHttp` → `TvException` mit `"Benutzername oder Passwort falsch"`; `pairedAuthFailureOnListMeansRevoked` → `REVOKED`.
  - `XtreamClientTest.emptyObjectIsEmptyList` – `parseCategories("{}")` == `emptyList()` (darf nicht brechen).
  - `XtreamClientTest.loginGivesUpAfterTenSeconds` – `FakeHttp` mit `delay(30_000)` (runTest, virtuelle Zeit), Adresse mit Schema
    → `TvException("Server nicht erreichbar")`, `currentTime` == 10 000.
  - AppState: gespeichertes Konto, `FakeHttp` antwortet auf alle Listen mit `auth: 0` → nach dem Laden zeigt der Bereich die
    Meldung „Benutzername oder Passwort falsch“ im selben Fehlerzustand wie heute bei HTTP 401 (vorhandenen Test zu 401 als Vorlage).
  - `DemoServerResponsesTest.authFailedFixtureIsAnError` – `auth-failed.json` → `TvException`.
- [ ] **Step 2:** `python3 -m unittest discover -s tools/demo-server -v` und `./gradlew :shared:desktopTest` → die neuen Tests FAIL.
- [ ] **Step 3:** Umsetzen wie unter Interfaces. Prüfen, dass `http.getText` auf allen Plattformen auf Abbruch reagiert
  (sonst wirkt `withTimeout` erst nach Ende des Aufrufs) – falls nicht, im Ledger als Ruling vermerken.
- [ ] **Step 4:** Tests → PASS; `make demo-fixtures` (neue Datei), `git diff` zeigt nur `auth-failed.json`.
- [ ] **Step 5:** Sichtprüfung TV: `make tv-login LOGIN_PASS=falsch` → Meldung bei der Anmeldung; gespeichertes Demo-Konto,
  Demo-Server mit geändertem Passwort neu starten, Zwischenspeicher veraltet (`adb shell pm clear` nicht – Login weg; stattdessen
  „Listen neu laden“) → Meldung statt leerer Listen.
- [ ] **Step 6:** `git commit -m "Treat auth failures on list requests as login errors"`

#### Task 5 – Erweiterung (Vincent, Option a): vom Fehler direkt zur Anmeldemaske

Heute kommt der Nutzer mit abgelehntem Zugang ins (leere) Menü, nie zur Maske; korrigieren geht nur über „Anbieter entfernen“
(löscht Favoriten/Verlauf/Profildaten, `Storage.removeAccount`) und neu anlegen.

**Interfaces (zusätzlich):**
- `Storage.updateAccount(id: String, account: Account)` – ersetzt Adresse/Benutzer/Passwort, **Kennung und Daten bleiben**.
- `AppState.editAccount(id: String, notice: String? = null)` – öffnet `Screen.Login` vorbefüllt (Server, Benutzer; Passwort leer),
  merkt `loginEditingId = id` und `loginNotice = notice`; Zurück führt dorthin, wo man war.
- `AppState.login(account, name)` – bei gesetztem `loginEditingId` → `store.updateAccount(id, r.account)` statt neuem Anbieter,
  danach Listen aus dem Netz neu laden.
- Start/Neu laden: bricht ein Bereich des aktiven Anbieters mit der Anmelde-Fehlermeldung ab (`"Benutzername oder Passwort falsch"`)
  → `editAccount(activeAccountId, "Passwort falsch oder Abo abgelaufen – bitte prüfen")` statt Übersicht/leerem Menü.
  `REVOKED` (gekoppelte Geräte) bleibt wie bisher.
- Einstellungen → Anbieter: Knopf **„Zugangsdaten ändern“** (TV `account:edit`, PC entsprechend; iPhone, falls es dort eine
  Anbieter-Verwaltung gibt, sonst ➖ in `PLATTFORMEN.md` begründen).

**Zusätzliche Tests:** `StorageTest.updateAccountKeepsData` (Favorit bleibt nach `updateAccount`); AppState
`authFailureAtStartOpensPrefilledLogin` (Screen = Login, Server/Benutzer vorbefüllt, Hinweis gesetzt);
`loginWhileEditingUpdatesSameAccount` (gleiche `activeAccountId`, Anzahl Anbieter unverändert, Favorit erhalten);
TV-UI: Maske zeigt Hinweis und vorbefüllte Felder; Einstellungen `account:edit` öffnet die Maske.
**Doku:** `PLATTFORMEN.md` Zeile zu Anbietern/Anmeldung ergänzen; Commit `Open the login form when the provider rejects the saved credentials`.
