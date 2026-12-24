package com.rafaaudio.dspglobalout.data

object PresetRepository {
    val defaultPresets = listOf(
        DspPreset(
            id = "transparent",
            name = "Mastering Transparent",
            description = "Clean, open mastering chain for acoustic and orchestral mixes.",
            dynamics = DynamicsParams(isEnabled = true, thresholdDb = -14f, ratio = 2.0f, attackMs = 30f, releaseMs = 200f, makeupGainDb = 1.5f),
            eq = EqParams(
                isEnabled = true,
                bands = listOf(
                    EqBand(1, 40f, 0.5f, 0.8f),
                    EqBand(2, 220f, -0.5f, 1.2f),
                    EqBand(3, 1200f, 0.2f, 1.0f),
                    EqBand(4, 4500f, 1.5f, 1.5f),
                    EqBand(5, 14000f, 2.0f, 1.0f)
                ),
                lowCutHz = 25f,
                highCutHz = 20000f
            ),
            imager = ImagerParams(isEnabled = true, widthPercent = 115f, bassCrossoverHz = 100f, bassWidthPercent = 90f),
            tube = TubeParams(isEnabled = false, drive = 10f, bias = 50f, mix = 15f, tubeType = "12AX7"),
            limiter = LimiterParams(isEnabled = true, ceilingDb = -0.3f, releaseMs = 40f, truePeak = true)
        ),
        DspPreset(
            id = "punchy_edm",
            name = "Punchy EDM Club",
            description = "High energy, tight low-end and crisp high fidelity air.",
            dynamics = DynamicsParams(isEnabled = true, thresholdDb = -20f, ratio = 4.5f, attackMs = 10f, releaseMs = 80f, makeupGainDb = 3.5f),
            eq = EqParams(
                isEnabled = true,
                bands = listOf(
                    EqBand(1, 60f, 3.5f, 1.2f),
                    EqBand(2, 180f, -1.0f, 1.5f),
                    EqBand(3, 1000f, 0f, 1.0f),
                    EqBand(4, 3500f, 2.5f, 1.2f),
                    EqBand(5, 12000f, 4.0f, 0.8f)
                ),
                lowCutHz = 20f,
                highCutHz = 20000f
            ),
            imager = ImagerParams(isEnabled = true, widthPercent = 135f, bassCrossoverHz = 120f, bassWidthPercent = 85f),
            tube = TubeParams(isEnabled = true, drive = 35f, bias = 60f, mix = 25f, tubeType = "EL34"),
            limiter = LimiterParams(isEnabled = true, ceilingDb = -0.1f, releaseMs = 30f, truePeak = true)
        ),
        DspPreset(
            id = "warm_analog",
            name = "Warm Analog Tube",
            description = "Vintage console saturation with smooth rolled-off highs and thick mids.",
            dynamics = DynamicsParams(isEnabled = true, thresholdDb = -16f, ratio = 2.5f, attackMs = 25f, releaseMs = 300f, makeupGainDb = 2.0f),
            eq = EqParams(
                isEnabled = true,
                bands = listOf(
                    EqBand(1, 80f, 2.0f, 1.0f),
                    EqBand(2, 350f, 1.5f, 0.9f),
                    EqBand(3, 1500f, -0.8f, 1.2f),
                    EqBand(4, 5000f, 0.5f, 1.0f),
                    EqBand(5, 10000f, -1.5f, 1.5f)
                ),
                lowCutHz = 30f,
                highCutHz = 18000f
            ),
            imager = ImagerParams(isEnabled = true, widthPercent = 105f, bassCrossoverHz = 150f, bassWidthPercent = 95f),
            tube = TubeParams(isEnabled = true, drive = 65f, bias = 45f, mix = 50f, tubeType = "Germanium"),
            limiter = LimiterParams(isEnabled = true, ceilingDb = -0.5f, releaseMs = 60f, truePeak = true)
        ),
        DspPreset(
            id = "vocal_presence",
            name = "Vocal Lead Polish",
            description = "Focused vocal clarity, de-essing, and controlled dynamic range.",
            dynamics = DynamicsParams(isEnabled = true, thresholdDb = -22f, ratio = 3.5f, attackMs = 5f, releaseMs = 120f, makeupGainDb = 4.0f),
            eq = EqParams(
                isEnabled = true,
                bands = listOf(
                    EqBand(1, 100f, -2.0f, 1.5f),
                    EqBand(2, 400f, -1.0f, 1.2f),
                    EqBand(3, 2500f, 2.0f, 1.5f),
                    EqBand(4, 6500f, 3.5f, 2.0f),
                    EqBand(5, 12000f, 2.5f, 1.0f)
                ),
                lowCutHz = 80f,
                highCutHz = 19000f
            ),
            imager = ImagerParams(isEnabled = true, widthPercent = 110f, bassCrossoverHz = 200f, bassWidthPercent = 100f),
            tube = TubeParams(isEnabled = true, drive = 20f, bias = 55f, mix = 20f, tubeType = "12AX7"),
            limiter = LimiterParams(isEnabled = true, ceilingDb = -0.3f, releaseMs = 30f, truePeak = true)
        ),
        DspPreset(
            id = "podcast_broadcast",
            name = "Podcast Broadcast",
            description = "Warm broadcast speech with maximum loudness and pristine clarity.",
            dynamics = DynamicsParams(isEnabled = true, thresholdDb = -24f, ratio = 5.0f, attackMs = 8f, releaseMs = 150f, makeupGainDb = 5.0f),
            eq = EqParams(
                isEnabled = true,
                bands = listOf(
                    EqBand(1, 120f, 1.5f, 1.0f),
                    EqBand(2, 300f, -1.5f, 1.2f),
                    EqBand(3, 1800f, 1.0f, 1.0f),
                    EqBand(4, 5000f, 2.0f, 1.5f),
                    EqBand(5, 10000f, 0.5f, 1.0f)
                ),
                lowCutHz = 75f,
                highCutHz = 16000f
            ),
            imager = ImagerParams(isEnabled = true, widthPercent = 100f, bassCrossoverHz = 150f, bassWidthPercent = 100f),
            tube = TubeParams(isEnabled = false, drive = 15f, bias = 50f, mix = 10f, tubeType = "12AX7"),
            limiter = LimiterParams(isEnabled = true, ceilingDb = -1.0f, releaseMs = 50f, truePeak = true)
        )
    )
}
