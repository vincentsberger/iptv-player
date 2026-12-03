package de.vincentsberger.iptvplayer.desktop.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ContextMenuArea
import androidx.compose.foundation.ContextMenuItem
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import de.vincentsberger.iptvplayer.shared.data.Item
import de.vincentsberger.iptvplayer.shared.data.Section
import de.vincentsberger.iptvplayer.shared.data.splitProviderTag
import de.vincentsberger.iptvplayer.shared.posterFacts

/** Senderlogo; ohne Logo der Anfangsbuchstabe statt einer Kürzel-Kachel. */
@Composable
fun ChannelLogo(item: Item, size: Dp, modifier: Modifier = Modifier) {
    if (item.logo != null) {
        // Senderlogos sind meist breiter als hoch → breiter Rahmen, sonst bleiben sie winzig.
        AsyncImage(item.logo, null, contentScale = ContentScale.Fit, modifier = modifier.size(width = size * 1.6f, height = size))
    } else {
        Box(modifier.size(size), Alignment.Center) {
            Headline(item.name.trim().take(1).uppercase(), (size.value * 0.55f).sp, color = Muted)
        }
    }
}

@Composable
internal fun BoxScope.FavoriteToggle(
    favorite: Boolean,
    visible: Boolean,
    onToggle: () -> Unit,
    interactionSource: MutableInteractionSource? = null,
) {
    AnimatedVisibility(favorite || visible, Modifier.align(Alignment.TopEnd), enter = fadeIn(tween(STATE_MS)), exit = fadeOut(tween(STATE_MS))) {
        IconButton(
            onClick = onToggle,
            interactionSource = interactionSource,
            modifier = Modifier.padding(6.dp).size(30.dp).handCursor().background(Bg.copy(alpha = 0.8f), SmallCorner),
        ) {
            Icon(if (favorite) Icons.Rounded.Star else Icons.Rounded.StarBorder, if (favorite) "Favorit entfernen" else "Als Favorit merken", tint = if (favorite) Signal else TextColor, modifier = Modifier.size(18.dp))
        }
    }
}

/**
 * Karte für Film, Serie, Folge oder Sender. Hover wie der Fokus der TV-App: warmweißer Ring und leichtes Vergrößern –
 * beides ändert das Layout nicht (Ring außen gezeichnet, Skalierung per graphicsLayer), daneben springt nichts.
 * [fillCell] = im Raster die Zellbreite füllen und das Seitenverhältnis halten.
 */
