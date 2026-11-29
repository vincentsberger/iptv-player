package de.vincentsberger.iptvplayer.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text

/** Taste(n) und was sie auslösen – eine Zeile der Übersicht. */
private class KeyHelp(val keys: String, val action: String)

/**
 * Tastenbelegung der Fernbedienung, erhoben aus [playerActionFor] und den Browse-Bildschirmen.
 * Ändert sich dort eine Belegung, gehört diese Liste mit angepasst.
 */
private val remoteKeyGroups: List<Pair<String, List<KeyHelp>>> = listOf(
    "Überall" to listOf(
        KeyHelp("▲ ▼ ◀ ▶", "Bewegen"),
        KeyHelp("OK", "Auswählen"),
        KeyHelp("OK halten", "Kontextmenü (Favorit, Kategorie ausblenden …)"),
        KeyHelp("Zurück", "Eine Ebene zurück"),
    ),
    "Live TV" to listOf(
        KeyHelp("0 – 9", "Senderwahl per Nummer"),
        KeyHelp("▲ ▼  CH+ CH−", "Zappen"),
        KeyHelp("OK", "Senderliste mit Programm"),
        KeyHelp("◀ ▶", "Sender-Info"),
        KeyHelp("Menü  OK halten", "Ton, Untertitel, Bildformat"),
        KeyHelp("L  Letzter-Sender-Taste", "Letzter Sender"),
        KeyHelp("S", "Schlaf-Timer"),
    ),
    "Filme & Serien" to listOf(
        KeyHelp("OK  ⏯", "Pause / weiter"),
        KeyHelp("◀ ▶  ⏪ ⏩", "Spulen (halten = schneller)"),
        KeyHelp("▲", "Info (bei Serien: vorige Folge)"),
        KeyHelp("▼  Menü", "Ton, Untertitel, Bildformat (bei Serien ▼: nächste Folge)"),
    ),
)

/** Abschnitt „Fernbedienung“ in den Einstellungen: feste Übersicht, die Tastenleisten je Element bleiben. */
@Composable
internal fun RemoteKeysSettings() {
    SettingsPanel("Fernbedienung") {
        Column(Modifier.testTag("settings:remote-keys")) {
            remoteKeyGroups.forEach { (group, keys) ->
                Text(group, color = Muted, fontSize = 15.sp, modifier = Modifier.padding(top = 10.dp, bottom = 4.dp))
                keys.forEach { help ->
                    Row(Modifier.padding(vertical = 3.dp)) {
                        Text(help.keys, fontFamily = Mono, fontSize = 15.sp, modifier = Modifier.width(240.dp))
                        Text(help.action, fontSize = 16.sp)
                    }
                }
            }
        }
    }
}
