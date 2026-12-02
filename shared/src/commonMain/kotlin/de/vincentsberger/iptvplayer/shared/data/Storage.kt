package de.vincentsberger.iptvplayer.shared.data

import de.vincentsberger.iptvplayer.shared.ColorTheme

import de.vincentsberger.iptvplayer.shared.encodeBrowseOptions
import de.vincentsberger.iptvplayer.shared.decodeBrowseOptions
import de.vincentsberger.iptvplayer.shared.BrowseSort
import de.vincentsberger.iptvplayer.shared.BrowseOptions
import de.vincentsberger.iptvplayer.shared.net.BANDWIDTH_LIMITS_MBPS
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Ein gespeicherter Anbieter. [id] ist stabil: Wer sich erneut anmeldet, bekommt seine Favoriten zurück. */
/** Gespeicherter Anbieter; [name] = selbst vergebener Name („Name in der App“), null = keiner. */
data class SavedAccount(val id: String, val account: Account, val name: String? = null)

/** Ein Profil auf dem Gerät (z. B. je Person am gemeinsamen Fernseher); gilt für alle Anbieter. */
data class Profile(val id: String, val name: String)

private fun cleanName(name: String?): String? = name?.trim()?.takeIf { it.isNotEmpty() }

/** Stabile Kennung eines Zugangs (Server ohne Schema + Benutzer bzw. Playlist-Link). */
fun accountId(account: Account): String {
    val identity = when (account) {
        is Account.Xtream -> "x|${hostOf(account.server).lowercase()}|${account.username}"
        is Account.M3u -> "m|${account.url}"
    }
    return identity.hashCode().toUInt().toString(16)
}

/**
 * Speichert Zugangsdaten, Favoriten, Verlauf und Lautstärke – nur lokal auf dem Gerät.
 * Wo genau, entscheidet die Plattform über [KeyValueStore].
 *
 * Mehrere Anbieter: Favoriten, Verlauf, ausgeblendete Kategorien und „wo man war“ gehören zum
 * gerade aktiven Anbieter (Schlüssel „a:<id>:…“). Einstellungen wie Sortierung oder Lautstärke gelten für alle.
 *
 * Profile: Favoriten, Verlauf und letzte Suchen gehören zusätzlich zum aktiven Profil (Schlüssel „a:<id>:p:<profil>:…“).
 * Die Profilliste selbst gilt für das ganze Gerät.
 */
class Storage(private val kv: KeyValueStore) {

    init {
        migrateProfiles()
        migrateSingleAccount()
    }

    companion object {
        /** Marke: Standard-Farbthema schon übernommen (siehe [adoptThemeDefault]). */
        private const val THEME_DEFAULT_KEY = "themeDefault"
        const val SUBTITLES_OFF = "off"
        const val MAX_PROFILE_NAME = 20
        const val DEFAULT_PROFILE_NAME = "Ich"

        /** Daten, die zu einem Anbieter gehören (ohne Präfix gespeichert bis Version 1.2). */
        private val PER_ACCOUNT_KEYS = listOf("hidden", "liveCountries", "movieCountries", "seriesCountries", "lastTab", "lastLiveCat") +
            Section.entries.map { "lastCat:${it.name}" } + Section.entries.map { "cacheMeta:${it.name}" } + listOf("dashboardCats", "accountStatus")

        /** Daten, die zu Anbieter **und** Profil gehören. */
        private val PER_PROFILE_KEYS = listOf("favorites", "history", "recentSearches", "watched")

        /** Daten je Profil, die Stream-Adressen (mit Zugangsdaten) enthalten – beim Ändern der Zugangsdaten umgeschrieben. */
        private val URL_KEYED = listOf("favorites", "history")
    }

    // ---------- Anbieter ----------

