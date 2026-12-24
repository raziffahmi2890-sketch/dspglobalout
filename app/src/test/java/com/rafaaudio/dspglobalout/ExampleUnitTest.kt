package com.rafaaudio.dspglobalout

import com.rafaaudio.dspglobalout.data.AutoEqParser
import com.rafaaudio.dspglobalout.data.CutFilterConfig
import com.rafaaudio.dspglobalout.data.EqMath
import com.rafaaudio.dspglobalout.data.LicenseManager
import com.rafaaudio.dspglobalout.data.defaultEqBands
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun logPositionGuardsInvalidRanges() {
        assertEquals(0f, EqMath.logPosition(0f), 1e-4f)
        assertEquals(0f, EqMath.logPosition(-50f), 1e-4f)
        assertEquals(0f, EqMath.logPosition(Float.NaN), 1e-4f)
        assertEquals(1f, EqMath.logPosition(50000f), 1e-4f)

        val mid = EqMath.logPosition(1000f, 20f, 20000f)
        assertTrue(mid in 0.55f..0.60f)
        val roundTrip = EqMath.positionToFreq(mid, 20f, 20000f)
        assertEquals(1000f, roundTrip, 5f)
    }

    @Test
    fun dbConversionIsAccurate() {
        assertEquals(1.0f, EqMath.dbToLinear(0f), 1e-4f)
        assertEquals(0.0f, EqMath.linearToDb(1f), 1e-4f)
        assertEquals(2.0f, EqMath.dbToLinear(6.0206f), 0.01f)
    }

    @Test
    fun flatEqProducesZeroDbResponse() {
        val db = EqMath.computeResponseDb(1000f, defaultEqBands(), CutFilterConfig())
        assertEquals(0f, db, 0.01f)
    }

    @Test
    fun autoEqParserParsesFiveBands() {
        val text = """
            Filter 1: ON LSC Fc 65 Hz Gain 3.5 dB Q 0.71
            Filter 2: ON PK Fc 250 Hz Gain -2.0 dB Q 1.4
            Filter 3: ON PK Fc 1000 Hz Gain 1.0 dB Q 1.0
            Filter 4: ON PK Fc 3500 Hz Gain 2.5 dB Q 1.2
            Filter 5: ON HSC Fc 10000 Hz Gain 1.5 dB Q 0.71
        """.trimIndent()
        val bands = AutoEqParser.parseToFiveBands(text)
        assertEquals(5, bands.size)
        assertEquals(65f, bands[0].freqHz, 0.1f)
        assertEquals(3.5f, bands[0].gainDb, 0.1f)
        assertEquals(-2.0f, bands[1].gainDb, 0.1f)
    }

    @Test
    fun licenseChecksumWorks() {
        val serial = LicenseManager.generateExampleSerial("RAFA", "2026")
        assertTrue(LicenseManager.verifyOfflineSerial(serial))
        assertFalse(LicenseManager.verifyOfflineSerial("RAFA-BAD1-CODE-0000"))
    }
}
