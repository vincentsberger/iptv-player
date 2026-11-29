# Sparsames Laden – Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Filme und Serien laden auf TV und PC geglättet (kleinere Puffer) und auf Wunsch mit einer Obergrenze von 10/20/30 Mbit/s – Live TV bleibt unberührt.

**Architecture:** Reine Drossel-Logik (`TokenBucket`) und die Einstellung in `shared`. TV: kleinerer `DefaultLoadControl` und ein drosselnder `DataSource`-Wrapper für Player und Downloads. PC: kleinerer VLC-Prefetch und – nur bei aktiver Grenze und Film/Serie – ein lokaler Zwischenserver, der gedrosselt weiterreicht.

**Tech Stack:** Kotlin MP, Media3/ExoPlayer + OkHttp (TV), vlcj + JDK `HttpServer`/`HttpClient` (PC), Compose (beide).

**Spec:** `docs/superpowers/specs/2026-11-29-bandwidth-design.md`

## Global Constraints

- Bezeichner englisch, Kommentare deutsch, Zeilen ≤ 160; Commits englisch **ohne** Co-Authored-By; Branch `feat/bandwidth-limit` (existiert).
- Grenzen: Aus (Standard) / 10 / 20 / 30 Mbit/s, **je Gerät** (Schlüssel ohne Konto/Profil, wie `pauseDl`). 1 Mbit/s = 1 000 000 Bit/s.
- Gedrosselt: Filme, Serien, „Sendung verpasst“ (`Section.MOVIES`/`SERIES`, auch `catchup = true`), Downloads. **Nie** Live (`Section.LIVE`). Wiedergabe aus heruntergeladenen Dateien nie.
- Ein Topf je Gerät; Wiedergabe hat Vorrang vor Downloads.
- Hinweistext der Einstellung exakt: „Gilt für Filme, Serien und Downloads. Liegt die Grenze unter der Bitrate eines Films, ruckelt er.“
- TV-Puffer: `DefaultLoadControl` min = max = **25 000 ms**, Start 2 500 ms, nach Hänger 5 000 ms. PC: `:prefetch-buffer-size=4096` bei Film/Serie.
- Statistik bei aktiver Grenze und nicht-Live: Zeile „gedrosselt auf X Mbit/s“.
- Schnelle Läufe: `./gradlew :shared:desktopTest :desktopApp:test`; TV-UI-Tests nur einzelne Klassen, Gesamtsuite einmal am Ende.

## Review Focus

- **Grenze während der Wiedergabe ändern:** wirkt sofort (kein Neustart), auch von Aus auf an und zurück. → Test `rateChangeTakesEffectImmediately` (Task 1), Handprobe Task 5.
- **Live trotz aktiver Grenze:** nie gedrosselt, am PC nie über den Zwischenserver. → Test `liveNeverUsesProxy` (Task 4), TV `livePlaybackIsNotThrottled` (Task 3).
- **Spulen bei aktiver Grenze am PC:** `Range` kommt durch den Zwischenserver an (206 + `Content-Range`). → Test `forwardsRange` (Task 4).
- **Anbieter leitet weiter (302 auf CDN):** Zwischenserver folgt. → Test `followsRedirects` (Task 4).
- **Film + Download gleichzeitig:** Film bekommt Vorrang. → Test `downloadWaitsWhilePlaybackIsWaiting` (Task 1).

---

### Task 1: `TokenBucket` und Einstellung in `shared`

**Files:**
- Create: `shared/src/commonMain/kotlin/de/vincentsberger/iptvplayer/shared/net/TokenBucket.kt`
- Modify: `shared/src/commonMain/kotlin/de/vincentsberger/iptvplayer/shared/data/Storage.kt` (neben `pauseDownloadsWhilePlaying`, ~Zeile 311), `shared/src/commonMain/kotlin/de/vincentsberger/iptvplayer/shared/state/SettingsStore.kt` (Interface + Impl, wie `pauseDownloadsWhilePlaying`), `shared/src/commonMain/kotlin/de/vincentsberger/iptvplayer/shared/player/stats/StatsText.kt`
- Test: `shared/src/commonTest/kotlin/de/vincentsberger/iptvplayer/shared/net/TokenBucketTest.kt`, Ergänzung im vorhandenen Settings-Test (`grep -l pauseDownloadsWhilePlaying shared/src/commonTest -r`), `…/stats/StatsTextTest.kt` falls vorhanden, sonst neu

