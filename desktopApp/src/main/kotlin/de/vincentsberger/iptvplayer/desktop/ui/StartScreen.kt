package de.vincentsberger.iptvplayer.desktop.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.vincentsberger.iptvplayer.desktop.download.LocalDownloads
import de.vincentsberger.iptvplayer.shared.AppState
import de.vincentsberger.iptvplayer.shared.HomeRow
import de.vincentsberger.iptvplayer.shared.Tab
import de.vincentsberger.iptvplayer.shared.connectionsLabel
import de.vincentsberger.iptvplayer.shared.remainingLabel
import de.vincentsberger.iptvplayer.shared.data.HistoryEntry
import de.vincentsberger.iptvplayer.shared.data.Item
import de.vincentsberger.iptvplayer.shared.data.Section
import de.vincentsberger.iptvplayer.shared.standLabel
import de.vincentsberger.iptvplayer.shared.subscriptionLabel
import java.util.Calendar

/** Startseite: Weiterschauen, zuletzt gesehene Sender, Favoriten – dort weitermachen, wo man war. */
@Composable
internal fun StartScreen(app: AppState) {
    StartScreenContent(app)
}

/** Begrüßung nach Tageszeit (Stunde 0–23). */
internal fun greeting(hour: Int): String = when (hour) { in 5..10 -> "Guten Morgen"; in 11..17 -> "Guten Tag"; else -> "Guten Abend" }

/** Neu-Reihen zeigen höchstens so viele Einträge; „Alle anzeigen“ öffnet den Rest. */
private const val NEW_ROW_LIMIT = 30

/**
 * „Abo bis 14.03.2027 · 1 von 2 Verbindungen in Gebrauch“ – nur, wenn das Abo in höchstens 7 Tagen abläuft (dann rot).
 * Sonst steht das Abo ohnehin unten in der Seitenleiste, im selben Wortlaut.
 */
@Composable
private fun AccountLine(app: AppState) {
    val status = app.accountStatus ?: return
    if (!app.accountExpiresSoon()) return
    val info = status.info
    val cons = connectionsLabel(info)?.let { " · $it" }.orEmpty()
    val stale = if (app.accountStatusStale) " · Stand vom ${standLabel(status.fetchedAt)}" else ""
    Text(subscriptionLabel(info) + cons + stale, color = Danger, modifier = Modifier.padding(start = 40.dp, bottom = 10.dp))
}

/** Solange keine Kategorie gewählt ist: Hinweis statt der Neu-Reihen. */
@Composable
private fun ChooseCategoriesCard(app: AppState) {
    Row(
        Modifier.padding(start = 40.dp, end = 40.dp, bottom = 14.dp).panel().padding(horizontal = 22.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text("Wähle, was dich interessiert", fontWeight = FontWeight.SemiBold)
            Text("Dann zeigt die Startseite neue Filme und Folgen aus diesen Kategorien.", color = Muted, fontSize = 14.sp)
        }
        PrimaryButton("Kategorien wählen") { app.selectTab(Tab.SETTINGS) }
    }
}

