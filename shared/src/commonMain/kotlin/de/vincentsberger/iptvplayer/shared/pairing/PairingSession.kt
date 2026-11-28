package de.vincentsberger.iptvplayer.shared.pairing

import de.vincentsberger.iptvplayer.shared.data.Account
import de.vincentsberger.iptvplayer.shared.data.HttpSource
import de.vincentsberger.iptvplayer.shared.data.PlatformHttp
import de.vincentsberger.iptvplayer.shared.data.currentTimeMillis
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Was die Oberfläche während einer Kopplung zeigt. */
sealed interface PairingUiState {
    data object Idle : PairingUiState
    data object Starting : PairingUiState
    /** Code am Bildschirm zeigen, darunter die Adresse für die Eingabe von Hand. */
    data class Waiting(val userCode: String, val verificationUri: String) : PairingUiState
    /** Am Handy bestätigt, jetzt wird angemeldet – nicht mehr abbrechbar (die Zugangsdaten kommen nur einmal). */
    data object LoggingIn : PairingUiState
    data class Failed(val message: String, val canRetry: Boolean = true) : PairingUiState
    data object Done : PairingUiState
}

/**
 * Eine Kopplung mit dem IPTV Manager für die Oberflächen (TV, PC, iPhone): Code holen, im Takt nachfragen, bei Erfolg
 * [onApproved] mit dem neuen Konto und dem Namen „IPTV Manager · <Gerät>“. Eine zweite Anfrage für dieselbe Adresse
 * (Doppelklick am Handy) bekommt die laufende Kopplung, keine neue.
 */
class PairingSession(
    private val http: HttpSource = PlatformHttp,
    private val scope: CoroutineScope,
    private val deviceName: String,
    private val wait: suspend (Long) -> Unit = { delay(it) },
    private val now: () -> Long = ::currentTimeMillis,
    private val onApproved: suspend (account: Account.Xtream, name: String) -> Unit,
) {
    private val _state = MutableStateFlow<PairingUiState>(PairingUiState.Idle)
    val state: StateFlow<PairingUiState> = _state.asStateFlow()

    private val mutex = Mutex()
    private var job: Job? = null
    private var current: Pair<String, PairStart>? = null
    private var lastBaseUrl: String? = null
    /** Vom Manager erhaltenes Konto, bis die Anmeldung geklappt hat – „Erneut versuchen“ meldet nur neu an. */
    private var approved: Pair<Account.Xtream, String>? = null

    /** Startet (oder übernimmt) die Kopplung mit [baseUrl]; liefert die Bestätigungsadresse fürs Handy, null bei Fehler. */
    suspend fun begin(baseUrl: String): String? = mutex.withLock {
        current?.let { (url, start) -> if (url == baseUrl && job?.isActive == true) return@withLock start.verificationUriComplete }
        job?.cancel()
        lastBaseUrl = baseUrl
        _state.value = PairingUiState.Starting
        approved = null
        val start = try {
            ManagerPairing.start(http, baseUrl, deviceName)
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            // Auch Unerwartetes (abgerissene Verbindung beim Lesen) wird zur Meldung statt zum Absturz.
            _state.value = PairingUiState.Failed((e as? PairingException)?.message ?: "IPTV Manager unter $baseUrl nicht erreichbar")
            return@withLock null
        }
        current = baseUrl to start
        job = scope.launch { follow(baseUrl, start) }
        _state.value = PairingUiState.Waiting(start.userCode, start.verificationUri)
        start.verificationUriComplete
    }

    /** Für Knöpfe: [begin] ohne auf das Ergebnis zu warten. */
    fun start(baseUrl: String) {
        scope.launch { begin(baseUrl) }
    }

    /** Nach einem gescheiterten Login nur neu anmelden (das Konto ist schon da), sonst neu koppeln. */
    fun retry() {
        val pending = approved
        if (pending != null) job = scope.launch { finishLogin(pending.first, pending.second) } else lastBaseUrl?.let(::start)
    }

    /** Beendet das Nachfragen sofort (Bildschirm verlassen, Abbrechen). */
    fun cancel() {
        job?.cancel()
        job = null
        current = null
        approved = null
        _state.value = PairingUiState.Idle
    }

    private suspend fun follow(baseUrl: String, start: PairStart) {
        val result = try {
            ManagerPairing.awaitApproval(http, baseUrl, start, wait, now)
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            _state.value = PairingUiState.Failed(e.message ?: "Kopplung fehlgeschlagen")
            return
        }
        current = null
        when (result) {
            is PollResult.Approved -> {
                approved = result.account to "IPTV Manager · $deviceName"
                finishLogin(result.account, "IPTV Manager · $deviceName")
            }
            PollResult.Denied -> _state.value = PairingUiState.Failed("Am Handy abgelehnt")
            else -> _state.value = PairingUiState.Failed("Code abgelaufen")
        }
    }

    private suspend fun finishLogin(account: Account.Xtream, name: String) {
        _state.value = PairingUiState.LoggingIn
        _state.value = try {
            onApproved(account, name)
            approved = null
            PairingUiState.Done
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            PairingUiState.Failed(e.message ?: "Anmeldung fehlgeschlagen")
        }
    }
}
