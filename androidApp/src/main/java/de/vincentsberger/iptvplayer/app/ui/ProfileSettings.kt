package de.vincentsberger.iptvplayer.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import de.vincentsberger.iptvplayer.shared.AppState

/** Kennung für „neues Profil“ im Bearbeiten-Zustand (echte Profile haben Ziffern als Kennung). */
private const val NEW_PROFILE = "new"

/**
 * Profile verwalten: wechseln, anlegen, umbenennen, löschen. Jede Person am gemeinsamen Fernseher hat eigenen
 * Verlauf, eigene Favoriten und Suchen; Filter und Einstellungen gelten für alle.
 */
@Composable
fun ProfileSettings(vm: AppState) {
    // Kennung des Profils, dessen Name gerade bearbeitet wird ([NEW_PROFILE] = neues), sonst null.
    var editing by remember { mutableStateOf<String?>(null) }
    var name by remember { mutableStateOf("") }
    var confirmRemove by remember { mutableStateOf<String?>(null) }

    fun save() {
        val id = editing ?: return
        val ok = if (id == NEW_PROFILE) vm.addProfile(name) != null else vm.renameProfile(id, name)
        if (!ok) { Feedback.show("Bitte einen Namen eingeben"); return }
        Feedback.show(if (id == NEW_PROFILE) "Profil „${name.trim()}“ angelegt" else "Profil umbenannt")
        editing = null
    }

    SettingsPanel("Profile") {
        Text("Jede Person hat eigenen Verlauf, eigene Favoriten und Suchen. Filter und Einstellungen gelten für alle.", color = Muted, fontSize = 15.sp)
        vm.profiles.forEach { profile ->
            val active = profile.id == vm.activeProfile.id
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                Text(
                    profile.name + if (active) " · aktiv" else "", fontSize = 16.sp, maxLines = 1,
                    color = if (active) TextColor else TextSoft, modifier = Modifier.weight(1f),
                )
                if (!active) {
                    TvButton("Wechseln", Modifier.testTag("profile:switch:${profile.id}"), icon = Icons.Rounded.SwapHoriz) {
                        vm.switchProfile(profile.id); Feedback.show("Gewechselt zu ${profile.name}")
                    }
                }
                TvButton("Umbenennen", Modifier.testTag("profile:rename:${profile.id}"), icon = Icons.Rounded.Edit) {
                    editing = profile.id; name = profile.name
                }
                if (vm.profiles.size > 1) {
                    val asking = confirmRemove == profile.id
                    TvButton(
                        if (asking) "Wirklich löschen?" else "Löschen", Modifier.testTag("profile:remove:${profile.id}"),
                        icon = Icons.Rounded.DeleteOutline, style = if (asking) ButtonStyle.Primary else ButtonStyle.Danger,
                    ) {
                        if (!asking) { confirmRemove = profile.id; return@TvButton }
                        confirmRemove = null
                        if (vm.removeProfile(profile.id)) Feedback.show("Profil gelöscht")
                    }
                }
            }
        }
        if (editing != null) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TvTextField(
                    name, { name = it }, "Name", Modifier.testTag("profile:name").weight(1f), leading = Icons.Rounded.Person,
                    keyboardType = KeyboardType.Text, imeAction = ImeAction.Done, onDone = ::save,
                )
                TvButton("Speichern", Modifier.testTag("profile:save"), icon = Icons.Rounded.Check, style = ButtonStyle.Primary) { save() }
            }
        } else {
            TvButton("Profil hinzufügen", Modifier.testTag("profile:add"), icon = Icons.Rounded.Add) {
                editing = NEW_PROFILE; name = "Profil ${vm.profiles.size + 1}"
            }
        }
    }
}
