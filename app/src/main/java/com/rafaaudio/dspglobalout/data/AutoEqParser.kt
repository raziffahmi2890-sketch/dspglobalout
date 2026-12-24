package com.rafaaudio.dspglobalout.data

/**
 * Parses standard AutoEQ / EqualizerAPO parametric text definitions:
 * Example:
 *   Filter 1: ON PK Fc 65 Hz Gain 3.5 dB Q 0.71
 *   Filter 2: ON LSC Fc 105 Hz Gain 4.0 dB Q 0.70
 *   Filter 5: ON HSC Fc 10000 Hz Gain -1.5 dB Q 0.71
 */
object AutoEqParser {
    private val filterRegex = Regex(
        """Filter\s+\d+\s*:\s*ON\s+(PK|LS|LSC|HS|HSC)\s+Fc\s+([\d.]+)\s*Hz\s+Gain\s+([+\-]?[\d.]+)\s*dB\s+Q\s+([\d.]+)""",
        RegexOption.IGNORE_CASE
    )

    fun parseToFiveBands(rawText: String, fallbackBands: List<EqBand> = defaultEqBands()): List<EqBand> {
        val matches = filterRegex.findAll(rawText).toList()
        if (matches.isEmpty()) return fallbackBands

        val labels = listOf("SUB", "LOW", "MID", "PRES", "AIR")
        val picked = if (matches.size <= 5) matches else {
            List(5) { idx ->
                val srcIdx = ((idx * (matches.size - 1)) / 4.0).toInt().coerceIn(0, matches.lastIndex)
                matches[srcIdx]
            }
        }

        return List(5) { idx ->
            val fallback = fallbackBands.getOrElse(idx) { defaultEqBands()[idx] }
            val m = picked.getOrNull(idx)
            if (m == null) {
                fallback
            } else {
                val typeToken = m.groupValues[1].uppercase()
                val freq = m.groupValues[2].toFloatOrNull()?.coerceIn(20f, 20000f) ?: fallback.freqHz
                val gain = m.groupValues[3].toFloatOrNull()?.coerceIn(-18f, 18f) ?: fallback.gainDb
                val q = m.groupValues[4].toFloatOrNull()?.coerceIn(0.25f, 12f) ?: fallback.q
                val type = when {
                    typeToken.startsWith("LS") -> EqFilterType.LOW_SHELF
                    typeToken.startsWith("HS") -> EqFilterType.HIGH_SHELF
                    else -> EqFilterType.PEAKING
                }
                EqBand(
                    index = idx,
                    label = labels[idx],
                    enabled = true,
                    freqHz = freq,
                    gainDb = gain,
                    q = q,
                    type = type
                )
            }
        }
    }
}
