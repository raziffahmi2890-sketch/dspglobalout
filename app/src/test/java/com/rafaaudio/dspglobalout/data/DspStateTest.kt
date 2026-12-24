package com.rafaaudio.dspglobalout.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class DspStateTest {
    @Test
    fun dynamicEqBandValuesAreBoundedAndCrossoversStayOrdered() {
        val params = DynamicsParams()

        val updated = withDynamicEqBand(
            params,
            params.bands.first().copy(
                cutoffFrequencyHz = 50000f,
                thresholdDb = -100f,
                ratio = 25f,
                attackMs = 0f,
                releaseMs = 5000f,
                kneeDb = 25f,
                preGainDb = -30f,
                postGainDb = 30f
            )
        )
        val band = updated.bands.first()

        assertEquals(1175f, band.cutoffFrequencyHz, 0f)
        assertEquals(-60f, band.thresholdDb, 0f)
        assertEquals(20f, band.ratio, 0f)
        assertEquals(0.1f, band.attackMs, 0f)
        assertEquals(2000f, band.releaseMs, 0f)
        assertEquals(20f, band.kneeDb, 0f)
        assertEquals(-24f, band.preGainDb, 0f)
        assertEquals(24f, band.postGainDb, 0f)
        assertTrue(updated.bands.zipWithNext().all { (lower, upper) ->
            lower.cutoffFrequencyHz < upper.cutoffFrequencyHz
        })
    }

    @Test
    fun unknownDynamicEqBandIsIgnored() {
        val params = DynamicsParams()

        assertSame(params, withDynamicEqBand(params, DynamicEqBand(99, "Unknown", 1000f)))
    }

    @Test
    fun routingModuleCanMoveEarlierAndLater() {
        val order = listOf("dynamics", "eq", "imager", "limiter")

        assertEquals(
            listOf("dynamics", "imager", "eq", "limiter"),
            moveRoutingModule(order, "imager", -1)
        )
        assertEquals(
            listOf("dynamics", "eq", "limiter", "imager"),
            moveRoutingModule(order, "imager", 1)
        )
    }

    @Test
    fun routingModuleDoesNotMoveBeyondEndsOrForUnknownIds() {
        val order = listOf("dynamics", "eq", "limiter")

        assertSame(order, moveRoutingModule(order, "dynamics", -1))
        assertSame(order, moveRoutingModule(order, "limiter", 1))
        assertSame(order, moveRoutingModule(order, "unknown", 1))
    }

    @Test
    fun bassAndVocalPresetsHaveDistinctDynamicEqProfiles() {
        val bass = PresetRepository.defaultPresets.first { it.id == "bass_nonjok" }
        val vocal = PresetRepository.defaultPresets.first { it.id == "vokal_jelas" }

        assertEquals("Bass Nonjok", bass.name)
        assertEquals("Vokal Jelas", vocal.name)
        assertTrue(bass.dynamics.bands.first().postGainDb > vocal.dynamics.bands.first().postGainDb)
        assertTrue(vocal.dynamics.bands[2].postGainDb > bass.dynamics.bands[2].postGainDb)
    }

    @Test
    fun eqBandRetainsModuleSettingsAndClampsFrequencyGainAndQ() {
        val params = EqParams()
        val updated = withEqBand(
            params,
            params.bands.first().copy(
                frequencyHz = 50000f,
                gainDb = 20f,
                qFactor = 0.1f,
                isEnabled = false,
                filterType = EqFilterType.BELL
            )
        )

        assertEquals(20000f, updated.bands.first().frequencyHz, 0f)
        assertEquals(15f, updated.bands.first().gainDb, 0f)
        assertEquals(0.5f, updated.bands.first().qFactor, 0f)
        assertEquals(false, updated.bands.first().isEnabled)
        assertEquals(EqFilterType.BELL, updated.bands.first().filterType)
        assertEquals(EqFilterType.LOW_SHELF, params.bands.first().filterType)
        assertEquals(EqFilterType.HIGH_SHELF, params.bands.last().filterType)
    }
}
