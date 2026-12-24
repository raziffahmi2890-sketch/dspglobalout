package com.rafaaudio.dspglobalout.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun RotaryKnob(
    value: Float,
    onValueChange: (Float) -> Float,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    modifier: Modifier = Modifier,
    label: String = "",
    unit: String = "",
    size: Dp = 64.dp,
    step: Float = 0f,
    enabled: Boolean = true,
    showValueReadout: Boolean = true
) {
    var dragTotalChange by remember { mutableStateOf(0f) }

    val coercedValue = value.coerceIn(valueRange)
    val fraction = (coercedValue - valueRange.start) / (valueRange.endInclusive - valueRange.start)
    
    // Rotation angle from -135 deg to +135 deg (total 270 degrees)
    val targetAngle = -135f + (fraction * 270f)
    
    val animatedAngle by animateFloatAsState(
        targetValue = targetAngle,
        animationSpec = tween(durationMillis = 50),
        label = "KnobRotation"
    )

    val primaryColor = MaterialTheme.colorScheme.primary
    val surfaceVariant = MaterialTheme.colorScheme.surfaceVariant
    val outlineColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
    val disabledAlpha = if (enabled) 1f else 0.38f

    Column(
        modifier = modifier
            .widthIn(min = 0.dp, max = maxOf(size, 80.dp))
            .fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (label.isNotEmpty()) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = disabledAlpha),
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(4.dp))
        }

        Box(
            modifier = Modifier
                .size(size)
                .then(
                    if (enabled) {
                        Modifier.pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = { dragTotalChange = 0f },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    // Vertical drag: dragging up increases value, dragging down decreases
                                    dragTotalChange -= dragAmount.y * 1.2f
                                    val span = valueRange.endInclusive - valueRange.start
                                    val deltaValue = (dragTotalChange / 150f) * span
                                    dragTotalChange = 0f

                                    val newValue = (value + deltaValue).coerceIn(valueRange)
                                    val finalValue = if (step > 0f) {
                                        (Math.round((newValue - valueRange.start) / step) * step + valueRange.start)
                                            .coerceIn(valueRange)
                                    } else {
                                        newValue
                                    }
                                    val accepted = onValueChange(finalValue)
                                    // if needed we can handle callback result
                                }
                            )
                        }
                    } else Modifier
                ),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeWidth = size.toPx() * 0.1f
                val canvasSize = size.toPx()
                val radius = (canvasSize - strokeWidth) / 2f
                val center = Offset(canvasSize / 2f, canvasSize / 2f)

                // Track background arc (-135 to +135 deg = 270 deg span)
                drawArc(
                    color = outlineColor,
                    startAngle = 135f,
                    sweepAngle = 270f,
                    useCenter = false,
                    topLeft = Offset(center.x - radius, center.y - radius),
                    size = Size(radius * 2f, radius * 2f),
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )

                // Active value arc
                val activeSweep = fraction * 270f
                if (activeSweep > 0f) {
                    drawArc(
                        brush = Brush.sweepGradient(
                            listOf(primaryColor.copy(alpha = 0.7f), primaryColor),
                            center = center
                        ),
                        startAngle = 135f,
                        sweepAngle = activeSweep,
                        useCenter = false,
                        topLeft = Offset(center.x - radius, center.y - radius),
                        size = Size(radius * 2f, radius * 2f),
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                }

                // Knob Inner Body
                val innerRadius = radius - strokeWidth * 0.8f
                drawCircle(
                    color = surfaceVariant.copy(alpha = disabledAlpha),
                    radius = innerRadius,
                    center = center
                )

                // Knob Indicator Tick Line
                val angleRad = Math.toRadians(animatedAngle.toDouble() - 90.0)
                val tickLength = innerRadius * 0.65f
                val startTick = Offset(
                    center.x + (innerRadius * 0.25f) * cos(angleRad).toFloat(),
                    center.y + (innerRadius * 0.25f) * sin(angleRad).toFloat()
                )
                val endTick = Offset(
                    center.x + tickLength * cos(angleRad).toFloat(),
                    center.y + tickLength * sin(angleRad).toFloat()
                )

                drawLine(
                    color = primaryColor.copy(alpha = disabledAlpha),
                    start = startTick,
                    end = endTick,
                    strokeWidth = strokeWidth * 0.35f,
                    cap = StrokeCap.Round
                )
            }
        }

        if (showValueReadout) {
            Spacer(modifier = Modifier.height(2.dp))
            val displayStr = if (kotlin.math.abs(coercedValue) >= 10f) {
                String.format("%.1f", coercedValue)
            } else {
                String.format("%.2f", coercedValue)
            }
            Text(
                text = "$displayStr $unit".trim(),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = disabledAlpha),
                maxLines = 1
            )
        }
    }
}
