package de.vincentsberger.iptvplayer.desktop.ui

import de.vincentsberger.iptvplayer.shared.data.Section
import de.vincentsberger.iptvplayer.shared.player.stats.throttleLine
import de.vincentsberger.iptvplayer.desktop.download.LocalDownloads
import de.vincentsberger.iptvplayer.desktop.download.isDone
import de.vincentsberger.iptvplayer.desktop.LocalWindowRebuild
import de.vincentsberger.iptvplayer.shared.Screen
import de.vincentsberger.iptvplayer.desktop.player.useNativeVideo
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.ui.awt.SwingPanel
import de.vincentsberger.iptvplayer.shared.epgExcerpt
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.TooltipArea
import de.vincentsberger.iptvplayer.shared.mediaBadges
import de.vincentsberger.iptvplayer.shared.isPausedForInfo
import de.vincentsberger.iptvplayer.shared.PauseStage
import de.vincentsberger.iptvplayer.shared.PauseInfo
import de.vincentsberger.iptvplayer.shared.channelNumberOf
import androidx.compose.runtime.SideEffect

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CalendarViewWeek
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Forward30
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Insights
import de.vincentsberger.iptvplayer.shared.player.stats.ConnectionQuality
import androidx.compose.material.icons.rounded.Subtitles
import de.vincentsberger.iptvplayer.desktop.player.VlcTrack
import de.vincentsberger.iptvplayer.shared.data.Storage
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.DpOffset
import androidx.compose.foundation.TooltipPlacement
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.vincentsberger.iptvplayer.shared.AppState
import de.vincentsberger.iptvplayer.shared.data.Item
import de.vincentsberger.iptvplayer.desktop.player.VlcPlayer
import de.vincentsberger.iptvplayer.desktop.player.VlcSetup
import de.vincentsberger.iptvplayer.desktop.player.monotonicMs
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import de.vincentsberger.iptvplayer.shared.formatTime
import de.vincentsberger.iptvplayer.shared.player.PlaybackController
import de.vincentsberger.iptvplayer.shared.player.endsAt
import de.vincentsberger.iptvplayer.shared.player.seekMultiplier
import de.vincentsberger.iptvplayer.shared.epgProgress

