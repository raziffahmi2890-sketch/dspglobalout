package com.rafaaudio.dspglobalout.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rafaaudio.dspglobalout.data.DynamicEqBand
import com.rafaaudio.dspglobalout.data.DspUiState
import com.rafaaudio.dspglobalout.ui.components.ModuleCard
import com.rafaaudio.dspglobalout.ui.components.RotaryKnob

@Composable
fun DynamicsScreen(
    uiState: DspUiState,
    onToggleDynamics: (Boolean) -> Unit,
    onUpdateBand: (DynamicEqBand) -> Unit,
    modifier: Modifier = Modifier
) {
    val bands = uiState.dynamics.bands
    val scrollState = rememberScrollState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            "Four-band dynamic equalizer for imported tracks. Android device support is required; unsupported tracks continue playing dry and show a status message in the Mixer.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        ModuleCard(
            title = "Dynamic Equalizer",
            subtitle = "Per-band compression via Android DynamicsProcessing",
            isEnabled = uiState.dynamics.isEnabled,
            onToggle = onToggleDynamics
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                bands.forEachIndexed { index, band ->
                    DynamicEqBandCard(
                        band = band,
                        minCutoffHz = bands.getOrNull(index - 1)?.cutoffFrequencyHz?.plus(25f) ?: 60f,
                        maxCutoffHz = bands.getOrNull(index + 1)?.cutoffFrequencyHz?.minus(25f) ?: 20000f,
                        onUpdate = onUpdateBand
                    )
                }
            }
        }
    }
}

@Composable
private fun DynamicEqBandCard(
    band: DynamicEqBand,
    minCutoffHz: Float,
    maxCutoffHz: Float,
    onUpdate: (DynamicEqBand) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(band.name, style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Band ${band.id}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = band.isEnabled,
                    onCheckedChange = { onUpdate(band.copy(isEnabled = it)) }
                )
            }

            Text(
                "Upper cutoff: ${band.cutoffFrequencyHz.toInt()} Hz",
                style = MaterialTheme.typography.labelMedium
            )
            Slider(
                value = band.cutoffFrequencyHz,
                onValueChange = { onUpdate(band.copy(cutoffFrequencyHz = it)) },
                valueRange = minCutoffHz..maxCutoffHz,
                enabled = band.isEnabled
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                RotaryKnob(
                    value = band.thresholdDb,
                    onValueChange = { onUpdate(band.copy(thresholdDb = it)); it },
                    valueRange = -60f..0f,
                    label = "Threshold",
                    unit = "dB",
                    size = 56.dp,
                    enabled = band.isEnabled
                )
                RotaryKnob(
                    value = band.ratio,
                    onValueChange = { onUpdate(band.copy(ratio = it)); it },
                    valueRange = 1f..20f,
                    label = "Ratio",
                    unit = ":1",
                    size = 56.dp,
                    enabled = band.isEnabled
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                RotaryKnob(
                    value = band.attackMs,
                    onValueChange = { onUpdate(band.copy(attackMs = it)); it },
                    valueRange = 0.1f..1000f,
                    label = "Attack",
                    unit = "ms",
                    size = 56.dp,
                    enabled = band.isEnabled
                )
                RotaryKnob(
                    value = band.releaseMs,
                    onValueChange = { onUpdate(band.copy(releaseMs = it)); it },
                    valueRange = 10f..2000f,
                    label = "Release",
                    unit = "ms",
                    size = 56.dp,
                    enabled = band.isEnabled
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                RotaryKnob(
                    value = band.kneeDb,
                    onValueChange = { onUpdate(band.copy(kneeDb = it)); it },
                    valueRange = 0f..20f,
                    label = "Knee",
                    unit = "dB",
                    size = 56.dp,
                    enabled = band.isEnabled
                )
                RotaryKnob(
                    value = band.postGainDb,
                    onValueChange = { onUpdate(band.copy(postGainDb = it)); it },
                    valueRange = -24f..24f,
                    label = "Post gain",
                    unit = "dB",
                    size = 56.dp,
                    enabled = band.isEnabled
                )
            }
        }
    }
}
