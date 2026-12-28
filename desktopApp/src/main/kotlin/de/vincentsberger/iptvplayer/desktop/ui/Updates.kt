package de.vincentsberger.iptvplayer.desktop.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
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
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.vincentsberger.iptvplayer.desktop.update.DebUpdater
import de.vincentsberger.iptvplayer.desktop.update.UpdateStep
import de.vincentsberger.iptvplayer.shared.AppState
import de.vincentsberger.iptvplayer.shared.DeviceNotes
import de.vincentsberger.iptvplayer.shared.LatestRelease
import de.vincentsberger.iptvplayer.shared.UpdatePlatform
import kotlinx.coroutines.launch
import java.io.File

/** Laufende Version (aus dem Build) – leer beim Entwickeln ohne Paket. */
internal val appVersion: String get() = System.getProperty("iptvplayer.version").orEmpty()

/**
 * Fassung aus dem Microsoft Store (`build-msix.ps1` setzt `-Diptvplayer.store=true`): Updates liefert der Store. Die App
 * fragt dann nie bei GitHub nach – ein GitHub-Update legte sonst eine .msi neben die Store-App.
 */
internal val isStoreBuild: Boolean get() = System.getProperty("iptvplayer.store") == "true"

internal const val STORE_UPDATES_TEXT = "Updates kommen über den Microsoft Store."

/** Seite im Browser öffnen. */
internal fun openInBrowser(url: String) {
    runCatching { java.awt.Desktop.getDesktop().browse(java.net.URI(url)) }
}

/** Selbst-Update der laufenden App (Main.kt); Standard ohne – dann führt der Hinweis zur Download-Seite. */
internal val LocalUpdater = staticCompositionLocalOf { DebUpdater(appPath = null, dir = File("")) }

/** Beendet die App ordentlich und startet sie neu (Main.kt) – nach einem Update. */
internal val LocalRestart = staticCompositionLocalOf<() -> Unit> { {} }

/**
 * Knopf zum Update: unter Linux (App aus dem .deb) gleich installieren – mit Fortschritt, Passwortabfrage des Systems und
 * Neustart –, sonst die Download-Seite öffnen (Windows-Installer, entpackte App).
 */
@Composable
internal fun UpdateAction(release: LatestRelease) {
    val updater = LocalUpdater.current
    if (!updater.canInstall(release)) {
        PrimaryButton("Download-Seite öffnen", Icons.Rounded.SystemUpdate) { openInBrowser(release.pageUrl) }
        return
    }
    when (val step = updater.step) {
        is UpdateStep.Loading -> Column(Modifier.width(260.dp).testTag("update:loading")) {
            Text("Wird geladen · ${(step.progress * 100).toInt()} %", color = Muted, fontSize = 14.sp)
            ProgressBar(step.progress, Modifier.fillMaxWidth().padding(top = 6.dp))
        }
        UpdateStep.Installing -> Text("Wird installiert – bitte mit deinem Passwort bestätigen.", color = Muted, fontSize = 14.sp)
        is UpdateStep.Installed -> PrimaryButton("Neu starten", Icons.Rounded.RestartAlt, onClick = LocalRestart.current)
        UpdateStep.Idle -> PrimaryButton("Jetzt installieren", Icons.Rounded.SystemUpdate) { updater.install(release) }
        is UpdateStep.Failed -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(step.message, color = Danger, fontSize = 14.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                PrimaryButton("Erneut versuchen", Icons.Rounded.Refresh) { updater.install(release) }
                SecondaryButton("Download-Seite öffnen") { openInBrowser(release.pageUrl) }
            }
        }
    }
}

/** „Version 2.9.0 ist verfügbar.“ bzw. „… ist installiert.“, sobald nur noch der Neustart fehlt. */
@Composable
private fun updateTitle(release: LatestRelease): String {
    val installed = LocalUpdater.current.step as? UpdateStep.Installed
    return if (installed?.version == release.version) "Version ${release.version} ist installiert." else "Version ${release.version} ist verfügbar."
}

/** Updates am PC: Hinweis, Vorschau und [UpdateAction]. */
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
            Text(updateTitle(update), color = TextColor)
            update.notes?.let { UpdatePreview(it) }
            UpdateAction(update)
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
internal fun UpdateHint(release: LatestRelease) {
    Row(
        Modifier.padding(start = 40.dp, end = 40.dp, bottom = 14.dp).panel().padding(horizontal = 22.dp, vertical = 14.dp).testTag("update-hint"),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(Icons.Rounded.SystemUpdate, null, tint = Signal, modifier = Modifier.size(26.dp))
        Text(updateTitle(release), fontSize = 17.sp, modifier = Modifier.weight(1f, fill = false))
        UpdateAction(release)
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
