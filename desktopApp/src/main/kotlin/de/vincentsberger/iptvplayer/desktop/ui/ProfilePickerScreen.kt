package de.vincentsberger.iptvplayer.desktop.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.vincentsberger.iptvplayer.shared.AppState
import de.vincentsberger.iptvplayer.shared.Screen
import de.vincentsberger.iptvplayer.shared.data.Profile

/** Steht gerade „Wer schaut?“ im Fenster? Vor der Anmeldung nie. */
internal fun profileChoiceShown(app: AppState): Boolean = app.profileChoicePending && app.screen != Screen.Login

/**
 * „Wer schaut?“ – bei mindestens zwei Profilen beim Start oder über das Profil in der Seitenleiste. Fokus beginnt auf dem
 * zuletzt aktiven Profil; Pfeiltasten und Enter wählen, Esc behält das Profil (fängt das Fenster ab, `globalActionFor`).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ProfilePickerScreen(app: AppState) {
    val activeFocus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    LaunchedEffect(Unit) { runCatching { activeFocus.requestFocus() } }
    Box(
        Modifier.fillMaxSize().testTag("profile-picker").onPreviewKeyEvent { e ->
            val direction = arrowDirection(e.key).takeIf { e.type == KeyEventType.KeyDown } ?: return@onPreviewKeyEvent false
            focusManager.moveFocus(direction)
            true
        },
    ) {
        DepthBackground()
        Column(
            Modifier.align(Alignment.Center).verticalScroll(rememberScrollState()).padding(40.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Kicker("Profile")
            Headline("Wer schaut?", 38.sp, Modifier.padding(top = 8.dp, bottom = 32.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                app.profiles.forEach { profile ->
                    val active = profile.id == app.activeProfile.id
                    ProfileTile(profile, if (active) Modifier.focusRequester(activeFocus) else Modifier) { app.switchProfile(profile.id) }
                }
            }
        }
    }
}

private fun arrowDirection(key: Key): FocusDirection? = when (key) {
    Key.DirectionLeft -> FocusDirection.Left
    Key.DirectionRight -> FocusDirection.Right
    Key.DirectionUp -> FocusDirection.Up
    Key.DirectionDown -> FocusDirection.Down
    else -> null
}

/** Kachel mit großem Anfangsbuchstaben und Name – bewusst ohne Profilfarben (Style-Lock). */
@Composable
private fun ProfileTile(profile: Profile, modifier: Modifier, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val bg by animateColorAsState(if (hovered) Surface2 else Surface1, tween(STATE_MS), label = "profile-bg")
    Column(
        modifier.testTag("profile:tile:${profile.id}").size(width = 160.dp, height = 176.dp).clip(Corner)
            .background(bg).border(1.dp, Line, Corner)
            .hoverable(interaction).handCursor().focusRing().clickable(interaction, indication = null, onClick = onClick)
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(profile.name.take(1).uppercase(), color = TextColor, fontSize = 60.sp, fontWeight = FontWeight.SemiBold)
        Text(profile.name, color = TextSoft, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp))
    }
}
