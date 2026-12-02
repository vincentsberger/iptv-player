package de.vincentsberger.iptvplayer.desktop.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.vincentsberger.iptvplayer.desktop.player.VlcSetup
import de.vincentsberger.iptvplayer.shared.AppState
import de.vincentsberger.iptvplayer.shared.Device
import de.vincentsberger.iptvplayer.shared.OpenSourceLicenses
import de.vincentsberger.iptvplayer.shared.brand.APP_NAME
import de.vincentsberger.iptvplayer.shared.brand.AppInfo
import uk.co.caprica.vlcj.binding.LibVlc

/** „Neuigkeiten“: Versionsverlauf öffnen (Ebene über dem Fenster, [ReleaseNotesLayer]). */
@Composable
internal fun NewsSettings(app: AppState) {
    SecondaryButton("Versionsverlauf", Icons.Rounded.History, modifier = Modifier.testTag("settings:versions")) { app.showVersionHistory() }
}

/**
 * „Über VistoPlayer“: Version und Build, Entwickler, Lizenz, Links (öffnen im Browser), Open-Source-Lizenzen und Systeminfo
 * für Fehlermeldungen. Angaben aus [AppInfo] – gleich auf TV, PC und iPhone.
 */
@Composable
internal fun AboutSettings() {
    var licenses by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LogoMark(40.dp)
            Column(Modifier.padding(start = 14.dp)) {
                Text(APP_NAME, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Text("Version ${appVersion.ifEmpty { "(Entwicklung)" }} · Build ${AppInfo.build}", color = Muted, fontSize = 13.sp, fontFamily = Mono)
            }
        }
        Text("Entwickelt von ${AppInfo.DEVELOPER}", color = TextColor)
        Text("${AppInfo.COPYRIGHT} · Lizenz: ${AppInfo.LICENSE_NAME}", color = Muted, fontSize = 13.sp)
        Text("${AppInfo.PRIVACY_SHORT} ${AppInfo.NO_CONTENT}", color = Muted, fontSize = 13.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 4.dp)) {
            SecondaryButton("Quellcode", Icons.Rounded.Code) { openInBrowser(AppInfo.SOURCE_URL) }
            SecondaryButton("Fehler melden & Ideen", Icons.Rounded.BugReport) { openInBrowser(AppInfo.ISSUES_URL) }
            SecondaryButton("Datenschutz", Icons.Rounded.PrivacyTip) { openInBrowser(AppInfo.PRIVACY_URL) }
        }
        SecondaryButton(if (licenses) "Open-Source-Lizenzen ausblenden" else "Open-Source-Lizenzen", Icons.Rounded.Description) { licenses = !licenses }
        if (licenses) {
            OpenSourceLicenses.forDevice(Device.PC).forEach {
                Text(
                    "${it.name} · ${it.license}", color = TextSoft, fontSize = 13.sp,
                    modifier = Modifier.handCursor().clickable { openInBrowser(it.url) },
                )
            }
        }
        Kicker("Systeminfo", modifier = Modifier.padding(top = 6.dp))
        Text(systemInfo(), color = TextSoft, fontSize = 13.sp, fontFamily = Mono)
    }
}

/** Betriebssystem, Java und libVLC – zum Kopieren in eine Fehlermeldung. */
private fun systemInfo(): String {
    fun prop(name: String) = System.getProperty(name).orEmpty()
    val vlc = runCatching { if (VlcSetup.available) LibVlc.libvlc_get_version() else null }.getOrNull() ?: "nicht geladen"
    return "${prop("os.name")} ${prop("os.version")} (${prop("os.arch")}) · Java ${prop("java.version")} · libVLC $vlc"
}
