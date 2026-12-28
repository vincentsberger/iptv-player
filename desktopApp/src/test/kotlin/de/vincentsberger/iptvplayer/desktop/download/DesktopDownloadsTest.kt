package de.vincentsberger.iptvplayer.desktop.download

import de.vincentsberger.iptvplayer.shared.DownloadInfo.State
import de.vincentsberger.iptvplayer.shared.DownloadStartResult
import de.vincentsberger.iptvplayer.shared.data.Item
import de.vincentsberger.iptvplayer.shared.data.Section
import de.vincentsberger.iptvplayer.shared.testing.InMemoryKeyValueStore
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import java.io.File
import java.io.IOException
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Warteschlange, Zustände und gespeicherte Liste der PC-Downloads (Übertragung als Attrappe). */
class DesktopDownloadsTest {

    private val root: File = Files.createTempDirectory("downloads").toFile()
    private val dir = File(root, "downloads")
    private val kv = InMemoryKeyValueStore()
    private var clock = 0L
    private val first = film(1)
    private val second = film(2)

    /** Je Aufruf ein Tor: Der Test entscheidet, wann und wie die Übertragung endet. */
    private val gates = mutableListOf<Pair<String, CompletableDeferred<Unit>>>()
    private val waiting = Transfer { url, part, _ ->
        part.file.writeText("film")
        part.onProgress(4, 8)
        CompletableDeferred<Unit>().also { gates += url to it }.await()
    }

    @AfterTest
    fun cleanUp() { root.deleteRecursively() }

    private fun film(n: Int) = Item("$n", "Film $n", null, "10", "http://tv.example/movie/user/pass/$n.mkv", Section.MOVIES)

    private fun downloads(transfer: Transfer = waiting, free: Long = 50_000_000_000, retries: List<Long> = listOf(0, 0)) =
        DesktopDownloads(dir, kv, transfer, { free }, CoroutineScope(Dispatchers.Unconfined), { ++clock }, retries)

    private fun DesktopDownloads.states() = all.associate { it.item.name to it.state }

    @Test
    fun loadsOneAfterTheOther() {
        val d = downloads()
        assertEquals(DownloadStartResult.STARTED, d.start(first))
        d.start(second)
        assertEquals(mapOf("Film 1" to State.LOADING, "Film 2" to State.QUEUED), d.states())
        assertEquals(0.5f, d.infoFor(first.url)?.progress)
        gates[0].second.complete(Unit)
        assertEquals(mapOf("Film 1" to State.DONE, "Film 2" to State.LOADING), d.states())
        assertEquals("film", assertNotNull(d.localFile(first.url)).readText())
        assertNull(d.localFile(second.url))
    }

    @Test
    fun rulesApply() {
        assertEquals(DownloadStartResult.NO_SPACE, downloads(free = 10).start(first))
        val d = downloads()
        d.start(first)
        assertEquals(DownloadStartResult.ALREADY, d.start(first))
        assertEquals(DownloadStartResult.NOT_POSSIBLE, d.start(first.copy(section = Section.LIVE)))
    }

    @Test
    fun pausesWhileWatchingAndContinues() {
        val d = downloads()
        d.start(first)
        d.setPaused(true)
        assertEquals(State.PAUSED, d.infoFor(first.url)?.state)
        d.start(second)
        assertEquals(1, gates.size, "pausiert startet nichts")
        d.setPaused(false)
        assertEquals(State.LOADING, d.infoFor(first.url)?.state)
        assertEquals(listOf(first.url, first.url), gates.map { it.first })
    }

    @Test
    fun removeDeletesFilesAndMovesOn() {
        val d = downloads()
        d.start(first); d.start(second)
        d.remove(first.url)
        assertEquals(mapOf("Film 2" to State.LOADING), d.states())
        assertEquals(1, dir.listFiles().orEmpty().size, "nur der Teil von Film 2")
        gates.last().second.complete(Unit)
        d.remove(second.url)
        assertEquals(0, dir.listFiles().orEmpty().size)
    }

    @Test
    fun openDownloadsContinueAfterRestart() {
        val before = downloads()
        before.start(first)
        gates[0].second.complete(Unit)
        before.start(second)
        before.close()
        assertEquals(2, gates.size)

        val after = downloads()
        assertEquals(mapOf("Film 1" to State.DONE, "Film 2" to State.QUEUED), after.states())
        after.resumeOpen()
        assertEquals(State.LOADING, after.infoFor(second.url)?.state)
        assertNotNull(after.localFile(first.url))
    }

    @Test
    fun brokenConnectionIsRetriedThenFails() {
        var calls = 0
        val d = downloads({ _, _, _ -> calls++; throw IOException("weg") })
        d.start(first)
        assertEquals(3, calls, "erster Versuch und zwei Wiederholungen")
        assertEquals(State.FAILED, d.infoFor(first.url)?.state)
        d.retry(first.url)
        assertEquals(6, calls)
    }

    @Test
    fun permanentFailureIsNotRetried() {
        var calls = 0
        val d = downloads({ _, _, _ -> calls++; throw PermanentFailure("404") })
        d.start(first)
        assertEquals(1, calls)
        assertEquals(State.FAILED, d.infoFor(first.url)?.state)
    }

    /** Dateinamen sind für andere Programme sichtbar – die Adresse enthält Benutzername und Passwort. */
    @Test
    fun fileNamesHideTheAddress() {
        downloads().start(first)
        val name = dir.listFiles().orEmpty().single().name
        assertFalse("user" in name || "pass" in name)
        assertTrue(name.endsWith(".mkv.part"))
    }

    @Test
    fun brokenListNeverPointsOutsideTheFolder() {
        val outside = File(root, "wichtig.txt").apply { writeText("x") }
        kv.putString("downloads", "DONE\t1\t1\t1\t../wichtig.txt\t${first.toJson()}\nkaputt")
        val d = downloads()
        d.remove(first.url)
        assertTrue(outside.exists())
        assertEquals(emptyList(), d.all)
        kv.putString("downloads", "kaputt")
        assertEquals(emptyList(), downloads().all)
    }
}
