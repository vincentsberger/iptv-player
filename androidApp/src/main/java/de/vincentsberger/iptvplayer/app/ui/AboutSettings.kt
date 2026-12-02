package de.vincentsberger.iptvplayer.app.ui

import android.os.Build
import androidx.annotation.OptIn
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.MediaLibraryInfo
import androidx.media3.common.util.UnstableApi
import androidx.tv.material3.Text
import de.vincentsberger.iptvplayer.app.update.Updater
import de.vincentsberger.iptvplayer.shared.AppState
import de.vincentsberger.iptvplayer.shared.Device
import de.vincentsberger.iptvplayer.shared.OpenSourceLicenses
import de.vincentsberger.iptvplayer.shared.brand.APP_NAME
import de.vincentsberger.iptvplayer.shared.brand.AppInfo

/** Ein Link der „Über“-Seite – am Fernseher als QR-Code, weil es keinen Browser gibt. */
private enum class AboutLink(val label: String, val url: String) {
    SOURCE("Quellcode", AppInfo.SOURCE_URL),
    ISSUES("Fehler melden & Ideen", AppInfo.ISSUES_URL),
    PRIVACY("Datenschutz", AppInfo.PRIVACY_URL),
}

/**
 * Einstellungen → App → „Über VistoPlayer“: Version und Build, Entwickler, Lizenz, Links (QR-Code), Versionsverlauf, Open-Source-Lizenzen und
 * Systeminfo für Fehlermeldungen. Angaben aus [AppInfo] – gleich auf TV, PC und iPhone.
 */
@OptIn(UnstableApi::class)
@Composable
internal fun AboutSettings(vm: AppState) {
    val context = LocalContext.current
    val version = remember { Updater.currentVersion(context) }
    var link by rememberSaveable { mutableStateOf<AboutLink?>(null) }
    var licenses by rememberSaveable { mutableStateOf(false) }
    SettingsPanel("Über $APP_NAME") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LogoMark(48.dp)
            Column(Modifier.padding(start = 16.dp)) {
                Text(APP_NAME, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
                Text("Version $version · Build ${AppInfo.build}", color = Muted, fontSize = 15.sp, fontFamily = Mono)
            }
        }
        Text("Entwickelt von ${AppInfo.DEVELOPER}", fontSize = 16.sp, fontWeight = FontWeight.Medium)
        Text("${AppInfo.COPYRIGHT} · Lizenz: ${AppInfo.LICENSE_NAME}", color = Muted, fontSize = 15.sp)
        Text("${AppInfo.PRIVACY_SHORT} ${AppInfo.NO_CONTENT}", color = Muted, fontSize = 15.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 6.dp)) {
            AboutLink.entries.forEach { l ->
                TvButton(l.label, Modifier.testTag("about:link:${l.name.lowercase()}"), icon = l.icon, selected = link == l) {
                    link = if (link == l) null else l
                }
            }
        }
        link?.let { l ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                QrCode(l.url, 160.dp, Modifier.testTag("about:qr"))
                Column(Modifier.padding(start = 24.dp)) {
                    Text(l.label, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                    Text("Mit der Handy-Kamera scannen oder abtippen:", color = Muted, fontSize = 15.sp)
                    Text(AppInfo.short(l.url), color = TextSoft, fontSize = 15.sp, fontFamily = Mono)
                }
            }
        }
        // Hier statt bei den Updates: Store-Fassungen haben keinen Update-Bereich, den Verlauf aber auch.
        TvButton("Versionsverlauf", Modifier.testTag("settings:versions"), icon = Icons.Rounded.History) { vm.showVersionHistory() }
        TvButton(
            if (licenses) "Open-Source-Lizenzen ausblenden" else "Open-Source-Lizenzen",
            Modifier.testTag("about:licenses"), icon = Icons.Rounded.Description, selected = licenses,
        ) { licenses = !licenses }
        if (licenses) {
            OpenSourceLicenses.forDevice(Device.TV).forEach {
                Text("${it.name} · ${it.license}", fontSize = 15.sp)
                Text(AppInfo.short(it.url), color = Muted, fontSize = 14.sp, fontFamily = Mono)
            }
        }
        Kicker("Systeminfo", modifier = Modifier.padding(top = 8.dp))
        Text("${Build.MANUFACTURER} ${Build.MODEL}", color = TextSoft, fontSize = 15.sp)
        Text("Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) · Media3 ${MediaLibraryInfo.VERSION}", color = TextSoft, fontSize = 15.sp)
    }
}

private val AboutLink.icon
    get() = when (this) {
        AboutLink.SOURCE -> Icons.Rounded.Code
        AboutLink.ISSUES -> Icons.Rounded.BugReport
        AboutLink.PRIVACY -> Icons.Rounded.PrivacyTip
    }
