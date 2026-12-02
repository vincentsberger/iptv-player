package de.vincentsberger.iptvplayer.ios.ui

import de.vincentsberger.iptvplayer.shared.data.insecureServerHint
import de.vincentsberger.iptvplayer.ios.ui.design.SmallText
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.vincentsberger.iptvplayer.ios.ui.design.AppButton
import de.vincentsberger.iptvplayer.ios.ui.design.AppTextField
import de.vincentsberger.iptvplayer.ios.ui.design.ButtonSize
import de.vincentsberger.iptvplayer.ios.ui.design.ButtonStyle
import de.vincentsberger.iptvplayer.ios.ui.design.Wordmark
import de.vincentsberger.iptvplayer.ios.ui.design.LogoMark
import de.vincentsberger.iptvplayer.ios.ui.design.Segmented
import de.vincentsberger.iptvplayer.ios.ui.design.TinyText
import de.vincentsberger.iptvplayer.shared.AppState
import de.vincentsberger.iptvplayer.shared.data.Account
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import de.vincentsberger.iptvplayer.shared.data.PlatformHttp
import de.vincentsberger.iptvplayer.shared.pairing.ManagerPairing
import de.vincentsberger.iptvplayer.shared.pairing.PairingSession
import de.vincentsberger.iptvplayer.shared.pairing.PairingUiState
import platform.UIKit.UIDevice

