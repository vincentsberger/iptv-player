package de.vincentsberger.iptvplayer.shared.pairing

import de.vincentsberger.iptvplayer.shared.data.Account
import de.vincentsberger.iptvplayer.shared.data.HttpSource
import de.vincentsberger.iptvplayer.shared.data.PlatformHttp
import de.vincentsberger.iptvplayer.shared.data.TvException
import de.vincentsberger.iptvplayer.shared.data.currentTimeMillis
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

    /** Startet (oder übernimmt) die Kopplung mit [baseUrl]; liefert die Bestätigungsadresse fürs Handy, null bei Fehler. */
    suspend fun begin(baseUrl: String): String? = mutex.withLock {
        current?.let { (url, start) -> if (url == baseUrl && job?.isActive == true) return@withLock start.verificationUriComplete }
        job?.cancel()
        lastBaseUrl = baseUrl
        _state.value = PairingUiState.Starting
        val start = try {
            ManagerPairing.start(http, baseUrl, deviceName)
        } catch (e: PairingException) {
            _state.value = PairingUiState.Failed(e.message.orEmpty())
            return@withLock null
        }
        current = baseUrl to start
        _state.value = PairingUiState.Waiting(start.userCode, start.verificationUri)
        job = scope.launch { follow(baseUrl, start) }
        start.verificationUriComplete
    }

    /** Für Knöpfe: [begin] ohne auf das Ergebnis zu warten. */
    fun start(baseUrl: String) {
        scope.launch { begin(baseUrl) }
    }

    fun retry() {
        lastBaseUrl?.let(::start)
    }

    /** Beendet das Nachfragen sofort (Bildschirm verlassen, Abbrechen). */
    fun cancel() {
        job?.cancel()
        job = null
        current = null
        _state.value = PairingUiState.Idle
    }

    private suspend fun follow(baseUrl: String, start: PairStart) {
        val result = try {
            ManagerPairing.awaitApproval(http, baseUrl, start, wait, now)
        } catch (e: PairingException) {
            _state.value = PairingUiState.Failed(e.message.orEmpty())
            return
        }
        _state.value = when (result) {
            is PollResult.Approved -> try {
                onApproved(result.account, "IPTV Manager · $deviceName")
                PairingUiState.Done
            } catch (e: TvException) {
                PairingUiState.Failed(e.message ?: "Anmeldung fehlgeschlagen")
            }
            PollResult.Denied -> PairingUiState.Failed("Am Handy abgelehnt")
            else -> PairingUiState.Failed("Code abgelaufen")
        }
        current = null
    }
}
