package de.vincentsberger.iptvplayer.desktop.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun PrimaryButton(text: String, icon: ImageVector? = null, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Button(
        onClick, modifier.handCursor(), shape = Corner,
        colors = ButtonDefaults.buttonColors(containerColor = Signal, contentColor = OnSignal),
        contentPadding = PaddingValues(horizontal = 22.dp, vertical = 12.dp),
    ) {
        if (icon != null) { Icon(icon, null, Modifier.size(18.dp)); Box(Modifier.width(8.dp)) }
        Text(text, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun SecondaryButton(text: String, icon: ImageVector? = null, danger: Boolean = false, modifier: Modifier = Modifier, onClick: () -> Unit) {
    OutlinedButton(
        onClick, modifier.handCursor(), shape = Corner,
        border = BorderStroke(1.dp, if (danger) Danger else Line),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = if (danger) Danger else TextColor),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
    ) {
        if (icon != null) { Icon(icon, null, Modifier.size(18.dp)); Box(Modifier.width(8.dp)) }
        Text(text, fontWeight = FontWeight.Medium)
    }
}

/** Bestätigen von Endgültigem (Entfernen, Löschen): rot gefüllt, damit es sich klar vom Hauptknopf in Bernstein abhebt. */
@Composable
fun DangerButton(text: String, onClick: () -> Unit) {
    Button(
        onClick, Modifier.handCursor(), shape = Corner,
        colors = ButtonDefaults.buttonColors(containerColor = Danger, contentColor = OnSignal),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
    ) { Text(text, fontWeight = FontWeight.SemiBold) }
}
