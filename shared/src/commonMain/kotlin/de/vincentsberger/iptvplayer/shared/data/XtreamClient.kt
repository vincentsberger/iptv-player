package de.vincentsberger.iptvplayer.shared.data

import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

/** Client für die verbreitete "Xtream Codes"-API (player_api.php). */
class XtreamClient(account: Account.Xtream, private val http: HttpSource = PlatformHttp) {
    /** Adressen, die [login] der Reihe nach probiert: ohne Angabe erst https, dann http. */
    private val candidates = candidatesFor(account.server)

    /** Aktuelle Server-Adresse mit Schema. Vor dem Login wie bisher http, damit gespeicherte Konten weiter laufen. */
    var base = normalize(account.server)
        private set
    private val user = account.username.trim()
    private val pass = account.password.trim()
    private val paired = account.paired
    private val u = urlEncode(user)
    private val p = urlEncode(pass)
    private var liveExt = "ts"

    private fun api(action: String? = null, extra: String = "", server: String = base) = buildString {
        append(server).append("/player_api.php?username=").append(u).append("&password=").append(p)
        if (action != null) append("&action=").append(action)
        append(extra)
    }

    suspend fun login() {
        var unreachable: TvException? = null
        for (candidate in candidates) {
            val text = try {
                loginText(candidate)
            } catch (e: TvException) {
                if (isRevoked(e)) throw TvException(REVOKED)
                unreachable = e  // z. B. kein https auf diesem Server: nächste Adresse probieren
                continue
            }
            base = candidate
            checkLogin(text)
            return
        }
        throw unreachable ?: TvException(UNREACHABLE_MESSAGE)
    }

    /** Anmelde-Antwort von [candidate] – höchstens LOGIN_TIMEOUT_MS: eine kleine Antwort; wer so lange schweigt, antwortet nicht. */
    private suspend fun loginText(candidate: String): String =
        withTimeoutOrNull(LOGIN_TIMEOUT_MS) { http.getText(api(server = candidate)) } ?: throw TvException(UNREACHABLE_MESSAGE)

    /** Abo-Daten aus der letzten Anmeldung. */
    var accountInfo: AccountInfo? = null
        private set

    /** Erneute Anmeldung nur für die Abo-Daten (Ablauf, Verbindungen) – wirft bei Netz- oder Anmeldefehlern. */
    suspend fun fetchAccountInfo(): AccountInfo {
        val text = try {
            http.getText(api())
        } catch (e: TvException) {
            throw if (isRevoked(e)) TvException(REVOKED) else e
        }
        checkLogin(text)
        return accountInfo!!
    }

    /** Der IPTV Manager beantwortet gesperrte oder gelöschte Geräte-Zugänge mit 401/403 statt mit `auth: 0`. */
    private fun isRevoked(e: TvException) = paired && (e.message == HttpErrors.status(HTTP_UNAUTHORIZED) || e.message == HttpErrors.status(HTTP_FORBIDDEN))

    private fun checkLogin(text: String) {
        val json = parseJson(text) as? JsonObject
            ?: throw TvException("Unerwartete Antwort. Stimmt die Server-Adresse?")
        val info = json.obj("user_info") ?: throw TvException("Unerwartete Antwort vom Server")
        if (info.str("auth").toIntOrNull() != 1) throw TvException(if (paired) REVOKED else WRONG_CREDENTIALS)
        val status = info.str("status")
        if (status.isNotEmpty() && !status.equals("Active", ignoreCase = true)) {
            throw TvException("Dein Konto ist nicht aktiv (Status: $status)")
        }
        accountInfo = AccountInfo(
            expiresAt = epochMillis(info.str("exp_date")),
            maxConnections = info.str("max_connections").toIntOrNull(),
            activeConnections = info.str("active_cons").toIntOrNull(),
        )
        val formats = info.arr("allowed_output_formats")?.mapNotNull { (it as? JsonPrimitive)?.content }.orEmpty()
        liveExt = if ("m3u8" in formats) "m3u8" else "ts"
    }

