package de.vincentsberger.iptvplayer.shared.state

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.vincentsberger.iptvplayer.shared.BundledChangelog
import de.vincentsberger.iptvplayer.shared.Changelog
import de.vincentsberger.iptvplayer.shared.Device
import de.vincentsberger.iptvplayer.shared.ReleaseNotes
import de.vincentsberger.iptvplayer.shared.Updates
import de.vincentsberger.iptvplayer.shared.brand.APP_NAME
import de.vincentsberger.iptvplayer.shared.data.Storage

/** Anzeige von Release-Notizen: einmal nach dem Update oder auf Wunsch der ganze Verlauf. */
sealed interface ReleaseNotesView {
    /** Nach dem Update: Einträge seit [since] mit Inhalt fürs Gerät, neueste zuerst (Titel bei einem Eintrag „Neu in …“). */
    data class WhatsNew(val entries: List<ReleaseNotes>, val since: String) : ReleaseNotesView

    /** Alle Versionen, neueste zuerst. */
    data class History(val entries: List<ReleaseNotes>) : ReleaseNotesView
}

/** Überschrift der Anzeige – gleich auf TV, PC und iPhone. */
val ReleaseNotesView.title: String
    get() = when (this) {
        is ReleaseNotesView.WhatsNew -> entries.singleOrNull()?.let { "Neu in $APP_NAME ${it.version}" } ?: "Neu seit Version $since"
        is ReleaseNotesView.History -> "Versionsverlauf"
    }

/** „Was ist neu“ nach dem Update und Versionsverlauf – Quelle ist die mitgelieferte `CHANGELOG.md` ([BundledChangelog]). */
interface ReleaseNotesState {
    /** Offene Anzeige von Release-Notizen, sonst null. */
    val releaseNotesView: ReleaseNotesView?

    /**
     * Einmal beim Start: nach einem Update „Was ist neu“ öffnen ([releaseNotesView]) – oder, wenn es fürs Gerät nichts Neues
     * oder Verbessertes gibt, den Text für einen kurzen Hinweis liefern. Neuinstallation, gleiche Version, Downgrade: null.
     */
    fun checkWhatsNew(currentVersion: String, device: Device, entries: List<ReleaseNotes> = BundledChangelog.entries): String?

    /** Versionsverlauf öffnen (Einstellungen → App); die Oberfläche zeigt je Eintrag den Abschnitt ihres Geräts. */
    fun showVersionHistory(entries: List<ReleaseNotes> = BundledChangelog.entries)

    /** Anzeige schließen; „Was ist neu“ gilt danach als gesehen. */
    fun dismissReleaseNotes()
}

/** Merkt sich je Gerät die zuletzt gezeigte Version (`lastSeenVersion`). */
class ReleaseNotesStore(private val store: Storage) : ReleaseNotesState {
    override var releaseNotesView by mutableStateOf<ReleaseNotesView?>(null); private set

    /** Version, die beim Schließen des offenen „Was ist neu“ als gesehen gilt. */
    private var pendingSeen: String? = null

    override fun checkWhatsNew(currentVersion: String, device: Device, entries: List<ReleaseNotes>): String? {
        val seen = store.lastSeenVersion
        if (nothingToShow(seen, currentVersion)) {
            store.lastSeenVersion = currentVersion
            return null
        }
        // Bestandsnutzer beim ersten Start mit dieser Funktion: nur die aktuelle Version, nicht die ganze Historie.
        val due = if (seen == null) entries.filter { it.version == currentVersion } else Changelog.between(entries, seen, currentVersion)
        val forDevice = due.filter { !it.forDevice(device).isEmpty }
        if (forDevice.any { !it.forDevice(device).isBugfixOnly }) {
            pendingSeen = currentVersion
            releaseNotesView = ReleaseNotesView.WhatsNew(forDevice, since = seen ?: currentVersion)
            return null
        }
        store.lastSeenVersion = currentVersion
        return "Aktualisiert auf $currentVersion – Details unter Einstellungen → App"
    }

    /** Neuinstallation (noch nie eine Version gesehen und kein Anbieter gespeichert), gleiche Version oder Downgrade. */
    private fun nothingToShow(seen: String?, current: String): Boolean =
        if (seen == null) store.accounts().isEmpty() else !Updates.isNewer(current, seen)

    override fun showVersionHistory(entries: List<ReleaseNotes>) {
        releaseNotesView = ReleaseNotesView.History(entries)
    }

    override fun dismissReleaseNotes() {
        if (releaseNotesView is ReleaseNotesView.WhatsNew) pendingSeen?.let { store.lastSeenVersion = it }
        pendingSeen = null
        releaseNotesView = null
    }
}
