package de.vincentsberger.iptvplayer.desktop.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.vincentsberger.iptvplayer.desktop.download.LocalDownloads

/** Fortschritt als gerader Balken – kein Verlauf, keine Kapsel. */
@Composable
fun ProgressBar(progress: Float, modifier: Modifier = Modifier, height: Dp = 3.dp) {
    Box(modifier.height(height).background(Line)) {
        Box(Modifier.fillMaxWidth(progress.coerceIn(0f, 1f)).fillMaxHeight().background(Signal))
    }
}

@Composable
fun Loading(text: String) {
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        LogoLoader(56.dp, text)
    }
}

@Composable
fun ErrorView(message: String, onDownloads: (() -> Unit)? = null, onRetry: () -> Unit) {
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(Icons.Rounded.CloudOff, null, tint = Danger, modifier = Modifier.padding(bottom = 16.dp).size(44.dp))
        Headline("Das hat nicht geklappt", 28.sp)
        Text(message, color = Muted, modifier = Modifier.padding(top = 8.dp, bottom = 20.dp))
        PrimaryButton("Erneut versuchen", onClick = onRetry)
        // Ohne Internet: Heruntergeladenes läuft trotzdem.
        if (onDownloads != null && LocalDownloads.current.doneItems().isNotEmpty()) {
            SecondaryButton("Zu den Downloads", Icons.Rounded.DownloadForOffline, modifier = Modifier.padding(top = 10.dp), onClick = onDownloads)
        }
    }
}

@Composable
fun EmptyView(title: String, text: String, icon: ImageVector? = null) {
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        if (icon != null) Icon(icon, null, tint = Muted, modifier = Modifier.padding(bottom = 16.dp).size(48.dp))
        Headline(title, 28.sp)
        Text(text, color = Muted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 10.dp).width(440.dp))
    }
}