    /** Alle gespeicherten Anbieter in der Reihenfolge, in der sie hinzugefügt wurden. */
    fun accounts(): List<SavedAccount> =
        parseJson(kv.getString("accounts") ?: "[]").objects().mapNotNull { o ->
            val account = when (o.str("type")) {
                "xtream" -> Account.Xtream(o.str("server"), o.str("user"), o.str("pass"), paired = o.str("paired") == "true")
                "m3u" -> Account.M3u(o.str("url"))
                else -> null
            } ?: return@mapNotNull null
            SavedAccount(o.str("id").ifEmpty { accountId(account) }, account, cleanName(o.str("name")))
        }

    /** Kennung des aktiven Anbieters (null = keiner angemeldet). */
    var activeAccountId: String?
        get() = kv.getString("active")?.takeIf { id -> accounts().any { it.id == id } }
        set(v) = kv.putString("active", v)

    fun loadAccount(): Account? = activeAccountId?.let { id -> accounts().firstOrNull { it.id == id }?.account }

    /**
     * Anbieter speichern (neu oder mit geänderten Daten) und aktiv schalten. Liefert seine Kennung.
     * [name] ohne Inhalt behält einen schon gespeicherten Namen.
     */
    fun saveAccount(account: Account, name: String? = null): String {
        val id = accountId(account)
        val existing = accounts()
        val keptName = cleanName(name) ?: existing.firstOrNull { it.id == id }?.name
        // Ein bekannter Anbieter behält seinen Platz in der Liste, ein neuer kommt ans Ende.
        writeAccounts(
            if (existing.any { it.id == id }) existing.map { if (it.id == id) SavedAccount(id, account, keptName) else it }
            else existing + SavedAccount(id, account, keptName)
        )
        activeAccountId = id
        return id
    }

    /** Zugangsdaten des Anbieters [id] ersetzen – Kennung und damit Favoriten, Verlauf usw. bleiben; wird aktiv. */
    fun updateAccount(id: String, account: Account, name: String? = null) {
        val existing = accounts()
        val before = existing.firstOrNull { it.id == id }?.account ?: run { saveAccount(account, name); return }
        writeAccounts(existing.map { if (it.id == id) SavedAccount(id, account, cleanName(name) ?: it.name) else it })
        activeAccountId = id
        if (before is Account.Xtream && account is Account.Xtream && before != account) {
            profiles().forEach { p ->
                URL_KEYED.forEach { name ->
                    val k = profileKey(id, p.id, name)
                    kv.getString(k)?.let { kv.putString(k, rewriteStreamUrls(it, before, account)) }
                }
            }
        }
    }

    /** Anbieter samt Favoriten, Verlauf usw. löschen. War er aktiv, wird der erste verbliebene aktiv (oder keiner). */
    fun removeAccount(id: String) {
        PER_ACCOUNT_KEYS.forEach { kv.putString(key(id, it), null) }
        profiles().forEach { p -> PER_PROFILE_KEYS.forEach { kv.putString(profileKey(id, p.id, it), null) } }
        val rest = accounts().filterNot { it.id == id }
        writeAccounts(rest)
        if (kv.getString("active") == id) activeAccountId = rest.firstOrNull()?.id
    }

    private fun writeAccounts(list: List<SavedAccount>) {
        if (list.isEmpty()) { kv.putString("accounts", null); kv.putString("active", null); return }
        kv.putString("accounts", buildJsonArray {
            list.forEach { (id, a, name) ->
                add(buildJsonObject {
                    put("id", id)
                    if (name != null) put("name", name)
                    when (a) {
                        is Account.Xtream -> {
                            put("type", "xtream"); put("server", a.server); put("user", a.username); put("pass", a.password)
                            if (a.paired) put("paired", true)
                        }
                        is Account.M3u -> { put("type", "m3u"); put("url", a.url) }
                    }
                })
            }
        }.toString())
    }

