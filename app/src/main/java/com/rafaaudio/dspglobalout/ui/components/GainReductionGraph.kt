package com.rafaaudio.dspglobalout.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.max

@Composable
fun GainReductionGraph(
    thresholdDb: Float,   // e.g. -40 to 0
    ratio: Float,         // e.g. 1.0 to 20.0
    makeupGainDb: Float,  // e.g. 0 to 24
    currentInputDb: Float,// e.g. -60 to 0 for real-time dot
    modifier: Modifier = Modifier,
    title: String = "Dynamics Transfer Function & Knee"
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val surfaceVariant = MaterialTheme.colorScheme.surfaceVariant
    val outlineColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(8.dp)
    ) {
        if (title.isNotEmpty()) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val width = size.width
                val height = size.height

                // dB coordinate range: -60 dB to 0 dB
                val minDb = -60f
                val maxDb = 0f
                val dbSpan = maxDb - minDb

                fun dbToX(db: Float): Float {
                    val norm = (db - minDb) / dbSpan
                    return norm * width
                }

                fun dbToY(db: Float): Float {
                    val norm = (db - minDb) / dbSpan
                    // Invert Y because canvas 0 is top
                    return height - (norm * height)
                }

                // Draw Grid Lines every 15 dB (-60, -45, -30, -15, 0)
                val gridSteps = listOf(-60f, -45f, -30f, -15f, 0f)
                gridSteps.forEach { db ->
                    val x = dbToX(db)
                    val y = dbToY(db)
                    // Vertical grid
                    drawLine(
                        color = outlineColor,
                        start = Offset(x, 0f),
                        end = Offset(x, height),
                        strokeWidth = 1f
                    )
                    // Horizontal grid
                    drawLine(
                        color = outlineColor,
                        start = Offset(0f, y),
                        end = Offset(width, y),
                        strokeWidth = 1f
                    )
                }

                // 1:1 Reference diagonal line (Linearity line)
                drawLine(
                    color = outlineColor.copy(alpha = 0.6f),
                    start = Offset(0f, height),
                    end = Offset(width, 0f),
                    strokeWidth = 2f
                )

                // Transfer Function Path (Compression curve)
                val path = Path()
                val samples = 100
                for (i in 0..samples) {
                    val inDb = minDb + (i.toFloat() / samples) * dbSpan
                    // Compression logic:
                    // if inDb > thresholdDb, outDb = thresholdDb + (inDb - thresholdDb) / ratio
                    val outDbRaw = if (inDb > thresholdDb) {
                        thresholdDb + (inDb - thresholdDb) / ratio
                    } else {
                        inDb
                    }
                    val outDb = (outDbRaw + makeupGainDb).coerceIn(minDb, maxDb)

                    val x = dbToX(inDb)
                    val y = dbToY(outDb)

                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }

                // Draw Compression curve
                drawPath(
                    path = path,
                    color = primaryColor,
                    style = Stroke(width = 3f, cap = StrokeCap.Round)
                )

                // Draw Threshold Marker line vertical
                val threshX = dbToX(thresholdDb)
                drawLine(
                    color = secondaryColor.copy(alpha = 0.8f),
                    start = Offset(threshX, 0f),
                    end = Offset(threshX, height),
                    strokeWidth = 1.5f
                )

                // Real-time operating point dot
                val clampedInput = currentInputDb.coerceIn(minDb, maxDb)
                val activeOutDbRaw = if (clampedInput > thresholdDb) {
                    thresholdDb + (clampedInput - thresholdDb) / ratio
                } else {
                    clampedInput
                }
                val activeOutDb = (activeOutDbRaw + makeupGainDb).coerceIn(minDb, maxDb)
                val dotX = dbToX(clampedInput)
                val dotY = dbToY(activeOutDb)

                drawCircle(
                    color = Color.Red,
                    radius = 6f,
                    center = Offset(dotX, dotY)
                )
            }
        }
    }
}
