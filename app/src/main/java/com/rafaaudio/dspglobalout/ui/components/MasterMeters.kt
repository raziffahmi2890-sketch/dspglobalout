package com.rafaaudio.dspglobalout.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.rafaaudio.dspglobalout.data.EqMath
import com.rafaaudio.dspglobalout.data.MeterLevels
import com.rafaaudio.dspglobalout.ui.theme.StudioAmber
import com.rafaaudio.dspglobalout.ui.theme.StudioCoral
import com.rafaaudio.dspglobalout.ui.theme.StudioCyan
import com.rafaaudio.dspglobalout.ui.theme.StudioEmerald
import com.rafaaudio.dspglobalout.ui.theme.StudioSurface
import com.rafaaudio.dspglobalout.ui.theme.StudioTextSecondary

@Composable
fun MasterMeters(
    meters: MeterLevels,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val peakDbL = EqMath.linearToDb(meters.peakL).coerceIn(-60f, 3f)
    val peakDbR = EqMath.linearToDb(meters.peakR).coerceIn(-60f, 3f)
    val normL = ((peakDbL + 60f) / 63f).coerceIn(0f, 1f)
    val normR = ((peakDbR + 60f) / 63f).coerceIn(0f, 1f)
    val grNorm = ((-meters.limiterGrDb) / 18f).coerceIn(0f, 1f)

    if (compact) {
        Column(modifier = modifier) {
            MeterBar(normL, heightDp = 6)
            Spacer(Modifier.height(3.dp))
            MeterBar(normR, heightDp = 6)
        }
        return
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("MASTER METERS", style = MaterialTheme.typography.labelSmall, color = StudioTextSecondary)
            Text(
                text = String.format(java.util.Locale.US, "LUFS %.1f | GR %.1f dB", meters.lufsApprox.coerceIn(-60f, 0f), meters.limiterGrDb),
                style = MaterialTheme.typography.labelSmall,
                color = StudioCyan
            )
        }

        MeterRow("L", normL, peakDbL)
        MeterRow("R", normR, peakDbR)

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("GR", style = MaterialTheme.typography.labelSmall, color = StudioAmber, modifier = Modifier.width(18.dp))
            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .height(8.dp)
            ) {
                drawRoundRect(color = StudioSurface, cornerRadius = CornerRadius(4f, 4f))
                val fillW = size.width * grNorm
                if (fillW > 1f) {
                    drawRoundRect(
                        color = StudioAmber,
                        topLeft = Offset(size.width - fillW, 0f),
                        size = Size(fillW, size.height),
                        cornerRadius = CornerRadius(4f, 4f)
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = String.format(java.util.Locale.US, "%5.1f", meters.limiterGrDb),
                style = MaterialTheme.typography.labelSmall,
                color = StudioAmber,
                modifier = Modifier.width(38.dp)
            )
        }
    }
}

@Composable
private fun MeterRow(channel: String, norm: Float, db: Float) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(channel, style = MaterialTheme.typography.labelSmall, color = StudioTextSecondary, modifier = Modifier.width(18.dp))
        MeterBar(norm, modifier = Modifier.weight(1f), heightDp = 10)
        Spacer(Modifier.width(8.dp))
        Text(
            text = String.format(java.util.Locale.US, "%5.1f", db),
            style = MaterialTheme.typography.labelSmall,
            color = if (db > -1f) StudioCoral else StudioEmerald,
            modifier = Modifier.width(38.dp)
        )
    }
}

@Composable
private fun MeterBar(fraction: Float, modifier: Modifier = Modifier, heightDp: Int = 10) {
    Canvas(modifier = modifier.height(heightDp.dp).fillMaxWidth()) {
        val segments = 24
        val gap = 2.dp.toPx()
        val segW = (size.width - gap * (segments - 1)) / segments
        val litCount = (fraction * segments).toInt()
        for (i in 0 until segments) {
            val segColor = when {
                i >= 21 -> StudioCoral
                i >= 17 -> StudioAmber
                else -> StudioEmerald
            }
            val color: Color = if (i < litCount) segColor else StudioSurface
            drawRoundRect(
                color = color,
                topLeft = Offset(i * (segW + gap), 0f),
                size = Size(segW.coerceAtLeast(1f), size.height),
                cornerRadius = CornerRadius(2f, 2f)
            )
        }
    }
}
