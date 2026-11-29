# Statistik: tatsächlicher Stream-Server – Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Die Statistik (TV, PC) zeigt den Server, der den Stream nach allen Weiterleitungen tatsächlich liefert.

**Architecture:** Engines melden die tatsächliche Adresse in `EngineStats.deliveredUrl`; `StatsSampler` leitet daraus `server` und `redirectedFrom` ab (nur `host:port`).

**Tech Stack:** Kotlin MP, Media3 `TransferListener`, vlcj `NativeLog`.

**Spec:** `docs/superpowers/specs/2026-11-29-stats-real-host-design.md`

## Global Constraints

- Anzeige nur über `hostAndPort` – nie Pfad, Query, Zugangsdaten.
- Text exakt: `weitergeleitet von <host:port>`.
- Keine zusätzliche Netzwerkanfrage.
- iosUi muss weiter kompilieren (shared ändert sich).

## Review Focus

- HLS: Manifest vom Anbieter, Segmente vom CDN → „Server“ = Segment-Host → Test Task 2 (zwei Übertragungen, letzte gewinnt).
- Quellenwechsel/neuer Titel: alter Host darf nicht stehen bleiben → Tests Task 2 (`reset`) und Task 3 (`play` setzt zurück).
- Weiterleitung auf denselben Host (anderer Pfad) → keine Weiterleitungszeile → Test Task 1.
- Lokale Datei (Downloads, `file://`) → wie heute „Datei auf dem Gerät“, keine Weiterleitungszeile → Test Task 1.

---

### Task 1: shared – `deliveredUrl`, `redirectedFrom`, Anzeigetext

**Files:** `shared/…/player/stats/EngineStats.kt`, `PlaybackStats.kt`, `StatsText.kt`; Test `shared/src/commonTest/…/player/stats/` (neue Datei `RedirectedServerTest.kt`)

**Interfaces – Produces:** `EngineStats.deliveredUrl: String? = null`; `PlaybackStats.redirectedFrom: String? = null`; `fun redirectNote(s: PlaybackStats): String?` (StatsText.kt).

- [ ] Test: `StatsSampler().sample(EngineStats(deliveredUrl = "http://edge7.cdn.net/s/tok123/1.ts"), pulse, ctx(url = "http://portal.tv:8080/live/u/p/1.ts"))` → `server == "edge7.cdn.net"`, `redirectedFrom == "portal.tv:8080"`, `redirectNote == "weitergeleitet von portal.tv:8080"`, kein `tok123`/`u`/`p` in beiden Texten. Ohne `deliveredUrl` → `server == "portal.tv:8080"`, `redirectedFrom == null`. Gleicher Host → `null`. `file://` → `"Datei auf dem Gerät"`, `null`.
- [ ] RED: `./gradlew :shared:desktopTest --tests '*RedirectedServerTest*'`
- [ ] Umsetzen, GREEN, Commit `Show the server that actually delivers the stream in stats`.

### Task 2: TV – `TransferCounter.lastUri`, Anzeige

**Files:** `androidApp/…/ui/TransferCounter.kt`, `ExoPlaybackEngine.kt:77`, `StatsOverlay.kt:112`; Test `androidApp/src/androidTest/…/TransferCounterTest.kt`

- [ ] Tests: `onTransferStart` mit Netzwerk-Quelle → `lastUri` = `source.uri`; zwei Starts → letzte gewinnt; Cache (`isNetwork = false`) ändert nichts; `reset()` → `null`.
- [ ] Umsetzen: `@Volatile var lastUri: String?` gesetzt in `onTransferStart` (nur `isNetwork`), `reset` leert; `EngineStats(deliveredUrl = bytes.lastUri)`; Overlay zeigt `redirectNote` als zweite Zeile unter „Server“.
- [ ] Kompilieren; Emulator-Lauf in Task 4. Commit `TV: report the delivering server to stats`.

### Task 3: PC – VLC-Protokoll auslesen, Anzeige

**Files:** `desktopApp/…/player/VlcPlayer.kt`, neue `desktopApp/…/player/VlcRedirect.kt`, `desktopApp/…/ui/StatsOverlay.kt`; Test `desktopApp/src/test/…/player/VlcRedirectTest.kt`

- [ ] Test `redirectTarget(message: String): String?`: `"redirecting to: http://a/b"` → `"http://a/b"`; andere Meldungen → `null`; Leerzeichen am Ende getrimmt.
- [ ] Umsetzen: `NativeLog` der Factory (Stufe DEBUG) abonnieren, bei Treffer `@Volatile deliveredUrl` setzen; `play()` setzt auf `null`; `refreshStats` gibt ihn in `EngineStats` mit; `release()` gibt das Log frei. Overlay wie TV.
- [ ] Am echten VLC prüfen (lokaler Weiterleitungs-Server), dass die Zeile trotz `--quiet` ankommt.
- [ ] Commit `Desktop: report the delivering server from the VLC log`.

### Task 4: Doku und Gesamtprüfung

- [ ] `docs/PLATTFORMEN.md` Zeile zur Statistik ergänzen; Spec-Stand `umgesetzt`.
- [ ] `./gradlew :shared:desktopTest :desktopApp:test detekt` + Kompilieren aller Oberflächen inkl. iOS + `connectedDebugAndroidTest`.
- [ ] Commit `Document delivering server in stats`.
