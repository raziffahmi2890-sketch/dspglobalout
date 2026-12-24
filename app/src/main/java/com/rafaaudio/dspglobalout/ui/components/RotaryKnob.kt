package com.rafaaudio.dspglobalout.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rafaaudio.dspglobalout.ui.theme.StudioBorderStrong
import com.rafaaudio.dspglobalout.ui.theme.StudioCardElevated
import com.rafaaudio.dspglobalout.ui.theme.StudioCyan
import com.rafaaudio.dspglobalout.ui.theme.StudioTextPrimary
import com.rafaaudio.dspglobalout.ui.theme.StudioTextSecondary
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun RotaryKnob(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 58.dp,
    accentColor: Color = StudioCyan,
    defaultValue: Float = valueRange.start,
    valueText: String = String.format(java.util.Locale.US, "%.1f", value)
) {
    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(1e-5f)
    val fraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)
    val latestValue by rememberUpdatedState(value)
    val latestOnChange by rememberUpdatedState(onValueChange)

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Canvas(
            modifier = Modifier
                .size(size)
                .pointerInput(valueRange, defaultValue) {
                    detectTapGestures(
                        onDoubleTap = { latestOnChange(defaultValue.coerceIn(valueRange.start, valueRange.endInclusive)) }
                    )
                }
                .pointerInput(valueRange) {
                    detectVerticalDragGestures { _, dragAmount ->
                        val delta = (-dragAmount / 180f) * span
                        latestOnChange((latestValue + delta).coerceIn(valueRange.start, valueRange.endInclusive))
                    }
                }
        ) {
            val strokePx = size.toPx() * 0.09f
            val inset = strokePx * 0.9f
            val arcSize = Size(this.size.width - inset * 2f, this.size.height - inset * 2f)
            val topLeft = Offset(inset, inset)
            val startAngle = 135f
            val sweepMax = 270f

            drawArc(
                color = StudioBorderStrong,
                startAngle = startAngle,
                sweepAngle = sweepMax,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )

            drawArc(
                color = accentColor,
                startAngle = startAngle,
                sweepAngle = sweepMax * fraction,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )

            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val dialRadius = this.size.minDimension * 0.34f
            drawCircle(color = StudioCardElevated, radius = dialRadius, center = center)
            drawCircle(color = StudioBorderStrong, radius = dialRadius, center = center, style = Stroke(1.5f))

            val angleRad = ((startAngle + sweepMax * fraction) * PI / 180.0)
            val startPt = Offset(
                center.x + (dialRadius * 0.30f * cos(angleRad)).toFloat(),
                center.y + (dialRadius * 0.30f * sin(angleRad)).toFloat()
            )
            val endPt = Offset(
                center.x + (dialRadius * 0.86f * cos(angleRad)).toFloat(),
                center.y + (dialRadius * 0.86f * sin(angleRad)).toFloat()
            )
            drawLine(
                color = accentColor,
                start = startPt,
                end = endPt,
                strokeWidth = 3f,
                cap = StrokeCap.Round
            )
        }
        Spacer(Modifier.height(3.dp))
        Text(
            text = valueText,
            style = MaterialTheme.typography.labelMedium,
            color = StudioTextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = StudioTextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
