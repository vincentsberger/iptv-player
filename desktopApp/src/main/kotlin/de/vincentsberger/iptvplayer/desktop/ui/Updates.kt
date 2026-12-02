package de.vincentsberger.iptvplayer.desktop.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.vincentsberger.iptvplayer.shared.AppState
import de.vincentsberger.iptvplayer.shared.DeviceNotes
import de.vincentsberger.iptvplayer.shared.UpdatePlatform
import kotlinx.coroutines.launch

/** Laufende Version (aus dem Build) – leer beim Entwickeln ohne Paket. */
internal val appVersion: String get() = System.getProperty("iptvplayer.version").orEmpty()

/**
 * Fassung aus dem Microsoft Store (`build-msix.ps1` setzt `-Diptvplayer.store=true`): Updates liefert der Store. Die App
 * fragt dann nie bei GitHub nach – ein GitHub-Update legte sonst eine .msi neben die Store-App.
 */
internal val isStoreBuild: Boolean get() = System.getProperty("iptvplayer.store") == "true"

internal const val STORE_UPDATES_TEXT = "Updates kommen über den Microsoft Store."

/** Download-Seite im Browser öffnen (am PC installiert man das neue Paket selbst). */
internal fun openInBrowser(url: String) {
    runCatching { java.awt.Desktop.getDesktop().browse(java.net.URI(url)) }
}

/** Updates am PC: nur Hinweis und Link – installieren übernimmt das Paket (Windows-Installer bzw. .deb). */
@Composable
internal fun UpdateSettings(app: AppState) {
    val scope = rememberCoroutineScope()
    var checking by remember { mutableStateOf(false) }
    var upToDate by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (isStoreBuild) {
            Text(STORE_UPDATES_TEXT, color = Muted)
            return@Column
        }
        val update = app.availableUpdate
        if (update != null) {
            Text("Version ${update.version} ist verfügbar.", color = TextColor)
            update.notes?.let { UpdatePreview(it) }
            PrimaryButton("Download-Seite öffnen", Icons.Rounded.SystemUpdate) { openInBrowser(update.pageUrl) }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                SecondaryButton(if (checking) "Wird geprüft …" else "Nach Updates suchen", Icons.Rounded.Refresh) {
                    if (checking || appVersion.isEmpty()) return@SecondaryButton
                    scope.launch {
                        checking = true
                        upToDate = app.checkForUpdate(appVersion, DesktopUpdates, force = true) == null
                        checking = false
                    }
                }
                if (upToDate) Text("Du hast die neueste Version.", color = Muted)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Checkbox(app.updateCheck, { app.updateCheck = it })
            Text("Einmal am Tag automatisch nachsehen (bei GitHub)", color = Muted)
        }
    }
}

/** Neue Version: eigene Fläche mit Symbol in Bernstein und Hauptknopf (Muster TV `StartScreen`). */
@Composable
internal fun UpdateHint(version: String, onOpen: () -> Unit) {
    Row(
        Modifier.padding(start = 40.dp, end = 40.dp, bottom = 14.dp).panel().padding(horizontal = 22.dp, vertical = 14.dp).testTag("update-hint"),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(Icons.Rounded.SystemUpdate, null, tint = Signal, modifier = Modifier.size(26.dp))
        Text("Version $version ist verfügbar.", fontSize = 17.sp, modifier = Modifier.weight(1f, fill = false))
        PrimaryButton("Download-Seite öffnen", onClick = onOpen)
    }
}

/** Welche Release-Datei für diese PC-App zählt (.msi unter Windows, sonst .deb). */
internal val DesktopUpdates = UpdatePlatform.desktop(System.getProperty("os.name").orEmpty())

/** Vorschau im Update-Hinweis: höchstens fünf Punkte der angebotenen Version für den PC. */
@Composable
private fun UpdatePreview(notes: DeviceNotes) {
    val points = notes.new + notes.improved + notes.fixed
    Kicker("Das ist neu")
    points.take(PREVIEW_POINTS).forEach { Text("•  $it", color = TextSoft, fontSize = 14.sp) }
    if (points.size > PREVIEW_POINTS) Text("… und weitere", color = Muted, fontSize = 13.sp)
}

private const val PREVIEW_POINTS = 5