    /** Bis Version 1.2 gab es genau einen Zugang mit Daten ohne Präfix – einmalig übernehmen. */
    private fun migrateSingleAccount() {
        val type = kv.getString("type") ?: return
        val legacy = when (type) {
            "xtream" -> Account.Xtream(kv.getString("server").orEmpty(), kv.getString("user").orEmpty(), kv.getString("pass").orEmpty())
            "m3u" -> Account.M3u(kv.getString("url").orEmpty())
            else -> null
        }
        listOf("type", "server", "user", "pass", "url").forEach { kv.putString(it, null) }
        if (legacy == null) return
        val id = saveAccount(legacy)
        PER_ACCOUNT_KEYS.forEach { name ->
            kv.getString(name)?.let { kv.putString(key(id, name), it); kv.putString(name, null) }
        }
        PER_PROFILE_KEYS.forEach { name ->
            kv.getString(name)?.let { kv.putString(profileKey(id, activeProfileId, name), it); kv.putString(name, null) }
        }
    }

    /**
     * Bis Version 2.4 gab es keine Profile – einmalig ein Profil anlegen und Favoriten, Verlauf und Suchen jedes
     * Anbieters dorthin umziehen. Läuft nur, solange die Profilliste fehlt (oder leer/kaputt ist – dann wird sie
     * repariert statt beim Start abzustürzen); ein zweiter Start ändert nichts.
     */
    private fun migrateProfiles() {
        if (profiles().isNotEmpty()) return
        val first = Profile("1", DEFAULT_PROFILE_NAME)
        writeProfiles(listOf(first))
        kv.putString("activeProfile", first.id)
        accounts().forEach { acc ->
            PER_PROFILE_KEYS.forEach { name ->
                kv.getString(key(acc.id, name))?.let { kv.putString(profileKey(acc.id, first.id, name), it); kv.putString(key(acc.id, name), null) }
            }
        }
    }

    // ---------- Profile ----------

    /** Alle Profile in der Reihenfolge, in der sie angelegt wurden. */
    fun profiles(): List<Profile> =
        parseJson(kv.getString("profiles") ?: "[]").objects().map { Profile(it.str("id"), it.str("name")) }.filter { it.id.isNotEmpty() }

    /** Aktives Profil; fehlt es (gelöscht, nie gesetzt), gilt das erste. */
    var activeProfileId: String
        get() {
            val all = profiles()
            return kv.getString("activeProfile")?.takeIf { id -> all.any { it.id == id } } ?: all.firstOrNull()?.id.orEmpty()
        }
        set(v) = kv.putString("activeProfile", v)

    /**
     * Farbthema des aktiven Profils (Enum-Name, null = Standard). Gehört zur Person, nicht zum Anbieter – deshalb
     * „p:<profil>:theme“ statt der anbieterbezogenen [PER_PROFILE_KEYS].
     */
    var colorTheme: String?
        get() = kv.getString(themeKey(activeProfileId))
        set(v) = kv.putString(themeKey(activeProfileId), v)

    private fun themeKey(profileId: String) = "p:$profileId:theme"

    /**
     * Neuer Standard Nachtblau (seit VistoPlayer) nur für neue Installationen (TV/PC, einmal beim Start): Ist schon ein Anbieter
     * gespeichert, bekommen alle Profile ohne eigene Wahl das bisherige Anthrazit fest eingetragen – niemand sieht nach dem
     * Update ungefragt eine andere Optik. Danach nie wieder (Marke [THEME_DEFAULT_KEY]), auch nicht nach dem Abmelden.
     */
    fun adoptThemeDefault() {
        if (kv.getString(THEME_DEFAULT_KEY) != null) return
        if (accounts().isNotEmpty()) {
            val ids = profiles().map { it.id }.ifEmpty { listOf(activeProfileId) }
            for (id in ids) if (kv.getString(themeKey(id)) == null) kv.putString(themeKey(id), ColorTheme.ANTHRAZIT.name)
        }
        kv.putString(THEME_DEFAULT_KEY, ColorTheme.DEFAULT.name)
    }

    /** Sortierung und Filter in Filmen/Serien je Profil und Bereich. */
    fun browseOptions(s: Section): BrowseOptions = decodeBrowseOptions(kv.getString(browseKey(activeProfileId, s)))

    fun saveBrowseOptions(s: Section, o: BrowseOptions) = kv.putString(browseKey(activeProfileId, s), encodeBrowseOptions(o))

