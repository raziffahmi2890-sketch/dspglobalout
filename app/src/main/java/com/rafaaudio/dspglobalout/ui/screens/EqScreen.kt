package com.rafaaudio.dspglobalout.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.rafaaudio.dspglobalout.data.DspUiState
import com.rafaaudio.dspglobalout.ui.components.ModuleCard
import com.rafaaudio.dspglobalout.ui.components.RotaryKnob

@Composable
fun EqScreen(
    uiState: DspUiState,
    onToggleEq: (Boolean) -> Unit,
    onUpdateEqBand: (Int, Float?, Float?, Float?) -> Unit,
    onUpdateEqCuts: (Float?, Float?) -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    val eq = uiState.eq

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Parametric EQ Response Curve Canvas
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Text(
                    text = "5-Band Parametric Frequency Response",
                    style = MaterialTheme.typography.titleSmall
                )
                Spacer(modifier = Modifier.height(12.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp)
                ) {
                    val primaryColor = MaterialTheme.colorScheme.primary
                    val outlineColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)

                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val width = size.width
                        val height = size.height
                        val centerY = height / 2f

                        // Grid lines
                        for (i in 1..3) {
                            val y = (height / 4f) * i
                            drawLine(
                                color = outlineColor,
                                start = Offset(0f, y),
                                end = Offset(width, y),
                                strokeWidth = 1f
                            )
                        }

                        // Center 0 dB line
                        drawLine(
                            color = outlineColor.copy(alpha = 0.7f),
                            start = Offset(0f, centerY),
                            end = Offset(width, centerY),
                            strokeWidth = 1.5f
                        )

                        // Composite response curve
                        val path = Path()
                        val steps = 150
                        for (i in 0..steps) {
                            val x = (i.toFloat() / steps) * width
                            // Simulate aggregate gain contribution from bands
                            var aggregateGain = 0f
                            eq.bands.forEach { band ->
                                val bandNormX = (Math.log10(band.frequencyHz.toDouble() / 20.0) / Math.log10(20000.0 / 20.0)).toFloat()
                                val distance = (i.toFloat() / steps) - bandNormX
                                aggregateGain += (band.gainDb * kotlin.math.exp(- (distance * distance) * 15f * band.qFactor)).toFloat()
                            }

                            // Map gain (-15 to +15 dB) to Y
                            val normalizedGain = (aggregateGain.coerceIn(-15f, 15f) + 15f) / 30f
                            val y = height - (normalizedGain * height)

                            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                        }

                        drawPath(
                            path = path,
                            color = primaryColor,
                            style = Stroke(width = 3f, cap = StrokeCap.Round)
                        )
                    }
                }
            }
        }

        // Module Card for EQ Control
        ModuleCard(
            title = "Master 5-Band Equalizer",
            subtitle = "Surgical Parametric EQ with Low/High Cuts",
            isEnabled = eq.isEnabled,
            onToggle = onToggleEq
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                eq.bands.forEach { band ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = "Band ${band.id}",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "${band.frequencyHz.toInt()} Hz",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            RotaryKnob(
                                value = band.gainDb,
                                onValueChange = { newVal ->
                                    onUpdateEqBand(band.id, null, newVal, null)
                                    newVal
                                },
                                valueRange = -15f..15f,
                                label = "Gain",
                                unit = "dB",
                                size = 52.dp
                            )

                            RotaryKnob(
                                value = band.qFactor,
                                onValueChange = { newVal ->
                                    onUpdateEqBand(band.id, null, null, newVal)
                                    newVal
                                },
                                valueRange = 0.5f..10.0f,
                                label = "Q",
                                unit = "",
                                size = 52.dp
                            )
                        }
                    }
                }
            }
        }
    }
}
