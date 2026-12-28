package de.vincentsberger.iptvplayer.desktop.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import de.vincentsberger.iptvplayer.desktop.ScreenLayers
import de.vincentsberger.iptvplayer.desktop.download.DesktopDownloads
import de.vincentsberger.iptvplayer.desktop.download.LocalDownloads
import de.vincentsberger.iptvplayer.desktop.download.PermanentFailure
import de.vincentsberger.iptvplayer.desktop.download.Transfer
import de.vincentsberger.iptvplayer.shared.AppState
import de.vincentsberger.iptvplayer.shared.DownloadInfo
import de.vincentsberger.iptvplayer.shared.Screen
import de.vincentsberger.iptvplayer.shared.Tab
import de.vincentsberger.iptvplayer.shared.data.Item
import de.vincentsberger.iptvplayer.shared.data.Section
import de.vincentsberger.iptvplayer.shared.testing.InMemoryKeyValueStore
import de.vincentsberger.iptvplayer.shared.testing.testAppState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import org.junit.Rule
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

/** Downloads in der Oberfläche: Knöpfe auf Film- und Serienseite, Bereich „Downloads“, Offline-Reihe. */
class DownloadsUiTest {

    @get:Rule
    val rule = createComposeRule()

    private val root: File = Files.createTempDirectory("downloads-ui").toFile()
    private var clock = 0L
    private val finishes = Transfer { _, part, _ -> part.file.writeText("film") }
    private val stalls = Transfer { _, part, _ -> part.file.writeText("fi"); part.onProgress(2, 4); awaitCancellation() }

    @AfterTest
    fun cleanUp() { root.deleteRecursively() }

    private fun downloads(transfer: Transfer) =
        DesktopDownloads(File(root, "d"), InMemoryKeyValueStore(), transfer, { 50_000_000_000 }, CoroutineScope(Dispatchers.Unconfined), { ++clock })

    private fun show(downloads: DesktopDownloads, setUp: (AppState) -> Unit): AppState {
        val app = testAppState().also(setUp)
        rule.setContent { AppTheme { CompositionLocalProvider(LocalDownloads provides downloads) { ScreenLayers(app) {} } } }
        rule.waitForIdle()
        return app
    }

    private fun AppState.movie(name: String): Item = section(Section.MOVIES).items.first { it.name == name }
    private fun AppState.openMovie(name: String) = open(listOf(movie(name)), 0)
    private fun click(tag: String) = rule.onNodeWithTag(tag).performScrollTo().performClick().also { rule.waitForIdle() }
    private fun button(text: String) = rule.onNode(hasText(text) and hasClickAction())
    private fun confirm(text: String) =
        rule.onNode(hasText(text) and hasClickAction() and hasAnyAncestor(isDialog())).performClick().also { rule.waitForIdle() }

    @Test
    fun movieIsLoadedAndFoundInDownloads() {
        val d = downloads(finishes)
        val app = show(d) { it.selectTab(Tab.MOVIES); it.openMovie("Dune") }
        click("movie:download")
        assertEquals(DownloadInfo.State.DONE, d.all.single().state)
        button("In Downloads").performClick()
        rule.waitForIdle()
        assertEquals(Screen.Home, app.screen)
        assertEquals(Tab.DOWNLOADS, app.tab)
        button("Abspielen").performClick()
        rule.waitForIdle()
        assertEquals("Dune", assertIs<Screen.Player>(app.screen).items.single().name)
    }

    @Test
    fun runningDownloadAsksBeforeCancelling() {
        val d = downloads(stalls)
        val app = show(d) { it.selectTab(Tab.MOVIES); it.openMovie("Dune") }
        click("movie:download")
        button("Lädt · 50 %").assertExists()
        click("movie:download")
        assertEquals(1, d.all.size, "erst nachfragen")
        confirm("Abbrechen und verwerfen")
        assertNull(d.infoFor(app.movie("Dune").url))
        button("Herunterladen").assertExists()
    }

    @Test
    fun wholeSeasonIsQueued() {
        val d = downloads(stalls)
        show(d) { it.selectTab(Tab.SERIES); it.open(it.section(Section.SERIES).items, 0) }
        click("season:download")
        assertEquals(listOf("LOADING", "QUEUED"), d.all.map { it.state.name }.sorted())
        click("season:download")
        confirm("Abbrechen und verwerfen")
        assertEquals(0, d.all.size)
    }

    @Test
    fun emptyAreaExplainsHowToDownload() {
        show(downloads(finishes)) { it.selectTab(Tab.DOWNLOADS) }
        rule.onNodeWithText("Noch nichts heruntergeladen").assertExists()
    }

    @Test
    fun deletingAsksFirst() {
        val d = downloads(finishes)
        show(d) { d.start(it.movie("Dune")); it.selectTab(Tab.DOWNLOADS) }
        button("Löschen").performClick()
        rule.waitForIdle()
        assertEquals(1, d.all.size)
        confirm("Löschen")
        assertEquals(0, d.all.size)
    }

    @Test
    fun failedDownloadCanBeRetriedOrRemoved() {
        val d = downloads { _, _, _ -> throw PermanentFailure("404") }
        show(d) { d.start(it.movie("Dune")); it.selectTab(Tab.DOWNLOADS) }
        button("Erneut laden").assertExists()
        button("Entfernen").performClick()
        rule.waitForIdle()
        assertEquals(0, d.all.size)
    }

    @Test
    fun startPageShowsOfflineRowOnlyWithDownloads() {
        val d = downloads(finishes)
        val app = show(d) { it.selectTab(Tab.HOME) }
        rule.onAllNodesWithTag("media-card:Dune").assertCountEquals(0)
        d.start(app.movie("Dune"))
        rule.waitForIdle()
        rule.onNodeWithText("Offline verfügbar").assertExists()
        rule.onNodeWithTag("media-card:Dune").assertExists()
    }
}
