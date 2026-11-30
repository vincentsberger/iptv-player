package de.vincentsberger.iptvplayer.shared.player.stats

/** So meldet VLC (Modul `main`, Debug-Stufe) eine HTTP-Weiterleitung: „redirecting to: http://…“. */
private const val REDIRECT_PREFIX = "redirecting to: "

/** Ziel einer Weiterleitung aus einer VLC-Protokollzeile (PC: vlcj, iPhone: VLCKit); null, wenn die Zeile keine Weiterleitung ist. */
fun redirectTarget(message: String): String? =
    message.takeIf { it.startsWith(REDIRECT_PREFIX) }?.removePrefix(REDIRECT_PREFIX)?.trim()?.ifEmpty { null }