@OptIn(ExperimentalComposeUiApi::class, ExperimentalFoundationApi::class)
@Composable
fun PlayerScreen(
    app: AppState,
    startItems: List<Item>,
    startIndex: Int,
    startPosition: Long,
    fullscreen: Boolean,
    onToggleFullscreen: () -> Unit,
    onBack: () -> Unit,
    onTitle: (String?) -> Unit = {},
) {
    if (!VlcSetup.available) {
        Column(Modifier.fillMaxSize().background(Bg), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Headline("Wiedergabe-Engine fehlt", 28.sp)
            Text("Installiere VLC (64-Bit) von videolan.org oder liefere die VLC-Dateien mit der App aus (siehe README).", color = Muted, modifier = Modifier.padding(top = 8.dp, bottom = 20.dp))
            PrimaryButton("Zurück", onClick = onBack)
        }
        return
    }

    // Gewählte Ton-/Untertitelsprache gilt auch für den nächsten Film oder Sender.
    // Natives Video (GPU) mit Bedienung im Overlay-Fenster; kompatibel, wenn eingestellt oder das System keine
    // durchsichtigen Fenster kann. Gilt je Wiedergabe – ein Wechsel in den Einstellungen greift beim nächsten Start.
    val downloads = LocalDownloads.current
    val native = remember { useNativeVideo(app.compatibleVideo) }
    val player = remember {
        VlcPlayer(native, downloads::localFile).apply { preferredAudio = app.audioLanguage; preferredSubtitles = app.subtitleLanguage; videoFit = app.videoFit }
    }
    // Playlist, Quellen, Zappen, Verlauf, Ziffernwahl, nächste Folge, Neuverbinden: gemeinsamer Ablauf (shared), hier nur Anzeige.
    val c = remember { PlaybackController(app, player, startItems, startIndex, startPosition, System::currentTimeMillis, ::monotonicMs) }
    val item = c.item
    // Fenstertitel folgt dem laufenden Sender/Film (auch beim Zappen), beim Verlassen wieder der App-Name.
    LaunchedEffect(item) { onTitle(item.name) }
    DisposableEffect(Unit) { onDispose { onTitle(null) } }
    // Viele Anbieter erlauben nur eine Verbindung: Solange etwas aus dem Netz läuft, ruhen die Downloads.
    LaunchedEffect(item.url, app.pauseDownloadsWhilePlaying) { downloads.setPaused(app.pauseDownloadsWhilePlaying && !downloads.isDone(item.url)) }
    DisposableEffect(Unit) { onDispose { downloads.setPaused(false) } }
    val pause = remember { PauseInfo(System::currentTimeMillis) }
    var volumeHover by remember { mutableStateOf(false) }
    /** Kurz eingeblendete Lautstärke nach dem Mausrad (Prozent) – null = nichts anzeigen. */
    var volumeToast by remember { mutableStateOf<Int?>(null) }
    /** Info-Abzeichen (Auflösung, Ton, Sprache, Untertitel) – solange die Leiste sichtbar ist, alle 2 s aktualisiert. */
    var badges by remember { mutableStateOf(emptyList<String>()) }
    /** Eingetippte Nummer, die es nicht gibt – kurz als Hinweis zeigen. */
    var notFound by remember { mutableStateOf<Int?>(null) }
    val isLive = c.isLive
    val isEpisodes = c.isEpisodes && c.items.size > 1
    val position = c.positionMs
    val duration = c.durationMs
    var seeking by remember { mutableStateOf<Float?>(null) }
    var volume by remember { mutableFloatStateOf(app.volume.toFloat()) }
    var muted by remember { mutableStateOf(false) }
    var activity by remember { mutableIntStateOf(0) }
    var showUi by remember { mutableStateOf(barVisibleAtStart(isLive)) }
    var clock by remember { mutableStateOf("") }
    /** „Fortgesetzt bei …“ nur, bis die Leiste das erste Mal wieder ausgeblendet wurde. */
    var resumeHint by remember(c.startedFromMs) { mutableStateOf(true) }
    val focus = remember { FocusRequester() }
    var tracksOpen by remember { mutableStateOf(false) }
    var statsOpen by remember { mutableStateOf(false) }
    // Programm-Raster (nur Live TV); Tasten steuert der Handler unten, weil das Overlay-Fenster keinen Tastaturfokus bekommt.
    var guide by remember { mutableStateOf<PlayerGuideState?>(null) }
    LaunchedEffect(isLive) { if (!isLive) guide = null }
    // Umschalten auf anderem Weg (Ziffern, L) schließt das Raster ebenfalls – wie nach Enter im Raster.
    LaunchedEffect(item.url) { guide = null }
    // Esc soll bei offenem Raster/Statistik auch im Vollbild hier ankommen (das Fenster fängt Esc sonst vorher ab).
    val keyboard = LocalKeyboard.current
    val overlayOpen = guide != null || statsOpen
    DisposableEffect(overlayOpen) {
        keyboard.playerOverlayOpen = overlayOpen
        onDispose { keyboard.playerOverlayOpen = false }
    }
    fun toggleGuide() { guide = if (guide == null && isLive) PlayerGuideState(app, item, app.liveCategory) else null }
    fun guideEffect(effect: GuideEffect) {
        when (effect) {
            is GuideEffect.Switch -> { guide = null; if (effect.list == c.items) c.switchTo(effect.index) else c.openList(effect.list, effect.index) }
            is GuideEffect.CatchUp -> { guide = null; app.playCatchup(effect.channel, effect.entry) }
            GuideEffect.Close -> guide = null
        }
    }
    // Abtastung nur, solange Anzeige oder Fenster sichtbar sind – sonst keine Abfrage.
    LaunchedEffect(app.showConnectionIndicator || statsOpen, c.items, c.index) { if (app.showConnectionIndicator || statsOpen) c.runStats() }
    // Nach dem Wechsel Vollbild ↔ Fenster den Tastaturfokus zurückholen, sonst reagiert der Player nicht mehr auf Tasten.
    LaunchedEffect(fullscreen) { delay(150); runCatching { focus.requestFocus() } }
    var videoFit by remember { mutableStateOf(app.videoFit) }
    var audioDelay by remember { mutableStateOf(app.audioDelayMs) }
    /** Wie oft eine Spultaste schon wiederholt wurde (gehalten) – für größere Sprünge. */
    var seekRepeat by remember { mutableStateOf(0) }

    fun poke() { activity++ }

    /** Lautstärke setzen (Mausrad, ↑↓, + −) und kurz anzeigen; hebt Stummschaltung auf. */
    fun changeVolume(to: Float) {
        volume = to; muted = false; player.volume = volume.toInt(); volumeToast = volume.toInt()
    }

    // Vollbild-Wechsel baut das Fenster neu auf: VLC vorher vom Canvas lösen, danach hängt es sich selbst wieder an.
    val rebuild = LocalWindowRebuild.current
    DisposableEffect(rebuild, player) {
        val release: () -> Unit = { player.beforeWindowRebuild() }
        rebuild?.add(release)
        onDispose { rebuild?.remove(release) }
    }

    DisposableEffect(Unit) {
        onDispose {
            // Noch nicht angewendetes Spul-Ziel zählt (z. B. Esc direkt nach ▶▶): „Weiterschauen“ beginnt dort.
            c.saveNow()
            app.volume = volume.toInt()
            player.release()
        }
    }

    // Live: Zapp-Karte statt der ganzen Leiste; Filme/Folgen: Leiste wie bisher (poke), Infos für die Pause-Info vorladen (im Controller).
    LaunchedEffect(c.items, c.index) {
        c.startCurrent()
        if (!c.isLive) poke()
    }
    // Eigener Effekt: Die Überwachung läuft schon, während startCurrent noch das EPG lädt.
    LaunchedEffect(c.items, c.index) { c.watch() }
    LaunchedEffect(c.items, c.index) { player.volume = if (muted) 0 else volume.toInt() }

    // Zapp-Karte: erstes Bild startet den Countdown, danach regelmäßig prüfen, ob sie ausblenden soll.
    // Radiosender haben kein Bild: dann zählt der Start der Wiedergabe.
    LaunchedEffect(c.items, c.index, player.hasPicture || player.playing) { if (player.hasPicture || player.playing) c.zap.onFirstFrame() }
    LaunchedEffect(c.zap.channel) { while (c.zap.channel != null) { delay(250); c.zap.tick() } }

    // Pause-Info: angehalten (nicht puffernd, ohne Fehler, mit Bild) → kompakt, nach 5 s ausführlich.
    val paused = player.hasPicture &&
        isPausedForInfo(isLive, player.playing, player.buffering, ended = player.finished, failed = player.failed || c.connectionLost)
    LaunchedEffect(paused) { if (paused) pause.onPaused() else pause.onResumed() }
    LaunchedEffect(pause.stage) { while (pause.stage == PauseStage.COMPACT) { delay(250); pause.tick() } }

    // Spulen mit Ziel: einmal springen, sobald keine Taste mehr kommt; beim Folgenwechsel verwerfen.
    LaunchedEffect(Unit) { c.seek.runCommits(c::seekTo) }
    LaunchedEffect(volumeToast) { if (volumeToast != null) { delay(1500); volumeToast = null } }
    // Leiste weg → kein Exit-Ereignis mehr; sonst wäre der Regler beim nächsten Einblenden schon offen.
    LaunchedEffect(showUi) { if (!showUi) volumeHover = false }
    LaunchedEffect(showUi, c.items, c.index) {
        while (showUi) {
            val audio = player.audioTracks().firstOrNull { it.selected }
            badges = mediaBadges(player.videoWidth, player.videoHeight, audio?.channels, audio?.language, player.subtitleTracks().any { it.selected })
            delay(2000)
        }
    }
    LaunchedEffect(notFound) { if (notFound != null) { delay(2000); notFound = null } }

    // Lautstärke anwenden, sobald VLC wirklich abspielt
    LaunchedEffect(player.playing) {
        if (player.playing) player.audioDelayMs = audioDelay
        if (player.playing) player.volume = if (muted) 0 else volume.toInt()
    }

    // Nächste Folge automatisch – mit 10-Sekunden-Countdown, abbrechbar, in den Einstellungen abschaltbar
    LaunchedEffect(player.finished, c.index, c.nextCancelled) { c.runAutoNext() }

    // Senderwahl per Ziffern: kurz nach der letzten Ziffer umschalten
    LaunchedEffect(c.numberInput.digits) { c.commitDigits { notFound = it } }

    LaunchedEffect(activity, tracksOpen) {
        // Erster Lauf beim Öffnen: Live startet ohne Leiste (Zapp-Karte), erst eine Bewegung/Taste zeigt sie.
        if (activity == 0 && !tracksOpen && !barVisibleAtStart(isLive)) return@LaunchedEffect
        showUi = true
        if (tracksOpen) return@LaunchedEffect // Menü offen: Steuerleiste nicht ausblenden
        delay(if (c.startedFromMs > 0 && resumeHint) 6000 else 3500)
        showUi = false
        resumeHint = false
    }

    LaunchedEffect(Unit) {
        runCatching { focus.requestFocus() }
        val fmt = SimpleDateFormat("HH:mm", Locale.GERMANY)
        c.runClock(onSleep = onBack) { clock = fmt.format(Date()); player.applyPreferencesIfPending() }
    }

    // Maus: im kompatiblen Modus auf dem Player selbst, nativ im Overlay-Fenster – das Videofenster darunter bekäme sie sonst.
    val pointerHandling = Modifier
        .onPointerEvent(PointerEventType.Move) { poke() }
        // Mausrad: Lautstärke (mit kurzer Anzeige), auch wenn die Leiste ausgeblendet ist.
        .onPointerEvent(PointerEventType.Scroll) { ev ->
            if (ev.changes.any { it.isConsumed }) return@onPointerEvent // Raster blättert selbst
            val dy = ev.changes.firstOrNull()?.scrollDelta?.y ?: 0f
            if (dy != 0f) changeVolume(wheelVolume(volume, dy))
        }
        // Zeiger verschwindet mit der Leiste (Bewegung zeigt beides wieder).
        .pointerHoverIcon(if (showUi || guide != null) PointerIcon.Default else HiddenCursor)
        // Klick pausiert, Doppelklick schaltet Vollbild – wie bei VLC und YouTube.
        .combinedClickable(
            interactionSource = remember { MutableInteractionSource() }, indication = null,
            onDoubleClick = onToggleFullscreen,
        ) { poke(); if (!isLive) player.togglePause() }

    // Alles, was über dem Bild liegt: kompatibel direkt im Player, nativ im Overlay-Fenster (siehe PlayerOverlayWindow).
    val overlays: @Composable BoxScope.() -> Unit = {
        BufferingOverlay(
            titleKey = c.items to c.index, hasPicture = player.hasPicture || player.playing,
            visible = (player.buffering && player.error == null || c.reconnecting) && !c.connectionLost,
            reconnecting = c.reconnecting, modifier = Modifier.align(Alignment.Center),
        )
        if (c.connectionLost) {
            Column(Modifier.align(Alignment.Center).background(Surface1.copy(alpha = 0.94f), Corner).padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Headline("Wiedergabe nicht möglich", 26.sp)
                Text(player.error ?: "Die Verbindung zum Stream ist abgebrochen.", color = Muted, modifier = Modifier.padding(top = 6.dp, bottom = 16.dp))
                PrimaryButton("Erneut versuchen") { c.retry() }
            }
        }

        // Spulen mit Ziel (eigener Balken mit Markierung; die Leiste bleibt solange weg)
        c.seek.state?.let { SeekOverlay(it, durationMs = duration, positionMs = position) }

        // Pause-Info statt Pause-Symbol (nicht zusammen mit der Leiste)
        // Ruhiges Bild: weder Leiste noch Raster – erst dann Pause-Info und Zapp-Karte.
        val calm = !showUi && guide == null
        if (pause.stage != PauseStage.NONE && calm && c.nextIn == null) {
            val (title, subtitle) = app.pauseTitles(item)
            PauseInfoView(
                title = title, subtitle = subtitle,
                info = app.mediaInfoFor(item), stage = pause.stage,
                position = position, duration = duration, endsAt = endsAt(duration - position),
            )
        }

        // Zapp-Karte oben links (nur Live, nicht zusammen mit der Leiste)
        val zapItem = c.zap.channel
        val showZap = isLive && calm && !c.connectionLost
        if (showZap && zapItem != null) {
            val now = c.epg.getOrNull(0)
            ZapCardView(
                zapItem, channelNumberOf(zapItem, c.items), now, now?.let(::epgProgress) ?: 0f,
                Modifier.align(Alignment.TopStart).padding(start = 32.dp, top = ZapCardTop),
            )
        }
        // Hinweise oben rechts untereinander statt übereinander: Nummerneingabe, „nicht gefunden“, Lautstärke.
        Column(
            Modifier.align(Alignment.TopEnd).padding(top = 90.dp, end = 32.dp),
            horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (c.numberInput.digits.isNotEmpty()) {
                Text(
                    c.numberInput.digits + "_", color = Color.White, fontFamily = Mono, fontSize = 44.sp,
                    modifier = Modifier.background(Color(0xCC000000), Corner).padding(horizontal = 18.dp, vertical = 6.dp),
                )
            }
            notFound?.let { n ->
                Text(
                    "Sender $n nicht gefunden", color = Color.White, fontSize = 20.sp,
                    modifier = Modifier.background(Color(0xCC000000), Corner).padding(horizontal = 18.dp, vertical = 8.dp),
                )
            }
            volumeToast?.let { VolumeToast(it) }
        }

        // Programm-Raster über den unteren zwei Dritteln; Klick aufs freie Bild darüber schließt es.
        guide?.let { g ->
            Box(Modifier.matchParentSize().clickable(remember { MutableInteractionSource() }, indication = null) { guide = null })
            PlayerGuide(
                g, app, item, onEffect = ::guideEffect,
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(2f / 3f)
                    .background(Color(0xE6000000))
                    // Klicks und Mausrad auf dem Raster nicht an das Bild darunter weitergeben.
                    .clickable(remember { MutableInteractionSource() }, indication = null) {}
                    .onPointerEvent(PointerEventType.Scroll) { ev -> ev.changes.forEach { it.consume() } },
            )
        }

        // Countdown zur nächsten Folge
        c.nextIn?.let { secs ->
            val next = c.items.getOrNull(c.index + 1)
            Column(Modifier.align(Alignment.BottomEnd).padding(end = 32.dp, bottom = 140.dp).width(340.dp).panel().padding(20.dp)) {
                Kicker("Nächste Folge in $secs s", Signal)
                Headline(next?.name.orEmpty(), 20.sp, Modifier.padding(top = 6.dp, bottom = 14.dp), maxLines = 2)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PrimaryButton("Jetzt ansehen", Icons.Rounded.PlayArrow) { c.switchTo(c.index + 1) }
                    SecondaryButton("Abbrechen") { c.cancelNext() }
                }
            }
        }

        // Obere Leiste
        // Sind Leiste und Titel sichtbar, das ganze Bild leicht abdunkeln – Schrift und Knöpfe bleiben auch auf hellen
        // Szenen lesbar; die Verläufe oben und unten verstärken das an den Rändern.
        AnimatedVisibility(showUi && c.seek.state == null && guide == null, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.matchParentSize()) {
            Box(Modifier.fillMaxSize().background(Color(0x40000000)))
        }
        AnimatedVisibility(showUi && c.seek.state == null && guide == null, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.TopCenter)) {
            Row(
                Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color(0xCC000000), Color.Transparent))).padding(horizontal = 20.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onBack, Modifier.handCursor()) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Zurück", tint = Color.White) }
                if (isLive) Box(Modifier.padding(start = 8.dp).background(Color(0x33FFFFFF), SmallCorner).padding(6.dp)) { ChannelLogo(item, 36.dp) }
                Column(Modifier.weight(1f).padding(start = 14.dp)) {
                    if (isLive) Text(channelNumberOf(item, c.items).toString(), color = Muted, fontSize = 13.sp, fontFamily = Mono)
                    else if (isEpisodes) Text("${c.index + 1} / ${c.items.size}", color = Muted, fontSize = 13.sp)
                    Headline(item.name, 26.sp, color = Color.White)
                }
                c.sleepLeft?.let {
                    Icon(Icons.Rounded.Bedtime, "Schlaf-Timer", tint = Signal, modifier = Modifier.padding(end = 6.dp).size(20.dp))
                    Text("$it min", color = Color.White, fontFamily = Mono, fontSize = 15.sp, modifier = Modifier.padding(end = 20.dp))
                }
                MediaBadges(badges, Modifier.padding(end = 16.dp))
                // Bei sichtbarer Leiste sitzt der Indikator neben der Uhr statt darüber (siehe StatsLayer).
                if (app.showConnectionIndicator) {
                    ConnectionIndicator(c.stats?.quality ?: ConnectionQuality.UNKNOWN, onClick = { statsOpen = true }, modifier = Modifier.padding(end = 16.dp))
                }
                Text(clock, fontSize = 22.sp, fontFamily = Mono, color = Color.White)
            }
        }

        // Untere Leiste
        AnimatedVisibility(showUi && c.seek.state == null && guide == null, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.BottomCenter)) {
            Column(
                Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xEE000000)))).padding(start = 28.dp, end = 28.dp, top = 48.dp, bottom = 18.dp),
            ) {
                if (isLive) {
                    val now = c.epg.getOrNull(0)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        LiveBadge()
                        Text(now?.title ?: "Keine Programminformationen", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 12.dp))
                    }
                    // Kurze Beschreibung der laufenden Sendung, wenn der Anbieter eine liefert.
                    epgExcerpt(now, max = 200)?.let {
                        Text(it, color = Muted, fontSize = 13.sp, lineHeight = 18.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp).fillMaxWidth(0.7f))
                    }
                    if (now != null) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                            Text(now.start, color = Muted, fontSize = 13.sp)
                            ProgressBar(epgProgress(now), Modifier.weight(1f).padding(horizontal = 10.dp), height = 5.dp)
                            Text(now.end, color = Muted, fontSize = 13.sp)
                        }
                        c.epg.getOrNull(1)?.let { Text("Danach  ${it.start}  ${it.title}", color = Muted, modifier = Modifier.padding(top = 4.dp)) }
                    }
                } else {
                    if (c.startedFromMs > 0 && resumeHint) Text("Fortgesetzt bei ${formatTime(c.startedFromMs)}", color = Signal, fontSize = 14.sp)
                    Timeline(
                        value = seeking ?: if (duration > 0) position.toFloat() / duration else 0f,
                        seeking = seeking, durationMs = duration,
                        onValueChange = { seeking = it; poke() },
                        onValueChangeFinished = { seeking?.let { c.seekTo((it * duration).toLong()) }; seeking = null },
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isLive || isEpisodes) CtrlButton(Icons.Rounded.SkipPrevious, if (isLive) "Vorheriger Sender" else "Vorherige Folge", "↑") { c.switchTo(c.index - 1) }
                    if (!isLive) {
                        CtrlButton(Icons.Rounded.Replay10, "10 Sekunden zurück", "←") { c.seekTo((player.time - 10_000).coerceAtLeast(0)) }
                        val playIcon = if (player.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow
                        CtrlButton(playIcon, playPauseLabel(player.playing), "Leertaste", big = true) { player.togglePause() }
                        CtrlButton(Icons.Rounded.Forward30, "30 Sekunden vor", "→") { c.seekTo(player.time + 30_000) }
                    }
                    if (isLive || isEpisodes) CtrlButton(Icons.Rounded.SkipNext, if (isLive) "Nächster Sender" else "Nächste Folge", "↓") { c.switchTo(c.index + 1) }
                    if (!isLive) Text("${formatTime(position)} / ${formatTime(duration)}", color = Color.White, modifier = Modifier.padding(start = 12.dp))
                    if (!isLive && duration > 0) Text("endet um ${endsAt(duration - position)}", color = Muted, modifier = Modifier.padding(start = 12.dp))
                    Spacer(Modifier.weight(1f))
                    // Lautstärke-Regler nur, solange die Maus über Lautsprecher oder Regler steht.
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .onPointerEvent(PointerEventType.Enter) { volumeHover = true }
                            .onPointerEvent(PointerEventType.Exit) { volumeHover = false },
                    ) {
                        // Regler links vom Knopf: Der Knopf bleibt an seiner Stelle, der Regler klappt nach links auf.
                        AnimatedVisibility(volumeHover) {
                            Slider(
                                value = volume, valueRange = 0f..100f,
                                onValueChange = { volume = it; muted = false; player.volume = it.toInt(); poke() },
                                colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.White, inactiveTrackColor = Color(0x40FFFFFF)),
                                modifier = Modifier.width(130.dp),
                            )
                        }
                        CtrlButton(if (muted || volume < 1f) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp, "Ton aus", "M") {
                            muted = !muted; player.volume = if (muted) 0 else volume.toInt()
                        }
                    }
                    if (isLive) CtrlButton(Icons.Rounded.CalendarViewWeek, "Programm", "G") { toggleGuide() }
                    Box {
                        CtrlButton(Icons.Rounded.Subtitles, "Ton & Untertitel", "T") { tracksOpen = !tracksOpen }
                        TrackMenu(
                            player, expanded = tracksOpen,
                            onDismiss = { tracksOpen = false; runCatching { focus.requestFocus() } },
                            onAudio = { app.audioLanguage = it.language },
                            onSubtitles = { app.subtitleLanguage = it?.language ?: Storage.SUBTITLES_OFF },
                            videoFit = videoFit, onVideoFit = { videoFit = it; app.videoFit = it; player.videoFit = it },
                            audioDelay = audioDelay, onAudioDelay = { audioDelay = it; app.audioDelayMs = it; player.audioDelayMs = it },
                            sources = c.sources.size, source = c.sourceIndex, onSource = c::selectSource,
                        )
                    }
                    CtrlButton(Icons.Rounded.Insights, "Statistik", "I") { statsOpen = !statsOpen }
                    CtrlButton(Icons.Rounded.Bedtime, c.sleepLeft?.let { "Schlaf-Timer: noch $it min" } ?: "Schlaf-Timer", "S") { app.cycleSleepTimer() }
                    CtrlButton(if (fullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen, "Vollbild", "F", onClick = onToggleFullscreen)
                }
            }
        }

        // Ganz oben im Stapel: verdeckt weder Zapp-Karte noch Leiste und wird von keiner Ebene überdeckt
        StatsLayer(
            panelOpen = statsOpen, stats = c.stats, indicatorOn = app.showConnectionIndicator, barShown = showUi && c.seek.state == null,
            onOpen = { statsOpen = true }, onClose = { statsOpen = false },
            throttle = throttleLine(if (player.throttled) app.bandwidthLimitMbps else 0, live = item.section == Section.LIVE),
        )
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(focus)
            .onPreviewKeyEvent { ev ->
                if (ev.type == KeyEventType.KeyUp) { seekRepeat = 0; return@onPreviewKeyEvent false } // losgelassen: wieder kleine Sprünge
                if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                // Esc schließt zuerst das Statistik-Fenster.
                if (statsOpen && ev.key == Key.Escape) { statsOpen = false; return@onPreviewKeyEvent true }
                // Offenes Raster bekommt seine Tasten zuerst; Ziffern, L, S, T, I, F, M gehen weiter an den Player.
                guide?.let { g -> guideActionFor(ev.key)?.let { a -> g.onKey(a)?.let(::guideEffect); return@onPreviewKeyEvent true } }
                val digit = digitOf(ev.key)
                val action = if (digit != null) null else playerActionFor(ev.key, isLive, canSwitch = isLive || isEpisodes, fullscreen)
                // Live-Zappen zeigt die Zapp-Karte – die Leiste würde sie verdecken.
                if (showsBarOnKey(action, isDigit = digit != null, isLive = isLive)) poke()
                if (digit != null) { if (isLive) c.numberInput.type(digit); return@onPreviewKeyEvent true }
                if (action == null) return@onPreviewKeyEvent false
                // Spulen sammeln; jede andere Taste springt erst zum gesammelten Ziel.
                if (action != PlayerAction.SeekBack && action != PlayerAction.SeekForward) c.seek.commitNow()?.let(c::seekTo)
                when (action) {
                    PlayerAction.TogglePause -> player.togglePause()
                    PlayerAction.SeekBack -> { pause.dismissFull(); c.seek.press(-10_000L * seekMultiplier(seekRepeat++), player.time, duration) }
                    PlayerAction.SeekForward -> { pause.dismissFull(); c.seek.press(30_000L * seekMultiplier(seekRepeat++), player.time, duration) }
                    PlayerAction.Previous -> c.switchTo(c.index - 1)
                    PlayerAction.Next -> c.switchTo(c.index + 1)
                    PlayerAction.VolumeUp -> changeVolume(wheelVolume(volume, -1f))
                    PlayerAction.VolumeDown -> changeVolume(wheelVolume(volume, 1f))
                    PlayerAction.ToggleFullscreen -> onToggleFullscreen()
                    PlayerAction.ToggleMute -> { muted = !muted; player.volume = if (muted) 0 else volume.toInt() }
                    PlayerAction.Back -> onBack()
                    PlayerAction.LastChannel -> c.lastChannel()
                    PlayerAction.SleepTimer -> app.cycleSleepTimer()
                    PlayerAction.Tracks -> tracksOpen = !tracksOpen
                    PlayerAction.Stats -> statsOpen = !statsOpen
                    PlayerAction.Guide -> toggleGuide()
                    PlayerAction.Ignore -> Unit
                }
                true
            }
            .focusable()
            .then(if (native) Modifier else pointerHandling),
    ) {
        val canvas = player.canvas
        if (canvas != null) {
            SwingPanel(background = Color.Black, factory = { canvas }, modifier = Modifier.fillMaxSize())
            PlayerOverlayWindow(canvas, visible = app.screen is Screen.Player) {
                Box(Modifier.fillMaxSize().then(pointerHandling)) { CompositionLocalProvider(LocalCtrlTooltips provides !tracksOpen) { overlays() } }
            }
        } else {
            player.frame?.let { img ->
                // Melden, welches Bild jetzt gezeigt wird – erst dann darf der Player ältere Bilder freigeben.
                SideEffect { player.markShown(img) }
                Image(img, null, contentScale = contentScaleOf(videoFit), modifier = Modifier.fillMaxSize())
            }
            CompositionLocalProvider(LocalCtrlTooltips provides !tracksOpen) { overlays() }
        }
    }
}

