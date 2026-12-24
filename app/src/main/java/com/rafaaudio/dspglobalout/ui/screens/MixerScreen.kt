package com.rafaaudio.dspglobalout.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rafaaudio.dspglobalout.data.DspUiState
import com.rafaaudio.dspglobalout.ui.components.ModuleCard
import com.rafaaudio.dspglobalout.ui.components.RotaryKnob

@Composable
fun MixerScreen(
    uiState: DspUiState,
    onToggleImager: (Boolean) -> Unit,
    onToggleTube: (Boolean) -> Unit,
    onToggleLimiter: (Boolean) -> Unit,
    onUpdateImager: (Float?, Float?, Float?) -> Unit,
    onUpdateTube: (Float?, Float?, Float?, String?) -> Unit,
    onUpdateLimiter: (Float?, Float?, Boolean?) -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Advanced DSP Modules & Imager",
            style = MaterialTheme.typography.titleMedium
        )

        // Stereo Imager Module
        ModuleCard(
            title = "Stereo Imager & Widener",
            subtitle = "Multiband width & bass mono crossover",
            isEnabled = uiState.imager.isEnabled,
            onToggle = onToggleImager
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                RotaryKnob(
                    value = uiState.imager.widthPercent,
                    onValueChange = { newVal ->
                        onUpdateImager(newVal, null, null)
                        newVal
                    },
                    valueRange = 0f..200f,
                    label = "Width",
                    unit = "%"
                )
                RotaryKnob(
                    value = uiState.imager.bassCrossoverHz,
                    onValueChange = { newVal ->
                        onUpdateImager(null, newVal, null)
                        newVal
                    },
                    valueRange = 50f..300f,
                    label = "X-Over",
                    unit = "Hz"
                )
                RotaryKnob(
                    value = uiState.imager.bassWidthPercent,
                    onValueChange = { newVal ->
                        onUpdateImager(null, null, newVal)
                        newVal
                    },
                    valueRange = 0f..100f,
                    label = "Bass Width",
                    unit = "%"
                )
            }
        }

        // Tube Saturation Module
        ModuleCard(
            title = "Warm Tube Saturation",
            subtitle = "Harmonic color & tape warmth simulation",
            isEnabled = uiState.tube.isEnabled,
            onToggle = onToggleTube
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                RotaryKnob(
                    value = uiState.tube.drive,
                    onValueChange = { newVal ->
                        onUpdateTube(newVal, null, null, null)
                        newVal
                    },
                    valueRange = 0f..100f,
                    label = "Drive",
                    unit = "%"
                )
                RotaryKnob(
                    value = uiState.tube.bias,
                    onValueChange = { newVal ->
                        onUpdateTube(null, newVal, null, null)
                        newVal
                    },
                    valueRange = 0f..100f,
                    label = "Bias",
                    unit = "%"
                )
                RotaryKnob(
                    value = uiState.tube.mix,
                    onValueChange = { newVal ->
                        onUpdateTube(null, null, newVal, null)
                        newVal
                    },
                    valueRange = 0f..100f,
                    label = "Wet Mix",
                    unit = "%"
                )
            }
        }

        // Brickwall Limiter Module
        ModuleCard(
            title = "Brickwall True-Peak Limiter",
            subtitle = "Inter-sample peak protection & brickwall ceiling",
            isEnabled = uiState.limiter.isEnabled,
            onToggle = onToggleLimiter
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                RotaryKnob(
                    value = uiState.limiter.ceilingDb,
                    onValueChange = { newVal ->
                        onUpdateLimiter(newVal, null, null)
                        newVal
                    },
                    valueRange = -6.0f..0.0f,
                    label = "Ceiling",
                    unit = "dB"
                )
                RotaryKnob(
                    value = uiState.limiter.releaseMs,
                    onValueChange = { newVal ->
                        onUpdateLimiter(null, newVal, null)
                        newVal
                    },
                    valueRange = 5f..500f,
                    label = "Release",
                    unit = "ms"
                )
            }
        }
    }
}
