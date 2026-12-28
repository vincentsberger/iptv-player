package de.vincentsberger.iptvplayer.desktop.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.vincentsberger.iptvplayer.shared.AppState
import de.vincentsberger.iptvplayer.shared.data.Profile

/** Kennung für „neues Profil“ im Bearbeiten-Zustand (echte Profile haben Ziffern als Kennung). */
private const val NEW_PROFILE = "new"

/** Profile verwalten: wechseln, anlegen, umbenennen, löschen (mit Rückfrage; das letzte bleibt). */
@Composable
internal fun ProfileSettings(app: AppState) {
    // Kennung des Profils, dessen Name gerade bearbeitet wird ([NEW_PROFILE] = neues), sonst null.
    var editing by remember { mutableStateOf<String?>(null) }
    var removing by remember { mutableStateOf<Profile?>(null) }

    Text("Jede Person hat eigenen Verlauf, eigene Favoriten, Suchen und Farben. Filter und Einstellungen gelten für alle.", color = Muted, fontSize = 14.sp)
    app.profiles.forEach { profile ->
        if (editing == profile.id) {
            ProfileNameField(profile.name, onCancel = { editing = null }) { name -> app.renameProfile(profile.id, name).also { if (it) editing = null } }
        } else {
            ProfileRow(app, profile, onRename = { editing = profile.id }, onRemove = { removing = profile })
        }
    }
    if (editing == NEW_PROFILE) {
        ProfileNameField("Profil ${app.profiles.size + 1}", onCancel = { editing = null }) { name ->
            (app.addProfile(name) != null).also { if (it) editing = null }
        }
    } else {
        SecondaryButton("Profil hinzufügen", Icons.Rounded.Add, modifier = Modifier.padding(top = 6.dp).testTag("profile:add")) { editing = NEW_PROFILE }
    }
    removing?.let { profile ->
        ConfirmDialog(
            title = "Profil löschen?",
            text = "„${profile.name}“ wird mit Verlauf, Favoriten und Suchen gelöscht. Das lässt sich nicht rückgängig machen.",
            confirmLabel = "Löschen",
            onConfirm = { app.removeProfile(profile.id); removing = null },
            onDismiss = { removing = null },
        )
    }
}

@Composable
private fun ProfileRow(app: AppState, profile: Profile, onRename: () -> Unit, onRemove: () -> Unit) {
    val active = profile.id == app.activeProfile.id
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            profile.name + if (active) " · aktiv" else "", color = if (active) TextColor else TextSoft, maxLines = 1, overflow = TextOverflow.Ellipsis,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal, modifier = Modifier.weight(1f),
        )
        if (!active) {
            SecondaryButton("Wechseln", Icons.Rounded.SwapHoriz, modifier = Modifier.testTag("profile:switch:${profile.id}")) { app.switchProfile(profile.id) }
        }
        SecondaryButton("Umbenennen", Icons.Rounded.Edit, modifier = Modifier.testTag("profile:rename:${profile.id}"), onClick = onRename)
        if (app.profiles.size > 1) {
            SecondaryButton(
                "Löschen", Icons.Rounded.DeleteOutline, danger = true, modifier = Modifier.testTag("profile:remove:${profile.id}"), onClick = onRemove,
            )
        }
    }
}

/** Namensfeld mit Speichern (auch Enter) und Abbrechen. [onSave] liefert false, wenn der Name nicht taugt (leer). */
@Composable
private fun ProfileNameField(initial: String, onCancel: () -> Unit, onSave: (String) -> Boolean) {
    var name by remember { mutableStateOf(initial) }
    var invalid by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    fun save() { invalid = !onSave(name) }
    Column {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                name, { name = it; invalid = false }, Modifier.weight(1f).focusRequester(focus).testTag("profile:name"), singleLine = true, isError = invalid,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { save() }),
                shape = Corner, colors = fieldColors(),
            )
            PrimaryButton("Speichern", Icons.Rounded.Check, Modifier.testTag("profile:save")) { save() }
            SecondaryButton("Abbrechen", onClick = onCancel)
        }
        if (invalid) Text("Bitte einen Namen eingeben.", color = Danger, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
    }
}