/** Auswahl von Tonspur und Untertiteln (liest die Spuren beim Öffnen frisch aus VLC). */
@Composable
private fun TrackMenu(
    player: VlcPlayer,
    expanded: Boolean,
    onDismiss: () -> Unit,
    onAudio: (VlcTrack) -> Unit,
    onSubtitles: (VlcTrack?) -> Unit,
    videoFit: String,
    onVideoFit: (String) -> Unit,
    audioDelay: Int,
    onAudioDelay: (Int) -> Unit,
    /** Anzahl Quellen des Titels und die gewählte; bei einer Quelle kein Abschnitt. */
    sources: Int = 1,
    source: Int = 0,
    onSource: (Int) -> Unit = {},
) {
    val audio = remember(expanded) { if (expanded) player.audioTracks() else emptyList() }
    val subtitles = remember(expanded) { if (expanded) player.subtitleTracks() else emptyList() }
    DropdownMenu(expanded, onDismiss) {
        @Composable
        fun Entry(label: String, selected: Boolean, onClick: () -> Unit) = DropdownMenuItem(
            text = { Text(label) },
            onClick = { onClick(); onDismiss() },
            modifier = Modifier.handCursor(),
            leadingIcon = { Icon(Icons.Rounded.Check, null, tint = if (selected) Signal else Color.Transparent) },
        )
        if (sources > 1) {
            Text("QUELLE", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
            repeat(sources) { i -> Entry(if (i == 0) "Quelle 1 (Standard)" else "Quelle ${i + 1}", i == source) { onSource(i) } }
        }
        Text("TONSPUR", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = if (sources > 1) 12.dp else 6.dp, bottom = 6.dp))
        if (audio.isEmpty()) Text("Keine Auswahl verfügbar", color = Muted, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
        audio.forEach { t -> Entry(t.label, t.selected) { player.selectAudio(t); onAudio(t) } }
        // Direkt bei der Tonspur, in feinen Schritten; das Menü bleibt dabei offen, damit man nachstellen kann.
        Text("TON-VERZÖGERUNG", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 2.dp))
        AudioDelayStepper(audioDelay, onAudioDelay)
        Text("UNTERTITEL", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 6.dp))
        Entry("Aus", subtitles.none { it.selected }) { player.selectSubtitles(null); onSubtitles(null) }
        subtitles.forEach { t -> Entry(t.label, t.selected) { player.selectSubtitles(t); onSubtitles(t) } }
        Text("BILDFORMAT", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 6.dp))
        listOf("fit" to "Einpassen", "zoom" to "Füllen (beschneidet)", "fill" to "Strecken").forEach { (k, l) -> Entry(l, videoFit == k) { onVideoFit(k) } }
    }
}

