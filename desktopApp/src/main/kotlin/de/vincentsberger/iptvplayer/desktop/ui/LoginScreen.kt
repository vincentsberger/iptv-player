package de.vincentsberger.iptvplayer.desktop.ui

import de.vincentsberger.iptvplayer.shared.LoginEdit
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import de.vincentsberger.iptvplayer.shared.xtreamFromLink
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.vincentsberger.iptvplayer.shared.data.Account
import de.vincentsberger.iptvplayer.shared.data.HttpSource
import de.vincentsberger.iptvplayer.shared.data.PlatformHttp
import de.vincentsberger.iptvplayer.shared.pairing.ManagerPairing
import de.vincentsberger.iptvplayer.shared.pairing.PairingSession
import de.vincentsberger.iptvplayer.shared.pairing.PairingUiState
import de.vincentsberger.iptvplayer.shared.data.insecureServerHint
import kotlinx.coroutines.launch
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginScreen(
    onLogin: suspend (Account) -> Unit,
    onCancel: (() -> Unit)? = null,
    onPaired: suspend (Account, String) -> Unit = { a, _ -> onLogin(a) },
    pairingHttp: HttpSource = PlatformHttp,
    /** Zugangsdaten eines gespeicherten Anbieters ändern: Server/Benutzer vorbefüllt, Anlass als Hinweis. */
    edit: LoginEdit? = null,
) {
    val editXtream = edit?.account as? Account.Xtream
    var mode by remember { mutableStateOf(if (edit?.account is Account.M3u) LoginMode.M3u else LoginMode.Xtream) }
    val xtream = mode == LoginMode.Xtream
    var server by remember { mutableStateOf(editXtream?.server.orEmpty()) }
    var user by remember { mutableStateOf(editXtream?.username.orEmpty()) }
    var pass by remember { mutableStateOf("") }
    var showPass by remember { mutableStateOf(false) }
    var m3u by remember { mutableStateOf((edit?.account as? Account.M3u)?.url.orEmpty()) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(edit?.notice) }
    val scope = rememberCoroutineScope()
    var managerAddress by remember { mutableStateOf("") }
    val pairing = remember { PairingSession(pairingHttp, scope, pcDeviceName()) { a, n -> onPaired(a, n) } }
    DisposableEffect(Unit) { onDispose { pairing.cancel() } }
    val firstField = remember { FocusRequester() }

    fun submit() {
        if (busy) return
        val account = if (xtream) {
            if (server.isBlank() || user.isBlank() || pass.isBlank()) { error = "Bitte Server, Benutzername und Passwort eingeben."; return }
            Account.Xtream(server.trim(), user.trim(), pass.trim())
        } else {
            if (m3u.isBlank()) { error = "Bitte den Link zur Playlist eingeben."; return }
            Account.M3u(m3u.trim())
        }
        scope.launch {
            busy = true; error = null
            try { onLogin(account) } catch (e: Exception) { error = e.message ?: "Anmeldung fehlgeschlagen" } finally { busy = false }
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
    val narrow = maxWidth < 1280.dp
    // Hier drinnen, nicht davor: BoxWithConstraints komponiert seinen Inhalt erst beim Messen – ein Effekt außerhalb
    // feuerte, bevor das Serverfeld existiert, und der Fokus ging ins Leere.
    LaunchedEffect(Unit) { firstField.requestFocus() }
    Row(Modifier.fillMaxSize().background(Bg)) {
        // Links (Entwurf „01 Login“): ruhige Fläche mit Marke, Überschrift, drei nummerierten Punkten – ohne Verlauf
        // (Style-Lock), durch eine feine Linie vom Formular getrennt. Schmales Fenster: nur das Formular.
        if (!narrow) Box(Modifier.width(620.dp).fillMaxHeight().background(Surface1)) {
            Box(Modifier.align(Alignment.CenterEnd).width(1.dp).fillMaxHeight().background(Line))
            Masthead(modifier = Modifier.align(Alignment.TopStart).padding(56.dp))
            Column(Modifier.align(Alignment.BottomStart).padding(56.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                Text(
                    "Live TV, Filme und Serien deines Anbieters.", color = Color.White, fontSize = 44.sp, lineHeight = 46.sp,
                    fontWeight = FontWeight.SemiBold, letterSpacing = (-0.88).sp, modifier = Modifier.widthIn(max = 500.dp),
                )
                Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Feature("01", "Live TV mit ganzem Programm von Jetzt und Danach")
                    Feature("02", "Filme und Serien mit Startbild und Reihen")
                    Feature("03", "Weiterschauen, wo du aufgehört hast")
                }
            }
        }
        Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
            Column(
                Modifier.width(440.dp).verticalScroll(rememberScrollState()).padding(vertical = 32.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    // Mit onCancel: weiterer Anbieter, zurück zur Startseite möglich.
                    Headline(when { edit != null -> "Zugangsdaten ändern"; onCancel != null -> "Anbieter hinzufügen"; else -> "Anmelden" }, 28.sp)
                    Text("Gib die Zugangsdaten deines Anbieters ein.", color = Muted, fontSize = 14.sp)
                }
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    val colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = Surface2, activeContentColor = TextColor, activeBorderColor = Line,
                        inactiveContainerColor = Bg, inactiveContentColor = Muted, inactiveBorderColor = Line,
                    )
                    LoginMode.entries.forEachIndexed { i, m ->
                        SegmentedButton(
                            mode == m, { mode = m; error = null }, SegmentedButtonDefaults.itemShape(i, LoginMode.entries.size, Corner),
                            colors = colors, icon = {},
                        ) { Text(m.label, fontSize = 14.sp) }
                    }
                }
                if (xtream) {
                    // Ein eingefügter Xtream-Link (Strg V oder Rechtsklick) verteilt sich auf Server, Benutzer und Passwort.
                    Field(server, { v ->
                        val link = xtreamFromLink(v)
                        if (link != null) { server = link.server; user = link.username; pass = link.password; error = null } else server = v
                    }, "Server", "z. B. http://anbieter.example:8080", Icons.Rounded.Dns, focus = firstField)
                    Field(user, { user = it }, "Benutzername", null, Icons.Rounded.Person)
                    Field(
                        pass, { pass = it }, "Passwort", null, Icons.Rounded.Lock,
                        password = !showPass, onDone = ::submit,
                        trailing = {
                            IconButton({ showPass = !showPass }, Modifier.handCursor()) {
                                Icon(if (showPass) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, "Passwort anzeigen", tint = Muted, modifier = Modifier.size(18.dp))
                            }
                        },
                    )
                    insecureServerHint(server)?.let { Text(it, color = Muted, fontSize = 13.sp) }
                } else if (mode == LoginMode.M3u) {
                    Field(m3u, { m3u = it }, "Link zur M3U-Playlist", "z. B. http://anbieter.example/get.php?…", Icons.Rounded.Link, onDone = ::submit)
                } else {
                    fun pair() {
                        val base = ManagerPairing.normalizeBaseUrl(managerAddress)
                        if (base == null) error = "Bitte die Adresse des IPTV Managers eingeben, z. B. tv.example.de" else { error = null; pairing.start(base) }
                    }
                    Field(managerAddress, { managerAddress = it }, "Adresse des IPTV Managers", "z. B. tv.example.de", Icons.Rounded.Link, onDone = ::pair)
                    PairingPanel(pairing, onPair = ::pair, onCancel = onCancel)
                }
                error?.let { Text(it, color = Danger, fontSize = 14.sp) }
                if (mode != LoginMode.Manager) Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(top = 4.dp),
                ) {
                    Button(
                        { submit() }, Modifier.weight(1f).height(46.dp), enabled = !busy, shape = Corner,
                        colors = ButtonDefaults.buttonColors(containerColor = Signal, contentColor = OnSignal, disabledContainerColor = Signal.copy(alpha = 0.45f), disabledContentColor = OnSignal),
                    ) {
                        Text(if (busy) "Wird geprüft …" else "Anmelden", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        if (!busy) ShortcutCap("Enter", Modifier.padding(start = 8.dp), onPrimary = true)
                    }
                    if (onCancel != null && !busy) SecondaryButton("Abbrechen") { onCancel() }
                }
                if (xtream) KeyHint(listOf("Strg", "V"), "Link mit Zugangsdaten ins Server-Feld einfügen – füllt alles aus")
                Column {
                    Box(Modifier.fillMaxWidth().height(1.dp).background(Line))
                    Text(
                        "Diese App enthält keine Sender oder Inhalte. Du brauchst ein eigenes Abo bei einem Anbieter, der zur Verbreitung berechtigt ist.",
                        color = Muted, fontSize = 11.5.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 14.dp),
                    )
                }
            }
        }
    }
}
}

