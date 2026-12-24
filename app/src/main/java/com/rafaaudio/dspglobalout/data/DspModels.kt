package com.rafaaudio.dspglobalout.data

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

enum class EqFilterType(val nativeCode: Int, val shortLabel: String) {
    LOW_SHELF(0, "LS"),
    PEAKING(1, "PK"),
    HIGH_SHELF(2, "HS")
}

enum class FilterSlope(val nativeOrder: Int, val label: String) {
    SLOPE_12(1, "12 dB/oct"),
    SLOPE_24(2, "24 dB/oct")
}

enum class DspModuleId(val nativeId: Int, val displayName: String, val shortDesc: String) {
    EQ(0, "5-Band EQ", "Parametric + HPF/LPF Cut"),
    COMP(1, "4-Band Comp", "LR4 Multiband Dynamics"),
    TUBE(2, "Tube Sat", "Analog Harmonic Warmth"),
    IMAGER(3, "Imager", "Mid/Side + Mono Bass"),
    LIMITER(4, "Limiter", "Peak Safety + Soft Clip")
}

enum class TestSignalMode(val nativeCode: Int, val label: String) {
    BEAT_LOOP(2, "Beat Loop Sim"),
    PINK_NOISE(1, "Pink Noise"),
    SINE_WAVE(0, "Sine 440 Hz")
}

enum class AudioBackendMode(val label: String, val detail: String) {
    PREVIEW_NATIVE("Oboe Native DSP", "Playback lokal & test signal berlatensi rendah (C++17)"),
    GLOBAL_SESSION("Session / Global Prep", "Foreground service siap untuk integrasi DAC/Bluetooth"),
    BYPASS_SAFE("Safe Bypass", "Semua pemrosesan DSP dilewati langsung ke output")
}

data class EqBand(
    val index: Int,
    val label: String,
    val enabled: Boolean = true,
    val freqHz: Float,
    val gainDb: Float = 0f,
    val q: Float = 1.0f,
    val type: EqFilterType = EqFilterType.PEAKING
)

data class CutFilterConfig(
    val hpfEnabled: Boolean = false,
    val hpfFreqHz: Float = 60f,
    val hpfSlope: FilterSlope = FilterSlope.SLOPE_12,
    val lpfEnabled: Boolean = false,
    val lpfFreqHz: Float = 18000f,
    val lpfSlope: FilterSlope = FilterSlope.SLOPE_12
)

data class CompressorBand(
    val index: Int,
    val name: String,
    val rangeLabel: String,
    val enabled: Boolean = true,
    val thresholdDb: Float = -18f,
    val ratio: Float = 3.0f,
    val attackMs: Float = 12f,
    val releaseMs: Float = 120f,
    val makeupDb: Float = 0f,
    val kneeDb: Float = 4f
)

data class TubeConfig(
    val enabled: Boolean = true,
    val drive: Float = 0.25f,
    val mix: Float = 0.35f,
    val warmth: Float = 0.40f
)

data class ImagerConfig(
    val enabled: Boolean = true,
    val width: Float = 1.15f,
    val monoBassHz: Float = 120f
)

data class LimiterConfig(
    val enabled: Boolean = true,
    val ceilingDb: Float = -0.5f,
    val releaseMs: Float = 80f,
    val softClip: Boolean = true
)

data class MixerTrack(
    val id: String,
    val name: String,
    val gainDb: Float = 0f,
    val pan: Float = 0f,
    val muted: Boolean = false,
    val solo: Boolean = false,
    val uriString: String? = null,
    val isBuiltIn: Boolean = false
)

data class MeterLevels(
    val peakL: Float = 0f,
    val peakR: Float = 0f,
    val rmsL: Float = 0f,
    val rmsR: Float = 0f,
    val lufsApprox: Float = -60f,
    val compGrDb: List<Float> = listOf(0f, 0f, 0f, 0f),
    val limiterGrDb: Float = 0f,
    val sampleRate: Float = 48000f,
    val underruns: Int = 0
)