/** Tooltips der Player-Knöpfe an? Aus, solange ein Menü (Ton & Untertitel) offen ist – sonst legen sie sich darüber. */
internal val LocalCtrlTooltips = staticCompositionLocalOf { true }

private const val CTRL_TOOLTIP_DELAY_MS = 1_000

@Composable
@OptIn(ExperimentalFoundationApi::class)
internal fun CtrlButton(icon: ImageVector, label: String, shortcut: String? = null, big: Boolean = false, onClick: () -> Unit) {
    val button = @Composable {
        IconButton(onClick, Modifier.size(if (big) 56.dp else 44.dp).handCursor()) {
            Icon(icon, label, tint = Color.White, modifier = Modifier.size(if (big) 40.dp else 28.dp))
        }
    }
    if (!LocalCtrlTooltips.current) return button()
    // Tooltip mit Tastenkürzel: so lernt man die Tastatur beim Klicken nebenbei. Ruhig: fest über dem Knopf statt am
    // Mauszeiger, und erst nach einer Sekunde Verweilen – beim bloßen Überfahren der Leiste erscheint nichts.
    TooltipArea(
        tooltip = {
            Text(ctrlTooltip(label, shortcut), color = TextColor, fontSize = 13.sp,
                modifier = Modifier.background(Surface2, Corner).padding(horizontal = 10.dp, vertical = 5.dp))
        },
        delayMillis = CTRL_TOOLTIP_DELAY_MS,
        tooltipPlacement = TooltipPlacement.ComponentRect(Alignment.TopCenter, Alignment.TopCenter, DpOffset(0.dp, (-8).dp)),
        content = button,
    )
}


