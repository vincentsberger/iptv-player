package de.vincentsberger.iptvplayer.desktop.ui

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.ScrollWheel
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.onRoot
import de.vincentsberger.iptvplayer.shared.AppState
import de.vincentsberger.iptvplayer.shared.Screen
import de.vincentsberger.iptvplayer.shared.Tab
import de.vincentsberger.iptvplayer.shared.testing.FakeHttp
import de.vincentsberger.iptvplayer.shared.testing.SampleData
import de.vincentsberger.iptvplayer.shared.testing.testAppState
import org.junit.Rule
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Programm-Raster auf der Live-TV-Seite (Spec 2026-11-28-epg-grid-pc-design). Ortszeit 20:10. */
@OptIn(ExperimentalTestApi::class, ExperimentalEncodingApi::class)
class LiveGridTest {

    @get:Rule
    val rule = createComposeRule()

    private fun stream(id: Int, name: String, archive: Boolean = false, category: String = "1") =
        """{"stream_id":$id,"name":"$name","category_id":"$category","epg_channel_id":"ch$id.de",""" +
            """"tv_archive":${if (archive) 1 else 0},"tv_archive_duration":${if (archive) 3 else 0}}"""

    private val streams = listOf(stream(1, "Das Erste"), stream(2, "ZDF"), stream(3, "Drei", archive = true), stream(4, "Vier"))
        .joinToString(",", "[", "]")

    private fun listing(title: String, from: String, to: String, archive: Boolean = false) =
        """{"title":"${Base64.encode(title.encodeToByteArray())}","start":"2026-11-28 $from:00","end":"2026-11-28 $to:00",""" +
            """"has_archive":${if (archive) 1 else 0}}"""

    private val programmes = mapOf(
        "1" to listOf(listing("Tagesschau", "20:00", "20:15"), listing("Krimi", "20:15", "21:45")),
        "2" to listOf(listing("Show", "19:30", "20:45"), listing("Film", "20:45", "22:30")),
        "3" to listOf(listing("Alt", "19:00", "20:00", archive = true), listing("Neu", "20:00", "21:00")),
    )

    private lateinit var http: FakeHttp

    private fun show(grid: Boolean = true, liveStreams: String = streams): AppState {
        http = FakeHttp { url ->
            when (FakeHttp.actionOf(url)) {
                "get_live_streams" -> liveStreams
                "get_short_epg" -> """{"epg_listings":[]}"""
                "get_simple_data_table" -> {
                    val listings = programmes[url.substringAfter("stream_id=").substringBefore('&')].orEmpty()
                    """{"epg_listings":[${listings.joinToString(",")}]}"""
                }
                else -> SampleData.respond(url)
            }
        }
        val app = testAppState(http = http, localTime = { "2026-11-28 20:10:00" })
        app.liveGrid = grid
        app.liveCategory = "1"
        app.selectTab(Tab.LIVE)
        rule.setContent { AppTheme { HomeScreen(app) } }
        rule.waitForIdle()
        return app
    }

    private fun cell(channel: String, title: String) = rule.onNodeWithTag("grid-cell:$channel:$title")

    private fun scrollTime(units: Float) {
        rule.onNodeWithTag("live-grid").performMouseInput { moveTo(center); scroll(units, ScrollWheel.Horizontal) }
        rule.waitForIdle()
    }

    @Test
    fun listIsDefaultAndToggleIsRemembered() {
        val app = show(grid = false)
        cell("Das Erste", "Tagesschau").assertDoesNotExist()
        rule.onNodeWithTag("channel-card:Das Erste").assertExists()
        rule.onNodeWithTag("live-view:grid").performClick()
        assertTrue(app.liveGrid)
        cell("Das Erste", "Tagesschau").assertExists()
    }

    @Test
    fun clickOnRunningShowPlaysChannel() {
        val app = show()
        cell("Das Erste", "Tagesschau").performClick()
        assertTrue(app.screen is Screen.Player, "laufende Sendung spielt den Sender")
    }