data class DspPreset(
    val id: String,
    val name: String,
    val category: String,
    val isFactory: Boolean = false,
    val eqBands: List<EqBand>,
    val cutFilters: CutFilterConfig,
    val compBands: List<CompressorBand>,
    val tube: TubeConfig,
    val imager: ImagerConfig,
    val limiter: LimiterConfig,
    val moduleOrder: List<DspModuleId> = DspModuleId.entries.toList()
)

data class DspUiState(
    val engineRunning: Boolean = false,
    val engineInfo: String = "Stopped",
    val bypassAll: Boolean = false,
    val inputGainDb: Float = 0f,
    val outputGainDb: Float = 0f,
    val masterBalance: Float = 0f,
    val masterMuted: Boolean = false,
    val testSignalEnabled: Boolean = false,
    val testSignalMode: TestSignalMode = TestSignalMode.BEAT_LOOP,
    val testSignalFreqHz: Float = 440f,
    val testSignalLevelDb: Float = -14f,
    val loadedFileName: String? = null,
    val isPlayingFile: Boolean = false,
    val tracks: List<MixerTrack> = defaultMixerTracks(),
    val eqBands: List<EqBand> = defaultEqBands(),
    val selectedEqBand: Int = 2,
    val cutFilters: CutFilterConfig = CutFilterConfig(),
    val compBands: List<CompressorBand> = defaultCompBands(),
    val selectedCompBand: Int = 0,
    val tube: TubeConfig = TubeConfig(),
    val imager: ImagerConfig = ImagerConfig(),
    val limiter: LimiterConfig = LimiterConfig(),
    val moduleOrder: List<DspModuleId> = DspModuleId.entries.toList(),
    val activeOutputDevice: String = "Speaker / Internal Audio",
    val backendMode: AudioBackendMode = AudioBackendMode.PREVIEW_NATIVE,
    val meters: MeterLevels = MeterLevels(),
    val activePresetId: String = "factory_flat",
    val presets: List<DspPreset> = FactoryPresets.all,
    val licenseStatus: String = "Mode Trial / Studio Aktif",
    val licenseActivated: Boolean = false,
    val statusMessage: String? = null
)

fun defaultEqBands(): List<EqBand> = listOf(
    EqBand(0, "SUB", true, 65f, 0f, 0.71f, EqFilterType.LOW_SHELF),
    EqBand(1, "LOW", true, 250f, 0f, 1.0f, EqFilterType.PEAKING),
    EqBand(2, "MID", true, 1000f, 0f, 1.0f, EqFilterType.PEAKING),
    EqBand(3, "PRES", true, 3500f, 0f, 1.2f, EqFilterType.PEAKING),
    EqBand(4, "AIR", true, 11000f, 0f, 0.71f, EqFilterType.HIGH_SHELF)
)

fun defaultCompBands(): List<CompressorBand> = listOf(
    CompressorBand(0, "LOW", "< 160 Hz", true, -20f, 3.0f, 20f, 140f, 0f, 4f),
    CompressorBand(1, "L-MID", "160–800 Hz", true, -18f, 2.5f, 12f, 110f, 0f, 4f),
    CompressorBand(2, "H-MID", "0.8–4 kHz", true, -17f, 2.8f, 8f, 95f, 0.5f, 4f),
    CompressorBand(3, "HIGH", "> 4 kHz", true, -19f, 2.2f, 5f, 80f, 0.5f, 3f)
)

fun defaultMixerTracks(): List<MixerTrack> = listOf(
    MixerTrack("builtin_test", "Generator Uji Internal", gainDb = 0f, isBuiltIn = true),
    MixerTrack("local_wav", "Track Lokal (.WAV)", gainDb = 0f, isBuiltIn = false)
)

