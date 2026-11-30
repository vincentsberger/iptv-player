package de.vincentsberger.iptvplayer.shared.brand

/**
 * Name der App – eine Quelle für alle Oberflächen (Wortmarke, Fenstertitel, Handy-Login, Hinweise).
 *
 * Die Wortmarke setzt [APP_NAME_LEAD] in Textfarbe und [APP_NAME_TAIL] in der Akzentfarbe – wie das Logo in `tools/brand/make_icons.py`.
 * Technische Kennungen heißen bewusst weiter wie früher (Paket `de.vincentsberger.iptvplayer`, Datenordner „FreeIPTVPlayer“,
 * Debian-Paket „freeiptvplayer“, User-Agent), sonst wären Nutzer nach dem Update abgemeldet oder hätten die App doppelt.
 */
const val APP_NAME_LEAD = "Visto"
const val APP_NAME_TAIL = "Player"
const val APP_NAME = APP_NAME_LEAD + APP_NAME_TAIL