@Composable
private fun StartScreenContent(app: AppState) {
    val hour = remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }
    // Reihen mit optionalem „Alle anzeigen“ (Neu-Reihen öffnen Filme/Serien mit „Neu (7 Tage)“).
    // Reihenfolge und Auswahl aus den Einstellungen („Startseite“).
    val resume = app.continueWatchingAll
    val downloads = LocalDownloads.current
    val rows: List<Triple<String, List<Item>, (() -> Unit)?>> = app.homeRows.mapNotNull { row ->
        when (row) {
            HomeRow.CONTINUE -> Triple(row.title, resume.map { it.item }, null)
            HomeRow.NEW_MOVIES -> if (app.supportsDashboard) Triple(row.title, app.newMovies.take(NEW_ROW_LIMIT), { app.showNewInBrowse(Section.MOVIES) }) else null
            HomeRow.NEW_EPISODES -> if (app.supportsDashboard) Triple(row.title, app.newEpisodes.take(NEW_ROW_LIMIT), { app.showNewInBrowse(Section.SERIES) }) else null
            HomeRow.RECENT_CHANNELS -> Triple(row.title, app.recentChannels, null)
            HomeRow.OFFLINE -> Triple(row.title, downloads.doneItems(), { app.selectTab(Tab.DOWNLOADS) })
            HomeRow.FAVORITE_LIVE -> Triple(row.title, app.favoriteItems(Section.LIVE), null)
            HomeRow.FAVORITE_MOVIES -> Triple(row.title, app.favoriteItems(Section.MOVIES), null)
            HomeRow.FAVORITE_SERIES -> Triple(row.title, app.favoriteItems(Section.SERIES), null)
        }
    }.filter { it.second.isNotEmpty() }
    // Einmal am Tag im Hintergrund nach Updates suchen.
    LaunchedEffect(Unit) { if (!isStoreBuild && appVersion.isNotEmpty()) app.checkForUpdate(appVersion, DesktopUpdates) }
    val state = rememberLazyListState()
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    // Kopf und Hinweise scrollen mit den Reihen (wie TV) – kein fester Block über der Liste.
    Box(Modifier.fillMaxSize().hoverable(hover)) {
        LazyColumn(Modifier.testTag("start-list"), state = state) {
            item(key = "header") {
                // Überschrift ist der Bereich (wie überall); die Begrüßung tritt als Unterzeile zurück.
                PageHeader(Tab.HOME.title, "${greeting(hour)} – hier geht es dort weiter, wo du aufgehört hast.", Icons.Rounded.Home)
            }
            // Hinweise nach Dringlichkeit: Abo läuft ab (rot) → Update → Kategorien wählen (Angebot, kein Muss).
            item(key = "account") { if (app.supportsDashboard) AccountLine(app) }
            item(key = "update") {
                val update = app.availableUpdate?.takeUnless { isStoreBuild }
                AnimatedVisibility(update != null, enter = fadeIn(tween(STATE_MS)), exit = fadeOut(tween(STATE_MS))) {
                    if (update != null) UpdateHint(update.version) { openInBrowser(update.pageUrl) }
                }
            }
            item(key = "categories") {
                AnimatedVisibility(app.supportsDashboard && !app.dashboardConfigured, enter = fadeIn(tween(STATE_MS)), exit = fadeOut(tween(STATE_MS))) {
                    ChooseCategoriesCard(app)
                }
            }
            if (rows.isEmpty()) {
                item(key = "empty") {
                    Box(Modifier.fillMaxWidth().height(EMPTY_START_HEIGHT)) {
                        EmptyView("Willkommen", "Sobald du etwas ansiehst oder Favoriten speicherst, findest du es hier wieder.", Icons.Rounded.LiveTv)
                    }
                }
            }
            items(rows, key = { it.first }) { (title, list, showAll) ->
                // „Weiterschauen“ spielt direkt – die Entscheidung ist schon gefallen; sonst Film → Detailseite.
                val continueRow = title == HomeRow.CONTINUE.title
                val onOpen: (List<Item>, Int) -> Unit = if (continueRow) { l, i -> app.play(l, i) } else app::open
                val caption: ((Int, Item) -> Pair<String, String?>)? = if (continueRow) { i, item -> continueCaption(app, item, resume.getOrNull(i)) } else null
                ItemsRow(title, list, app.favorites, app::progressOf, onOpen, app::toggleFavorite, showAll, caption)
            }
        }
        // Scrollbalken nur, solange die Maus über der Startseite ist.
        AnimatedVisibility(hovered, Modifier.align(Alignment.CenterEnd).fillMaxHeight(), enter = fadeIn(tween(STATE_MS)), exit = fadeOut(tween(STATE_MS))) {
            VerticalScrollbar(rememberScrollbarAdapter(state), Modifier.fillMaxHeight())
        }
    }
}

private val EMPTY_START_HEIGHT = 420.dp

/**
 * Beschriftung unter „Weiterschauen“ (wie TV): Filme ihr Name und die Restzeit; Folgen der Serienname und „S2 · F3 · Titel“
 * (ist die Folge in keiner geladenen Staffel zu finden, ihr eigener Titel) – wie in der Pause-Info.
 */
private fun continueCaption(app: AppState, item: Item, entry: HistoryEntry?): Pair<String, String?> {
    val (title, episode) = app.pauseTitles(item)
    return title to (episode ?: entry?.let(::remainingLabel))
}