object FactoryPresets {
    val all: List<DspPreset> = listOf(
        DspPreset(
            id = "factory_flat",
            name = "Flat Reference",
            category = "Studio",
            isFactory = true,
            eqBands = defaultEqBands(),
            cutFilters = CutFilterConfig(false, 40f, FilterSlope.SLOPE_12, false, 18500f, FilterSlope.SLOPE_12),
            compBands = defaultCompBands().map { it.copy(ratio = 1.5f, thresholdDb = -12f, makeupDb = 0f) },
            tube = TubeConfig(false, 0.1f, 0.2f, 0.25f),
            imager = ImagerConfig(true, 1.0f, 120f),
            limiter = LimiterConfig(true, -0.5f, 80f, true)
        ),
        DspPreset(
            id = "factory_karaoke",
            name = "Live Karaoke Vocal",
            category = "Vocal",
            isFactory = true,
            eqBands = listOf(
                EqBand(0, "SUB", true, 75f, -1.5f, 0.71f, EqFilterType.LOW_SHELF),
                EqBand(1, "LOW", true, 240f, -2.5f, 1.4f, EqFilterType.PEAKING),
                EqBand(2, "MID", true, 1250f, 1.5f, 1.1f, EqFilterType.PEAKING),
                EqBand(3, "PRES", true, 3800f, 3.0f, 1.3f, EqFilterType.PEAKING),
                EqBand(4, "AIR", true, 11500f, 2.5f, 0.71f, EqFilterType.HIGH_SHELF)
            ),
            cutFilters = CutFilterConfig(true, 75f, FilterSlope.SLOPE_24, false, 18000f, FilterSlope.SLOPE_12),
            compBands = listOf(
                CompressorBand(0, "LOW", "< 160 Hz", true, -20f, 2.5f, 18f, 130f, 0f, 4f),
                CompressorBand(1, "L-MID", "160–800 Hz", true, -19f, 3.0f, 10f, 100f, 1.0f, 4f),
                CompressorBand(2, "H-MID", "0.8–4 kHz", true, -21f, 3.5f, 6f, 85f, 2.0f, 5f),
                CompressorBand(3, "HIGH", "> 4 kHz", true, -20f, 2.8f, 4f, 70f, 1.5f, 4f)
            ),
            tube = TubeConfig(true, 0.30f, 0.38f, 0.48f),
            imager = ImagerConfig(true, 1.25f, 140f),
            limiter = LimiterConfig(true, -0.3f, 65f, true)
        ),
        DspPreset(
            id = "factory_ceksound",
            name = "Bass Boost Cek Sound",
            category = "Live PA",
            isFactory = true,
            eqBands = listOf(
                EqBand(0, "SUB", true, 58f, 5.5f, 0.75f, EqFilterType.LOW_SHELF),
                EqBand(1, "LOW", true, 190f, 1.5f, 1.2f, EqFilterType.PEAKING),
                EqBand(2, "MID", true, 650f, -1.5f, 1.1f, EqFilterType.PEAKING),
                EqBand(3, "PRES", true, 3200f, 2.0f, 1.0f, EqFilterType.PEAKING),
                EqBand(4, "AIR", true, 12000f, 3.5f, 0.71f, EqFilterType.HIGH_SHELF)
            ),
            cutFilters = CutFilterConfig(true, 34f, FilterSlope.SLOPE_24, false, 19000f, FilterSlope.SLOPE_12),
            compBands = listOf(
                CompressorBand(0, "LOW", "< 160 Hz", true, -22f, 4.0f, 25f, 160f, 2.0f, 4f),
                CompressorBand(1, "L-MID", "160–800 Hz", true, -19f, 2.5f, 12f, 120f, 0.5f, 4f),
                CompressorBand(2, "H-MID", "0.8–4 kHz", true, -18f, 3.0f, 8f, 95f, 1.0f, 4f),
                CompressorBand(3, "HIGH", "> 4 kHz", true, -18f, 2.5f, 5f, 80f, 1.5f, 3f)
            ),
            tube = TubeConfig(true, 0.35f, 0.32f, 0.55f),
            imager = ImagerConfig(true, 1.32f, 110f),
            limiter = LimiterConfig(true, -0.2f, 55f, true)
        ),
        DspPreset(
            id = "factory_broadcast",
            name = "Broadcast Loudness",
            category = "Stream",
            isFactory = true,
            eqBands = listOf(
                EqBand(0, "SUB", true, 70f, 1.5f, 0.71f, EqFilterType.LOW_SHELF),
                EqBand(1, "LOW", true, 280f, -1.0f, 1.3f, EqFilterType.PEAKING),
                EqBand(2, "MID", true, 1100f, 0.5f, 1.0f, EqFilterType.PEAKING),
                EqBand(3, "PRES", true, 3600f, 2.0f, 1.1f, EqFilterType.PEAKING),
                EqBand(4, "AIR", true, 10500f, 2.0f, 0.71f, EqFilterType.HIGH_SHELF)
            ),
            cutFilters = CutFilterConfig(true, 55f, FilterSlope.SLOPE_12, true, 17500f, FilterSlope.SLOPE_12),
            compBands = listOf(
                CompressorBand(0, "LOW", "< 160 Hz", true, -24f, 4.0f, 14f, 110f, 3.0f, 5f),
                CompressorBand(1, "L-MID", "160–800 Hz", true, -22f, 3.5f, 10f, 90f, 2.5f, 5f),
                CompressorBand(2, "H-MID", "0.8–4 kHz", true, -22f, 4.0f, 6f, 80f, 2.5f, 5f),
                CompressorBand(3, "HIGH", "> 4 kHz", true, -21f, 3.0f, 4f, 70f, 2.0f, 4f)
            ),
            tube = TubeConfig(true, 0.22f, 0.30f, 0.40f),
            imager = ImagerConfig(true, 1.18f, 130f),
            limiter = LimiterConfig(true, -0.5f, 50f, true)
        ),
        DspPreset(
            id = "factory_warm_tube",
            name = "Warm Tube Master",
            category = "Mastering",
            isFactory = true,
            eqBands = listOf(
                EqBand(0, "SUB", true, 80f, 2.0f, 0.71f, EqFilterType.LOW_SHELF),
                EqBand(1, "LOW", true, 320f, 1.0f, 0.9f, EqFilterType.PEAKING),
                EqBand(2, "MID", true, 1000f, -0.5f, 1.0f, EqFilterType.PEAKING),
                EqBand(3, "PRES", true, 3000f, 0.5f, 1.0f, EqFilterType.PEAKING),
                EqBand(4, "AIR", true, 12500f, 1.5f, 0.71f, EqFilterType.HIGH_SHELF)
            ),
            cutFilters = CutFilterConfig(true, 32f, FilterSlope.SLOPE_12, false, 18500f, FilterSlope.SLOPE_12),
            compBands = defaultCompBands().map { it.copy(thresholdDb = -16f, ratio = 2.0f, kneeDb = 6f, makeupDb = 1.0f) },
            tube = TubeConfig(true, 0.48f, 0.50f, 0.72f),
            imager = ImagerConfig(true, 1.22f, 125f),
            limiter = LimiterConfig(true, -0.6f, 95f, true)
        ),
        DspPreset(
            id = "factory_podcast",
            name = "Podcast Clear",
            category = "Vocal",
            isFactory = true,
            eqBands = listOf(
                EqBand(0, "SUB", true, 90f, -3.0f, 0.71f, EqFilterType.LOW_SHELF),
                EqBand(1, "LOW", true, 220f, 1.0f, 1.2f, EqFilterType.PEAKING),
                EqBand(2, "MID", true, 900f, -1.5f, 1.6f, EqFilterType.PEAKING),
                EqBand(3, "PRES", true, 4000f, 3.0f, 1.1f, EqFilterType.PEAKING),
                EqBand(4, "AIR", true, 10000f, 1.5f, 0.71f, EqFilterType.HIGH_SHELF)
            ),
            cutFilters = CutFilterConfig(true, 85f, FilterSlope.SLOPE_24, true, 15500f, FilterSlope.SLOPE_12),
            compBands = defaultCompBands().map { it.copy(thresholdDb = -22f, ratio = 3.5f, makeupDb = 2.0f) },
            tube = TubeConfig(false, 0.15f, 0.25f, 0.35f),
            imager = ImagerConfig(true, 0.85f, 160f),
            limiter = LimiterConfig(true, -1.0f, 60f, false)
        )
    )
}

