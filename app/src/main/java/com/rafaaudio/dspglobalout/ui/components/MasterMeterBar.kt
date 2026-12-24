package com.rafaaudio.dspglobalout.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

@Composable
fun MasterMeterBar(
    rmsLevelDb: Float,   // e.g. -60 to 0 dB
    peakLevelDb: Float,  // e.g. -60 to 0 dB
    modifier: Modifier = Modifier,
    channelLabel: String = "L",
    height: Dp = 160.dp,
    width: Dp = 20.dp
) {
    // dB Range: -60 dB to +6 dB
    val minDb = -60f
    val maxDb = 6f
    val dbRange = maxDb - minDb

    val clampedRms = rmsLevelDb.coerceIn(minDb, maxDb)
    val clampedPeak = peakLevelDb.coerceIn(minDb, maxDb)

    val rmsFraction = ((clampedRms - minDb) / dbRange).coerceIn(0f, 1f)
    val peakFraction = ((clampedPeak - minDb) / dbRange).coerceIn(0f, 1f)

    val animatedRms = remember { Animatable(rmsFraction) }
    val animatedPeak = remember { Animatable(peakFraction) }

    LaunchedEffect(rmsFraction) {
        animatedRms.animateTo(rmsFraction, animationSpec = tween(durationMillis = 80))
    }
    LaunchedEffect(peakFraction) {
        animatedPeak.animateTo(peakFraction, animationSpec = tween(durationMillis = 50))
    }

    val trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
    val greenColor = Color(0xFF4CAF50)
    val yellowColor = Color(0xFFFFEB3B)
    val redColor = Color(0xFFF44336)
    val peakColor = Color(0xFFFFFFFF)

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = channelLabel,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(4.dp))

        Box(
            modifier = Modifier
                .width(width)
                .height(height)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val corner = CornerRadius(4f, 4f)

                // Background track
                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset.Zero,
                    size = size,
                    cornerRadius = corner
                )

                // Gradient brush for meters (-60dB at bottom to +6dB at top)
                val gradientBrush = Brush.verticalGradient(
                    colors = listOf(redColor, yellowColor, greenColor, greenColor),
                    startY = 0f,
                    endY = h
                )

                // RMS Fill Height
                val rmsHeight = h * animatedRms.value
                if (rmsHeight > 0f) {
                    drawRoundRect(
                        brush = gradientBrush,
                        topLeft = Offset(2f, h - rmsHeight),
                        size = Size(w - 4f, rmsHeight),
                        cornerRadius = corner
                    )
                }

                // Peak Indicator Line
                val peakY = h * (1f - animatedPeak.value)
                val peakHeight = 3f
                drawRect(
                    color = peakColor,
                    topLeft = Offset(0f, peakY.coerceIn(0f, h - peakHeight)),
                    size = Size(w, peakHeight)
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))
        val dbDisplay = if (peakLevelDb <= -59f) "-∞" else String.format("%.0f", peakLevelDb)
        Text(
            text = dbDisplay,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun StereoMasterMeters(
    leftRms: Float,
    leftPeak: Float,
    rightRms: Float,
    rightPeak: Float,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        MasterMeterBar(rmsLevelDb = leftRms, peakLevelDb = leftPeak, channelLabel = "L")
        MasterMeterBar(rmsLevelDb = rightRms, peakLevelDb = rightPeak, channelLabel = "R")
    }
}
