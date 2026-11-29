package de.vincentsberger.iptvplayer.desktop.player

/** So meldet VLC (Modul `main`, Debug-Stufe) eine HTTP-Weiterleitung: „redirecting to: http://…“. */
private const val REDIRECT_PREFIX = "redirecting to: "

/** Ziel einer Weiterleitung aus einer VLC-Protokollzeile; null, wenn die Zeile keine Weiterleitung ist. */
internal fun redirectTarget(message: String): String? =
    message.takeIf { it.startsWith(REDIRECT_PREFIX) }?.removePrefix(REDIRECT_PREFIX)?.trim()?.ifEmpty { null }
