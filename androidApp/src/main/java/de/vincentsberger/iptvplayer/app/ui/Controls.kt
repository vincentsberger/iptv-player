package de.vincentsberger.iptvplayer.app.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Surface
import androidx.tv.material3.Text

enum class ButtonStyle { Primary, Secondary, Danger }

/** Schaltfläche: im Fokus immer weiß mit dunkler Schrift – überall gleich, damit man sofort sieht, wo man ist. */
@Composable
fun TvButton(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    style: ButtonStyle = ButtonStyle.Secondary,
    selected: Boolean = false,
    onClick: () -> Unit,
) {
    val container = when {
        style == ButtonStyle.Primary || selected -> Signal
        style == ButtonStyle.Danger -> Danger.copy(alpha = 0.18f)
        else -> Surface2
    }
    Surface(
        onClick = onClick,
        modifier = modifier.keyHints(KeyHint(RemoteKey.OK, "Auswählen")),
        shape = ClickableSurfaceDefaults.shape(Corner),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = container,
            contentColor = when { style == ButtonStyle.Danger -> Danger; style == ButtonStyle.Primary || selected -> OnSignal; else -> TextColor },
            focusedContainerColor = FocusBg,
            focusedContentColor = FocusFg,
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.05f),
    ) {
        Row(
            Modifier.padding(horizontal = 22.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (icon != null) Icon(icon, size = 20.dp)
            Text(text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** Texteingabe für die Fernbedienung. OK öffnet die Bildschirmtastatur. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TvTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    leading: ImageVector? = null,
    password: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Uri,
    imeAction: ImeAction = ImeAction.Next,
    /** Wird bei „Fertig“ auf der Bildschirmtastatur ausgelöst (z. B. Anmelden). */
    onDone: (() -> Unit)? = null,
) {
    var focused by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val shape = Corner
    // Der Fokus kommt per Fernbedienung, bevor die Tastatur aufgeht. Schrumpft der sichtbare Bereich danach,
    // scrollt das Feld sich selbst wieder ins Bild. Die Höhe als Schlüssel startet das bei jedem Animationsschritt
    // neu, so dass am Ende die endgültige Tastaturhöhe zählt.
    val bringIntoView = remember { BringIntoViewRequester() }
    val imeBottom = WindowInsets.ime.getBottom(LocalDensity.current)
    LaunchedEffect(focused, imeBottom) { if (focused && imeBottom > 0) bringIntoView.bringIntoView() }
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = TextStyle(color = TextColor, fontSize = 18.sp, fontFamily = Archivo),
        cursorBrush = SolidColor(Signal),
        visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(
            keyboardType = if (password) KeyboardType.Password else keyboardType,
            imeAction = imeAction,
            autoCorrectEnabled = false,
        ),
        keyboardActions = if (onDone != null) KeyboardActions(onDone = { onDone() }) else KeyboardActions.Default,
        modifier = modifier
            .bringIntoViewRequester(bringIntoView)
            // Fernbedienung: Ein Textfeld würde die Pfeiltasten für den Cursor behalten und den Fokus
            // nie wieder hergeben. Getippt wird auf dem TV ohnehin über die Bildschirmtastatur,
            // daher bewegen die Pfeiltasten hier immer den Fokus zum nächsten Element.
            .onPreviewKeyEvent { ev -> ev.type == KeyEventType.KeyDown && dpadDirection(ev.key)?.let(focusManager::moveFocus) == true }
            .onFocusChanged { focused = it.isFocused }
            .keyHints(KeyHint(RemoteKey.OK, "Tastatur öffnen"), KeyHint(RemoteKey.UP_DOWN, "nächstes Feld"))
            .background(if (focused) Surface2 else Surface1, shape)
            .border(2.dp, if (focused) Signal else Line, shape)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        decorationBox = { inner ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (leading != null) Icon(leading, tint = if (focused) Signal else Muted, size = 22.dp)
                Box(Modifier.weight(1f)) {
                    if (value.isEmpty()) Text(placeholder, color = Muted, fontSize = 18.sp, maxLines = 1)
                    inner()
                }
            }
        },
    )
}

/** Pfeiltaste → Fokusrichtung; andere Tasten → null. */
internal fun dpadDirection(key: Key): FocusDirection? = when (key) {
    Key.DirectionUp -> FocusDirection.Up
    Key.DirectionDown -> FocusDirection.Down
    Key.DirectionLeft -> FocusDirection.Left
    Key.DirectionRight -> FocusDirection.Right
    else -> null
}
