package de.vincentsberger.iptvplayer.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import de.vincentsberger.iptvplayer.shared.AppState

/**
 * „Wer schaut?“ – erscheint bei mindestens zwei Profilen beim Start, nach langer Pause oder über „Profil wechseln“.
 * Kacheln mit Anfangsbuchstabe und Name; Fokus startet auf dem zuletzt aktiven Profil. Zurück behält das Profil.
 */
@Composable
fun ProfilePickerScreen(vm: AppState) {
    val activeFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { activeFocus.requestFocus() } }
    BackHandler { vm.skipProfileChoice() }

    Box(Modifier.fillMaxSize()) {
        DepthBackground()
        Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
            Kicker("Profile")
            Headline("Wer schaut?", size = 40.sp, modifier = Modifier.padding(top = 8.dp, bottom = 40.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                vm.profiles.forEach { profile ->
                    val focus = if (profile.id == vm.activeProfile.id) Modifier.focusRequester(activeFocus) else Modifier
                    Surface(
                        onClick = { vm.switchProfile(profile.id) },
                        modifier = focus.testTag("profile:tile:${profile.id}").size(width = 180.dp, height = 200.dp),
                        shape = ClickableSurfaceDefaults.shape(Corner),
                        colors = cardColors(),
                        border = cardBorder(),
                        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.08f),
                    ) {
                        Column(
                            Modifier.fillMaxSize().padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Text(profile.name.take(1).uppercase(), fontSize = 72.sp, fontWeight = FontWeight.Bold)
                            Text(profile.name, fontSize = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp))
                        }
                    }
                }
            }
        }
    }
}
