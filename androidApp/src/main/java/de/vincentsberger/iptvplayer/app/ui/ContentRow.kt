package de.vincentsberger.iptvplayer.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.input.key.key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import de.vincentsberger.iptvplayer.shared.data.Item
import de.vincentsberger.iptvplayer.shared.data.Section

/** Kartenbreiten aus [PosterCard] – die Beschriftung darunter bleibt so breit wie die Karte. */
private val PosterWidth = 150.dp
private val WideCardWidth = 260.dp

/** Höhe, auf die „Alle anzeigen“ in einer Kartenreihe mittig gesetzt wird. */
private val PosterHeightForShowAll = 200.dp

/**
 * Liste mit Rubrik-Titel und waagerecht scrollenden Karten (wie bei Streamingdiensten).
 * Jede Reihe merkt sich ihre Karte: ▲/▼ zwischen Reihen kehrt dorthin zurück, statt geometrisch auf die Karte zu
 * springen, die gerade zufällig darunter steht; eine Reihe, die man zum ersten Mal betritt, beginnt bei der ersten Karte.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun ContentRow(
    title: String,
    items: List<Item>,
    rowKey: String,
    restoreKey: String?,
    restoreRequester: FocusRequester,
    favorites: Set<String>,
    progressOf: (Item) -> Float,
    onFocus: (Item, String) -> Unit,
    onClick: (List<Item>, Int) -> Unit,
    onLongClick: (Item) -> Unit,
    /** Optional: „Alle anzeigen“ als letzter Knopf der Reihe (auf der Fernbedienung einfach weiter nach rechts). */
    onShowAll: (() -> Unit)? = null,
    /** Fokus auf die erste Karte – z. B. für den Startfokus der Seite. */
    firstCard: FocusRequester = remember { FocusRequester() },
    /** Optional: Titel und Untertitel unter jeder Karte (z. B. „Weiterschauen“: Serie + „S2 · F3 · Folge“). */
    caption: ((Int, Item) -> Pair<String, String?>)? = null,
) {
    Column(Modifier.padding(top = 6.dp)) {
        SectionTitle(title, Modifier.padding(start = 48.dp))
        LazyRow(
            Modifier.focusRestorer { firstCard },
            contentPadding = PaddingValues(horizontal = 48.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            items(items.size) { i ->
                val item = items[i]
                val key = "$rowKey:$i"
                val mod = (if (key == restoreKey) Modifier.focusRequester(restoreRequester) else Modifier)
                    .then(if (i == 0) Modifier.focusRequester(firstCard) else Modifier)
                    .testTag("card:$key")
                if (item.section == Section.LIVE) {
                    LogoCard(item, item.favKey in favorites, { onFocus(item, key) }, { onClick(items, i) }, { onLongClick(item) }, mod)
                } else {
                    val wide = item.section == Section.SERIES && !item.isSeriesFolder
                    Column(if (caption != null) Modifier.width(if (wide) WideCardWidth else PosterWidth) else Modifier) {
                        PosterCard(
                            item, item.favKey in favorites, progressOf(item), { onFocus(item, key) },
                            { onClick(items, i) }, { onLongClick(item) }, mod, wide = wide,
                        )
                        caption?.invoke(i, item)?.let { (title, subtitle) -> CardCaption(title, subtitle) }
                    }
                }
            }
            if (onShowAll != null) item {
                Box(Modifier.height(PosterHeightForShowAll), contentAlignment = Alignment.Center) {
                    TvButton("Alle anzeigen", Modifier.testTag("$rowKey:showall"), onClick = onShowAll)
                }
            }
        }
    }
}

/** Titel (eine Zeile) und gedämpfter Untertitel unter einer Karte; Abstand oben, weil die fokussierte Karte wächst. */
@Composable
private fun CardCaption(title: String, subtitle: String?) {
    Column(Modifier.padding(top = 12.dp)) {
        Text(title, color = TextColor, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        subtitle?.let { Text(it, color = Muted, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    }
}