    @Test
    fun clickOnFutureShowOnlyShowsInfo() {
        val app = show()
        cell("ZDF", "Film").performClick()
        rule.onNodeWithTag("grid-info").assertTextContains("Film", substring = true)
        assertFalse(app.screen is Screen.Player, "künftige Sendung spielt nicht")
    }

    @Test
    fun clickOnPastArchiveShowPlaysCatchup() {
        val app = show()
        scrollTime(-5f)
        cell("Drei", "Alt").performClick()
        val player = app.screen as? Screen.Player
        assertTrue(player?.items?.singleOrNull()?.catchup == true, "Archiv-Sendung spielt nachträglich")
    }

    @Test
    fun clickOnChannelWithoutDataPlays() {
        val app = show()
        cell("Vier", "Keine Programmdaten").performClick()
        assertTrue(app.screen is Screen.Player)
    }

    @Test
    fun filterNarrowsGridRows() {
        show()
        rule.onNodeWithTag("live-filter").performTextInput("zd")
        cell("ZDF", "Film").assertExists()
        cell("Das Erste", "Tagesschau").assertDoesNotExist()
    }

    @Test
    fun onlyVisibleRowsLoadProgramme() {
        show(liveStreams = (1..300).joinToString(",", "[", "]") { stream(it, "Sender $it") })
        val loaded = http.requests.filter { FakeHttp.actionOf(it) == "get_simple_data_table" }
            .map { it.substringAfter("stream_id=").substringBefore('&') }.toSet()
        assertTrue(loaded.size in 1 until 60, "nur sichtbare Zeilen plus Vorrat laden, geladen: ${loaded.size}")
    }

    @Test
    fun categorySwitchResetsToNow() {
        val app = show()
        scrollTime(8f)
        rule.onAllNodes(hasTestTag("grid-time") and hasText("20:00")).assertCountEquals(0) // weggescrollt
        rule.runOnIdle { app.liveCategory = "2" }
        rule.runOnIdle { app.liveCategory = "1" }
        rule.waitForIdle()
        rule.onAllNodesWithTag("grid-time").onFirst().assertTextEquals("20:00")
        cell("Das Erste", "Tagesschau").assertIsSelected() // Maus steht noch im Raster – Info-Leiste zeigt deren Vorschau
    }

    @Test
    fun emptyCategoryShowsEmptyView() {
        val app = show()
        rule.runOnIdle { app.liveCategory = AppState.LIVE_FAV }
        rule.onNodeWithText("Keine Sender").assertExists()
    }

    // ---------- Tastatur ----------

    private fun press(key: Key) {
        rule.onRoot().performKeyInput { pressKey(key) }
        rule.waitForIdle()
    }

    @Test
    fun downKeepsTimePosition() {
        show()
        press(Key.DirectionRight) // „Krimi“ ab 20:15
        press(Key.DirectionDown)
        cell("ZDF", "Show").assertIsSelected()
    }

    @Test
    fun downFromRunningShowStaysInThePresent() {
        show()
        press(Key.DirectionDown) // „Show“ läuft noch
        press(Key.DirectionDown) // um 20:10 läuft „Neu“, nicht das schon beendete „Alt“
        cell("Drei", "Neu").assertIsSelected()
    }

    @Test
    fun enterOnRunningShowPlays() {
        val app = show()
        press(Key.Enter)
        assertTrue(app.screen is Screen.Player)
    }

    @Test
    fun leftAtLimitGoesToCategories() {
        val app = show(liveStreams = listOf(stream(1, "Das Erste"), stream(2, "ZDF", category = "2")).joinToString(",", "[", "]"))
        press(Key.DirectionRight)
        cell("Das Erste", "Krimi").assertIsSelected()
        press(Key.DirectionLeft) // vor der Grenze: ◀ bleibt im Raster
        cell("Das Erste", "Tagesschau").assertIsSelected()
        assertEquals("1", app.liveCategory)
        press(Key.DirectionLeft) // „Tagesschau“ beginnt an der linken Grenze (kein Archiv)
        press(Key.DirectionDown) // jetzt in den Kategorien: nächste Kategorie (leere blendet die App aus, darum ZDF in „2“)
        assertEquals("2", app.liveCategory)
    }