/** Lautstärke per Mausrad: je Raste 5 Prozentpunkte, nach oben scrollen = lauter, begrenzt auf 0–100. */
internal fun wheelVolume(volume: Float, scrollDeltaY: Float): Float =
    (volume - scrollDeltaY * 5f).coerceIn(0f, 100f)

/** Unsichtbarer Mauszeiger – über dem laufenden Bild, solange die Leiste ausgeblendet ist. */
// lazy: erst beim ersten Ausblenden erzeugen – ohne Bildschirm (headless, z. B. in Tests) würde das sonst scheitern.
private val HiddenCursor by lazy {
    PointerIcon(
        java.awt.Toolkit.getDefaultToolkit().createCustomCursor(java.awt.image.BufferedImage(1, 1, java.awt.image.BufferedImage.TYPE_INT_ARGB), java.awt.Point(0, 0), "hidden"),
    )
}

/** Was eine Taste im Player auslöst. */
/** Faktor für gehaltene Spultasten: erst normale Sprünge, dann dreifach, dann sechsfach. */
/**
 * Zeigt dieser Tastendruck die Steuerleiste? Live-Zappen (▲▼, letzter Sender, Ziffern) nicht – dort erscheint die
 * Zapp-Karte; Pausieren von Filmen/Folgen auch nicht – dort erscheint die Pause-Info.
 */