    /**
     * Früheren Schalter „neueste zuerst“ übernehmen (TV/PC, einmal beim Start): Filme und Serien aller Profile beginnen mit
     * „Sortieren: Jahr“, sofern dort noch nichts gewählt ist; danach ist der Schalter aus.
     */
    fun adoptNewestFirst() {
        if (!sortByYear) return
        val ids = profiles().map { it.id }.ifEmpty { listOf(activeProfileId) }
        for (id in ids) for (s in listOf(Section.MOVIES, Section.SERIES)) {
            val k = browseKey(id, s)
            if (kv.getString(k) == null) kv.putString(k, encodeBrowseOptions(BrowseOptions(sort = BrowseSort.YEAR)))
        }
        sortByYear = false
    }

    private fun browseKey(profileId: String, s: Section) = "p:$profileId:browse:${s.name}"

    /** Neues Profil anlegen; null bei leerem Namen. Die Kennung ist die höchste bisherige plus eins. */
    fun addProfile(name: String): Profile? {
        val clean = profileName(name) ?: return null
        val all = profiles()
        val profile = Profile(((all.mapNotNull { it.id.toIntOrNull() }.maxOrNull() ?: 0) + 1).toString(), clean)
        writeProfiles(all + profile)
        return profile
    }

    fun renameProfile(id: String, name: String): Boolean {
        val clean = profileName(name) ?: return false
        val all = profiles()
        if (all.none { it.id == id }) return false
        writeProfiles(all.map { if (it.id == id) it.copy(name = clean) else it })
        return true
    }

    /** Profil samt seinen Daten bei allen Anbietern löschen. Das letzte Profil bleibt (false). */
    fun removeProfile(id: String): Boolean {
        val all = profiles()
        if (all.size <= 1 || all.none { it.id == id }) return false
        val wasActive = activeProfileId == id
        accounts().forEach { acc -> PER_PROFILE_KEYS.forEach { kv.putString(profileKey(acc.id, id, it), null) } }
        kv.putString(themeKey(id), null) // die Kennung wird wiederverwendet – ein neues Profil soll nichts erben
        val rest = all.filterNot { it.id == id }
        writeProfiles(rest)
        if (wasActive) activeProfileId = rest.first().id
        return true
    }

    private fun profileName(name: String): String? = name.trim().take(MAX_PROFILE_NAME).trim().takeIf { it.isNotEmpty() }

    private fun writeProfiles(list: List<Profile>) {
        kv.putString("profiles", buildJsonArray { list.forEach { p -> add(buildJsonObject { put("id", p.id); put("name", p.name) }) } }.toString())
    }

    private fun profileKey(accountId: String, profileId: String, name: String) = "a:$accountId:p:$profileId:$name"

    /** Schlüssel des aktiven Anbieters und Profils (Favoriten, Verlauf, Suchen). */
    private fun pk(name: String) = profileKey(kv.getString("active").orEmpty(), activeProfileId, name)

    private fun key(id: String, name: String) = "a:$id:$name"

    /** Schlüssel des aktiven Anbieters; ohne Anbieter landet alles unter „a::…“ und wird nie gelesen. */
    private fun k(name: String) = key(kv.getString("active").orEmpty(), name)

    /** Alles löschen (alle Anbieter und Einstellungen). */
    fun clear() = kv.clear()

    fun favorites(): Set<String> =
        (parseJson(kv.getString(pk("favorites")) ?: "[]") as? JsonArray)
            ?.mapNotNull { (it as? JsonPrimitive)?.content }?.toSet().orEmpty()

    fun saveFavorites(keys: Set<String>) {
        kv.putString(pk("favorites"), buildJsonArray { keys.forEach { add(JsonPrimitive(it)) } }.toString())
    }

    /** Gesehene Folgen ([Item.watchKey]) des aktiven Profils – ohne Obergrenze, unabhängig vom kurzen Verlauf. */
    fun watched(): Set<String> =
        (parseJson(kv.getString(pk("watched")) ?: "[]") as? JsonArray)
            ?.mapNotNull { (it as? JsonPrimitive)?.content }?.toSet().orEmpty()

