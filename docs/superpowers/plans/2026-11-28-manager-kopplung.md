# Kopplung mit dem IPTV Manager (Player-Seite) – Plan C2

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Plattformen:** TV ✅ (Handy-QR mit Weiterleitung + Rückfallebene) · PC 🟡 (nur Rückfallebene: Adresse eintippen, Code anzeigen – kein lokaler Handy-Server am PC) · iPhone 🟡 (wie PC)

**Goal:** Der Player koppelt sich ohne Tippen am Fernseher mit einem IPTV Manager. Das Handy gibt nur die Manager-Adresse ein und bestätigt dort, der Player bekommt einen eigenen Geräte-Zugang und meldet sich damit als normales Xtream-Konto an.

**Architecture:** Plattformneutrale Logik in `shared/…/pairing/ManagerPairing.kt` (Adresse normalisieren, `pair/start`, `pair/poll`, Warteschleife). Dazu ein neuer JSON-POST in der HTTP-Schicht (`HttpSource.postJson`). `PhoneLogin` bekommt eine dritte Option „IPTV Manager“. `PhoneLoginServer` beantwortet sie mit einer 302 auf die Bestätigungsseite des Managers. Die Oberflächen (TV, PC, iPhone) bekommen einen Modus „IPTV Manager“ mit Kopplungsanzeige. Gekoppelte Konten werden markiert, damit ein entzogener Zugang klar gemeldet wird.

**Tech Stack:** Kotlin Multiplatform, Compose (tv-material / Material3 / Compose MP iOS), OkHttp (Android, PC), NSURLSession (iOS), kotlinx-serialization-json (`JsonElement`), kotlin.test.

**Spec:** `../iptv-manager/docs/superpowers/specs/2026-11-28-mehrbenutzer-geraetekopplung-design.md`, Abschnitt 5 (Gegenstück: Abschnitt 4, Plan C1 im Manager). Idee: `docs/ideen/2026-11-27-manager-schnittstelle.md`.

## Global Constraints

- Konventionen aus `CLAUDE.md`: Bezeichner englisch, KDoc und Kommentare deutsch, Zeilen bis 160. Commits englisch ohne Co-Authored-By. Branch `feat/manager-pairing` von `master`. PR auf Deutsch mit Label `platform:mehrere`. `docs/PLATTFORMEN.md` und `docs/ROADMAP.md` aktualisieren. Neue Zustände nicht in `AppState` selbst, `AppState` bleibt Fassade.
- Manager-Vertrag (Plan C1):
  - `POST {base}/api/pair/start` Body `{"deviceName": …}` → 200 `{ deviceCode, userCode ("K7M-3XQ"), verificationUri, verificationUriComplete, interval, expiresIn }`, 429 bei zu vielen Versuchen.
  - `POST {base}/api/pair/poll` Body `{"deviceCode": …}` → 200 `{ serverUrl, username, password }` oder 400 `{ error: authorization_pending | slow_down | access_denied | expired_token }`.
- Polling: Start mit `interval`. Bei `slow_down` Intervall **+5 s** (RFC 8628). Ende nach `expiresIn` → „abgelaufen“.
- Gerätename: Android `Build.MODEL` (Fallback „Fernseher“), PC `"PC"` + Hostname, iPhone `UIDevice.name`. Kontoname nach Erfolg: **„IPTV Manager · <Gerätename>“**.
- Adresse normalisieren: ohne Schema → `https://`. Pfad, Query und abschließender `/` werden entfernt (`tv.example.de/` → `https://tv.example.de`). Nur `http`/`https`.
- Texte:
  - Warten: „Bestätige am Handy …“, Code groß, darunter „oder öffne <verificationUri> und gib den Code ein“.
  - Fehler: abgelehnt „Am Handy abgelehnt“, abgelaufen „Code abgelaufen“, nicht erreichbar „IPTV Manager unter <Adresse> nicht erreichbar“. Jeweils mit [Erneut versuchen].
  - Entzogen: „Zugang wurde entzogen – neu koppeln“.

## Review Focus

