# Farbthemen zum Umschalten – Design

**Stand:** 2026-11-29 · mittel · entworfen
**Plattformen:** TV ✅ · PC ✅ · iPhone ❌ – Themes und Auswahl liegen in `shared`; das iPhone (Vorabversion) bleibt
vorerst fest bei „Anthrazit & Bernstein“, weil seine Farben noch feste `val`s sind und der Umbau dort eigens Aufwand
ist. Nachziehen ist ein eigener Schritt, die gemeinsame Logik steht dann bereit.

## Warum

„Anthrazit & Bernstein“ ist manchem abends gut, tagsüber aber zu dunkel und zu braun. Gewünscht: andere Farben zur
Wahl, insbesondere kühler/bläulicher und etwas heller. Alles andere (Layout, Schrift, Formen, Icon) bleibt.

## Ziele

- Vier Themes zur Wahl, Standard bleibt „Anthrazit & Bernstein“.
- Umschalten in den Einstellungen wirkt sofort, ohne Neustart.
- Das Theme gehört zum **Profil** (wie Favoriten und Verlauf): jede Person am Fernseher hat ihre Farben.
- Jedes Theme hält dieselben Kontrastregeln (`PaletteTest` läuft über alle).

## Nicht-Ziele

- iPhone (siehe Kopf), helles Theme, eigene Farben frei wählen, Schrift/Ecken je Theme.
- App-Icon, Startbildschirm-Fenster (Android-`themes.xml`) und Logo bleiben Anthrazit & Bernstein.
- Kein „nach Uhrzeit wechseln“.

## Anti-Ziele

- Ein Theme, das irgendwo unlesbar wird (Text, Fokus, Fehler). Lieber weniger Themes als ein unlesbares.
- Flackern/Neuaufbau der Navigation beim Umschalten (Fokus darf nicht verloren gehen).

## Ansätze

- **1. Umschaltbar auf TV, PC und iPhone** – einheitlich, aber der iPhone-Umbau kommt obendrauf.
- **2. Umschaltbar auf TV und PC, iPhone später (gewählt)** – kleiner; das iPhone ist Vorabversion.
- **3. Nur die eine Palette aufhellen** – billig, aber kein Wechsel möglich; verworfen.

## Themes (Werte vorgeschlagen, Kontraste vorab geprüft)

| Rolle | Anthrazit & Bernstein | Schiefer & Eisblau | Nachtblau & Petrol | OLED-Schwarz |
|---|---|---|---|---|
| BgDeep | 141210 | 1B222B | 0C1119 | 000000 |
| Bg | 1A1816 | 222A34 | 111823 | 000000 |
| Surface0 | 1F1D1A | 28313C | 151D2A | 0A0A0A |
| Surface1 | 25221F | 2E3844 | 1A2332 | 121212 |
| Surface2 | 2F2B27 | 384350 | 222D3E | 1C1C1C |
| Line | 3B3631 | 46525F | 2E3A4D | 2A2A2A |
| Text | EEE7DE | E8EEF4 | E6ECF3 | EDEDED |
| TextSoft | D6CDC1 | CBD5DF | C8D2DE | D0D0D0 |
| Muted | A99F93 | A3B0BE | 93A0B2 | A0A0A0 |
| Signal | FFB224 | 7CC4FA | 2EC4B6 | FFB224 |
| OnSignal | 1A1205 | 0B1A26 | 04201D | 1A1205 |
| Danger | FF6B5E | FF9488 | FF6B5E | FF6B5E |
| FocusBg | FFF3DF | EAF4FD | E8F6F4 | FFF3DF |
| FocusFg | 1E1912 | 14202B | 0F1A1F | 1E1912 |
| Shade | 0B0A09 | 0A0D11 | 06090D | 000000 |

„Schiefer & Eisblau“ ist der direkte Wunsch (heller, blaugrau). Feinjustieren der Werte ist erlaubt, solange
`PaletteTest` grün bleibt.

## Entschieden

- **shared:** `Palette` wird von `object` mit `const val` zu einer `data class Palette(bgDeep: Long, …)` plus
  `enum class ColorTheme(val label: String, val palette: Palette)` mit den vier Einträgen. `Palette.Default`
  (bzw. `ColorTheme.ANTHRAZIT.palette`) ersetzt bisherige Zugriffe auf Konstanten, wo kein Theme nötig ist
  (Logo, Icons).
- **Speicher:** je **Person**, nicht je Anbieter – die Profilliste ist gerätweit (`profiles`, `activeProfile`), das
  Theme also auch: eigener Schlüssel `p:<profileId>:theme` (bewusst **nicht** in `PER_PROFILE_KEYS`, die hängen am
  Anbieter `a:<id>:p:…`). Anbieterwechsel/-löschen lässt das Theme stehen; `removeProfile` räumt den Schlüssel mit
  ab. Wert = Enum-Name; unbekannt/leer → Anthrazit; neues Profil startet mit Anthrazit (*eigene Entscheidung*).
  `SettingsStore` bekommt `var colorTheme: ColorTheme` (Compose-State), neu gelesen beim Profilwechsel.
- **Vor der Profilwahl** (Login, „Wer schaut?“ beim Start und nach Pause): Theme des zuletzt aktiven Profils – beim
  Start gibt es so keinen Farbsprung; wählt man eine andere Person, färbt sich die App einmal um (*eigene Entscheidung*).
- **PC-Fenstergrund** (`Main.kt`, `ScreenLayers.kt`) folgt dem Theme (*eigene Entscheidung*).
- **TV:** Die obersten `val Bg = Color(Palette.Bg)` in `androidApp/…/ui/Components.kt` werden wie am PC zu
  `@Composable @ReadOnlyComposable`-Gettern über ein `LocalPalette`; die App setzt `LocalPalette` an der Wurzel aus
  `state.colorTheme`. Aufrufe außerhalb von Composables (Lambdas wie `drawBehind`, `Modifier.panel()`) holen die Farbe
  vorher im Composable-Scope bzw. werden `composed {}` (wie PC-`panel()`).
- **PC:** vorhandene `Palette`-Klasse/`LocalPalette` in `desktopApp/…/ui/Components.kt` bekommt die Werte aus dem
  gewählten Theme; Bereitstellung an der Wurzel aus `state.colorTheme`.
- **Auswahl-UI:** neuer Eintrag „Farben“ in den Einstellungen (Abschnitt Darstellung bzw. passend), Liste der vier
  Themes mit kleiner Farbprobe (Fläche + Akzent) und Häkchen am aktiven. TV per Fernbedienung bedienbar.
- **`PaletteTest`:** läuft über `ColorTheme.entries` und nennt im Fehlertext das Theme.
- **`tools/brand/make_icons.py`:** liest die Anthrazit-Werte weiter aus `Palette.kt` – Regex an das neue Format
  anpassen (oder die Default-Werte in einer erkennbaren Form belassen).
- **Doku:** `PLATTFORMEN.md` (neue Zeile Farbthemen: TV ✅ · PC ✅ · iPhone ❌), `.tastemaker/style-lock.md` (Themes
  ergänzen, „Verworfen“ bereinigen), ROADMAP falls dort geführt. PR-Label `platform:mehrere`.

## Dem Umsetzenden überlassen

- Genauer Ort und Wortlaut des Einstellungseintrags je Oberfläche.
- Wie die Farbprobe aussieht (solange klein und lesbar).
- Ob `ColorTheme` in `shared/Palette.kt` oder eigener Datei liegt.
- Wie nicht-composable Farbzugriffe am TV im Einzelnen umgebaut werden.