    fun saveWatched(keys: Set<String>) {
        kv.putString(pk("watched"), buildJsonArray { keys.forEach { add(JsonPrimitive(it)) } }.toString())
    }

    fun history(): List<HistoryEntry> =
        parseJson(kv.getString(pk("history")) ?: "[]").objects().mapNotNull(::entryFrom)

    fun saveHistory(list: List<HistoryEntry>) {
        val arr = buildJsonArray {
            list.forEach { e ->
                add(buildJsonObject {
                    put("id", e.item.id); put("name", e.item.name); put("logo", e.item.logo ?: "")
                    put("cat", e.item.categoryId); put("url", e.item.url); put("section", e.item.section.name)
                    e.item.number?.let { put("num", it.toString()) }
                    put("pos", e.position); put("dur", e.duration); put("upd", e.updated)
                })
            }
        }
        kv.putString(pk("history"), arr.toString())
    }

    var volume: Int
        get() = kv.getString("volume")?.toIntOrNull() ?: 80
        set(v) = kv.putString("volume", v.toString())

    // ---------- Komfort-Einstellungen ----------

    var sortAz: Boolean
        get() = kv.getString("sortAz") == "1"
        set(v) = kv.putString("sortAz", if (v) "1" else null)

    /** Reihenfolge der Startseiten-Reihen (Namen von HomeRow); leer = Standard. */
    var homeRowOrder: List<String>
        get() = kv.getString("homeRowOrder")?.split(',')?.filter { it.isNotBlank() }.orEmpty()
        set(v) = kv.putString("homeRowOrder", v.joinToString(",").ifEmpty { null })

    /** Ausgeblendete Startseiten-Reihen. */
    var hiddenHomeRows: Set<String>
        get() = kv.getString("hiddenHomeRows")?.split(',')?.filter { it.isNotBlank() }?.toSet().orEmpty()
        set(v) = kv.putString("hiddenHomeRows", v.joinToString(",").ifEmpty { null })

    var playerLandscape: Boolean
        get() = kv.getString("playerLandscape") == "1"
        set(v) = kv.putString("playerLandscape", if (v) "1" else null)

    var sortByYear: Boolean
        get() = kv.getString("sortByYear") == "1"
        set(v) = kv.putString("sortByYear", if (v) "1" else null)

    /** Beim Start direkt den zuletzt gesehenen Sender abspielen. */
    var startWithLastChannel: Boolean
        get() = kv.getString("startLast") == "1"
        set(v) = kv.putString("startLast", if (v) "1" else null)

    /** Am Ende einer Folge automatisch die nächste starten (Standard: an). */
    var autoNextEpisode: Boolean
        get() = kv.getString("autoNext") != "0"
        set(v) = kv.putString("autoNext", if (v) null else "0")

    /** Verbindungsanzeige (Punkte) im Player; Standard aus. */
    var showConnectionIndicator: Boolean
        get() = kv.getString("connIndicator") == "1"
        set(v) = kv.putString("connIndicator", if (v) "1" else null)

    /** PC: Video über den Bild-Callback statt nativ (Rückfallebene, falls die native Ausgabe auf einem System hakt). */
    var compatibleVideo: Boolean
        get() = kv.getString("compatibleVideo") == "1"
        set(v) = kv.putString("compatibleVideo", if (v) "1" else null)

    /** Weiterschauen auch auf dem Startbildschirm des Fernsehers (Android TV „Watch Next“); Standard an. */
    var showOnSystemHome: Boolean
        get() = kv.getString("systemHome") != "0"
        set(v) = kv.putString("systemHome", if (v) null else "0")

    /** „Bandbreite begrenzen“ in Mbit/s, je Gerät; 0 = aus (Standard), nur Werte aus [BANDWIDTH_LIMITS_MBPS]. */
    var bandwidthLimitMbps: Int
        get() = kv.getString("bwLimit")?.toIntOrNull()?.takeIf { it in BANDWIDTH_LIMITS_MBPS } ?: 0
        set(v) = kv.putString("bwLimit", v.takeIf { it != 0 && it in BANDWIDTH_LIMITS_MBPS }?.toString())

