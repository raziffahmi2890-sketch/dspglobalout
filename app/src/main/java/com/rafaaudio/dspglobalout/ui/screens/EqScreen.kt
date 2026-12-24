package com.rafaaudio.dspglobalout.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.rafaaudio.dspglobalout.data.DspUiState
import com.rafaaudio.dspglobalout.data.EqBand
import com.rafaaudio.dspglobalout.data.EqFilterType
import com.rafaaudio.dspglobalout.data.EqParams
import com.rafaaudio.dspglobalout.ui.components.ModuleCard
import com.rafaaudio.dspglobalout.ui.components.RotaryKnob
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.tanh

@Composable
fun EqScreen(
    uiState: DspUiState,
    onToggleEq: (Boolean) -> Unit,
    onUpdateEqBand: (EqBand) -> Unit,
    onUpdateEqParams: (EqParams) -> Unit,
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
        Text(
            text = "5-band parametric EQ: Low Shelf, Bell/Peak, High Shelf, plus independent low-cut and high-cut filters. This EQ is currently stored as configuration and is not applied to Mixer tracks.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        EqResponseCard(eq = eq)

        ModuleCard(
            title = "5-Band Parametric EQ",
            subtitle = "Each band: filter type, frequency, gain, Q, and enable",
            isEnabled = eq.isEnabled,
            onToggle = onToggleEq
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                eq.bands.forEach { band ->
                    EqBandCard(
                        band = band,
                        moduleEnabled = eq.isEnabled,
                        onUpdate = onUpdateEqBand
                    )
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Cut filter modules", style = MaterialTheme.typography.titleSmall)
                Text(
                    "Low-cut (high-pass) and high-cut (low-pass) are independent filters.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                CutFilterModule(
                    name = "Low cut / HPF",
                    frequencyHz = eq.lowCutHz,
                    frequencyRange = 20f..200f,
                    isEnabled = eq.lowCutEnabled,
                    moduleEnabled = eq.isEnabled,
                    onToggle = { onUpdateEqParams(eq.copy(lowCutEnabled = it)) },
                    onFrequencyChange = { onUpdateEqParams(eq.copy(lowCutHz = it)) }
                )
                HorizontalDivider()
                CutFilterModule(
                    name = "High cut / LPF",
                    frequencyHz = eq.highCutHz,
                    frequencyRange = 5000f..20000f,
                    isEnabled = eq.highCutEnabled,
                    moduleEnabled = eq.isEnabled,
                    onToggle = { onUpdateEqParams(eq.copy(highCutEnabled = it)) },
                    onFrequencyChange = { onUpdateEqParams(eq.copy(highCutHz = it)) }
                )
                SlopeSelector(
                    slope = eq.cutSlopeDbPerOctave,
                    enabled = eq.isEnabled,
                    onSelect = { onUpdateEqParams(eq.copy(cutSlopeDbPerOctave = it)) }
                )
            }
        }
    }
}