    /** Aktionen für Kategorien und Einträge eines Bereichs – zugleich die Schlüssel im Zwischenspeicher. */
    fun listActions(section: Section): Pair<String, String> = when (section) {
        Section.LIVE -> "get_live_categories" to "get_live_streams"
        Section.MOVIES -> "get_vod_categories" to "get_vod_streams"
        Section.SERIES -> "get_series_categories" to "get_series"
    }

    suspend fun fetch(action: String): String = http.getText(api(action))

    /** Antwort einer Liste als Zeichenstrom – große Film-/Serienlisten nie ganz als Text im Speicher. */
    suspend fun <T> readList(action: String, block: (CharReader) -> T): T = http.readChars(api(action), block)

    fun parseCategories(text: String): List<Category> = parseCategories(StringCharReader(text))

    fun parseItems(section: Section, text: String): List<Item> = parseItems(section, StringCharReader(text))

    /** Kategorien stückweise; abgeschnittene/kaputte Antwort → [TvException] ([JsonArrayScanner]). */
    fun parseCategories(reader: CharReader): List<Category> =
        mutableListOf<Category>().also { out ->
            JsonArrayScanner.forEachObject(reader, ::rejectIfAuthFailed) { out += Category(it.str("category_id"), it.str("category_name")) }
        }

    /** Einträge stückweise: je Objekt sofort ein [Item], der Rest wird verworfen ([JsonArrayScanner]). */
    fun parseItems(section: Section, reader: CharReader, onCount: (Int) -> Unit = {}): List<Item> {
        val convert: (JsonObject) -> Item? = when (section) {
            Section.LIVE -> ::liveItem
            Section.MOVIES -> ::movieItem
            Section.SERIES -> ::seriesItem
        }
        return mutableListOf<Item>().also { out ->
            JsonArrayScanner.forEachObject(reader, ::rejectIfAuthFailed) { o ->
                convert(o)?.let { out += it; if (out.size % COUNT_STEP == 0) onCount(out.size) }
            }
            onCount(out.size)
        }
    }

    /** Liste erwartet, Objekt bekommen: `user_info.auth` ≠ 1 heißt abgelehnter Zugang (Start ohne neue Anmeldung) – sonst leer. */
    private fun rejectIfAuthFailed(text: String) {
        val info = (runCatching { parseJson(text) }.getOrNull() as? JsonObject)?.obj("user_info") ?: return
        if (info.str("auth").toIntOrNull() != 1) throw TvException(if (paired) REVOKED else WRONG_CREDENTIALS)
    }

    private fun liveItem(it: JsonObject): Item? {
        val id = safePathSegment(it.str("stream_id")).ifEmpty { return null }
        return Item(id, it.str("name"), it.str("stream_icon").ifBlank { null }, it.str("category_id"),
            "$base/live/$u/$p/$id.$liveExt", Section.LIVE, number = it.str("num").toIntOrNull()?.takeIf { n -> n > 0 },
            hasEpg = it.str("epg_channel_id").isNotBlank(),
            archiveDays = if (it.str("tv_archive") == "1") it.str("tv_archive_duration").toIntOrNull() ?: 0 else 0)
    }

    private fun movieItem(it: JsonObject): Item? {
        val id = safePathSegment(it.str("stream_id")).ifEmpty { return null }
        val ext = safeExtension(it.str("container_extension"), "mp4")
        return Item(id, it.str("name"), it.str("stream_icon").ifBlank { null }, it.str("category_id"),
            "$base/movie/$u/$p/$id.$ext", Section.MOVIES, epochMillis(it.str("added")), it.str("is_adult") == "1",
            rating = listRating(it.str("rating")), genre = it.str("genre").ifBlank { null })
    }

    private fun seriesItem(it: JsonObject): Item =
            Item(it.str("series_id"), it.str("name"), it.str("cover").ifBlank { null }, it.str("category_id"), "", Section.SERIES,
                epochMillis(it.str("last_modified")), it.str("is_adult") == "1", rating = listRating(it.str("rating")),
                genre = it.str("genre").ifBlank { null },
                // Sparsam (Fire TV): nur das erste Hintergrundbild und der Trailer, nicht die ganze Liste.
                backdrop = firstHttpUrl(it["backdrop_path"]), trailer = it.str("youtube_trailer").trim().ifBlank { null },
                plot = it.str("plot").trim().ifBlank { null })