- **Adresse mit Tippfehler oder ohne Manager dahinter** (404/HTML statt JSON) → „nicht erreichbar“, kein Absturz, das Handy bekommt eine Fehlerseite statt einer leeren Antwort (Task 1, 3).
- **Bildschirm verlassen während des Wartens** → die Warteschleife endet. Kein Login im Hintergrund, kein Poll nach dem Verlassen (Task 4).
- **`slow_down` mehrfach hintereinander** → Intervall wächst jedes Mal um 5 s, nie unter dem Start-Intervall (Task 1).
- **Handy schickt „IPTV Manager“ zweimal** (Doppelklick) → nur eine laufende Kopplung, die zweite Anfrage bekommt dieselbe Weiterleitung (Task 3).
- **Gespeicherte Konten aus älteren Versionen** (ohne Markierung „gekoppelt“) laden unverändert (Task 2).

---

### Task 1: JSON-POST und `ManagerPairing`

**Files:**
- Modify: `shared/src/commonMain/kotlin/de/vincentsberger/iptvplayer/shared/data/Platform.kt` (`HttpSource.postJson`, `expect suspend fun httpPostJson`), `Platform.android.kt`, `Platform.desktop.kt`, `Platform.ios.kt`, `testing/src/commonMain/kotlin/de/vincentsberger/iptvplayer/shared/testing/Fakes.kt` (`FakeHttp` mit `poster`)
- Create: `shared/src/commonMain/kotlin/de/vincentsberger/iptvplayer/shared/pairing/ManagerPairing.kt`
- Test: `shared/src/commonTest/kotlin/de/vincentsberger/iptvplayer/shared/pairing/ManagerPairingTest.kt`

**Interfaces:**
- Produces:
  - `data class HttpReply(val status: Int, val body: String)`
  - `HttpSource.postJson(url: String, json: String): HttpReply` (Statuscodes ≥ 400 werfen **nicht**, nur Netzfehler werfen `TvException` wie bei GET)
  - `FakeHttp(responder, poster: (url: String, json: String) -> HttpReply = { _, _ -> HttpReply(404, "") })` mit `posts: List<Pair<String, String>>`
  - `object ManagerPairing`:
    - `normalizeBaseUrl(raw: String): String?` (null bei ungültig)
    - `suspend fun start(http: HttpSource, baseUrl: String, deviceName: String): PairStart`
    - `suspend fun poll(http: HttpSource, baseUrl: String, deviceCode: String): PollResult`
    - `suspend fun awaitApproval(http: HttpSource, baseUrl: String, start: PairStart, wait: suspend (Long) -> Unit = ::delay, now: () -> Long = { Clock.System.now().toEpochMilliseconds() }): PollResult`
  - `data class PairStart(val deviceCode: String, val userCode: String, val verificationUri: String, val verificationUriComplete: String, val intervalSec: Int, val expiresInSec: Int)`
  - `sealed interface PollResult { Pending; SlowDown; Denied; Expired; data class Approved(val account: Account.Xtream) }` (Pending und SlowDown nur aus `poll`, nie aus `awaitApproval`)
  - `class PairingException(message: String) : Exception(message)` für „nicht erreichbar“ und „zu viele Versuche“ (429)

- [ ] **Step 1: Failing tests** `ManagerPairingTest` (kotlin.test, `runTest`, `FakeHttp` mit `poster`):
  - `normalizesAddresses`: `"tv.example.de/"` → `"https://tv.example.de"`, `"http://10.0.0.5:3000/link?x"` → `"http://10.0.0.5:3000"`, `"ftp://x"` → null, `""` → null
  - `startPostsDeviceNameAndParsesTheAnswer`: Post an `https://tv.example.de/api/pair/start` mit `{"deviceName":"Fire TV"}`
  - `startOnHtmlOr404SaysUnreachable` (Review Focus): `PairingException` mit „nicht erreichbar“
  - `pollMapsRfcErrors`: 400 `authorization_pending`/`slow_down`/`access_denied`/`expired_token` → `Pending`/`SlowDown`/`Denied`/`Expired`
  - `approvedPollBecomesAnXtreamAccount`: `Account.Xtream(server = serverUrl, username, password)`
  - `awaitApprovalHonoursIntervalAndSlowDown` (Review Focus): Antworten `pending, slow_down, slow_down, approved` → aufgezeichnete Wartezeiten `[5000, 10000, 15000]`
  - `awaitApprovalStopsAfterExpiry`: `now` läuft über `expiresIn` → `Expired` ohne weiteren Poll