@Composable
private fun EqResponseCard(eq: EqParams) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val outlineColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Text("Estimated EQ response", style = MaterialTheme.typography.titleSmall)
            Text(
                "Preview only; the current Mixer playback path does not apply this static EQ.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val width = size.width
                    val height = size.height
                    val centerY = height / 2f

                    for (i in 1..3) {
                        val y = (height / 4f) * i
                        drawLine(
                            color = outlineColor,
                            start = Offset(0f, y),
                            end = Offset(width, y),
                            strokeWidth = 1f
                        )
                    }
                    drawLine(
                        color = outlineColor.copy(alpha = 0.7f),
                        start = Offset(0f, centerY),
                        end = Offset(width, centerY),
                        strokeWidth = 1.5f
                    )

                    val path = Path()
                    val steps = 150
                    for (i in 0..steps) {
                        val normalizedFrequency = i.toFloat() / steps
                        val frequencyHz = 20.0 * 1000.0.pow(normalizedFrequency.toDouble())
                        var aggregateGain = 0f

                        if (eq.isEnabled) {
                            eq.bands.filter { it.isEnabled }.forEach { band ->
                                val bandPosition = logPosition(band.frequencyHz, 20f, 20000f)
                                val distance = normalizedFrequency - bandPosition
                                val bandGain = when (band.filterType) {
                                    EqFilterType.BELL ->
                                        band.gainDb * exp(
                                            (-distance * distance * 15f * band.qFactor).toDouble()
                                        ).toFloat()
                                    EqFilterType.LOW_SHELF -> {
                                        val lowShelfWeight =
                                            (1.0 + tanh(
                                                ((bandPosition - normalizedFrequency) * band.qFactor * 3f).toDouble()
                                            )) / 2.0
                                        band.gainDb * lowShelfWeight.toFloat()
                                    }
                                    EqFilterType.HIGH_SHELF -> {
                                        val highShelfWeight =
                                            (1.0 + tanh(
                                                ((normalizedFrequency - bandPosition) * band.qFactor * 3f).toDouble()
                                            )) / 2.0
                                        band.gainDb * highShelfWeight.toFloat()
                                    }
                                }
                                aggregateGain += bandGain
                            }

                            if (eq.lowCutEnabled && frequencyHz < eq.lowCutHz) {
                                aggregateGain -= (
                                    eq.cutSlopeDbPerOctave.toDouble() *
                                        ln(eq.lowCutHz.toDouble() / frequencyHz) / ln(2.0)
                                ).toFloat()
                            }
                            if (eq.highCutEnabled && frequencyHz > eq.highCutHz) {
                                aggregateGain -= (
                                    eq.cutSlopeDbPerOctave.toDouble() *
                                        ln(frequencyHz / eq.highCutHz.toDouble()) / ln(2.0)
                                ).toFloat()
                            }
                        }

                        val normalizedGain = (aggregateGain.coerceIn(-15f, 15f) + 15f) / 30f
                        val y = height - (normalizedGain * height)
                        val x = normalizedFrequency * width
                        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }

                    drawPath(
                        path = path,
                        color = primaryColor,
                        style = Stroke(width = 3f, cap = StrokeCap.Round)
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                listOf("20 Hz", "100 Hz", "1 kHz", "10 kHz", "20 kHz").forEach {
                    Text(it, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
private fun EqBandCard(
    band: EqBand,
    moduleEnabled: Boolean,
    onUpdate: (EqBand) -> Unit
) {
    var showFilterTypes by remember(band.id) { mutableStateOf(false) }
    val enabled = moduleEnabled && band.isEnabled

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
                Column(modifier = Modifier.weight(1f)) {
                    Text("Band ${band.id}", style = MaterialTheme.typography.titleSmall)
                    Box {
                        TextButton(
                            onClick = { showFilterTypes = true },
                            enabled = moduleEnabled
                        ) {
                            Text(band.filterType.label)
                        }
                        DropdownMenu(
                            expanded = showFilterTypes,
                            onDismissRequest = { showFilterTypes = false }
                        ) {
                            EqFilterType.entries.forEach { filterType ->
                                DropdownMenuItem(
                                    text = { Text(filterType.label) },
                                    onClick = {
                                        showFilterTypes = false
                                        onUpdate(band.copy(filterType = filterType))
                                    }
                                )
                            }
                        }
                    }
                }
                Switch(
                    checked = band.isEnabled,
                    onCheckedChange = { onUpdate(band.copy(isEnabled = it)) },
                    enabled = moduleEnabled
                )
            }

            Text(
                "Frequency: ${formatFrequency(band.frequencyHz)}",
                style = MaterialTheme.typography.labelMedium
            )
            LogFrequencySlider(
                frequencyHz = band.frequencyHz,
                frequencyRange = 20f..20000f,
                enabled = enabled,
                onFrequencyChange = { onUpdate(band.copy(frequencyHz = it)) }
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                RotaryKnob(
                    value = band.gainDb,
                    onValueChange = { onUpdate(band.copy(gainDb = it)); it },
                    valueRange = -15f..15f,
                    label = "Gain",
                    unit = "dB",
                    size = 52.dp,
                    enabled = enabled
                )
                RotaryKnob(
                    value = band.qFactor,
                    onValueChange = { onUpdate(band.copy(qFactor = it)); it },
                    valueRange = 0.5f..10f,
                    label = "Q",
                    size = 52.dp,
                    enabled = enabled
                )
            }
        }
    }
}

@Composable
private fun CutFilterModule(
    name: String,
    frequencyHz: Float,
    frequencyRange: ClosedFloatingPointRange<Float>,
    isEnabled: Boolean,
    moduleEnabled: Boolean,
    onToggle: (Boolean) -> Unit,
    onFrequencyChange: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(name, style = MaterialTheme.typography.titleSmall)
            Switch(
                checked = isEnabled,
                onCheckedChange = onToggle,
                enabled = moduleEnabled
            )
        }
        Text(
            "Cutoff: ${formatFrequency(frequencyHz)}",
            style = MaterialTheme.typography.labelMedium
        )
        LogFrequencySlider(
            frequencyHz = frequencyHz,
            frequencyRange = frequencyRange,
            enabled = moduleEnabled && isEnabled,
            onFrequencyChange = onFrequencyChange
        )
    }
}

@Composable
private fun SlopeSelector(
    slope: Float,
    enabled: Boolean,
    onSelect: (Float) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { expanded = true }, enabled = enabled) {
            Text("Cut slope: ${slope.toInt()} dB/oct")
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            listOf(12f, 24f, 36f, 48f).forEach { option ->
                DropdownMenuItem(
                    text = { Text("${option.toInt()} dB/oct") },
                    onClick = {
                        expanded = false
                        onSelect(option)
                    }
                )
            }
        }
    }
}

@Composable
private fun LogFrequencySlider(
    frequencyHz: Float,
    frequencyRange: ClosedFloatingPointRange<Float>,
    enabled: Boolean,
    onFrequencyChange: (Float) -> Unit
) {
    Slider(
        value = logPosition(frequencyHz, frequencyRange.start, frequencyRange.endInclusive),
        onValueChange = {
            onFrequencyChange(frequencyAtPosition(it, frequencyRange.start, frequencyRange.endInclusive))
        },
        valueRange = 0f..1f,
        enabled = enabled
    )
}

private fun logPosition(frequencyHz: Float, minimumHz: Float, maximumHz: Float): Float {
    val boundedFrequency = frequencyHz.coerceIn(minimumHz, maximumHz)
    val normalizedPosition = ln(boundedFrequency.toDouble() / minimumHz.toDouble()) /
    ln(maximumHz.toDouble() / minimumHz.toDouble())
    return normalizedPosition.toFloat().coerceIn(0f, 1f)
}

private fun frequencyAtPosition(position: Float, minimumHz: Float, maximumHz: Float): Float =
    (minimumHz.toDouble() *
        (maximumHz.toDouble() / minimumHz.toDouble()).pow(position.toDouble())).toFloat()

private fun formatFrequency(frequencyHz: Float): String =
    if (frequencyHz < 1000f) "${frequencyHz.toInt()} Hz" else "%.1f kHz".format(frequencyHz / 1000f)