/**
 * Pure Kotlin EQ math utilities shared by EqScreen and Unit Tests.
 */
object EqMath {
    const val MIN_FREQ_HZ = 20f
    const val MAX_FREQ_HZ = 20000f

    fun linearToDb(linear: Float): Float {
        val safe = max(linear, 1e-6f)
        return 20f * log10(safe)
    }

    fun dbToLinear(db: Float): Float = 10f.pow(db / 20f)

    /**
     * Safe logarithmic mapping from frequency to [0f, 1f] with range guards
     * to prevent NaN / Infinity when freqHz <= 0 or minFreq >= maxFreq.
     */
    fun logPosition(
        freqHz: Float,
        minFreqHz: Float = MIN_FREQ_HZ,
        maxFreqHz: Float = MAX_FREQ_HZ
    ): Float {
        val safeMin = if (minFreqHz.isFinite() && minFreqHz > 0f) minFreqHz else MIN_FREQ_HZ
        val safeMax = if (maxFreqHz.isFinite() && maxFreqHz > safeMin) maxFreqHz else max(safeMin * 10f, MAX_FREQ_HZ)
        val safeFreq = if (freqHz.isFinite() && freqHz > 0f) freqHz.coerceIn(safeMin, safeMax) else safeMin
        val denom = ln(safeMax.toDouble()) - ln(safeMin.toDouble())
        if (denom <= 1e-9) return 0f
        return ((ln(safeFreq.toDouble()) - ln(safeMin.toDouble())) / denom).toFloat().coerceIn(0f, 1f)
    }