/** „[Strg] [V] Link … einfügen“ – Tastenkappen mit Erklärung (Entwurf `.kh`). */
@Composable
private fun KeyHint(keys: List<String>, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        keys.forEach { ShortcutCap(it) }
        Text(text, color = Muted, fontSize = 12.sp, maxLines = 1)
    }
}

@Composable
private fun Field(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    placeholder: String?,
    icon: ImageVector,
    password: Boolean = false,
    onDone: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    focus: FocusRequester? = null,
) {
    // Beschriftung über dem Feld, Rahmen im Fokus in Signal (Entwurf `.fld/.inp`).
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, color = Muted, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        OutlinedTextField(
            value = value,
            onValueChange = onChange,
            placeholder = placeholder?.let { { Text(it, color = Muted, fontSize = 15.sp) } },
            leadingIcon = { Icon(icon, null, tint = Muted, modifier = Modifier.size(18.dp)) },
            trailingIcon = trailing,
            singleLine = true,
            textStyle = androidx.compose.ui.text.TextStyle(fontSize = 15.sp),
            visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
            keyboardOptions = KeyboardOptions(keyboardType = if (password) KeyboardType.Password else KeyboardType.Uri, imeAction = if (onDone != null) ImeAction.Done else ImeAction.Next),
            keyboardActions = KeyboardActions(onDone = { onDone?.invoke() }),
            shape = Corner,
            colors = fieldColors(),
            modifier = Modifier.fillMaxWidth().testTag("field:$label").semantics { contentDescription = label }
                .then(if (focus != null) Modifier.focusRequester(focus) else Modifier),
        )
    }
}

