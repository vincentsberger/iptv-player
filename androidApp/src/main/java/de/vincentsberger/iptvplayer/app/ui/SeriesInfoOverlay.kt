package de.vincentsberger.iptvplayer.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.tv.material3.Text
import de.vincentsberger.iptvplayer.shared.data.MediaInfo

/**
 * Ganze Beschreibung einer Serie als Dialog über der Serienseite – aufgebaut wie „Was ist neu“: Fokus auf „Schließen“,
 * ▲▼ scrollen den Text, OK oder Zurück schließt. Die Seite darunter bleibt unverändert.
 */
@Composable
fun SeriesInfoOverlay(title: String, facts: String, info: MediaInfo, onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val scroll = rememberScrollState()
        val scope = rememberCoroutineScope()
        val step = with(LocalDensity.current) { DialogScrollStep.toPx() }
        val focus = remember { FocusRequester() }
        // Erst anfordern, wenn das Dialogfenster fokussiert ist – sonst vergibt Android den Fokus danach neu.
        val windowFocused = LocalWindowInfo.current.isWindowFocused
        LaunchedEffect(windowFocused) { if (windowFocused) runCatching { focus.requestFocus() } }
        Box(
            Modifier.fillMaxSize().background(BgDeep.copy(alpha = 0.92f))
                .onPreviewKeyEvent { e -> e.type == KeyEventType.KeyDown && scrollDialogByKey(e.key, scroll, scope, step) },
            contentAlignment = Alignment.Center,
        ) {
            Column(Modifier.width(820.dp).panel().padding(36.dp)) {
                Kicker("Serie", Signal)
                Text(title, fontSize = 30.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp))
                Text(facts, color = Muted, fontSize = 17.sp, modifier = Modifier.padding(top = 6.dp, bottom = 18.dp))
                // weight: Bei langem Text bekommt er nur den Rest – „Schließen“ bleibt immer sichtbar.
                Column(
                    Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(max = 520.dp).verticalScroll(scroll).testTag("seriesinfo:text"),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    info.plot?.let { Text(it, color = TextColor, fontSize = 18.sp, lineHeight = 27.sp) }
                    info.cast.takeIf { it.isNotEmpty() }?.let {
                        Column {
                            Kicker("Besetzung")
                            Text(it.joinToString(", "), color = TextColor, fontSize = 17.sp, modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                }
                Row(Modifier.padding(top = 24.dp), verticalAlignment = Alignment.CenterVertically) {
                    TvButton("Schließen", Modifier.focusRequester(focus).testTag("seriesinfo:close"), style = ButtonStyle.Primary, onClick = onClose)
                    if (scroll.maxValue > 0) Text("▲▼ blättern", color = Muted, fontSize = 15.sp, modifier = Modifier.padding(start = 20.dp))
                }
            }
        }
    }
}