**Interfaces:**
- Produces:
  ```kotlin
  /** Nicht threadsicher – Aufrufer synchronisieren. Zeit in ms (monoton, injiziert). */
  class TokenBucket {
      enum class Priority { PLAYBACK, DOWNLOAD }
      data class Grant(val waitMs: Long, val booked: Boolean)
      var limitBps: Long                       // 0 = aus; Setzen löscht Schulden/Guthaben (wirkt sofort)
      fun reserve(bytes: Int, priority: Priority, nowMs: Long): Grant
  }
  val BANDWIDTH_LIMITS_MBPS: List<Int> = listOf(0, 10, 20, 30)
  // Storage: var bandwidthLimitMbps: Int  (Schlüssel "bwLimit", Standard 0, nur Werte aus BANDWIDTH_LIMITS_MBPS)
  // SettingsStore: var bandwidthLimitMbps: Int (Compose-State wie pauseDownloadsWhilePlaying)
  fun throttleLine(limitMbps: Int, live: Boolean): String?   // „gedrosselt auf 10 Mbit/s“ oder null (aus / Live)
  ```
  Regeln: Guthaben höchstens `limitBps × 0,25 s` (Burst). `PLAYBACK` bucht immer (Guthaben darf negativ werden; `waitMs = Schuld / Rate`). `DOWNLOAD`: musste in der letzten **1 000 ms** ein `PLAYBACK`-Aufruf warten → `Grant(200, booked = false)` (Aufrufer fragt nach dem Warten erneut), sonst buchen wie `PLAYBACK`. `limitBps == 0` → `Grant(0, true)`.

- [ ] **Step 1: Failing tests** `TokenBucketTest`: `offMeansNoWait`; `burstPassesWithoutWait` (8 Mbit/s, 250 000 Byte bei t=0 → `waitMs == 0`); `rateIsKept` (8 Mbit/s, 10 × 1 000 000 Byte im selben Moment → letzte Wartezeit ≈ 10 s ± 0,3 s); `refillsOverTime` (Schuld abgebaut nach passender Zeit); `rateChangeTakesEffectImmediately` (Schuld bei 1 Mbit/s, `limitBps = 30 Mbit/s` → nächste Reservierung kleiner Menge ohne Wartezeit); `downloadWaitsWhilePlaybackIsWaiting` (Playback mit Wartezeit bei t=0 → Download bei t=500 `booked == false`, bei t=1 600 `booked == true`). Settings: `bandwidthLimitDefaultsToOffAndPersists` (Standard 0; 20 setzen → neue Instanz auf gleichem `InMemoryKeyValueStore` liest 20; Wert 15 wird ignoriert/auf 0). `throttleLine(10, false) == "gedrosselt auf 10 Mbit/s"`, `throttleLine(0, false) == null`, `throttleLine(10, true) == null`.
- [ ] **Step 2:** `./gradlew :shared:desktopTest` → FAIL (fehlende Symbole).
- [ ] **Step 3:** Implementieren.
- [ ] **Step 4:** `./gradlew :shared:desktopTest` → PASS.
- [ ] **Step 5: Commit** `Add a token bucket and the bandwidth limit setting`

### Task 2: TV – kleinerer Puffer und Drossel im Datenweg

**Files:**
- Create: `androidApp/src/main/java/de/vincentsberger/iptvplayer/app/download/Bandwidth.kt`, `androidApp/src/main/java/de/vincentsberger/iptvplayer/app/download/ThrottledDataSource.kt`
- Modify: `androidApp/src/main/java/de/vincentsberger/iptvplayer/app/download/Downloads.kt:54-58, 154-159`, `androidApp/src/main/java/de/vincentsberger/iptvplayer/app/ui/PlayerScreen.kt:105-114` (`buildPlayer`) und die Stelle `LaunchedEffect(item.url)` (~Zeile 246), `androidApp/src/main/java/de/vincentsberger/iptvplayer/app/MainActivity.kt` (Grenze anwenden)
- Test: `androidApp/src/androidTest/java/de/vincentsberger/iptvplayer/app/ThrottledDataSourceTest.kt`

