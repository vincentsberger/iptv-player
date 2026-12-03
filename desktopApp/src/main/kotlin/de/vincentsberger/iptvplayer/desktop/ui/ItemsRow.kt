package de.vincentsberger.iptvplayer.desktop.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.HorizontalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.vincentsberger.iptvplayer.shared.data.Item
import kotlinx.coroutines.launch

/**
 * Waagerechte Reihe. Blättern: ‹ ›-Knöpfe beim Überfahren (je etwa eine Bildschirmbreite), Touchpad waagerecht,
 * Umschalt + Mausrad oder Scrollbalken. Das Mausrad allein bleibt bei der Seite – die Startseite besteht fast nur aus
 * Reihen, sonst käme man mit dem Rad nicht mehr nach unten.
 */
@Composable
fun ItemsRow(
    title: String,
    items: List<Item>,
    favorites: Set<String>,
    progressOf: (Item) -> Float,
    onOpen: (List<Item>, Int) -> Unit,
    onToggleFavorite: (Item) -> Unit,
    /** Optional: „Alle anzeigen“ rechts neben dem Titel (z. B. für die Neu-Reihen). */
    onShowAll: (() -> Unit)? = null,
    /** Optional: Titel und Untertitel unter jeder Karte statt des Namens – siehe [MediaCard]. */
    caption: ((Int, Item) -> Pair<String, String?>)? = null,
) {
    val state = rememberLazyListState()
    val rowHover = remember { MutableInteractionSource() }
    val rowHovered by rowHover.collectIsHoveredAsState()
    val scope = rememberCoroutineScope()
    fun page(direction: Int) {
        scope.launch { state.animateScrollBy(direction * state.layoutInfo.viewportSize.width * ROW_PAGE_SHARE) }
    }
    // Hover gilt für Reihe und Scrollbalken zusammen – sonst verschwände der Balken, sobald man ihn greifen will.
    Column(Modifier.padding(bottom = 28.dp).hoverable(rowHover)) {
        Row(Modifier.fillMaxWidth().padding(start = 40.dp, end = 40.dp, top = 14.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Headline(title, 20.sp, Modifier.weight(1f))
            if (onShowAll != null) SecondaryButton("Alle anzeigen", onClick = onShowAll)
        }
        Box {
            LazyRow(state = state, contentPadding = PaddingValues(horizontal = 40.dp, vertical = 16.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                itemsIndexed(items) { i, item ->
                    MediaCard(
                        item, item.favKey in favorites, progressOf(item), { onOpen(items, i) }, { onToggleFavorite(item) },
                        caption = caption?.invoke(i, item),
                    )
                }
            }
            if (rowHovered && state.canScrollBackward) RowPager(Icons.Rounded.ChevronLeft, "Zurückblättern", Modifier.align(Alignment.CenterStart)) { page(-1) }
            if (rowHovered && state.canScrollForward) RowPager(Icons.Rounded.ChevronRight, "Weiterblättern", Modifier.align(Alignment.CenterEnd)) { page(1) }
        }
        // Scrollbalken nur beim Überfahren; der Platz bleibt reserviert, damit darunter nichts springt.
        Box(Modifier.padding(horizontal = 40.dp).fillMaxWidth().height(SCROLLBAR_SPACE)) {
            androidx.compose.animation.AnimatedVisibility(rowHovered, enter = fadeIn(tween(STATE_MS)), exit = fadeOut(tween(STATE_MS))) {
                HorizontalScrollbar(rememberScrollbarAdapter(state), Modifier.fillMaxWidth().testTag("row-scrollbar"))
            }
        }
    }
}

/** Höhe, die ein Scrollbalken belegt (auch wenn er gerade ausgeblendet ist). */
val SCROLLBAR_SPACE = 8.dp

/** Blätterknopf am Rand einer Reihe: kantig, mit Linie, über den Karten. */
@Composable
private fun RowPager(icon: ImageVector, label: String, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier.padding(horizontal = 4.dp).size(36.dp, 72.dp).background(Surface2, Corner).border(1.dp, Line, Corner)
            .clickable(onClickLabel = label, onClick = onClick).handCursor().semantics { contentDescription = label }.testTag("row-pager:$label"),
        Alignment.Center,
    ) { Icon(icon, null, tint = TextColor) }
}

private const val ROW_PAGE_SHARE = 0.8f