    /** Erste http(s)-Adresse aus `backdrop_path` (Liste oder einzelner Wert), sonst null. */
    private fun firstHttpUrl(value: kotlinx.serialization.json.JsonElement?): String? = when (value) {
        is JsonArray -> (value.firstOrNull() as? JsonPrimitive)?.content
        is JsonPrimitive -> value.content
        else -> null
    }?.trim()?.takeIf { it.startsWith("http", ignoreCase = true) }

    /** Unix-Sekunden des Anbieters → ms; leer, „0“ oder keine Zahl → null. */
    private fun epochMillis(seconds: String): Long? = seconds.trim().toLongOrNull()?.takeIf { it > 0 }?.times(1000)

    suspend fun categories(section: Section): List<Category> = parseCategories(fetch(listActions(section).first))

    suspend fun items(section: Section): List<Item> = parseItems(section, fetch(listActions(section).second))

    /** Film-Infos für die Pause-Info; null, wenn der Anbieter keine liefert. */
    suspend fun vodInfo(item: Item): MediaInfo? = parseVodInfo(http.getText(api("get_vod_info", "&vod_id=${urlEncode(item.id)}")))

    fun parseVodInfo(text: String): MediaInfo? = (parseJson(text) as? JsonObject)?.let(::mediaInfoOf)

    /** Serien-Infos aus der `get_series_info`-Antwort. */
    fun parseSeriesInfo(json: JsonObject): MediaInfo? = mediaInfoOf(json)

    private fun mediaInfoOf(json: JsonObject): MediaInfo? {
        val info = json["info"] as? JsonObject ?: return null
        val date = listOf("releasedate", "releaseDate", "release_date").map { info.str(it) }.firstOrNull { it.isNotBlank() }
        val (age, certification) = ageRatingOf(info)
        return MediaInfo(
            year = date?.take(4)?.takeIf { y -> y.length == 4 && y.all(Char::isDigit) },
            rating = listRating(info.str("rating")),
            durationSecs = info.str("duration_secs").toIntOrNull(),
            age = age,
            certification = certification,
            genres = info.str("genre").split(',', '/').map { it.trim() }.filter { it.isNotEmpty() },
            plot = (info.str("plot").ifBlank { info.str("description") }).trim().ifBlank { null },
            director = info.str("director").trim().ifBlank { null },
            cast = info.str("cast").ifBlank { info.str("actors") }.split(',').map { it.trim() }.filter { it.isNotEmpty() },
            country = info.str("country").trim().ifBlank { null },
            originalTitle = info.str("o_name").trim().takeIf { it.isNotEmpty() && !sameTitle(it, info.str("name")) },
            backdrop = firstHttpUrl(info["backdrop_path"]),
            trailer = info.str("youtube_trailer").ifBlank { info.str("trailer") }.trim().ifBlank { null },
        ).takeIf {
            it.year != null || it.ratingLabel != null || it.durationLabel != null || it.fskLabel != null || it.genres.isNotEmpty() ||
                it.plot != null || it.director != null || it.cast.isNotEmpty() || it.backdrop != null || it.trailer != null
        }
    }

    /** „Arrival“ und „Arrival (2016) [FHD]“ sind derselbe Titel – Jahr und Qualität im Namen machen keinen Originaltitel. */
    private fun sameTitle(original: String, name: String): Boolean =
        original.equals(name.trim(), ignoreCase = true) || original.equals(name.replace(TITLE_SUFFIX, "").trim(), ignoreCase = true)

    suspend fun seasons(series: Item): List<Season> = seasonsAndInfo(series).first

    /** Staffeln und – aus derselben Antwort – die Serien-Infos. */
    suspend fun seasonsAndInfo(series: Item): Pair<List<Season>, MediaInfo?> {
        val json = parseJson(http.getText(api("get_series_info", "&series_id=${urlEncode(series.id)}"))) as? JsonObject
            ?: return emptyList<Season>() to null
        return parseSeasons(json, series) to parseSeriesInfo(json)
    }