    fun positionToFreq(
        pos: Float,
        minFreqHz: Float = MIN_FREQ_HZ,
        maxFreqHz: Float = MAX_FREQ_HZ
    ): Float {
        val safeMin = if (minFreqHz.isFinite() && minFreqHz > 0f) minFreqHz else MIN_FREQ_HZ
        val safeMax = if (maxFreqHz.isFinite() && maxFreqHz > safeMin) maxFreqHz else max(safeMin * 10f, MAX_FREQ_HZ)
        val p = if (pos.isFinite()) pos.coerceIn(0f, 1f) else 0f
        return (safeMin.toDouble() * (safeMax.toDouble() / safeMin.toDouble()).pow(p.toDouble())).toFloat()
    }

    fun formatFreq(freqHz: Float): String {
        val f = if (freqHz.isFinite()) freqHz.coerceIn(MIN_FREQ_HZ, MAX_FREQ_HZ) else MIN_FREQ_HZ
        return if (f >= 1000f) String.format(java.util.Locale.US, "%.2fk", f / 1000f)
        else String.format(java.util.Locale.US, "%.0f", f)
    }

    /**
     * Evaluates combined biquad magnitude response in dB at [freqHz] for RBJ EQ bands + cut filters.
     */
    fun computeResponseDb(
        freqHz: Float,
        bands: List<EqBand>,
        cutFilters: CutFilterConfig,
        sampleRate: Double = 48000.0
    ): Float {
        val w = 2.0 * PI * freqHz.coerceIn(10f, (sampleRate * 0.48).toFloat()).toDouble() / sampleRate
        val cosW = cos(w)
        val cos2W = cos(2.0 * w)
        val sinW = sin(w)
        val sin2W = sin(2.0 * w)

        var totalMagSq = 1.0

        fun applyBiquad(type: Int, fc: Double, gainDb: Double, q: Double) {
            val safeFc = fc.coerceIn(15.0, sampleRate * 0.46)
            val safeQ = q.coerceIn(0.2, 16.0)
            val omega = 2.0 * PI * safeFc / sampleRate
            val sn = sin(omega)
            val cs = cos(omega)
            val alpha = sn / (2.0 * safeQ)
            val a = 10.0.pow(gainDb / 40.0)
            val rb0: Double
            val rb1: Double
            val rb2: Double
            val ra0: Double
            val ra1: Double
            val ra2: Double
            when (type) {
                0 -> { // Low Shelf
                    val beta = sqrt(a) / safeQ
                    rb0 = a * ((a + 1) - (a - 1) * cs + beta * sn)
                    rb1 = 2 * a * ((a - 1) - (a + 1) * cs)
                    rb2 = a * ((a + 1) - (a - 1) * cs - beta * sn)
                    ra0 = (a + 1) + (a - 1) * cs + beta * sn
                    ra1 = -2 * ((a - 1) + (a + 1) * cs)
                    ra2 = (a + 1) + (a - 1) * cs - beta * sn
                }
                2 -> { // High Shelf
                    val beta = sqrt(a) / safeQ
                    rb0 = a * ((a + 1) + (a - 1) * cs + beta * sn)
                    rb1 = -2 * a * ((a - 1) + (a + 1) * cs)
                    rb2 = a * ((a + 1) + (a - 1) * cs - beta * sn)
                    ra0 = (a + 1) - (a - 1) * cs + beta * sn
                    ra1 = 2 * ((a - 1) - (a + 1) * cs)
                    ra2 = (a + 1) - (a - 1) * cs - beta * sn
                }
                3 -> { // LPF
                    rb0 = (1 - cs) * 0.5
                    rb1 = 1 - cs
                    rb2 = (1 - cs) * 0.5
                    ra0 = 1 + alpha
                    ra1 = -2 * cs
                    ra2 = 1 - alpha
                }
                4 -> { // HPF
                    rb0 = (1 + cs) * 0.5
                    rb1 = -(1 + cs)
                    rb2 = (1 + cs) * 0.5
                    ra0 = 1 + alpha
                    ra1 = -2 * cs
                    ra2 = 1 - alpha
                }
                else -> { // Peaking
                    rb0 = 1 + alpha * a
                    rb1 = -2 * cs
                    rb2 = 1 - alpha * a
                    ra0 = 1 + alpha / a
                    ra1 = -2 * cs
                    ra2 = 1 - alpha / a
                }
            }
            val b0 = rb0 / ra0
            val b1 = rb1 / ra0
            val b2 = rb2 / ra0
            val a1 = ra1 / ra0
            val a2 = ra2 / ra0

            val numRe = b0 + b1 * cosW + b2 * cos2W
            val numIm = -(b1 * sinW + b2 * sin2W)
            val denRe = 1.0 + a1 * cosW + a2 * cos2W
            val denIm = -(a1 * sinW + a2 * sin2W)

            val num = numRe * numRe + numIm * numIm
            val den = max(denRe * denRe + denIm * denIm, 1e-18)
            totalMagSq *= (num / den)
        }

        if (cutFilters.hpfEnabled) {
            repeat(cutFilters.hpfSlope.nativeOrder) {
                applyBiquad(4, cutFilters.hpfFreqHz.toDouble(), 0.0, 0.7071)
            }
        }
        bands.forEach { band ->
            if (band.enabled && abs(band.gainDb) > 0.01f) {
                applyBiquad(band.type.nativeCode, band.freqHz.toDouble(), band.gainDb.toDouble(), band.q.toDouble())
            }
        }
        if (cutFilters.lpfEnabled) {
            repeat(cutFilters.lpfSlope.nativeOrder) {
                applyBiquad(3, cutFilters.lpfFreqHz.toDouble(), 0.0, 0.7071)
            }
        }

        val db = 10.0 * log10(max(totalMagSq, 1e-12))
        return db.toFloat().coerceIn(-24f, 24f)
    }

    /**
     * Transfer function output dB for compressor curve preview.
     */
    fun compressorOutputDb(
        inputDb: Float,
        thresholdDb: Float,
        ratio: Float,
        kneeDb: Float,
        makeupDb: Float
    ): Float {
        val safeRatio = ratio.coerceAtLeast(1f)
        val slope = 1f - (1f / safeRatio)
        val diff = inputDb - thresholdDb
        val gr = when {
            kneeDb > 0.01f && abs(diff) < kneeDb * 0.5f -> {
                val x = diff + kneeDb * 0.5f
                -slope * (x * x) / (2f * kneeDb)
            }
            diff >= kneeDb * 0.5f -> -slope * diff
            else -> 0f
        }
        return (inputDb + gr + makeupDb).coerceIn(-60f, 6f)
    }
}
