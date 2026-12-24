package com.rafaaudio.dspglobalout.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.rafaaudio.dspglobalout.data.EqMath
import com.rafaaudio.dspglobalout.data.MeterLevels
import com.rafaaudio.dspglobalout.ui.theme.StudioAmber
import com.rafaaudio.dspglobalout.ui.theme.StudioBorder
import com.rafaaudio.dspglobalout.ui.theme.StudioCoral
import com.rafaaudio.dspglobalout.ui.theme.StudioCyan
import com.rafaaudio.dspglobalout.ui.theme.StudioEmerald
import com.rafaaudio.dspglobalout.ui.theme.StudioSurface
import com.rafaaudio.dspglobalout.ui.theme.StudioTextPrimary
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
        Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            VerticalCompactBar(normL)
            VerticalCompactBar(normR)
        }
        return
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("REAL-TIME MASTER OUTPUT METERS", style = MaterialTheme.typography.titleMedium, color = StudioTextPrimary)
                Text("Live L/R Peaks, RMS, LUFS & Limiter GR", style = MaterialTheme.typography.labelSmall, color = StudioCyan)
            }
            Text(
                text = String.format(java.util.Locale.US, "LUFS: %.1f dB", meters.lufsApprox.coerceIn(-60f, 0f)),
                style = MaterialTheme.typography.titleSmall,
                color = StudioAmber
            )
        }

        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(StudioSurface)
                .border(1.dp, StudioBorder, RoundedCornerShape(12.dp))
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            VerticalMeterColumn("LEFT (L)", normL, peakDbL)
            VerticalMeterColumn("RIGHT (R)", normR, peakDbR)
            VerticalMeterColumn("LIMITER GR", grNorm, meters.limiterGrDb, isGr = true)
        }
    }
}

@Composable
private fun VerticalCompactBar(fraction: Float) {
    Canvas(modifier = Modifier.width(6.dp).fillMaxHeight()) {
        val segments = 16
        val gap = 1f
        val totalH = size.height
        val segH = (totalH - gap * (segments - 1)) / segments
        val litCount = (fraction * segments).toInt()
        for (i in 0 until segments) {
            val indexFromTop = segments - 1 - i
            val segColor = when {
                indexFromTop >= 13 -> StudioCoral
                indexFromTop >= 10 -> StudioAmber
                else -> StudioEmerald
            }
            val color: Color = if (indexFromTop < litCount) segColor else StudioSurface
            val y = i * (segH + gap)
            drawRoundRect(
                color = color,
                topLeft = Offset(0f, y),
                size = Size(size.width, segH.coerceAtLeast(1f)),
                cornerRadius = CornerRadius(1f, 1f)
            )
        }
    }
}

@Composable
private fun VerticalMeterColumn(label: String, fraction: Float, dbValue: Float, isGr: Boolean = false) {
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .width(80.dp)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = StudioTextSecondary)

        Box(
            modifier = Modifier
                .weight(1f)
                .width(28.dp)
                .padding(vertical = 6.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(StudioSurface)
                .border(1.dp, StudioBorder, RoundedCornerShape(6.dp))
        ) {
            VerticalSegmentedBar(fraction = fraction, isGr = isGr, modifier = Modifier.fillMaxSize())
        }

        Text(
            text = String.format(java.util.Locale.US, "%.1f", dbValue) + "dB",
            style = MaterialTheme.typography.labelSmall,
            color = if (!isGr && dbValue > -1f) StudioCoral else if (isGr) StudioAmber else StudioEmerald
        )
    }
}

@Composable
private fun VerticalSegmentedBar(fraction: Float, isGr: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val segments = 32
        val gap = 2.dp.toPx()
        val totalH = size.height
        val segH = (totalH - gap * (segments - 1)) / segments
        val litCount = (fraction * segments).toInt()
        for (i in 0 until segments) {
            val indexFromTop = segments - 1 - i
            val segColor = when {
                isGr -> StudioAmber
                indexFromTop >= 26 -> StudioCoral
                indexFromTop >= 20 -> StudioAmber
                else -> StudioEmerald
            }
            val color: Color = if (indexFromTop < litCount) segColor else StudioSurface
            val y = i * (segH + gap)
            drawRoundRect(
                color = color,
                topLeft = Offset(2f, y),
                size = Size(size.width - 4f, segH.coerceAtLeast(1f)),
                cornerRadius = CornerRadius(2f, 2f)
            )
        }
    }
}