@Composable
fun MediaCard(
    item: Item,
    favorite: Boolean,
    progress: Float,
    onClick: () -> Unit,
    onToggleFavorite: (() -> Unit)?,
    modifier: Modifier = Modifier,
    fillCell: Boolean = false,
    /** Optional: Titel und gedämpfter Untertitel statt des Namens unter der Karte (z. B. „Weiterschauen“: Serie + „S2 · F3 · Folge“). */
    caption: Pair<String, String?>? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val live = item.section == Section.LIVE
    val (w, h) = cardSize(item)
    val wide = w == WideWidth
    val scale by animateFloatAsState(if (hovered) HOVER_SCALE else 1f, tween(STATE_MS + 20, easing = FastOutSlowInEasing), label = "card-scale")
    val ring by animateFloatAsState(if (hovered) 1f else 0f, tween(STATE_MS), label = "card-ring")
    val titleColor by animateColorAsState(if (hovered) TextColor else Muted, tween(STATE_MS), label = "card-title")
    val ringColor = FocusRing
    // Lage der Kachel merken: Das Detail-Fenster wächst beim Öffnen von hier aus auf.
    val anchor = LocalDetailAnchor.current
    var coords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val focus = remember { FocusRequester() }
    // Verschwindet die Kachel (Player statt Startseite, Reihe scrollt weg), darf der Anker nicht auf ihren toten
    // Requester zeigen – sonst ginge die Fokus-Rückgabe beim Schließen ins Leere (Compose warnt nur noch).
    DisposableEffect(anchor, focus) { onDispose { if (anchor.tileFocus === focus) anchor.tileFocus = null } }
    val open = {
        coords?.takeIf { it.isAttached }?.let { anchor.tileCenter = it.boundsInWindow().center }
        anchor.tileFocus = focus
        onClick()
    }

    val menu = listOfNotNull(
        ContextMenuItem(if (live) "Ansehen" else "Öffnen", open),
        onToggleFavorite?.let { ContextMenuItem(favoriteMenuLabel(favorite), it) },
    )
    Column(
        (if (fillCell) modifier.fillMaxWidth() else modifier.width(w))
            .graphicsLayer { scaleX = scale; scaleY = scale },
    ) {
        WithContextMenu(menu) {
        Card(
            onClick = open,
            interactionSource = interaction,
            shape = Corner,
            colors = CardDefaults.cardColors(containerColor = Surface1),
            border = BorderStroke(1.dp, Line),
            modifier = Modifier
                .then(if (fillCell) Modifier.fillMaxWidth().aspectRatio(if (wide) WIDE_RATIO else POSTER_RATIO) else Modifier.size(w, h))
                .drawWithContent {
                    drawContent()
                    if (ring > 0f) {
                        val inset = HOVER_RING.toPx() / 2
                        drawRoundRect(
                            ringColor.copy(alpha = ring), topLeft = Offset(-inset, -inset), size = Size(size.width + 2 * inset, size.height + 2 * inset),
                            cornerRadius = CornerRadius(4.dp.toPx() + inset), style = Stroke(HOVER_RING.toPx()),
                        )
                    }
                }
                .handCursor().hoverable(interaction).focusRequester(focus)
                .onGloballyPositioned { coords = it }.testTag("media-card:${item.name}"),
        ) {
            Box(Modifier.fillMaxSize()) {
                when {
                    live -> Box(Modifier.fillMaxSize().padding(16.dp), Alignment.Center) { ChannelLogo(item, 64.dp) }
                    item.logo != null -> AsyncImage(item.logo, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    else -> {
                        // Ohne Cover: Art des Inhalts als Symbol plus Titel, damit die Karte nicht leer wirkt.
                        Icon(sectionIcon(item.section), null, tint = Line, modifier = Modifier.align(Alignment.TopStart).padding(14.dp).size(36.dp))
                        Column(Modifier.align(Alignment.BottomStart).padding(14.dp)) {
                            Headline(item.name, 18.sp, maxLines = 4)
                            posterFacts(item)?.let {
                                Text(it, color = Muted, fontSize = 12.sp, fontFamily = Mono, maxLines = 1, modifier = Modifier.padding(top = 4.dp))
                            }
                        }
                    }
                }
                // Jahr und Bewertung auf dem Cover (wie TV), auf dunklem Grund unten links.
                if (!live && item.logo != null) posterFacts(item)?.let {
                    Text(
                        it, color = TextColor, fontSize = 13.sp, maxLines = 1,
                        modifier = Modifier.align(Alignment.BottomStart).padding(8.dp).background(Bg.copy(alpha = 0.8f), SmallCorner)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
                if (onToggleFavorite != null) FavoriteToggle(favorite, hovered, onToggleFavorite)
                if (progress > 0f) ProgressBar(progress, Modifier.align(Alignment.BottomCenter).fillMaxWidth())
            }
        }
        }
        // Ohne Cover steht der Titel schon groß in der Karte – dann keine zweite Unterschrift (außer einer eigenen Beschriftung).
        if (caption != null) CardCaption(caption.first, caption.second, titleColor)
        else if (live || item.logo != null) Text(
            splitProviderTag(item.name).name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 14.sp,
            color = titleColor, modifier = Modifier.padding(top = 8.dp, start = 1.dp),
        )
    }
}

/** Rechtsklick-Menü um [content]; ohne Einträge gibt es keins. */
@Composable
fun WithContextMenu(items: List<ContextMenuItem>, content: @Composable () -> Unit) {
    if (items.isEmpty()) content() else ContextMenuArea(items = { items }, content = content)
}

fun favoriteMenuLabel(favorite: Boolean) = if (favorite) "Aus Favoriten entfernen" else "Zu Favoriten hinzufügen"

/** Hochformat (Filme, Serien) ist schmal, Sender und Folgen sind breit. */
private val PosterWidth = 160.dp
private val WideWidth = 220.dp

/** Kartengröße je Art: Sender und einzelne Folgen breit, Filme und Serien im Hochformat. */
fun cardSize(item: Item): Pair<Dp, Dp> = when {
    item.section == Section.LIVE -> WideWidth to 124.dp
    item.section == Section.SERIES && !item.isSeriesFolder -> WideWidth to 124.dp
    else -> PosterWidth to 236.dp
}

/** Rasterspalten passen sich dem Fenster an; die Karten füllen ihre Zelle (`fillCell`), also bleiben keine Lücken. */
fun cardColumns(wide: Boolean): GridCells = GridCells.Adaptive(if (wide) 210.dp else 150.dp)

/** Hover der Karte: Vergrößerung und Ringbreite wie der Fokus der TV-App. */
internal const val HOVER_SCALE = 1.08f
private val HOVER_RING = 3.dp
private const val POSTER_RATIO = 2f / 3f
private const val WIDE_RATIO = 16f / 9f

/** Titel (eine Zeile, hellt beim Überfahren auf wie der Name) und gedämpfter Untertitel unter einer Karte. */
@Composable
private fun CardCaption(title: String, subtitle: String?, titleColor: Color) {
    Column(Modifier.padding(top = 8.dp, start = 1.dp)) {
        Text(splitProviderTag(title).name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 14.sp, color = titleColor)
        subtitle?.let {
            Text(it, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 13.sp, color = Muted, modifier = Modifier.testTag("card-subtitle"))
        }
    }
}
