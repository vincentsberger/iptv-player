package de.vincentsberger.iptvplayer.shared.data

import de.vincentsberger.iptvplayer.shared.testing.InMemoryKeyValueStore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Profile: Favoriten, Verlauf und Suchen je Profil, alles andere je Anbieter. */
class ProfileStorageTest {

    private val kv = InMemoryKeyValueStore()
    private val storage = Storage(kv)
    private val accountA = Account.M3u("http://a.example/x.m3u")
    private val accountB = Account.M3u("http://b.example/x.m3u")

    @Test
    fun freshInstallHasOneProfileNamedIch() {
        assertEquals(listOf(Profile("1", "Ich")), storage.profiles())
        assertEquals("1", storage.activeProfileId)
    }

    @Test
    fun migrationMovesPersonalDataOfEveryAccountAndRunsOnce() {
        val a = storage.saveAccount(accountA)
        val b = storage.saveAccount(accountB)
        // Stand vor dem Update: keine Profile, persönliche Daten direkt unter dem Anbieter.
        kv.values.remove("profiles"); kv.values.remove("activeProfile")
        kv.values.keys.filter { ":p:" in it }.forEach { kv.values.remove(it) }
        listOf(a, b).forEach { id ->
            kv.putString("a:$id:favorites", "[\"f-$id\"]")
            kv.putString("a:$id:history", "[]")
            kv.putString("a:$id:recentSearches", "[\"s-$id\"]")
            kv.putString("a:$id:hidden", "[\"h\"]")
        }

        val migrated = Storage(kv)
        assertEquals(listOf(Profile("1", "Ich")), migrated.profiles())
        assertEquals("[\"f-$a\"]", kv.getString("a:$a:p:1:favorites"))
        assertEquals("[\"s-$b\"]", kv.getString("a:$b:p:1:recentSearches"))
        assertNull(kv.getString("a:$a:favorites"))
        assertEquals("[\"h\"]", kv.getString("a:$a:hidden"))
        assertEquals(setOf("f-$b"), migrated.favorites())

        migrated.saveFavorites(setOf("neu"))
        Storage(kv)
        assertEquals(setOf("neu"), Storage(kv).favorites())
    }

    @Test
    fun profilesKeepPersonalDataApartButShareAccountData() {
        storage.saveAccount(accountA)
        storage.saveFavorites(setOf("fav"))
        storage.saveRecentSearches(listOf("tatort"))
        storage.saveHiddenCategories(setOf("LIVE:1"))
        storage.saveCountries(Section.LIVE, setOf("DE"))

        val anna = storage.addProfile("Anna")!!
        storage.activeProfileId = anna.id
        assertTrue(storage.favorites().isEmpty())
        assertTrue(storage.recentSearches().isEmpty())
        assertTrue(storage.history().isEmpty())
        assertEquals(setOf("LIVE:1"), storage.hiddenCategories())
        assertEquals(setOf("DE"), storage.countries(Section.LIVE))

        storage.activeProfileId = "1"
        assertEquals(setOf("fav"), storage.favorites())
        assertEquals(listOf("tatort"), storage.recentSearches())
    }

    @Test
    fun addProfileTrimsAndCapsAndRejectsBlank() {
        assertEquals(Profile("2", "Anna"), storage.addProfile("  Anna  "))
        assertEquals(Storage.MAX_PROFILE_NAME, storage.addProfile("x".repeat(25))!!.name.length)
        assertNull(storage.addProfile("   "))
        assertEquals(listOf("1", "2", "3"), storage.profiles().map { it.id })
    }

    @Test
    fun renameProfileRejectsBlankAndUnknownId() {
        assertTrue(storage.renameProfile("1", " Papa "))
        assertEquals("Papa", storage.profiles().single().name)
        assertFalse(storage.renameProfile("1", "  "))
        assertFalse(storage.renameProfile("99", "Niemand"))
        assertEquals("Papa", storage.profiles().single().name)
    }

    @Test
    fun removeProfileClearsItsDataForAllAccountsAndRefusesTheLast() {
        val a = storage.saveAccount(accountA)
        val anna = storage.addProfile("Anna")!!
        storage.activeProfileId = anna.id
        storage.saveFavorites(setOf("a"))
        val b = storage.saveAccount(accountB)
        storage.saveFavorites(setOf("b"))
        storage.activeProfileId = "1"

        assertTrue(storage.removeProfile(anna.id))
        assertEquals(listOf("1"), storage.profiles().map { it.id })
        assertTrue(kv.values.keys.none { it == "a:$a:p:${anna.id}:favorites" || it == "a:$b:p:${anna.id}:favorites" })
        assertFalse(storage.removeProfile("1"))
        assertEquals(1, storage.profiles().size)
    }

    @Test
    fun removingActiveProfileActivatesFirstRemaining() {
        val anna = storage.addProfile("Anna")!!
        storage.activeProfileId = anna.id
        storage.removeProfile(anna.id)
        assertEquals("1", storage.activeProfileId)
    }

    @Test
    fun removeAccountClearsPersonalDataOfAllProfiles() {
        val a = storage.saveAccount(accountA)
        storage.saveFavorites(setOf("ich"))
        val anna = storage.addProfile("Anna")!!
        storage.activeProfileId = anna.id
        storage.saveFavorites(setOf("anna"))

        storage.removeAccount(a)
        assertTrue(kv.values.keys.none { it.startsWith("a:$a:") })
    }

    @Test
    fun emptyOrBrokenProfileListIsRepairedInsteadOfCrashing() {
        listOf("[]", "{kaputt").forEach { broken ->
            kv.putString("profiles", broken)
            val repaired = Storage(kv)
            assertEquals(listOf(Profile("1", "Ich")), repaired.profiles())
            assertEquals("1", repaired.activeProfileId)
        }
    }

    @Test
    fun watchedIsKeptPerProfile() {
        storage.saveAccount(accountA)
        storage.saveWatched(setOf("200:1"))
        val anna = storage.addProfile("Anna")!!
        storage.activeProfileId = anna.id
        assertEquals(emptySet(), storage.watched())
        storage.activeProfileId = "1"
        assertEquals(setOf("200:1"), storage.watched())
    }

    @Test
    fun removeProfileClearsWatched() {
        val a = storage.saveAccount(accountA)
        val anna = storage.addProfile("Anna")!!
        storage.activeProfileId = anna.id
        storage.saveWatched(setOf("200:1"))
        storage.activeProfileId = "1"
        storage.removeProfile(anna.id)
        assertTrue(kv.values.keys.none { it == "a:$a:p:${anna.id}:watched" })
    }
}
