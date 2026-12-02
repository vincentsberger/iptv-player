package de.vincentsberger.iptvplayer.shared

import de.vincentsberger.iptvplayer.shared.brand.AppInfo
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class OpenSourceLicensesTest {
    @Test
    fun everyDeviceHasVlcOrMedia3() {
        assertTrue(OpenSourceLicenses.forDevice(Device.TV).any { it.name == "Media3 ExoPlayer" })
        assertTrue(OpenSourceLicenses.forDevice(Device.PC).any { "LGPL" in it.license })
        assertTrue(OpenSourceLicenses.forDevice(Device.IPHONE).any { "LGPL" in it.license })
        Device.entries.flatMap(OpenSourceLicenses::forDevice).forEach { assertTrue(it.url.startsWith("https://"), it.name) }
    }

    @Test
    fun appInfoNamesDeveloper() {
        assertEquals("Vincent Simonsberger", AppInfo.DEVELOPER)
        assertTrue(AppInfo.build == "dev" || Regex("[0-9a-f]{7}").matches(AppInfo.build), AppInfo.build) // lokal „dev“, im CI der Commit
    }
}