internal fun showsBarOnKey(action: PlayerAction?, isDigit: Boolean, isLive: Boolean): Boolean = when {
    action == PlayerAction.VolumeUp || action == PlayerAction.VolumeDown -> false // eigene Lautstärke-Anzeige
    !isLive -> action != PlayerAction.TogglePause // Pausieren zeigt die Pause-Info, nicht die Leiste
    isDigit -> false
    else -> action != PlayerAction.Previous && action != PlayerAction.Next && action != PlayerAction.LastChannel
}

/** Beim Öffnen: Live zeigt die Zapp-Karte statt der Leiste, Filme/Folgen die Leiste. */
internal fun barVisibleAtStart(isLive: Boolean): Boolean = !isLive

private fun contentScaleOf(fit: String): ContentScale = when (fit) {
    "zoom" -> ContentScale.Crop
    "fill" -> ContentScale.FillBounds
    else -> ContentScale.Fit
}

internal enum class PlayerAction {
    TogglePause, SeekBack, SeekForward, Previous, Next, VolumeUp, VolumeDown,
    ToggleFullscreen, ToggleMute, Back, LastChannel, SleepTimer, Tracks, Stats, Guide, Ignore,
}

/** Tasten bei offenem Programm-Raster (Live TV). */
internal enum class GuideAction { Up, Down, Left, Right, PageUp, PageDown, Ok, Close }