    /** Downloads während der Wiedergabe aus dem Netz pausieren (Standard: an). */
    var pauseDownloadsWhilePlaying: Boolean
        get() = kv.getString("pauseDl") != "0"
        set(v) = kv.putString("pauseDl", if (v) null else "0")

    /** Von selbst nach Updates suchen (Standard: an). */
    var updateCheck: Boolean
        get() = kv.getString("updateCheck") != "0"
        set(v) = kv.putString("updateCheck", if (v) null else "0")

    /** Zeitpunkt der letzten Update-Suche (ms). */
    /** Version, deren „Was ist neu“ zuletzt gezeigt (oder bewusst übersprungen) wurde – je Gerät, nicht je Profil. */
    var lastSeenVersion: String?
        get() = kv.getString("lastSeenVersion")
        set(v) = kv.putString("lastSeenVersion", v)

    var lastUpdateCheck: Long
        get() = kv.getString("lastUpdateCheck")?.toLongOrNull() ?: 0
        set(v) = kv.putString("lastUpdateCheck", v.toString())

    /** Ton-Verzögerung in ms (Lippensynchronität, z. B. mit Soundbar); nur die Desktop-App (VLC) nutzt sie. */
    var audioDelayMs: Int
        get() = kv.getString("audioDelay")?.toIntOrNull() ?: 0
        set(v) = kv.putString("audioDelay", if (v == 0) null else v.toString())

    /** Bildformat im Player: „fit“ (Standard), „zoom“ oder „fill“. */
    var videoFit: String
        get() = kv.getString("videoFit") ?: "fit"
        set(v) = kv.putString("videoFit", if (v == "fit") null else v)

    // ---------- Ton und Untertitel ----------

    /** Bevorzugte Sprache der Tonspur (z. B. „en“); null = Vorgabe des Anbieters. */
    var audioLanguage: String?
        get() = kv.getString("audioLang")
        set(v) = kv.putString("audioLang", v)

    /** Bevorzugte Untertitel-Sprache, [SUBTITLES_OFF] = bewusst ausgeschaltet, null = Vorgabe des Anbieters. */
    var subtitleLanguage: String?
        get() = kv.getString("subLang")
        set(v) = kv.putString("subLang", v)

    // ---------- Wo man aufgehört hat ----------

    var lastTab: String?
        get() = kv.getString(k("lastTab"))
        set(v) = kv.putString(k("lastTab"), v)

    var lastLiveCategory: String?
        get() = kv.getString(k("lastLiveCat"))
        set(v) = kv.putString(k("lastLiveCat"), v)

    fun lastBrowseCategory(section: Section): String? = kv.getString(k("lastCat:${section.name}"))
    fun saveLastBrowseCategory(section: Section, key: String?) = kv.putString(k("lastCat:${section.name}"), key)

    /** Ausgeblendete Kategorien als „SECTION:id“. */
    fun hiddenCategories(): Set<String> =
        (parseJson(kv.getString(k("hidden")) ?: "[]") as? JsonArray)
            ?.mapNotNull { (it as? JsonPrimitive)?.content }?.toSet().orEmpty()

    fun saveHiddenCategories(keys: Set<String>) {
        kv.putString(k("hidden"), buildJsonArray { keys.forEach { add(JsonPrimitive(it)) } }.toString())
    }

    /** Stand des Zwischenspeichers je Bereich (wann zuletzt erfolgreich geladen, wie viele Einträge). */
    fun cacheMeta(section: Section): CacheMeta? {
        val raw = kv.getString(k("cacheMeta:${section.name}")) ?: return null
        return try {
        (parseJson(raw) as? JsonObject)?.let {
            CacheMeta(
                loadedAt = it.str("loadedAt").toLong(),
                count = it.str("count").toInt(),
                previousCount = it.str("previousCount").toIntOrNull(),
                failed = it.str("failed") == "true",
            )
        }
    } catch (e: Exception) {
        null
    }
    }

