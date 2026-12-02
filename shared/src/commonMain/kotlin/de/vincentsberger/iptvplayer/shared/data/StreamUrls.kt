package de.vincentsberger.iptvplayer.shared.data

/**
 * Gemerkte Xtream-Adressen in [text] (Favoriten- oder Verlaufs-JSON) auf geänderte Zugangsdaten umschreiben:
 * `<schema><server>/<art>/<benutzer>/<passwort>/…` bekommt den neuen Benutzer, das neue Passwort und – falls geändert – den
 * neuen Server. Das Schema bleibt, solange der neue Server keins vorgibt: ohne Angabe wählt der Login selbst (https zuerst).
 * Nötig, weil Favoriten, Fortschritt und „Weiterschauen“ an der Adresse hängen und diese die Zugangsdaten enthält.
 */
internal fun rewriteStreamUrls(text: String, old: Account.Xtream, new: Account.Xtream): String {
    val oldPath = "${urlEncode(old.username.trim())}/${urlEncode(old.password.trim())}/"
    val newPath = "${urlEncode(new.username.trim())}/${urlEncode(new.password.trim())}/"
    val newHost = serverHost(new.server)
    val newScheme = serverScheme(new.server)
    val pattern = Regex("""(https?://)${Regex.escape(serverHost(old.server))}/(live|movie|series|timeshift)/${Regex.escape(oldPath)}""")
    return pattern.replace(text) { m -> "${newScheme ?: m.groupValues[1]}$newHost/${m.groupValues[2]}/$newPath" }
}

private fun serverHost(server: String) = XtreamClient.normalize(server).substringAfter("://")

private fun serverScheme(server: String): String? = server.trim().lowercase().let {
    when {
        it.startsWith("https://") -> "https://"
        it.startsWith("http://") -> "http://"
        else -> null
    }
}
