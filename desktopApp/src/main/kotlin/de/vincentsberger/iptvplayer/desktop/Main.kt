package de.vincentsberger.iptvplayer.desktop

import kotlinx.coroutines.Dispatchers
import de.vincentsberger.iptvplayer.desktop.player.Bandwidth
import de.vincentsberger.iptvplayer.desktop.player.initNativeVideoThreads
import de.vincentsberger.iptvplayer.desktop.ui.LocalMainWindow
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.isSpecified
import androidx.compose.runtime.Composable
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.WindowState
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import de.vincentsberger.iptvplayer.desktop.ui.AppTheme
import de.vincentsberger.iptvplayer.desktop.ui.desktopPalette
import de.vincentsberger.iptvplayer.desktop.ui.PlayerScreen
import de.vincentsberger.iptvplayer.shared.AppState
import de.vincentsberger.iptvplayer.desktop.ui.ReleaseNotesHost
import de.vincentsberger.iptvplayer.shared.brand.APP_NAME
import de.vincentsberger.iptvplayer.shared.data.FileKeyValueStore
import de.vincentsberger.iptvplayer.shared.data.FilePlaylistCache
import de.vincentsberger.iptvplayer.shared.data.Storage
import java.awt.Dimension
import java.awt.GraphicsEnvironment
import java.awt.Rectangle
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.pointer.PointerEventPass as PassThrough
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isBackPressed
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.runtime.CompositionLocalProvider
import de.vincentsberger.iptvplayer.desktop.ui.GlobalAction
import de.vincentsberger.iptvplayer.desktop.ui.KeyboardState
import de.vincentsberger.iptvplayer.desktop.ui.LocalKeyboard
import de.vincentsberger.iptvplayer.desktop.ui.LocalRestart
import de.vincentsberger.iptvplayer.desktop.ui.LocalUpdater
import de.vincentsberger.iptvplayer.desktop.update.DebUpdater
import de.vincentsberger.iptvplayer.desktop.ui.globalActionFor
import de.vincentsberger.iptvplayer.desktop.ui.detailItemOf
import de.vincentsberger.iptvplayer.shared.Tab

/** Fensterweite Tasten: merkt Strg und Tastaturbedienung, führt [globalActionFor] aus. True = Taste verbraucht. */
private fun handleWindowKey(ev: KeyEvent, app: AppState, fullscreen: FullscreenController, keyboard: KeyboardState): Boolean {
    keyboard.ctrlHeld = ev.isCtrlPressed
    if (ev.type != KeyEventType.KeyDown) return false
    keyboard.keyboardMode = true
    when (val action = globalActionFor(app.screen, ev.key, ev.isCtrlPressed, ev.isAltPressed, fullscreen.isFullscreen, keyboard.playerOverlayOpen)) {
        null -> return false
        GlobalAction.ExitFullscreen -> fullscreen.set(false)
        GlobalAction.Back -> app.back()
        GlobalAction.FocusSearch -> { closeDetail(app); app.selectTab(Tab.SEARCH); keyboard.searchFocusRequests++ }
        is GlobalAction.SelectTab -> { closeDetail(app); app.selectTab(action.tab) }
    }
    return true
}

/** Bereichswechsel per Strg bei offenem Detail-Fenster: erst schließen, sonst wechselt der Bereich unsichtbar darunter. */
private fun closeDetail(app: AppState) {
    if (detailItemOf(app.screen) != null) app.back()
}

private const val APP_TITLE = APP_NAME

/** Fenstertitel: beim Abspielen der Sender- oder Filmname vorn (Taskleiste zeigt den Anfang). */
internal fun windowTitle(playing: String?): String = playing?.takeIf { it.isNotBlank() }?.let { "$it – $APP_TITLE" } ?: APP_TITLE

private fun Rectangle.toBounds() = Bounds(x, y, width, height)

