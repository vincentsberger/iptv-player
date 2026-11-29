package de.vincentsberger.iptvplayer.shared.state

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.vincentsberger.iptvplayer.shared.data.Profile
import de.vincentsberger.iptvplayer.shared.data.Storage

/**
 * Profile auf einem Gerät: Jede Person am gemeinsamen Fernseher hat eigenen Verlauf, eigene Favoriten und Suchen.
 * Gibt es mindestens zwei Profile, fragt die App beim Start und nach langer Pause, wer schaut ([profileChoicePending]).
 */
interface Profiles {
    val profiles: List<Profile>
    val activeProfile: Profile

    /** Die Oberfläche soll fragen, wer schaut (nur der TV zeigt das an). */
    val profileChoicePending: Boolean
    fun switchProfile(id: String)
    fun addProfile(name: String): Profile?
    fun renameProfile(id: String, name: String): Boolean
    fun removeProfile(id: String): Boolean

    /** Auswahl von Hand öffnen („Profil wechseln“). */
    fun chooseProfile()

    /** Auswahl schließen, das aktive Profil bleibt (Zurück, Link vom Startbildschirm). */
    fun skipProfileChoice()
}

class ProfileStore(
    private val store: Storage,
    private val favs: HistoryStore,
    private val settings: SettingsStore,
) : Profiles {

    override var profiles by mutableStateOf(store.profiles()); private set
    override var activeProfile by mutableStateOf(active()); private set
    override var profileChoicePending by mutableStateOf(profiles.size >= 2); private set

    override fun switchProfile(id: String) {
        if (profiles.none { it.id == id }) return
        store.activeProfileId = id
        refresh()
        favs.reloadForAccount()
        settings.reloadColorTheme()
        profileChoicePending = false
    }

    override fun addProfile(name: String): Profile? = store.addProfile(name).also { refresh() }

    override fun renameProfile(id: String, name: String): Boolean = store.renameProfile(id, name).also { refresh() }

    override fun removeProfile(id: String): Boolean {
        val wasActive = activeProfile.id == id
        if (!store.removeProfile(id)) return false
        refresh()
        if (wasActive) { favs.reloadForAccount(); settings.reloadColorTheme() }
        return true
    }

    override fun chooseProfile() {
        if (profiles.size >= 2) profileChoicePending = true
    }

    override fun skipProfileChoice() {
        profileChoicePending = false
    }

    /** Nach langer Pause sitzt vielleicht jemand anderes vor dem Fernseher – dann erneut fragen. true = fragt. */
    internal fun onAppResumed(backgroundMillis: Long): Boolean {
        if (profiles.size < 2 || backgroundMillis <= PROFILE_ASK_MS) return false
        profileChoicePending = true
        return true
    }

    private fun refresh() {
        profiles = store.profiles()
        activeProfile = active()
    }

    private fun active(): Profile = store.activeProfileId.let { id -> store.profiles().first { it.id == id } }

    companion object {
        const val PROFILE_ASK_MS = 30 * 60 * 1000L
    }
}
