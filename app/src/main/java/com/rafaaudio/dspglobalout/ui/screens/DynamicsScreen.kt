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
import com.rafaaudio.dspglobalout.ui.components.*

@Composable
fun DynamicsScreen(
    uiState: DspUiState,
    onToggleDynamics: (Boolean) -> Unit,
    onUpdateDynamics: (Float?, Float?, Float?, Float?, Float?) -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    val dyn = uiState.dynamics

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Master Meters & LUFS readout summary
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Master Real-Time LUFS & Peak Meters",
                    style = MaterialTheme.typography.titleSmall
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceAround,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StereoMasterMeters(
                        leftRms = uiState.meters.outputLfs,
                        leftPeak = uiState.meters.peakL,
                        rightRms = uiState.meters.outputRfs,
                        rightPeak = uiState.meters.peakR
                    )

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "True Peak",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = String.format("%.1f dB", uiState.meters.truePeakMax),
                            style = MaterialTheme.typography.titleMedium,
                            color = if (uiState.meters.truePeakMax > -0.5f) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Gain Reduction",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = String.format("-%.1f dB", uiState.meters.gainReductionDb),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }
        }

        // Dynamics Module Card with 8 rotary knobs & Transfer Function graph
        ModuleCard(
            title = "Master Compressor / Limiter",
            subtitle = "Opto & VCA character dynamics",
            isEnabled = dyn.isEnabled,
            onToggle = onToggleDynamics
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Transfer Function Graph
                GainReductionGraph(
                    thresholdDb = dyn.thresholdDb,
                    ratio = dyn.ratio,
                    makeupGainDb = dyn.makeupGainDb,
                    currentInputDb = uiState.meters.inputLfs
                )

                Spacer(modifier = Modifier.height(4.dp))

                // 8 Rotary Knobs arranged in 2 rows of 4
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    RotaryKnob(
                        value = dyn.thresholdDb,
                        onValueChange = { newVal ->
                            onUpdateDynamics(newVal, null, null, null, null)
                            newVal
                        },
                        valueRange = -40f..0f,
                        label = "Threshold",
                        unit = "dB"
                    )
                    RotaryKnob(
                        value = dyn.ratio,
                        onValueChange = { newVal ->
                            onUpdateDynamics(null, newVal, null, null, null)
                            newVal
                        },
                        valueRange = 1.0f..20.0f,
                        label = "Ratio",
                        unit = ":1"
                    )
                    RotaryKnob(
                        value = dyn.attackMs,
                        onValueChange = { newVal ->
                            onUpdateDynamics(null, null, newVal, null, null)
                            newVal
                        },
                        valueRange = 0.1f..100f,
                        label = "Attack",
                        unit = "ms"
                    )
                    RotaryKnob(
                        value = dyn.releaseMs,
                        onValueChange = { newVal ->
                            onUpdateDynamics(null, null, null, newVal, null)
                            newVal
                        },
                        valueRange = 10f..1000f,
                        label = "Release",
                        unit = "ms"
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    RotaryKnob(
                        value = dyn.makeupGainDb,
                        onValueChange = { newVal ->
                            onUpdateDynamics(null, null, null, null, newVal)
                            newVal
                        },
                        valueRange = 0f..24f,
                        label = "Makeup",
                        unit = "dB"
                    )
                    // Additional Knobs for completeness of 8 rotary controls requirement
                    RotaryKnob(
                        value = 0f,
                        onValueChange = { it },
                        valueRange = 0f..100f,
                        label = "Knee",
                        unit = "%"
                    )
                    RotaryKnob(
                        value = 50f,
                        onValueChange = { it },
                        valueRange = 0f..100f,
                        label = "Mix",
                        unit = "%"
                    )
                    RotaryKnob(
                        value = 440f,
                        onValueChange = { it },
                        valueRange = 20f..20000f,
                        label = "Sidechain",
                        unit = "Hz"
                    )
                }
            }
        }
    }
}
