package de.vincentsberger.iptvplayer.desktop.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import de.vincentsberger.iptvplayer.shared.AppState
import de.vincentsberger.iptvplayer.shared.Tab
import de.vincentsberger.iptvplayer.shared.data.Section
import kotlinx.coroutines.delay

internal fun Tab.icon(): ImageVector = when (this) {
    Tab.HOME -> Icons.Rounded.Home
    Tab.SEARCH -> Icons.Rounded.Search
    Tab.LIVE -> Icons.Rounded.LiveTv
    Tab.MOVIES -> Icons.Rounded.Movie
    Tab.SERIES -> Icons.Rounded.VideoLibrary
    Tab.FAVORITES -> Icons.Rounded.Star
    Tab.SETTINGS -> Icons.Rounded.Settings
    Tab.DOWNLOADS -> Icons.Rounded.DownloadForOffline
}

@Composable
fun HomeScreen(app: AppState) {
    // Strg 1–8 und Strg+F fängt das Fenster ab (Main.kt, globalActionFor) – sie wirken auch ohne Tastaturfokus.
    BoxWithConstraints(Modifier.fillMaxSize()) {
        DepthBackground()
        CompositionLocalProvider(LocalCompact provides (maxWidth < 1280.dp)) {
            // Nach Anmeldung/Start: Ladebildschirm, bis der aktuelle Bereich da ist – dann weich überblenden.
            // Erst nach 300 ms zeigen: Bei schnellen Servern soll nichts kurz aufblitzen.
            var slow by remember { mutableStateOf(false) }
            LaunchedEffect(app.startupDone) { slow = false; if (!app.startupDone) { delay(300); slow = true } }
            // Danach die Übersicht (bis „Weiter“), dann die App.
            val overview = app.overview
            val phase = when { !app.startupDone -> if (slow) 1 else 0; overview != null -> 2; else -> 3 }
            Crossfade(phase, animationSpec = tween(400), label = "startup") { p ->
                if (p == 0) Box(Modifier.fillMaxSize())
                else if (p == 1) PlaylistLoadingScreen(app)
                else if (p == 2) PlaylistOverviewScreen(app, overview ?: emptyList())
                else Row(Modifier.fillMaxSize()) {
                    Sidebar(app)
                    AnimatedContent(app.tab, Modifier.weight(1f).fillMaxHeight(), transitionSpec = { tabTransition() }, label = "tab") { tab ->
                        Box(Modifier.fillMaxSize()) {
                            when (tab) {
                                Tab.LIVE -> LiveScreen(app)
                                Tab.MOVIES -> BrowseScreen(app, Section.MOVIES)
                                Tab.SERIES -> BrowseScreen(app, Section.SERIES)
                                Tab.FAVORITES -> FavoritesScreen(app)
                                Tab.HOME -> StartScreen(app)
                                Tab.SEARCH -> SearchScreen(app)
                                Tab.SETTINGS -> SettingsScreen(app)
                                Tab.DOWNLOADS -> DownloadsScreen(app)
                            }
                        }
                    }
                }
            }
        }
    }
}