- [ ] **Step 2:** `./gradlew :shared:desktopTest --tests '*ManagerPairingTest*'` → FAIL
- [ ] **Step 3:** Implementieren (OkHttp: `RequestBody` mit `application/json`, NSURLSession: `HTTPMethod = POST`). JSON mit `buildJsonObject` schreiben, Antworten mit `parseJson` und `JsonObject.str` lesen.
- [ ] **Step 4:** `./gradlew :shared:desktopTest` → grün. Compile-Check aller Plattformen (Befehl aus `CLAUDE.md`) → grün.
- [ ] **Step 5: Commit** `git commit -m "Add device-code pairing with the IPTV Manager"`

### Task 2: Gekoppelte Konten markieren, Entzug erkennen

**Files:**
- Modify: `shared/…/data/Storage.kt` (`SavedAccount.paired: Boolean = false`, Lesen/Schreiben, fehlt das Feld → false), `shared/…/AppState.kt` (`login(account, name, paired = false)`), die Stelle, an der ein Login-Fehler des aktiven Kontos in eine Meldung übersetzt wird (`TvException`/`HttpErrors`)
- Test: `shared/src/commonTest/…/StorageTest.kt` (bzw. vorhandene Storage-Tests), `AppStateTest.kt`

**Interfaces:**
- Produces: `AppState.login(account: Account, name: String? = null, paired: Boolean = false)`. Schlägt die Anmeldung eines gespeicherten Kontos mit `paired = true` mit einem Auth-Fehler fehl (Xtream `auth: 0` bzw. 401), lautet die Meldung „Zugang wurde entzogen – neu koppeln“.

- [ ] **Step 1: Failing tests**:
  - `pairedFlagRoundTrips` und `accountsWithoutPairedFlagLoadAsNotPaired` (Review Focus: gespeichertes JSON ohne Feld)
  - `AppStateTest.revokedPairedAccountSaysReconnect`: gekoppeltes Konto, `FakeHttp` antwortet beim Login mit `{"user_info":{"auth":0}}` → Fehlermeldung wie oben
- [ ] **Step 2:** → FAIL
- [ ] **Step 3:** Implementieren
- [ ] **Step 4:** `./gradlew :shared:desktopTest :desktopApp:test` → grün
- [ ] **Step 5: Commit** `git commit -m "Remember paired accounts and explain a revoked access"`

### Task 3: Handy-Formular und Weiterleitung

**Files:**
- Modify: `shared/…/PhoneLogin.kt`, `androidApp/…/PhoneLoginServer.kt`
- Test: `shared/src/commonTest/…/PhoneLoginTest.kt`

**Interfaces:**
- Consumes: `ManagerPairing.normalizeBaseUrl` (Task 1)
- Produces:
  - `PhoneLogin.Result.PairWithManager(baseUrl: String)` (aus `type=manager`, Feld `address`). Ungültige Adresse → `Invalid("Bitte die Adresse des IPTV Managers eingeben, z. B. tv.example.de")`.
  - `formPage`: dritte Auswahl „IPTV Manager“ mit nur einem Feld „Adresse“, `show()` kennt drei Formulare
  - `PhoneLogin.unreachablePage(address: String)`: Fehlerseite „IPTV Manager unter … nicht erreichbar“ mit Link zurück zum Formular
  - `PhoneLoginServer(onAccount: (Account) -> Unit, onPair: suspend (baseUrl: String) -> String?)`. `onPair` liefert `verificationUriComplete` oder null. Der Server antwortet mit `302 Location: <url>` bzw. mit der Fehlerseite. Eine zweite Anfrage, während eine Kopplung läuft, bekommt dieselbe URL (Review Focus: einmal starten, Ergebnis merken).
  - `respond()` kann Zusatz-Header (für `Location`) und den passenden Status-Text („Found“).

- [ ] **Step 1: Failing tests** `PhoneLoginTest`:
  - `managerOptionGivesPairWithManager`: `type=manager&address=tv.example.de` → `PairWithManager("https://tv.example.de")`
  - `managerOptionWithoutAddressAsksForIt`
  - `formPageOffersTheManagerOption`: Seite enthält `value="manager"` und das Feld `address`
  - `unreachablePageEscapesTheAddress`
- [ ] **Step 2:** → FAIL
- [ ] **Step 3:** Implementieren. `PhoneLoginServer`: Zweig für `PairWithManager` (dazu ein kleiner Unit-Test der Antwortzeile, falls die Antwort-Erzeugung als reine Funktion herausgelöst wird).
- [ ] **Step 4:** `./gradlew :shared:desktopTest` und `:androidApp:compileDebugKotlin` → grün
- [ ] **Step 5: Commit** `git commit -m "Let the phone form start a manager pairing and redirect to it"`