@OptIn(ExperimentalComposeUiApi::class) // onPointerEvent: Zurück-Taste der Maus
fun main() {
    // Linux: Xlib vor dem ersten AWT-Aufruf threadfest machen – VLC zeichnet nativ aus eigenen Threads in unser Fenster.
    initNativeVideoThreads()
    application {
        val kv = remember { FileKeyValueStore() }
        val memory = remember { screenMemory(WindowPrefs(kv)) }
        val windowState = rememberWindowState(memory.start)
        val app = remember {
            // Frühere Einstellungen übernehmen: Schalter „neueste zuerst“ in die Leiste, Farbthema bestehender Installationen.
            AppState(Storage(kv), playlistCache = FilePlaylistCache::forAccount, prewarm = Dispatchers.Default)
                .also { it.adoptNewestFirst(); it.adoptThemeDefault() }
        }
        val fullscreen = remember { FullscreenController(windowState) }
        val keyboard = remember { KeyboardState() }
        var playing by remember { mutableStateOf<String?>(null) }
        TrackBounds(windowState, memory)
        // „Bandbreite begrenzen“ gilt ab dem nächsten Lesen (Zwischenserver) bzw. ab dem nächsten Titel (Wechsel Aus ↔ an).
        LaunchedEffect(app.bandwidthLimitMbps) { Bandwidth.setLimitMbps(app.bandwidthLimitMbps) }
        val updater = remember { DebUpdater.forThisApp().also { it.detect() } }
        val quit: () -> Unit = { shutDown(app, memory, windowState); exitApplication() }
        // Erst alles speichern, dann die neue Version starten – beide lesen dieselben Daten.
        val restart: () -> Unit = { quit(); DebUpdater.packagedAppPath?.let(DebUpdater::launchAgain) }
        Window(
            onCloseRequest = quit,
            title = windowTitle(playing),
            state = windowState,
            // Fensterweite Tasten (globalActionFor) wirken auch, wenn kein Element den Tastaturfokus hat – z. B. Esc nach dem
            // Vollbild-Wechsel (Linux und Windows bauen das Fenster dabei neu auf, der Compose-Fokus geht verloren).
            onPreviewKeyEvent = { ev -> handleWindowKey(ev, app, fullscreen, keyboard) },
        ) {
            fullscreen.window = window
            minimumSize(memory.work).let { (w, h) -> window.minimumSize = Dimension(w, h) }
            // Fenster selbst dunkel statt Weiß: Beim Überblenden, Starten und Vergrößern blitzt sonst kurz Weiß durch.
            // Fenstergrund folgt dem Farbthema (auch beim Wechsel in den Einstellungen).
            val palette = remember(app.colorTheme) { desktopPalette(app.colorTheme.palette) }
            // Direkt beim Komponieren statt im Effekt: ein Effekt käme erst nach dem ersten Bild – genau dann blitzte es.
            java.awt.Color(palette.bg.toArgb()).let { window.background = it; window.contentPane.background = it }
            // Fenster verlässt den Vordergrund (z. B. Strg+Alt+…): Das Loslassen von Strg kommt hier nie an.
            val active = LocalWindowInfo.current.isWindowFocused
            LaunchedEffect(active) { if (!active) keyboard.ctrlHeld = false }
            CompositionLocalProvider(
                LocalKeyboard provides keyboard, LocalMainWindow provides window, LocalWindowRebuild provides fullscreen.beforeRebuild,
                LocalUpdater provides updater, LocalRestart provides restart,
            ) { AppTheme(palette) {
                Box(
                    Modifier.fillMaxSize()
                        // Klick → Mausbedienung (Fokusrahmen aus); Zurück-Taste der Maus schließt das Detail-Fenster wie Esc.
                        .onPointerEvent(PointerEventType.Press, PassThrough.Initial) { ev ->
                            keyboard.keyboardMode = false
                            if (ev.buttons.isBackPressed && detailItemOf(app.screen) != null) app.back()
                        },
                ) {
                    ScreenLayers(app) { s ->
                        PlayerScreen(
                            app, s.items, s.index, s.startPosition,
                            fullscreen = fullscreen.isFullscreen,
                            onToggleFullscreen = fullscreen::toggle,
                            onBack = {
                                if (fullscreen.isFullscreen) fullscreen.set(false)
                                app.back()
                            },
                            onTitle = { playing = it },
                        )
                    }
                    ReleaseNotesHost(app)
                }
            } }
        }
    }
}

@Composable
private fun TrackBounds(state: WindowState, memory: WindowMemory) {
    LaunchedEffect(state) { snapshotFlow { state.floatingBounds() }.collect(memory::track) }
}

/** Schließt die App: Fensterlage merken, Laden und Zwischenserver beenden. */
private fun shutDown(app: AppState, memory: WindowMemory, state: WindowState) {
    memory.save(maximized = state.placement == WindowPlacement.Maximized)
    app.close()
    Bandwidth.stop()
}

/** Arbeitsbereich (ohne Taskleiste) und alle Bildschirme vom System. */
private fun screenMemory(prefs: WindowPrefs): WindowMemory {
    val env = GraphicsEnvironment.getLocalGraphicsEnvironment()
    return WindowMemory(prefs, env.maximumWindowBounds.toBounds(), env.screenDevices.map { it.defaultConfiguration.bounds.toBounds() })
}

@Composable
private fun rememberWindowState(start: SavedWindow): WindowState = with(start.bounds) {
    rememberWindowState(
        placement = if (start.maximized) WindowPlacement.Maximized else WindowPlacement.Floating,
        position = WindowPosition(x.dp, y.dp),
        size = DpSize(width.dp, height.dp),
    )
}

/** Lage und Größe im normalen Zustand; null, solange das Fenster maximiert, im Vollbild oder noch nicht platziert ist. */
private fun WindowState.floatingBounds(): Bounds? {
    if (placement != WindowPlacement.Floating || !position.isSpecified || !size.isSpecified) return null
    return Bounds(position.x.value.toInt(), position.y.value.toInt(), size.width.value.toInt(), size.height.value.toInt())
}
