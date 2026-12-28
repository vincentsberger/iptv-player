package de.vincentsberger.iptvplayer.desktop.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import de.vincentsberger.iptvplayer.desktop.update.DebUpdater
import de.vincentsberger.iptvplayer.desktop.update.UpdateBody
import de.vincentsberger.iptvplayer.shared.LatestRelease
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Rule
import java.nio.file.Files
import java.security.MessageDigest
import kotlin.test.Test
import kotlin.test.assertTrue

/** Update-Hinweis: installieren und neu starten, wo es geht – sonst die Download-Seite. */
class UpdateActionTest {

    @get:Rule
    val rule = createComposeRule()

    private val deb = "paket".encodeToByteArray()
    private val release = LatestRelease(
        "9.9.0", "https://example.org", null, "https://example.org/a.deb", debSha256 = MessageDigest.getInstance("SHA-256").digest(deb).toHexString(),
    )

    @Test
    fun packagedAppInstallsAndRestarts() {
        val dir = Files.createTempDirectory("update-action").toFile()
        val updater = DebUpdater(
            "/opt/x", dir, run = { 0 }, open = { UpdateBody(deb.inputStream(), deb.size.toLong()) }, scope = CoroutineScope(Dispatchers.Unconfined),
        ).also { it.detect() }
        var restarted = false
        rule.setContent {
            AppTheme { CompositionLocalProvider(LocalUpdater provides updater, LocalRestart provides { restarted = true }) { UpdateHint(release) } }
        }
        rule.onNodeWithText("Version 9.9.0 ist verfügbar.").assertExists()
        rule.onNode(hasText("Jetzt installieren") and hasClickAction()).performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Version 9.9.0 ist installiert.").assertExists()
        rule.onNode(hasText("Neu starten") and hasClickAction()).performClick()
        assertTrue(restarted)
        dir.deleteRecursively()
    }

    @Test
    fun otherwiseTheDownloadPageOpens() {
        rule.setContent { AppTheme { UpdateHint(release) } }
        rule.onNode(hasText("Download-Seite öffnen") and hasClickAction()).assertExists()
    }
}
