package de.vincentsberger.iptvplayer.shared

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DeviceTierTest {
    private val mb = 1024L * 1024

    @Test
    fun lowRamFlagMeansLowEnd() = assertTrue(isLowEndDevice(lowRamFlag = true, totalRamBytes = 4_096 * mb, sdkInt = 34))

    @Test
    fun oneGigabyteIsLowEnd() = assertTrue(isLowEndDevice(lowRamFlag = false, totalRamBytes = 1_024 * mb, sdkInt = 34))

    @Test
    fun androidBefore7IsLowEnd() = assertTrue(isLowEndDevice(lowRamFlag = false, totalRamBytes = 2_048 * mb, sdkInt = 23))

    @Test
    fun limitsAreExclusive() = assertFalse(isLowEndDevice(lowRamFlag = false, totalRamBytes = 1_536 * mb, sdkInt = 24))

    @Test
    fun currentStickIsNotLowEnd() = assertFalse(isLowEndDevice(lowRamFlag = false, totalRamBytes = 2_048 * mb, sdkInt = 28))
}