**Interfaces:**
- Consumes: `TokenBucket`, `TokenBucket.Priority` (Task 1), `vm.bandwidthLimitMbps`.
- Produces:
  ```kotlin
  object Bandwidth {
      @Volatile var throttlePlayback: Boolean          // vom Player je Eintrag gesetzt: section != LIVE
      fun setLimitMbps(mbps: Int)                      // synchronisiert auf TokenBucket.limitBps
      fun await(bytes: Int, priority: TokenBucket.Priority)  // blockiert den Lese-Thread (Thread.sleep), Schleife bei booked == false
      internal var clock: () -> Long                    // SystemClock.elapsedRealtime, im Test ersetzbar
  }
  class ThrottledDataSource(upstream: DataSource, priority: () -> TokenBucket.Priority?) : DataSource
  class ThrottledDataSource.Factory(upstream: DataSource.Factory, priority: () -> TokenBucket.Priority?) : DataSource.Factory
  ```
  `read()` liest vom Upstream und ruft danach `Bandwidth.await(n, p)`, wenn `priority()` nicht null ist; alle übrigen Methoden reichen durch (inkl. `addTransferListener`, `getUri`, `getResponseHeaders`).

- [ ] **Step 1: Failing tests** `ThrottledDataSourceTest` (Upstream: `ByteArrayDataSource` mit 1 MB): `passesBytesUnchanged` (gelesene Bytes == Quelle); `noPriorityMeansNoWait` (Grenze 1 Mbit/s, Priorität null → 1 MB in < 300 ms); `throttlesWithPriority` (Grenze 8 Mbit/s, PLAYBACK → 1 MB dauert ≥ 0,7 s); `livePlaybackIsNotThrottled` (Priorität-Lambda wie im Player: `{ if (Bandwidth.throttlePlayback) PLAYBACK else null }`, `throttlePlayback = false` → < 300 ms). Nach jedem Test `Bandwidth.setLimitMbps(0)`.
- [ ] **Step 2:** `./gradlew :androidApp:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=de.vincentsberger.iptvplayer.app.ThrottledDataSourceTest` → FAIL (vorher `adb uninstall de.vincentsberger.iptvplayer`).
- [ ] **Step 3:** Implementieren. Verdrahtung: Downloads-Manager bekommt `ThrottledDataSource.Factory(http) { DOWNLOAD }`; `playerDataSource` legt den Wrapper um den Upstream (`DefaultDataSource.Factory(context, http)`), **nicht** um den `CacheDataSource` (heruntergeladene Dateien bleiben ungedrosselt): `{ if (Bandwidth.throttlePlayback) PLAYBACK else null }`. `buildPlayer`: `.setLoadControl(DefaultLoadControl.Builder().setBufferDurationsMs(25_000, 25_000, 2_500, 5_000).build())`. PlayerScreen: `Bandwidth.throttlePlayback = item.section != Section.LIVE` im vorhandenen `LaunchedEffect(item.url)`. MainActivity: `LaunchedEffect(vm.bandwidthLimitMbps) { Bandwidth.setLimitMbps(vm.bandwidthLimitMbps) }`.
- [ ] **Step 4:** Testklasse erneut → PASS; `./gradlew :androidApp:compileDebugKotlin :androidApp:compileDebugAndroidTestKotlin` → BUILD SUCCESSFUL.
- [ ] **Step 5: Commit** `Throttle TV playback and downloads and shrink the player buffer`

### Task 3: TV – Einstellung und Statistik

**Files:**
- Modify: `androidApp/src/main/java/de/vincentsberger/iptvplayer/app/ui/BrowseScreens.kt` (`ComfortSettings`, Abschnitt „Wiedergabe“, ~Zeile 479), `androidApp/src/main/java/de/vincentsberger/iptvplayer/app/ui/StatsOverlay.kt` (~Zeile 99, unter „Datenrate“)
- Test: `androidApp/src/androidTest/java/de/vincentsberger/iptvplayer/app/BandwidthSettingsTest.kt`, Ergänzung `StatsLayerTest.kt`

