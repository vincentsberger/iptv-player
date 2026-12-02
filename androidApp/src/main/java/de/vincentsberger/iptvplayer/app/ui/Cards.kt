package de.vincentsberger.iptvplayer.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.Star
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import coil.compose.AsyncImage
import de.vincentsberger.iptvplayer.app.download.Downloads
import de.vincentsberger.iptvplayer.shared.data.Item
import de.vincentsberger.iptvplayer.shared.data.splitProviderTag
import de.vincentsberger.iptvplayer.shared.posterFacts

private fun Modifier.onFocused(action: () -> Unit) = onFocusChanged { if (it.isFocused) action() }

@Composable
internal fun cardColors() = ClickableSurfaceDefaults.colors(
    containerColor = Surface1, contentColor = TextColor,
    focusedContainerColor = Surface2, focusedContentColor = TextColor,
)

@Composable
internal fun cardBorder() = ClickableSurfaceDefaults.border(
    border = Border(BorderStroke(1.dp, Line)),
    focusedBorder = Border(BorderStroke(3.dp, FocusBg)),
)

@Composable
private fun BoxScope.FavoriteBadge() {
    Box(
        Modifier.align(Alignment.TopEnd).padding(8.dp).size(26.dp).background(Bg.copy(alpha = 0.85f), SmallCorner),
        Alignment.Center,
    ) { Icon(Icons.Rounded.Star, tint = Signal, size = 16.dp) }
}

/** Gesehene Folge: Haken oben rechts (dort sitzt bei Folgen sonst nichts – Folgen haben keinen Favoriten-Stern). */
@Composable
private fun BoxScope.WatchedBadge() {
    Box(
        Modifier.align(Alignment.TopEnd).padding(8.dp).size(26.dp).background(Bg.copy(alpha = 0.85f), SmallCorner),
        Alignment.Center,
    ) { Icon(Icons.Rounded.CheckCircle, tint = Signal, size = 16.dp) }
}

/** Heruntergeladen: auch ohne Internet abspielbar. */
@Composable
private fun BoxScope.OfflineBadge() {
    Row(
        Modifier.align(Alignment.TopStart).padding(8.dp).background(Bg.copy(alpha = 0.88f), SmallCorner).padding(horizontal = 7.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.DownloadForOffline, tint = Signal, size = 16.dp)
        Text("Offline", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 4.dp))
    }
}

/** Hochformat-Cover für Filme und Serien. */
@Composable
fun PosterCard(
    item: Item,
    favorite: Boolean,
    progress: Float,
    onFocus: () -> Unit,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    wide: Boolean = false,
    /** Im Grid: Zellbreite füllen und das Seitenverhältnis halten (feste Größe würde das Cover beschneiden). */
    fillCell: Boolean = false,
    /** Gesehene Folge: Haken statt Favoriten-Stern. */
    watched: Boolean = false,
    /** Eigene feste Größe statt 260 × 146 bzw. 150 × 222 (z. B. kleinere Folgenbilder); [fillCell] hat Vorrang. */
    size: DpSize? = null,
) {
    Surface(
        onClick = onClick,
        onLongClick = onLongClick,
        modifier = modifier.onFocused(onFocus).itemHints(item).then(
            if (fillCell) Modifier.fillMaxWidth().aspectRatio(if (wide) 16f / 9f else 2f / 3f)
            else Modifier.size(size ?: DpSize(if (wide) 260.dp else 150.dp, if (wide) 146.dp else 222.dp)),
        ),
        shape = ClickableSurfaceDefaults.shape(Corner),
        colors = cardColors(),
        border = cardBorder(),
        scale = tvScale(1.08f),
    ) {
        if (item.logo != null) {
            AsyncImage(item.logo, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            // Ohne Cover: Art des Inhalts als Symbol plus Titel, damit die Karte nicht leer wirkt.
            Box(Modifier.fillMaxSize()) {
                Icon(sectionIcon(item.section), Modifier.align(Alignment.TopStart).padding(12.dp), tint = Line, size = 34.dp)
                Headline(item.name, 17.sp, Modifier.align(Alignment.BottomStart).padding(12.dp), maxLines = 4)
            }
        }
        if (favorite) FavoriteBadge() else if (watched) WatchedBadge()
        if (Downloads.isDone(item.url)) OfflineBadge()
        // Jahr und Bewertung aus der Liste, auf dunklem Grund unten links (ohne Detailabfrage).
        if (item.logo != null) posterFacts(item)?.let {
            Box(Modifier.fillMaxSize()) {
                Text(
                    it, color = Color.White, fontSize = 13.sp,
                    modifier = Modifier.align(Alignment.BottomStart).padding(8.dp).background(Color(0xCC000000), SmallCorner).padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }
        if (progress > 0f) ProgressBar(progress, Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(8.dp))
    }
}

/** Querformat-Kachel mit Senderlogo. */
@Composable
fun LogoCard(
    item: Item,
    favorite: Boolean,
    onFocus: () -> Unit,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        onLongClick = onLongClick,
        modifier = modifier.onFocused(onFocus).itemHints(item).size(width = 190.dp, height = 112.dp),
        shape = ClickableSurfaceDefaults.shape(Corner),
        colors = cardColors(),
        border = cardBorder(),
        scale = tvScale(1.08f),
    ) {
        Column(Modifier.fillMaxSize().padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            ChannelLogo(item, 56.dp)
            Text(splitProviderTag(item.name).name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 15.sp, modifier = Modifier.padding(top = 6.dp))
        }
        if (favorite) FavoriteBadge()
    }
}

@Composable
fun ChannelLogo(item: Item, size: Dp, modifier: Modifier = Modifier) {
    if (item.logo != null) {
        // Senderlogos sind meist breiter als hoch → breiter Rahmen, sonst bleiben sie winzig.
        AsyncImage(item.logo, null, contentScale = ContentScale.Fit, modifier = modifier.size(width = size * 1.6f, height = size))
    } else {
        // Ohne Logo der Anfangsbuchstabe statt einer Kürzel-Kachel.
        Box(modifier.size(size), Alignment.Center) {
            Headline(item.name.trim().take(1).uppercase(), (size.value * 0.55f).sp, color = Muted)
        }
    }
}