    private fun parseSeasons(json: JsonObject, series: Item): List<Season> {
        // Die meisten Server liefern {"1":[...],"2":[...]}, manche ein Array von Arrays.
        val raw: List<Pair<String, JsonArray?>> = when (val e = json["episodes"]) {
            is JsonObject -> e.entries.map { it.key to (it.value as? JsonArray) }
            is JsonArray -> e.mapIndexed { i, v -> (i + 1).toString() to (v as? JsonArray) }
            else -> return emptyList()
        }
        return raw
            .sortedBy { it.first.toIntOrNull() ?: Int.MAX_VALUE }
            .map { (seasonNo, arr) ->
                val details = HashMap<String, EpisodeDetail>()
                val list = arr.objects().mapNotNull { ep ->
                    val id = safePathSegment(ep.str("id")).ifEmpty { return@mapNotNull null }
                    val ext = safeExtension(ep.str("container_extension"), "mp4")
                    val num = ep.str("episode_num")
                    val title = ep.str("title").ifBlank { "Folge $num" }
                    val info = ep.obj("info")
                    val img = info?.str("movie_image")?.ifBlank { null } ?: series.logo
                    Item(id, title, img, series.id, "$base/series/$u/$p/$id.$ext", Section.SERIES).also { item ->
                        // Manche Anbieter liefern die Handlung nicht als `plot`, sondern als `description` oder `overview`.
                        val plot = info?.let { i -> PLOT_KEYS.firstNotNullOfOrNull { i.str(it).trim().ifBlank { null } } }
                        val secs = info?.let { it.str("duration_secs").toIntOrNull() ?: hmsToSecs(it.str("duration")) }?.takeIf { it > 0 }
                        if (plot != null || secs != null) details[item.url] = EpisodeDetail(plot, secs)
                    }
                }
                Season(seasonNo, list, details)
            }
            .filter { it.episodes.isNotEmpty() }
    }

    /**
     * Ganzes Programm eines Senders (vergangene Tage mit Archiv-Markierung und die kommenden Tage) – für die
     * Programmansicht, „Sendung verpasst“ und den Programmführer.
     */
    suspend fun fullEpg(streamId: String): List<EpgEntry> {
        val json = parseJson(http.getText(api("get_simple_data_table", "&stream_id=${urlEncode(streamId)}"))) as? JsonObject
            ?: return emptyList()
        return json["epg_listings"].objects().map {
            EpgEntry(
                base64(it.str("title")), time(it.str("start")), time(it.str("end")), dateTime(it.str("start")), dateTime(it.str("end")),
                description = base64(it.str("description")).trim(),
                hasArchive = it.str("has_archive") == "1",
            )
        }.cleaned()
    }

    /**
     * Adresse einer vergangenen Sendung im Archiv: `/timeshift/<user>/<pass>/<Minuten>/<JJJJ-MM-TT:HH-MM>/<id>.ts`,
     * Startzeit in der Zeit des Servers (so liefert das EPG sie auch). Ohne Start/Dauer → null.
     */
    fun timeshiftUrl(streamId: String, entry: EpgEntry): String? {
        val start = timeshiftStart(entry.startAt) ?: return null
        val minutes = entry.durationMinutes() ?: return null
        return "$base/timeshift/$u/$p/$minutes/$start/${safePathSegment(streamId)}.ts"
    }

    /** 10 statt 6: Anbieter mit zwei gemischten Quellen liefern jede Sendung doppelt – nach [cleaned] bleibt sonst kaum „Danach“. */
    suspend fun shortEpg(streamId: String): List<EpgEntry> {
        val json = parseJson(http.getText(api("get_short_epg", "&stream_id=${urlEncode(streamId)}&limit=10"))) as? JsonObject
            ?: return emptyList()
        return json["epg_listings"].objects().map {
            EpgEntry(
                base64(it.str("title")), time(it.str("start")), time(it.str("end")), dateTime(it.str("start")), dateTime(it.str("end")),
                description = base64(it.str("description")).trim(),
            )
        }.cleaned()
    }

    companion object {
        /** „7.3“, „7,3“ → 7.3; 0, leer oder Unsinn → null (viele Anbieter schreiben „0“ für „keine Bewertung“). */
        internal fun listRating(text: String): Double? = text.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0 && it <= 10 }