    fun saveCacheMeta(section: Section, meta: CacheMeta) {
        kv.putString(k("cacheMeta:${section.name}"), buildJsonObject {
            put("loadedAt", meta.loadedAt.toString()); put("count", meta.count.toString())
            put("previousCount", meta.previousCount?.toString() ?: ""); put("failed", meta.failed.toString())
        }.toString())
    }

    /** Für die Startseite gewählte Kategorien als „SECTION:id“. */
    fun dashboardCategories(): Set<String> =
        (parseJson(kv.getString(k("dashboardCats")) ?: "[]") as? JsonArray)
            ?.mapNotNull { (it as? JsonPrimitive)?.content }?.toSet().orEmpty()

    fun saveDashboardCategories(keys: Set<String>) {
        kv.putString(k("dashboardCats"), buildJsonArray { keys.forEach { add(JsonPrimitive(it)) } }.toString())
    }

    /** Zuletzt abgerufene Abo-Daten (für die Anzeige ohne Netz). */
    fun accountStatus(): AccountStatus? {
        val raw = kv.getString(k("accountStatus")) ?: return null
        return try {
            val o = parseJson(raw) as? JsonObject ?: return null
            AccountStatus(
                AccountInfo(o.str("expiresAt").toLongOrNull(), o.str("max").toIntOrNull(), o.str("active").toIntOrNull()),
                o.str("fetchedAt").toLong(),
            )
        } catch (e: Exception) {
            null
        }
    }

    fun saveAccountStatus(status: AccountStatus) {
        kv.putString(k("accountStatus"), buildJsonObject {
            put("expiresAt", status.info.expiresAt?.toString() ?: ""); put("max", status.info.maxConnections?.toString() ?: "")
            put("active", status.info.activeConnections?.toString() ?: ""); put("fetchedAt", status.fetchedAt.toString())
        }.toString())
    }

    /** Gewählte Länderkürzel eines Bereichs („DE“, „AT“); leer = alle Länder. Live behält seinen alten Schlüssel. */
    fun countries(s: Section): Set<String> =
        (parseJson(kv.getString(k(countriesKey(s))) ?: "[]") as? JsonArray)
            ?.mapNotNull { (it as? JsonPrimitive)?.content }?.toSet().orEmpty()

    fun saveCountries(s: Section, tags: Set<String>) {
        kv.putString(k(countriesKey(s)), buildJsonArray { tags.forEach { add(JsonPrimitive(it)) } }.toString())
    }

    private fun countriesKey(s: Section) = when (s) {
        Section.LIVE -> "liveCountries"
        Section.MOVIES -> "movieCountries"
        Section.SERIES -> "seriesCountries"
    }

    /** Zuletzt gesuchte Begriffe, neueste zuerst. */
    fun recentSearches(): List<String> =
        (parseJson(kv.getString(pk("recentSearches")) ?: "[]") as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.content }.orEmpty()

    fun saveRecentSearches(terms: List<String>) {
        kv.putString(pk("recentSearches"), buildJsonArray { terms.forEach { add(JsonPrimitive(it)) } }.toString())
    }

    fun liveCountries(): Set<String> = countries(Section.LIVE)
    fun saveLiveCountries(tags: Set<String>) = saveCountries(Section.LIVE, tags)

    private fun entryFrom(o: JsonObject): HistoryEntry? = try {
        HistoryEntry(
            Item(
                o.str("id"), o.str("name"), o.str("logo").ifBlank { null },
                o.str("cat"), o.str("url").ifBlank { return null }, Section.valueOf(o.str("section")),
                number = o.str("num").toIntOrNull(),
            ),
            o.str("pos").toLongOrNull() ?: 0, o.str("dur").toLongOrNull() ?: 0, o.str("upd").toLongOrNull() ?: 0,
        )
    } catch (e: IllegalArgumentException) {
        null
    }
}