/** Nummerierter Punkt der Bildfläche: Mono-Nummer gedämpft (Bernstein ist Signal, kein Schmuck), Text hell. */
@Composable
private fun Feature(number: String, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(number, color = Muted, fontSize = 14.sp, fontFamily = Mono)
        Text(text, color = TextSoft, fontSize = 15.sp)
    }
}

/** Anmeldearten am PC. */
private enum class LoginMode(val label: String) { Xtream("Xtream Codes"), M3u("M3U-Playlist"), Manager("IPTV Manager") }

/** Gerätename für die Kopplung („PC Wohnzimmer-Rechner“); ohne Rechnernamen nur „PC“. */
private fun pcDeviceName(): String = runCatching { "PC " + java.net.InetAddress.getLocalHost().hostName }.getOrDefault("PC").take(40)

/** Kopplung mit dem IPTV Manager: Knopf, Code zum Abtippen am Handy, Fehler mit „Erneut versuchen“. */
@Composable
private fun PairingPanel(session: PairingSession, onPair: () -> Unit, onCancel: (() -> Unit)?) {
    val state by session.state.collectAsState()
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        when (val s = state) {
            PairingUiState.Idle, PairingUiState.Done -> Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onPair, Modifier.weight(1f).height(46.dp), shape = Corner,
                    colors = ButtonDefaults.buttonColors(containerColor = Signal, contentColor = OnSignal),
                ) { Text("Koppeln", fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
                if (onCancel != null) SecondaryButton("Abbrechen") { onCancel() }
            }
            PairingUiState.Starting -> Text("Verbinde mit dem IPTV Manager …", color = Muted, fontSize = 14.sp)
            PairingUiState.LoggingIn -> Text("Am Handy bestätigt – melde an …", color = Muted, fontSize = 14.sp)
            is PairingUiState.Waiting -> {
                Text("Bestätige am Handy …", color = TextColor, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Text(s.userCode, color = Signal, fontSize = 40.sp, fontWeight = FontWeight.Bold, letterSpacing = 4.sp)
                Text("Öffne ${s.verificationUri} und gib den Code ein.", color = Muted, fontSize = 14.sp)
                SecondaryButton("Abbrechen") { session.cancel() }
            }
            is PairingUiState.Failed -> {
                Text(s.message, color = Danger, fontSize = 14.sp)
                if (s.canRetry) SecondaryButton("Erneut versuchen") { session.retry() }
            }
        }
    }
}
