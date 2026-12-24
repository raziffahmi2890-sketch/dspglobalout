package com.rafaaudio.dspglobalout.data

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

data class StereoGains(val left: Float, val right: Float)

fun calculateStereoGains(
    trackGainDb: Float,
    trackPan: Float,
    masterGainDb: Float,
    masterBalance: Float,
    muted: Boolean
): StereoGains {
    if (muted || trackGainDb <= -59.5f) return StereoGains(0f, 0f)

    val pan = (trackPan + masterBalance).coerceIn(-1f, 1f)
    val angle = (pan + 1f) * (PI / 4.0)
    val gain = 10.0.pow((trackGainDb + masterGainDb).coerceAtMost(0f) / 20.0)
    return StereoGains(
        left = (gain * cos(angle)).toFloat().coerceIn(0f, 1f),
        right = (gain * sin(angle)).toFloat().coerceIn(0f, 1f)
    )
}