        /** Ohne Schema erst https (verschlüsselt), dann http; mit Schema genau diese Adresse. */
        fun candidatesFor(server: String): List<String> {
            val s = server.trim()
            if (s.startsWith("http://", true) || s.startsWith("https://", true)) return listOf(normalize(s))
            val http = normalize(s)
            return listOf("https://" + http.removePrefix("http://"), http)
        }

        fun normalize(server: String): String {
            var s = server.trim().trimEnd('/')
            if (!s.startsWith("http://", true) && !s.startsWith("https://", true)) s = "http://$s"
            return s.removeSuffix("/player_api.php").removeSuffix("/get.php")
        }

        @OptIn(ExperimentalEncodingApi::class)
        private fun base64(s: String): String = try {
            Base64.Mime.decode(s).decodeToString()
        } catch (e: IllegalArgumentException) {
            s
        }

        /** „00:45:12“ bzw. „45:12“ → Sekunden; sonst null. */
        private fun hmsToSecs(s: String): Int? {
            val p = s.trim().split(':').map { it.toIntOrNull() ?: return null }
            return when (p.size) { 3 -> p[0] * 3600 + p[1] * 60 + p[2]; 2 -> p[0] * 60 + p[1]; else -> null }
        }

        private fun time(s: String): String = if (s.length >= 16) s.substring(11, 16) else s

        /** Jahr/Qualität am Ende des Namens: „ (2016) [FHD]“. */
        private val TITLE_SUFFIX = Regex("""\s*[(\[].*$""")

        private val dateTimePattern = Regex("""\d{4}-\d{2}-\d{2} \d{2}:\d{2}:\d{2}""")

        /** „yyyy-MM-dd HH:mm:ss“ oder leer – nur dann ist ein Vergleich mit der Ortszeit sinnvoll. */
        private fun dateTime(s: String): String = s.takeIf { dateTimePattern.matches(it) }.orEmpty()
    }
}

/** Meldung, wenn der IPTV Manager einen gekoppelten Geräte-Zugang gesperrt oder gelöscht hat. */
const val REVOKED = "Zugang wurde entzogen – neu koppeln"

private const val LOGIN_TIMEOUT_MS = 10_000L
private const val UNREACHABLE_MESSAGE = "Server nicht erreichbar"

/** Anbieter lehnt Benutzer/Passwort ab (`user_info.auth` ≠ 1) – auch ein abgelaufenes Abo antwortet so. */
const val WRONG_CREDENTIALS = "Benutzername oder Passwort falsch"

private const val HTTP_UNAUTHORIZED = 401
private const val HTTP_FORBIDDEN = 403

/** Felder, unter denen Anbieter die Handlung einer Folge liefern – in dieser Reihenfolge geprüft. */
private val PLOT_KEYS = listOf("plot", "description", "overview")

/**
 * Altersfreigabe: Anbieter nennen das Feld unterschiedlich – das erste befüllte gilt. Zahl → FSK-Alter, sonst die
 * Angabe wie geliefert (kurz genug für die Infozeile), sonst nichts.
 */
private fun ageRatingOf(info: JsonObject): Pair<Int?, String?> {
    val raw = AGE_KEYS.map { info.str(it).trim() }.firstOrNull { it.isNotEmpty() } ?: return null to null
    val age = AGE_NUMBER.matchEntire(raw)?.groupValues?.get(1)?.toIntOrNull()
    return age to raw.takeIf { age == null && it.length <= MAX_CERTIFICATION_LENGTH }
}

private val AGE_KEYS = listOf("age", "mpaa_rating", "certification", "content_rating")

/** Altersfreigabe als Zahl: „12“, „16+“, „FSK 18“, „ab 6“ – „PG-13“ dagegen ist keine FSK und bleibt Text. */
private val AGE_NUMBER = Regex("""(?i)(?:FSK\s*|ab\s+)?(\d{1,2})\s*\+?""")

/** Längere Angaben sind eher Beschreibungen als eine Freigabe – die passen nicht in die Infozeile. */
private const val MAX_CERTIFICATION_LENGTH = 12
