package com.rafaaudio.dspglobalout.data

import org.junit.Assert.assertEquals
import org.junit.Test

class MixerMathTest {
    @Test
    fun centerPanKeepsEqualChannels() {
        val gains = calculateStereoGains(0f, 0f, 0f, 0f, muted = false)

        assertEquals(gains.left, gains.right, 0.0001f)
        assertEquals(0.7071f, gains.left, 0.001f)
    }

    @Test
    fun fullLeftPanMutesRightChannel() {
        val gains = calculateStereoGains(0f, -1f, 0f, 0f, muted = false)

        assertEquals(1f, gains.left, 0.0001f)
        assertEquals(0f, gains.right, 0.0001f)
    }

    @Test
    fun minimumFaderLevelSilencesTrack() {
        val gains = calculateStereoGains(-60f, 0f, 0f, 0f, muted = false)

        assertEquals(0f, gains.left, 0f)
        assertEquals(0f, gains.right, 0f)
    }

    @Test
    fun masterBalanceShiftsEveryTrack() {
        val gains = calculateStereoGains(0f, 0f, 0f, -1f, muted = false)

        assertEquals(1f, gains.left, 0.0001f)
        assertEquals(0f, gains.right, 0.0001f)
    }

    @Test
    fun muteSilencesBothChannels() {
        val gains = calculateStereoGains(0f, 0f, 0f, 0f, muted = true)

        assertEquals(0f, gains.left, 0f)
        assertEquals(0f, gains.right, 0f)
    }
}
