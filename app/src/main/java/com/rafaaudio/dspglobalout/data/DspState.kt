package com.rafaaudio.dspglobalout.data

data class DynamicEqBand(
    val id: Int,
    val name: String,
    val cutoffFrequencyHz: Float,
    val isEnabled: Boolean = true,
    val thresholdDb: Float = -24f,
    val ratio: Float = 2.5f,
    val attackMs: Float = 10f,
    val releaseMs: Float = 180f,
    val kneeDb: Float = 4f,
    val preGainDb: Float = 0f,
    val postGainDb: Float = 0f
)

private val defaultDynamicEqBands = listOf(
    DynamicEqBand(id = 1, name = "Low", cutoffFrequencyHz = 250f, thresholdDb = -18f, ratio = 2f),
    DynamicEqBand(id = 2, name = "Low-mid", cutoffFrequencyHz = 1200f, thresholdDb = -22f, ratio = 2.5f),
    DynamicEqBand(id = 3, name = "High-mid", cutoffFrequencyHz = 5000f, thresholdDb = -24f, ratio = 3f),
    DynamicEqBand(id = 4, name = "High", cutoffFrequencyHz = 20000f, thresholdDb = -20f, ratio = 2f)
)

data class DynamicsParams(
    val isEnabled: Boolean = true,
    val bands: List<DynamicEqBand> = defaultDynamicEqBands
)

fun withDynamicEqBand(params: DynamicsParams, updatedBand: DynamicEqBand): DynamicsParams {
    val index = params.bands.indexOfFirst { it.id == updatedBand.id }
    if (index < 0) return params

    val lowerBound = params.bands.getOrNull(index - 1)?.cutoffFrequencyHz?.plus(25f) ?: 60f
    val upperBound = params.bands.getOrNull(index + 1)?.cutoffFrequencyHz?.minus(25f) ?: 20000f
    val boundedBand = updatedBand.copy(
        cutoffFrequencyHz = updatedBand.cutoffFrequencyHz.coerceIn(lowerBound, upperBound),
        thresholdDb = updatedBand.thresholdDb.coerceIn(-60f, 0f),
        ratio = updatedBand.ratio.coerceIn(1f, 20f),
        attackMs = updatedBand.attackMs.coerceIn(0.1f, 1000f),
        releaseMs = updatedBand.releaseMs.coerceIn(10f, 2000f),
        kneeDb = updatedBand.kneeDb.coerceIn(0f, 20f),
        preGainDb = updatedBand.preGainDb.coerceIn(-24f, 24f),
        postGainDb = updatedBand.postGainDb.coerceIn(-24f, 24f)
    )
    return params.copy(
        bands = params.bands.map { if (it.id == boundedBand.id) boundedBand else it }
    )
}

fun moveRoutingModule(routingOrder: List<String>, moduleId: String, offset: Int): List<String> {
    val currentIndex = routingOrder.indexOf(moduleId)
    val targetIndex = currentIndex + offset
    if (currentIndex < 0 || targetIndex !in routingOrder.indices) return routingOrder

    return routingOrder.toMutableList().apply {
        add(targetIndex, removeAt(currentIndex))
    }
}

enum class EqFilterType(val label: String) {
    LOW_SHELF("Low shelf"),
    BELL("Bell / peak"),
    HIGH_SHELF("High shelf")
}

data class EqBand(
    val id: Int,
    val frequencyHz: Float,
    val gainDb: Float,
    val qFactor: Float,
    val isEnabled: Boolean = true,
    val filterType: EqFilterType = when (id) {
        1 -> EqFilterType.LOW_SHELF
        5 -> EqFilterType.HIGH_SHELF
        else -> EqFilterType.BELL
    }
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
    val highCutHz: Float = 20000f, // 5k to 20k
    val lowCutEnabled: Boolean = true,
    val highCutEnabled: Boolean = true,
    val cutSlopeDbPerOctave: Float = 12f
)

fun withEqBand(params: EqParams, updatedBand: EqBand): EqParams {
    if (params.bands.none { it.id == updatedBand.id }) return params

    val boundedBand = updatedBand.copy(
        frequencyHz = updatedBand.frequencyHz.coerceIn(20f, 20000f),
        gainDb = updatedBand.gainDb.coerceIn(-15f, 15f),
        qFactor = updatedBand.qFactor.coerceIn(0.5f, 10f)
    )
    return params.copy(
        bands = params.bands.map { if (it.id == boundedBand.id) boundedBand else it }
    )
}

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
    val releaseMs: Float = 50f   // 5 to 500 ms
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
    val samplePeakMax: Float = -12f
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
    val isOutputMuted: Boolean = false,
    val stereoBalance: Float = 0f,
    val outputGainDb: Float = 0f,
    val oversampling: String = "4x", // "1x", "2x", "4x", "8x"
    val meters: MasterMeters = MasterMeters()
)