/**
 * Tastenbelegung bei offenem Raster, vor [playerActionFor] gefragt. `null` = an den Player weiterreichen
 * (Ziffern, L, S, T, I, F, M wirken auch bei offenem Raster).
 */
internal fun guideActionFor(key: Key): GuideAction? = when (key) {
    Key.DirectionUp -> GuideAction.Up
    Key.DirectionDown -> GuideAction.Down
    Key.DirectionLeft -> GuideAction.Left
    Key.DirectionRight -> GuideAction.Right
    Key.PageUp -> GuideAction.PageUp
    Key.PageDown -> GuideAction.PageDown
    Key.Enter, Key.NumPadEnter -> GuideAction.Ok
    Key.Escape, Key.Backspace, Key.G -> GuideAction.Close
    else -> null
}

/**
 * Tastenbelegung des Players als reine Funktion (testbar ohne VLC).
 * `null` = Taste nicht zuständig; [PlayerAction.Ignore] = Taste wird geschluckt, tut aber nichts
 * (z. B. Spulen bei Live TV).
 */
internal fun playerActionFor(key: Key, isLive: Boolean, canSwitch: Boolean, fullscreen: Boolean): PlayerAction? = when (key) {
    Key.Spacebar, Key.MediaPlayPause -> if (isLive) PlayerAction.Ignore else PlayerAction.TogglePause
    // Live: Enter öffnet das Programm-Raster (wie OK am TV).
    Key.Enter, Key.NumPadEnter -> if (isLive) PlayerAction.Guide else PlayerAction.TogglePause
    Key.G -> if (isLive) PlayerAction.Guide else null
    Key.DirectionLeft -> if (isLive) PlayerAction.Ignore else PlayerAction.SeekBack
    Key.DirectionRight -> if (isLive) PlayerAction.Ignore else PlayerAction.SeekForward
    // Ohne Liste (einzelner Film) gibt es nichts umzuschalten → ↑↓ regelt die Lautstärke wie in VLC und YouTube.
    Key.DirectionUp -> if (canSwitch) PlayerAction.Previous else if (isLive) PlayerAction.Ignore else PlayerAction.VolumeUp
    Key.DirectionDown -> if (canSwitch) PlayerAction.Next else if (isLive) PlayerAction.Ignore else PlayerAction.VolumeDown
    Key.PageUp -> if (canSwitch) PlayerAction.Previous else PlayerAction.Ignore
    Key.PageDown -> if (canSwitch) PlayerAction.Next else PlayerAction.Ignore
    // + und − überall (Key.Equals: auf US-Tastaturen liegt + auf der =-Taste).
    Key.Plus, Key.NumPadAdd, Key.Equals -> PlayerAction.VolumeUp
    Key.Minus, Key.NumPadSubtract -> PlayerAction.VolumeDown
    Key.F -> PlayerAction.ToggleFullscreen
    Key.M -> PlayerAction.ToggleMute
    Key.L -> if (isLive) PlayerAction.LastChannel else PlayerAction.Ignore
    Key.S -> PlayerAction.SleepTimer
    Key.T -> PlayerAction.Tracks
    Key.I -> PlayerAction.Stats
    // Im Vollbild verlässt Esc zuerst nur den Vollbildmodus.
    Key.Escape, Key.Backspace -> if (fullscreen) PlayerAction.ToggleFullscreen else PlayerAction.Back
    else -> null
}

/** Ziffer einer Taste (Hauptfeld oder Ziffernblock), sonst null. */
internal fun digitOf(key: Key): Int? = when (key) {
    Key.Zero, Key.NumPad0 -> 0; Key.One, Key.NumPad1 -> 1; Key.Two, Key.NumPad2 -> 2; Key.Three, Key.NumPad3 -> 3
    Key.Four, Key.NumPad4 -> 4; Key.Five, Key.NumPad5 -> 5; Key.Six, Key.NumPad6 -> 6; Key.Seven, Key.NumPad7 -> 7
    Key.Eight, Key.NumPad8 -> 8; Key.Nine, Key.NumPad9 -> 9
    else -> null
}
