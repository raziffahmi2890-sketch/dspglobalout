package com.rafaaudio.dspglobalout.data

data class DynamicsParams(
    val isEnabled: Boolean = true,
    val thresholdDb: Float = -18f, // range: -40 to 0
    val ratio: Float = 3.0f,       // range: 1.0 to 20.0
    val attackMs: Float = 15f,     // range: 0.1 to 100
    val releaseMs: Float = 150f,   // range: 10 to 1000
    val makeupGainDb: Float = 2f   // range: 0 to 24
)

data class EqBand(
    val id: Int,
    val frequencyHz: Float, // e.g. 60, 250, 1000, 4000, 12000
    val gainDb: Float,      // -15 to +15
    val qFactor: Float      // 0.5 to 10.0
)

data class EqParams(
    val isEnabled: Boolean = true,
    val bands: List<EqBand> = listOf(
        EqBand(1, 60f, 0f, 1.0f),
        EqBand(2, 250f, 0f, 1.0f),
        EqBand(3, 1000f, 0f, 1.0f),
        EqBand(4, 4000f, 0f, 1.0f),
        EqBand(5, 12000f, 0f, 1.0f)
    ),
    val lowCutHz: Float = 20f, // 20 to 200
    val highCutHz: Float = 20000f // 5k to 20k
)

data class ImagerParams(
    val isEnabled: Boolean = true,
    val widthPercent: Float = 120f, // 0 to 200%
    val bassCrossoverHz: Float = 120f, // 50 to 300Hz mono bass
    val bassWidthPercent: Float = 100f // 0 to 100%
)

data class TubeParams(
    val isEnabled: Boolean = false,
    val drive: Float = 25f,      // 0 to 100%
    val bias: Float = 50f,       // 0 to 100%
    val mix: Float = 30f,        // wet/dry 0 to 100%
    val tubeType: String = "12AX7" // "12AX7", "EL34", "Germanium"
)

data class LimiterParams(
    val isEnabled: Boolean = true,
    val ceilingDb: Float = -0.3f, // -6 to 0 dBFS
    val releaseMs: Float = 50f,   // 5 to 500 ms
    val truePeak: Boolean = true
)

data class RoutingNode(
    val id: String,
    val name: String,
    val isEnabled: Boolean,
    val orderIndex: Int
)

data class DspPreset(
    val id: String,
    val name: String,
    val description: String,
    val dynamics: DynamicsParams,
    val eq: EqParams,
    val imager: ImagerParams,
    val tube: TubeParams,
    val limiter: LimiterParams
)

data class MasterMeters(
    val inputLfs: Float = -45f,
    val inputRfs: Float = -45f,
    val outputLfs: Float = -24.0f,
    val outputRfs: Float = -24.0f,
    val peakL: Float = -12f,
    val peakR: Float = -12f,
    val gainReductionDb: Float = 0f,
    val truePeakMax: Float = -1.2f
)

data class DspUiState(
    val dynamics: DynamicsParams = DynamicsParams(),
    val eq: EqParams = EqParams(),
    val imager: ImagerParams = ImagerParams(),
    val tube: TubeParams = TubeParams(),
    val limiter: LimiterParams = LimiterParams(),
    val routingOrder: List<String> = listOf("dynamics", "eq", "imager", "tube", "limiter"),
    val activePreset: String = "Mastering Transparent",
    val isBypassed: Boolean = false,
    val isInputMuted: Boolean = false,
    val inputGainDb: Float = 0f,
    val outputGainDb: Float = 0f,
    val oversampling: String = "4x", // "1x", "2x", "4x", "8x"
    val meters: MasterMeters = MasterMeters()
)
