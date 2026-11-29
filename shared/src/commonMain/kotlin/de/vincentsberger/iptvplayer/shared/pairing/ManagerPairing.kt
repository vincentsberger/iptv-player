package de.vincentsberger.iptvplayer.shared.pairing

import de.vincentsberger.iptvplayer.shared.data.Account
import de.vincentsberger.iptvplayer.shared.data.HttpReply
import de.vincentsberger.iptvplayer.shared.data.HttpSource
import de.vincentsberger.iptvplayer.shared.data.TvException
import de.vincentsberger.iptvplayer.shared.data.currentTimeMillis
import de.vincentsberger.iptvplayer.shared.data.parseJson
import de.vincentsberger.iptvplayer.shared.data.str
import kotlinx.coroutines.delay
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Antwort auf `pair/start`: Codes und Zeiten (Sekunden), wie der IPTV Manager sie liefert. */
data class PairStart(
    val deviceCode: String,
    val userCode: String,
    val verificationUri: String,
    val verificationUriComplete: String,
    val intervalSec: Int,
    val expiresInSec: Int,
)

/** Ergebnis einer Nachfrage (`pair/poll`). [Pending] und [SlowDown] kommen nur aus [ManagerPairing.poll]. */
sealed interface PollResult {
    data object Pending : PollResult
    data object SlowDown : PollResult
    data object Denied : PollResult
    data object Expired : PollResult
    data class Approved(val account: Account.Xtream) : PollResult
}

/** Kopplung schlug fehl, bevor ein Code da war – die Meldung ist für Menschen gedacht. */
class PairingException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * Kopplung mit einem IPTV Manager nach RFC 8628 (Device Authorization Grant): Code holen, am Handy bestätigen lassen,
 * nachfragen, bis der Manager einen eigenen Geräte-Zugang liefert. Kein Login am Fernseher nötig.
 */
object ManagerPairing {
    /** Zuschlag je `slow_down` (RFC 8628 §3.5). */
    private const val SLOW_DOWN_STEP_MS = 5_000L
    private const val HTTP_OK = 200
    private const val HTTP_TOO_MANY = 429
    private const val DEFAULT_INTERVAL_S = 5
    private const val DEFAULT_EXPIRES_S = 600
    private const val MS = 1000L

    /** Adresse des Managers: ohne Schema → https, ohne Pfad/Query/abschließenden Schrägstrich; nur http(s). */
    fun normalizeBaseUrl(raw: String): String? {
        val trimmed = raw.trim()
        val withScheme = if ("://" in trimmed) trimmed else "https://$trimmed"
        val scheme = withScheme.substringBefore("://").lowercase()
        val host = withScheme.substringAfter("://").substringBefore('/').substringBefore('?').substringBefore('#')
        val valid = trimmed.isNotEmpty() && (scheme == "http" || scheme == "https") && host.isNotEmpty() && host.none { it.isWhitespace() }
        return if (valid) "$scheme://$host" else null
    }

    suspend fun start(http: HttpSource, baseUrl: String, deviceName: String): PairStart {
        val reply = post(http, "$baseUrl/api/pair/start", buildJsonObject { put("deviceName", deviceName) }, baseUrl)
        if (reply.status == HTTP_TOO_MANY) throw PairingException("Gerade zu viele Kopplungsversuche – bitte später erneut versuchen")
        val o = parseJson(reply.body) as? JsonObject
        val start = o?.let {
            PairStart(
                deviceCode = it.str("deviceCode"),
                userCode = it.str("userCode"),
                verificationUri = it.str("verificationUri"),
                verificationUriComplete = it.str("verificationUriComplete"),
                intervalSec = it.str("interval").toIntOrNull() ?: DEFAULT_INTERVAL_S,
                expiresInSec = it.str("expiresIn").toIntOrNull() ?: DEFAULT_EXPIRES_S,
            )
        }
        return start?.takeIf { reply.status == HTTP_OK && it.deviceCode.isNotEmpty() && it.userCode.isNotEmpty() } ?: throw unreachable(baseUrl)
    }

    suspend fun poll(http: HttpSource, baseUrl: String, deviceCode: String): PollResult {
        val reply = post(http, "$baseUrl/api/pair/poll", buildJsonObject { put("deviceCode", deviceCode) }, baseUrl)
        val o = parseJson(reply.body) as? JsonObject ?: return PollResult.Pending // kurzzeitig kaputte Antwort: weiter warten
        if (reply.status == HTTP_OK) {
            val account = Account.Xtream(o.str("serverUrl"), o.str("username"), o.str("password"), paired = true)
            return if (account.server.isNotEmpty() && account.username.isNotEmpty()) PollResult.Approved(account) else PollResult.Pending
        }
        return when (o.str("error")) {
            "slow_down" -> PollResult.SlowDown
            "access_denied" -> PollResult.Denied
            "expired_token" -> PollResult.Expired
            else -> PollResult.Pending // authorization_pending und 429: einfach weiter im Takt
        }
    }

    /**
     * Fragt im Takt von [PairStart.intervalSec] nach, bis bestätigt, abgelehnt oder abgelaufen. Erst warten, dann fragen;
     * jedes `slow_down` verlängert den Takt um 5 s; Netzfehler zählen wie „noch nicht bestätigt“. Endet mit [PollResult.Approved], [PollResult.Denied] oder [PollResult.Expired].
     */
    suspend fun awaitApproval(
        http: HttpSource,
        baseUrl: String,
        start: PairStart,
        wait: suspend (Long) -> Unit = { delay(it) },
        now: () -> Long = ::currentTimeMillis,
    ): PollResult {
        val deadline = now() + start.expiresInSec * MS
        var interval = start.intervalSec * MS
        while (true) {
            wait(interval)
            if (now() >= deadline) return PollResult.Expired
            // Netzaussetzer beim Nachfragen sind kein Abbruch: weiter im Takt bis zur Frist (der Code bleibt gültig).
            @Suppress("SwallowedException") // gewollt: ein Aussetzer zählt wie „noch nicht bestätigt“
            val r = try { poll(http, baseUrl, start.deviceCode) } catch (e: PairingException) { PollResult.Pending }
            when (r) {
                PollResult.Pending -> Unit
                PollResult.SlowDown -> interval += SLOW_DOWN_STEP_MS
                else -> return r
            }
        }
    }

    private suspend fun post(http: HttpSource, url: String, body: JsonObject, baseUrl: String): HttpReply =
        try {
            http.postJson(url, body.toString())
        } catch (e: TvException) {
            throw unreachable(baseUrl, e)
        }

    private fun unreachable(baseUrl: String, cause: Throwable? = null) = PairingException("IPTV Manager unter $baseUrl nicht erreichbar", cause)
}