**Interfaces:**
- Consumes: `vm.bandwidthLimitMbps`, `BANDWIDTH_LIMITS_MBPS`, `throttleLine` (Task 1).

- [ ] **Step 1: Failing tests:** `cyclesThroughLimits` (Knopf `setting:bandwidth` viermal `select()` → `vm.bandwidthLimitMbps` 10, 20, 30, 0; Text zeigt „Aus“ bzw. „10 Mbit/s“); `showsHint` (exakter Hinweistext sichtbar). `StatsLayerTest`: bei Grenze 10 und Film-Eintrag Text „gedrosselt auf 10 Mbit/s“, bei Live nicht.
- [ ] **Step 2:** Einzelne Klassen auf dem Emulator → FAIL.
- [ ] **Step 3:** Einstellung als ein `TvButton` mit wechselndem Text „Bandbreite begrenzen: Aus“ / „…: 10 Mbit/s“ (OK schaltet zum nächsten Wert, wie die bestehenden Auswahl-Knöpfe), darunter der Hinweis in `Muted`. Statistik: Zeile mit `throttleLine(vm.bandwidthLimitMbps, item.section == Section.LIVE)`, nur wenn nicht null.
- [ ] **Step 4:** Klassen erneut → PASS.
- [ ] **Step 5: Commit** `Add the bandwidth limit to the TV settings and stats`

### Task 4: PC – Prefetch, Zwischenserver, Einstellung, Statistik

**Files:**
- Create: `desktopApp/src/main/kotlin/de/vincentsberger/iptvplayer/desktop/player/ThrottlingProxy.kt`, `desktopApp/src/main/kotlin/de/vincentsberger/iptvplayer/desktop/player/Bandwidth.kt`
- Modify: `desktopApp/src/main/kotlin/de/vincentsberger/iptvplayer/desktop/player/VlcPlayer.kt:306-335` (`play(item, …)` reicht `item.section` bis `startMedia` durch), `desktopApp/src/main/kotlin/de/vincentsberger/iptvplayer/desktop/Main.kt` (Grenze anwenden, Proxy beim Beenden stoppen), `desktopApp/src/main/kotlin/de/vincentsberger/iptvplayer/desktop/ui/HomeScreen.kt:1262-1273` (`PlaybackSettings`), `desktopApp/src/main/kotlin/de/vincentsberger/iptvplayer/desktop/ui/StatsOverlay.kt:~115`
- Test: `desktopApp/src/test/kotlin/de/vincentsberger/iptvplayer/desktop/player/ThrottlingProxyTest.kt`, `…/player/VlcSourceTest.kt`

**Interfaces:**
- Consumes: `TokenBucket` (Task 1), `app.bandwidthLimitMbps`, `throttleLine`.
- Produces:
  ```kotlin
  object Bandwidth { fun setLimitMbps(mbps: Int); val limitMbps: Int; fun await(bytes: Int) }   // PC: nur PLAYBACK, synchronisiert, Thread.sleep
  class ThrottlingProxy(userAgent: String, await: (Int) -> Unit) {
      fun start(): Int                       // bindet 127.0.0.1:0, gibt den Port zurück
      fun urlFor(original: String): String   // http://127.0.0.1:<port>/s?u=<URL-codiert>
      fun stop()
  }
  /** Was VLC bekommt: URL (direkt oder über den Proxy) und Medien-Optionen – reine Funktion. */
  internal fun vlcSource(url: String, section: Section, limitMbps: Int, startMs: Long, viaProxy: (String) -> String): Pair<String, List<String>>
  ```
  `vlcSource`: immer `:http-user-agent`, `:network-caching=1500`, `:http-reconnect`, ggf. `:start-time`; bei `section != LIVE` zusätzlich `:prefetch-buffer-size=4096`; URL über `viaProxy` nur bei `limitMbps > 0 && section != LIVE`.
  Proxy: JDK `com.sun.net.httpserver.HttpServer` + `java.net.http.HttpClient` (`followRedirects(NORMAL)`); reicht `Range` und User-Agent weiter, gibt Status sowie `Content-Type`, `Content-Length`, `Content-Range`, `Accept-Ranges` zurück, kopiert in 16-KiB-Stücken mit `await(n)` danach; Schreibfehler zum Client → Upstream-Body schließen. Proxy wird beim ersten Bedarf gestartet und bleibt bis zum App-Ende.

