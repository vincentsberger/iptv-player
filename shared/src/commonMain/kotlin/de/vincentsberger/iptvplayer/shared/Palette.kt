package de.vincentsberger.iptvplayer.shared

/**
 * Farben einer Oberfläche als ARGB – die eine Stelle für alle Paletten (Fernseher, PC, iPhone). Die Apps machen daraus
 * ihre Compose-Farben; eine neue Farbe heißt: nur diese Datei ändern. [PaletteTest] prüft die Kontraste jedes
 * [ColorTheme], bevor etwas Unlesbares auf den Bildschirm kommt.
 */
data class Palette(
    /** Dunkelste Fläche: Seitenleiste am PC. */
    val bgDeep: Long,
    /** Grundfläche aller Bildschirme. */
    val bg: Long,
    /** Zwischen Grund und Karte: Platzhalter beim Laden, Verläufe. */
    val surface0: Long,
    /** Karten, Listenzeilen. */
    val surface1: Long,
    /** Erhobene Flächen: Panels, Chips, Eingabefelder. */
    val surface2: Long,
    /** Trennlinien, Spur von Fortschrittsbalken. */
    val line: Long,
    val text: Long,
    /** Zweitrangiger Text auf Video und in Inhaltsangaben – heller als [muted], ruhiger als [text]. */
    val textSoft: Long,
    val muted: Long,
    /** Akzent: Auswahl, Live, Fortschritt. */
    val signal: Long,
    /** Text auf [signal]-Flächen. */
    val onSignal: Long,
    /** Fehler – klar rot, damit er sich vom Akzent abhebt. */
    val danger: Long,
    val focusBg: Long,
    val focusFg: Long,
    /** Abdunkelung über Bildern und Video (mit Alpha verwenden). */
    val shade: Long,
) {
    companion object {
        /**
         * „Anthrazit & Bernstein“ (v2.1, bis 2.6 Standard und Marke): warmes Anthrazit wie ein abgedunkelter Kinosaal, Bernstein als
         * einziger Akzent. Der Fokus ist warmweiß statt reinweiß – aus 3 m Abstand das deutlichste Signal, blendet abends aber weniger.
         */
        val Anthrazit = Palette(
            bgDeep = 0xFF141210, bg = 0xFF1A1816, surface0 = 0xFF1F1D1A, surface1 = 0xFF25221F, surface2 = 0xFF2F2B27,
            line = 0xFF3B3631, text = 0xFFEEE7DE, textSoft = 0xFFD6CDC1, muted = 0xFFA99F93,
            signal = 0xFFFFB224, onSignal = 0xFF1A1205, danger = 0xFFFF6B5E,
            focusBg = 0xFFFFF3DF, focusFg = 0xFF1E1912, shade = 0xFF0B0A09,
        )

        /** „Schiefer & Eisblau“: heller und kühler als Anthrazit, blaugraue Flächen, eisblauer Akzent – für tagsüber. */
        val Schiefer = Palette(
            bgDeep = 0xFF1B222B, bg = 0xFF222A34, surface0 = 0xFF28313C, surface1 = 0xFF2E3844, surface2 = 0xFF384350,
            line = 0xFF46525F, text = 0xFFE8EEF4, textSoft = 0xFFCBD5DF, muted = 0xFFA3B0BE,
            signal = 0xFF7CC4FA, onSignal = 0xFF0B1A26, danger = 0xFFFF9488,
            focusBg = 0xFFEAF4FD, focusFg = 0xFF14202B, shade = 0xFF0A0D11,
        )

        /** „Nachtblau & Petrol“ (Standard und Marke seit VistoPlayer): dunkel wie Anthrazit, aber kühl; Petrol als Akzent. */
        val Nachtblau = Palette(
            bgDeep = 0xFF0C1119, bg = 0xFF111823, surface0 = 0xFF151D2A, surface1 = 0xFF1A2332, surface2 = 0xFF222D3E,
            line = 0xFF2E3A4D, text = 0xFFE6ECF3, textSoft = 0xFFC8D2DE, muted = 0xFF93A0B2,
            signal = 0xFF2EC4B6, onSignal = 0xFF04201D, danger = 0xFFFF6B5E,
            focusBg = 0xFFE8F6F4, focusFg = 0xFF0F1A1F, shade = 0xFF06090D,
        )

        /** „OLED-Schwarz“: reines Schwarz als Grund für OLED-Fernseher und sehr dunkle Räume, Bernstein bleibt Akzent. */
        val Oled = Palette(
            bgDeep = 0xFF000000, bg = 0xFF000000, surface0 = 0xFF0A0A0A, surface1 = 0xFF121212, surface2 = 0xFF1C1C1C,
            line = 0xFF2A2A2A, text = 0xFFEDEDED, textSoft = 0xFFD0D0D0, muted = 0xFFA0A0A0,
            signal = 0xFFFFB224, onSignal = 0xFF1A1205, danger = 0xFFFF6B5E,
            focusBg = 0xFFFFF3DF, focusFg = 0xFF1E1912, shade = 0xFF000000,
        )

        /** Marke (App-Icon, Logo-Animation, Startfenster): gilt in jedem Farbthema. Icons: tools/brand/make_icons.py liest denselben Namen. */
        val Brand = Nachtblau
    }
}

/** Wählbare Farbthemen; gespeichert wird der Name, [label] steht in den Einstellungen. */
enum class ColorTheme(val label: String, val palette: Palette) {
    ANTHRAZIT("Anthrazit & Bernstein", Palette.Anthrazit),
    SCHIEFER("Schiefer & Eisblau", Palette.Schiefer),
    NACHTBLAU("Nachtblau & Petrol", Palette.Nachtblau),
    OLED("OLED-Schwarz", Palette.Oled),
    ;

    companion object {
        /** Standard für Profile ohne eigene Wahl (seit VistoPlayer; bestehende Installationen behalten Anthrazit, siehe Storage.adoptThemeDefault). */
        val DEFAULT = NACHTBLAU

        /** Gespeicherter Name → Theme; fehlt er oder ist er unbekannt (alter Stand, umbenannt), gilt [DEFAULT]. */
        fun fromName(name: String?): ColorTheme = entries.firstOrNull { it.name == name } ?: DEFAULT
    }
}
