package com.rafaaudio.dspglobalout.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.rafaaudio.dspglobalout.data.CompressorBand
import com.rafaaudio.dspglobalout.data.EqMath
import com.rafaaudio.dspglobalout.ui.theme.StudioAmber
import com.rafaaudio.dspglobalout.ui.theme.StudioBorder
import com.rafaaudio.dspglobalout.ui.theme.StudioCyan
import com.rafaaudio.dspglobalout.ui.theme.StudioSurface

@Composable
fun DynamicsCurve(
    band: CompressorBand,
    grDb: Float,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(StudioSurface)
            .border(1.dp, StudioBorder, RoundedCornerShape(10.dp))
    ) {
        val w = size.width
        val h = size.height
        val minDb = -60f
        val maxDb = 0f
        val range = maxDb - minDb

        fun xForDb(db: Float) = ((db - minDb) / range).coerceIn(0f, 1f) * w
        fun yForDb(db: Float) = h - ((db - minDb) / range).coerceIn(0f, 1f) * h

        listOf(-48f, -36f, -24f, -12f).forEach { db ->
            val x = xForDb(db)
            val y = yForDb(db)
            drawLine(StudioBorder.copy(alpha = 0.65f), Offset(x, 0f), Offset(x, h), strokeWidth = 1f)
            drawLine(StudioBorder.copy(alpha = 0.65f), Offset(0f, y), Offset(w, y), strokeWidth = 1f)
        }

        drawLine(
            color = Color.White.copy(alpha = 0.25f),
            start = Offset(0f, h),
            end = Offset(w, 0f),
            strokeWidth = 1.5f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))
        )

        val tx = xForDb(band.thresholdDb)
        drawLine(
            color = StudioAmber.copy(alpha = 0.45f),
            start = Offset(tx, 0f),
            end = Offset(tx, h),
            strokeWidth = 1.5f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f))
        )

        val path = Path()
        val steps = 80
        for (i in 0..steps) {
            val inDb = minDb + (i / steps.toFloat()) * range
            val outDb = if (band.enabled) {
                EqMath.compressorOutputDb(inDb, band.thresholdDb, band.ratio, band.kneeDb, band.makeupDb)
            } else inDb
            val px = xForDb(inDb)
            val py = yForDb(outDb)
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        drawPath(path, color = if (band.enabled) StudioCyan else Color.Gray, style = Stroke(width = 3.5f))

        val ty = yForDb(
            if (band.enabled) EqMath.compressorOutputDb(band.thresholdDb, band.thresholdDb, band.ratio, band.kneeDb, band.makeupDb)
            else band.thresholdDb
        )
        drawCircle(color = StudioAmber, radius = 6f, center = Offset(tx, ty))

        if (grDb < -0.2f && band.enabled) {
            val activeIn = (band.thresholdDb + (-grDb) * 1.4f).coerceIn(minDb, maxDb)
            val activeOut = EqMath.compressorOutputDb(activeIn, band.thresholdDb, band.ratio, band.kneeDb, band.makeupDb)
            drawCircle(color = StudioAmber.copy(alpha = 0.4f), radius = 12f, center = Offset(xForDb(activeIn), yForDb(activeOut)))
            drawCircle(color = StudioAmber, radius = 5f, center = Offset(xForDb(activeIn), yForDb(activeOut)))
        }
    }
}