- [ ] **Step 1: Failing tests** `VlcSourceTest`: `liveNeverUsesProxy` (LIVE, Grenze 10 → Original-URL, kein Prefetch-Eintrag); `movieWithLimitUsesProxyAndPrefetch`; `movieWithoutLimitIsDirectButSmallPrefetch`. `ThrottlingProxyTest` (Ursprung: lokaler `HttpServer` mit 2 MB, `Range`-fähig, und `/redirect` → 302): `passesBytesUnchanged`; `forwardsRange` (`Range: bytes=100-199` → 206, `Content-Range: bytes 100-199/…`, 100 Byte); `followsRedirects`; `throttles` (`await` aus einem `TokenBucket` mit 8 Mbit/s → 2 MB dauern ≥ 1,5 s); `clientAbortClosesUpstream` (Client liest 64 KiB und schließt → Ursprung meldet Abbruch binnen 2 s).
- [ ] **Step 2:** `./gradlew :desktopApp:test --tests '*VlcSourceTest*' --tests '*ThrottlingProxyTest*'` → FAIL.
- [ ] **Step 3:** Implementieren und verdrahten (`startMedia` nutzt `vlcSource`). Einstellung in `PlaybackSettings`: „Bandbreite begrenzen“ mit vier Wahlmöglichkeiten im vorhandenen Auswahl-Muster der PC-Einstellungen (wie die Farbthemen), darunter der exakte Hinweistext. Statistik: Zeile mit `throttleLine(…)`. Main: `LaunchedEffect(app.bandwidthLimitMbps) { Bandwidth.setLimitMbps(it) }`.
- [ ] **Step 4:** `./gradlew :desktopApp:test detekt` → BUILD SUCCESSFUL.
- [ ] **Step 5: Commit** `Throttle PC movies through a local proxy and shrink VLC prefetch`

### Task 5: Messen, Doku, Abschluss

**Files:** `docs/PLATTFORMEN.md` (Abschnitt „Player“: neue Zeile), `docs/superpowers/specs/2026-11-29-bandwidth-design.md` (Stand → umgesetzt)

- [ ] **Step 1: Messung von Hand** mit Demo-Server (`vod.mp4`): TV (Emulator) und PC, je Grenze Aus und 10 Mbit/s – Datenrate in der Statistik ablesen: nach Start/Spulen höchstens ~5 s volle Leitung, danach im Mittel ≤ 1,5 × Bitrate; mit Grenze ≤ 10 Mbit/s; Start < 3 s; Spulen geht; Live unverändert. Am PC prüfen, ob `:prefetch-buffer-size` bei HTTP wirkt (Datenrate mit/ohne). Ergebnisse als Tabelle für den PR notieren. Abweichende Werte im Rahmen der Spec anpassen und als Ruling festhalten. Braucht den User am Bildschirm (PC) – dann fragen.
- [ ] **Step 2:** `PLATTFORMEN.md`: Zeile „Bandbreite begrenzen, sparsames Puffern“ – TV ✅ · PC ✅ · iPhone ➖ (Notiz: „Filme, Serien, Downloads; Live nie · iPhone: AVPlayer regelt selbst“).
- [ ] **Step 3:** `./gradlew :shared:desktopTest :desktopApp:test detekt :androidApp:compileDebugKotlin :iosUi:compileKotlinIosSimulatorArm64` → BUILD SUCCESSFUL; danach einmal `./gradlew :androidApp:connectedDebugAndroidTest` → alle grün.
- [ ] **Step 4: Commit** `Document bandwidth-friendly loading`