### Task 4: Kopplung in den Oberflächen (TV, PC, iPhone)

**Files:**
- Create: `shared/…/pairing/PairingSession.kt` (Zustandsmaschine für die Oberflächen)
- Modify: `androidApp/…/ui/LoginScreen.kt`, `androidApp/…/MainActivity.kt` (`onLogin` mit Name und `paired`), `desktopApp/…/ui/LoginScreen.kt`, `desktopApp/…/ScreenLayers.kt`, `iosUi/…/ui/LoginScreen.kt`
- Test: `shared/src/commonTest/…/pairing/PairingSessionTest.kt`, `desktopApp/src/test/…/ui/LoginScreenTest.kt`

**Interfaces:**
- Consumes: Task 1–3
- Produces:
  - `class PairingSession(http: HttpSource, scope: CoroutineScope, deviceName: String, onApproved: suspend (Account.Xtream, name: String) -> Unit)` mit `state: StateFlow<PairingUiState>`, `start(baseUrl)`, `retry()`, `cancel()`
  - `sealed interface PairingUiState { Idle; Starting; Waiting(userCode, verificationUri); Failed(message, canRetry = true); Done }`
  - `start(baseUrl)` während `Starting`/`Waiting` mit gleicher Adresse → nichts Neues. Liefert für den Handy-Server die laufende `verificationUriComplete` (`suspend fun begin(baseUrl): String?`).
  - `cancel()` beendet die Warteschleife sofort. Danach kein `poll` mehr (Review Focus).
  - TV: Handy-QR wie bisher. Wählt das Handy „IPTV Manager“, wechselt der TV in die Kopplungsanzeige. Dritter Modus-Knopf „IPTV Manager“: Adressfeld + [Koppeln] (Rückfallebene).
  - PC und iPhone: dritter Modus „IPTV Manager“ (SegmentedButton bzw. `Segmented`) mit Adressfeld und Kopplungsanzeige
  - Erfolg: `login(account, "IPTV Manager · <Gerätename>", paired = true)`

- [ ] **Step 1: Failing tests**:
  - `PairingSessionTest.happyPathEndsInDoneAndLogsIn`
  - `PairingSessionTest.cancelStopsPolling` (Review Focus): nach `cancel()` keine weiteren Posts in `FakeHttp.posts`
  - `PairingSessionTest.secondBeginReturnsTheSameUrl` (Review Focus Doppelklick)
  - `PairingSessionTest.deniedAndExpiredOfferRetry`
  - `desktopApp LoginScreenTest.managerModeShowsCodeAndAddress`: Modus „IPTV Manager“, Adresse eingeben, [Koppeln] → Code `K7M-3XQ` und Adresse sichtbar
- [ ] **Step 2:** → FAIL
- [ ] **Step 3:** Implementieren
- [ ] **Step 4:** `./gradlew :shared:desktopTest :desktopApp:test`, Compile-Check aller Plattformen, `./gradlew detekt` → grün. Einmal am Ende `./gradlew :androidApp:connectedDebugAndroidTest` (Emulator), Ergebnis lesen.
- [ ] **Step 5:** Rauchtest gegen einen lokalen Manager (Plan C1, `next start` + Demo-Anbieter): Desktop-App, Modus „IPTV Manager“, Adresse `http://localhost:3100` → Code erscheint → im Browser `/link` bestätigen → App meldet sich an und zeigt den Katalog. Danach Gerät im Manager sperren → App meldet „Zugang wurde entzogen – neu koppeln“.
- [ ] **Step 6:** `docs/PLATTFORMEN.md`: neue Zeile „Kopplung mit IPTV Manager“ (TV ✅ · PC 🟡 · iPhone 🟡, Notiz „PC/iPhone: Adresse eintippen“). `docs/ROADMAP.md`: Punkt „Zusammenspiel mit dem IPTV Manager“ auf die erledigte Kopplung kürzen (Sync bleibt offen). `docs/ideen/2026-11-27-manager-schnittstelle.md`: Abschnitt „Umsetzung: Kopplung per Code“ mit Verweis auf diesen Plan.
- [ ] **Step 7: Commit** `git commit -m "Pair with an IPTV Manager from TV, PC and iPhone"`