/**
 * Anmeldung bei einem Anbieter (Entwurf „1 Login“): Xtream Codes (Server, Benutzer, Passwort) oder M3U-Link,
 * dazu optional ein eigener Name für den Anbieter.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun LoginScreen(app: AppState) {
    // 0 = Xtream Codes, 1 = M3U-Link, 2 = IPTV Manager (Kopplung per Code)
    // Zugangsdaten eines gespeicherten Anbieters ändern: Server/Benutzer vorbefüllt, Anlass als Hinweis.
    val edit = app.loginEdit
    val editXtream = edit?.account as? Account.Xtream
    var mode by remember { mutableStateOf(if (edit?.account is Account.M3u) 1 else 0) }
    val xtream = mode == 0
    var managerAddress by remember { mutableStateOf("") }
    var server by remember { mutableStateOf(editXtream?.server.orEmpty()) }
    var user by remember { mutableStateOf(editXtream?.username.orEmpty()) }
    var pass by remember { mutableStateOf("") }
    var m3u by remember { mutableStateOf((edit?.account as? Account.M3u)?.url.orEmpty()) }
    var name by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(edit?.notice) }
    val scope = rememberCoroutineScope()
    val pairing = remember { PairingSession(PlatformHttp, scope, UIDevice.currentDevice.name.take(40).ifBlank { "iPhone" }) { a, n -> app.login(a, n) } }
    DisposableEffect(Unit) { onDispose { pairing.cancel() } }
    val focus = LocalFocusManager.current
    val canCancel = app.canCancelLogin
    if (canCancel) BackHandler { app.back() }

    val complete = if (xtream) server.isNotBlank() && user.isNotBlank() && pass.isNotBlank() else m3u.isNotBlank()
    fun submit() {
        if (!complete || busy) return
        focus.clearFocus()
        busy = true; error = null
        scope.launch {
            try {
                val account = if (xtream) Account.Xtream(server.trim(), user.trim(), pass.trim()) else Account.M3u(m3u.trim())
                app.login(account, name)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Meldungen aus shared enthalten nie die Adresse (Zugangsdaten).
                error = e.message ?: "Anmeldung fehlgeschlagen."
            } finally {
                busy = false
            }
        }
    }
    val next = { focus.moveFocus(FocusDirection.Down); Unit }

    Column(
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).imePadding()
            .verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = if (canCancel) 4.dp else 36.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        if (canCancel) AppButton("Abbrechen", { app.back() }, style = ButtonStyle.Secondary, size = ButtonSize.Small)

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            LogoMark(72.dp, Modifier.padding(bottom = 10.dp))
            Wordmark()
            Text(
                if (edit != null) "Zugangsdaten ändern – Favoriten und Verlauf bleiben erhalten."
                else "Melde dich bei deinem Anbieter an. Die Zugangsdaten bleiben auf diesem iPhone.",
                color = Muted, fontSize = 16.sp, lineHeight = 22.sp,
            )
        }

        Segmented(listOf("Xtream Codes", "M3U-Link", "IPTV Manager"), mode, { mode = it; error = null })

        if (mode == 2) {
            fun pair() {
                focus.clearFocus()
                val base = ManagerPairing.normalizeBaseUrl(managerAddress)
                if (base == null) error = "Bitte die Adresse des IPTV Managers eingeben, z. B. tv.example.de" else { error = null; pairing.start(base) }
            }
            AppTextField(
                managerAddress, { managerAddress = it }, "Adresse des IPTV Managers", placeholder = "tv.example.de",
                icon = Icons.Rounded.Link, keyboard = KeyboardType.Uri, ime = ImeAction.Done, onIme = { pair() },
            )
            error?.let { Text(it, color = Danger, fontSize = 15.sp) }
            val state by pairing.state.collectAsState()
            when (val s = state) {
                PairingUiState.Idle, PairingUiState.Done -> AppButton("Koppeln", { pair() }, Modifier.fillMaxWidth(), style = ButtonStyle.Primary)
                PairingUiState.Starting -> Text("Verbinde mit dem IPTV Manager …", color = Muted, fontSize = 15.sp)
                PairingUiState.LoggingIn -> Text("Bestätigt – melde an …", color = Muted, fontSize = 15.sp)
                is PairingUiState.Waiting -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Bestätige im IPTV Manager …", fontSize = 17.sp)
                    Text(s.userCode, fontSize = 36.sp, letterSpacing = 4.sp)
                    Text("Öffne ${s.verificationUri} und gib den Code ein.", color = Muted, fontSize = 15.sp)
                    AppButton("Abbrechen", { pairing.cancel() }, style = ButtonStyle.Secondary, size = ButtonSize.Small)
                }
                is PairingUiState.Failed -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(s.message, color = Danger, fontSize = 15.sp)
                    if (s.canRetry) AppButton("Erneut versuchen", { pairing.retry() }, style = ButtonStyle.Secondary, size = ButtonSize.Small)
                }
            }
            return@Column
        }

        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (xtream) {
                AppTextField(server, { server = it }, "Server", placeholder = "http://anbieter.example:8080", icon = Icons.Rounded.Dns, keyboard = KeyboardType.Uri, onIme = next)
                insecureServerHint(server)?.let { SmallText(it) }
                AppTextField(user, { user = it }, "Benutzername", placeholder = "Benutzername", icon = Icons.Rounded.Person, keyboard = KeyboardType.Ascii, onIme = next)
                AppTextField(pass, { pass = it }, "Passwort", placeholder = "Passwort", icon = Icons.Rounded.Lock, secret = true, keyboard = KeyboardType.Password, onIme = next)
            } else {
                AppTextField(m3u, { m3u = it }, "Link zur M3U-Playlist", placeholder = "http://anbieter.example/get.php?…", icon = Icons.Rounded.Link, keyboard = KeyboardType.Uri, onIme = next)
                insecureServerHint(m3u)?.let { SmallText(it) }
            }
        }

        AppTextField(name, { name = it }, "Name in der App (optional)", placeholder = "Mein Anbieter", ime = ImeAction.Done, onIme = { submit() })

        error?.let { Text(it, color = Danger, fontSize = 15.sp) }

        AppButton(
            if (busy) "Wird angemeldet …" else "Anmelden", { submit() }, Modifier.fillMaxWidth(),
            style = ButtonStyle.Primary, enabled = complete && !busy,
        )
        TinyText("Diese App ist ein reiner Player und enthält keine Inhalte.", Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
    }
}
