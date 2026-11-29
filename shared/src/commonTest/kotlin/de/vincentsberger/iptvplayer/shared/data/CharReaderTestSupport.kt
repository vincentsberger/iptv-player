package de.vincentsberger.iptvplayer.shared.data

/** Liest einen [CharReader] vollständig – für Tests. */
internal fun CharReader.readAllText(): String = buildString {
    val buf = CharArray(4096)
    while (true) {
        val n = read(buf)
        if (n < 0) return@buildString
        appendRange(buf, 0, n)
    }
}