    @Test
    fun keyAfterScrollingAwayStartsAtSelection() {
        show()
        scrollTime(8f) // Ansicht weg von der Auswahl („Tagesschau“)
        press(Key.DirectionRight)
        cell("Das Erste", "Krimi").assertIsSelected()
        rule.onAllNodesWithTag("grid-time").onFirst().assertTextEquals("20:00")
    }

    // ---------- Befunde aus dem Abschluss-Review ----------

    private fun firstTime() = rule.onAllNodesWithTag("grid-time").onFirst()

    @Test
    fun downOntoChannelWithoutDataKeepsTheWindow() {
        show()
        repeat(3) { press(Key.DirectionDown) } // über „Show“ (links angeschnitten) bis „Vier“ (keine Daten, Archiv in der Kategorie)
        firstTime().assertTextEquals("20:00")
    }

    @Test
    fun filterTypedInStepsKeepsFullProgramme() {
        show()
        rule.onNodeWithTag("live-filter").performTextInput("z")
        rule.onNodeWithTag("live-filter").performTextInput("d")
        scrollTime(8f) // bis ans Datenende von „Film“ (22:30)
        firstTime().assertTextEquals("21:30")
    }

    @Test
    fun rowsRollingUnderTheRestingPointerKeepTheSelectionInInfo() {
        show(liveStreams = (1..60).joinToString(",", "[", "]") { stream(it, "Sender $it") })
        cell("Sender 3", "Keine Programmdaten").performMouseInput { moveTo(center) }
        rule.mainClock.advanceTimeBy(400)
        press(Key.PageDown)
        press(Key.PageDown) // Liste rollt unter dem ruhenden Zeiger
        rule.mainClock.advanceTimeBy(400)
        rule.onNodeWithTag("grid-info").assertTextContains("Sender 21", substring = true, ignoreCase = true)
    }

    @Test
    fun keysStillWorkWhenTheSelectedChannelDisappears() {
        val app = show()
        rule.runOnIdle {
            app.section(de.vincentsberger.iptvplayer.shared.data.Section.LIVE).items.take(2).forEach(app::toggleFavorite)
            app.liveCategory = AppState.LIVE_FAV
        }
        rule.waitForIdle()
        press(Key.DirectionDown) // zweiter Favorit
        press(Key.F) // verschwindet aus „Favoriten“
        press(Key.DirectionLeft) // Auswahl rückt auf „Das Erste“; „Tagesschau“ steht an der Grenze (Favoriten ohne Archiv) → Kategorien
        press(Key.DirectionDown)
        assertEquals(AppState.LIVE_ALL, app.liveCategory)
    }

    @Test
    fun arrowBringsVerticallyScrolledSelectionBack() {
        show(liveStreams = (1..60).joinToString(",", "[", "]") { stream(it, "Sender $it") })
        rule.onNodeWithTag("live-grid").performMouseInput { moveTo(center); scroll(40f) }
        rule.waitForIdle()
        cell("Sender 1", "Tagesschau").assertDoesNotExist() // Stream 1 hat das Programm von „Das Erste“
        press(Key.DirectionRight)
        cell("Sender 1", "Krimi").assertIsSelected()
    }

    @Test
    fun categorySwitchStartsAtTheTopOfTheList() {
        val app = show(
            liveStreams = ((1..60).map { stream(it, "A $it") } + (61..120).map { stream(it, "B ${it - 60}", category = "2") })
                .joinToString(",", "[", "]"),
        )
        rule.onNodeWithTag("live-grid").performMouseInput { moveTo(center); scroll(40f) }
        rule.waitForIdle()
        rule.runOnIdle { app.liveCategory = "2" }
        rule.waitForIdle()
        cell("B 1", "Keine Programmdaten").assertExists()
    }
}
