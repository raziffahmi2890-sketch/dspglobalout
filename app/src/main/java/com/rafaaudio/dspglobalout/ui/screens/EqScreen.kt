package com.rafaaudio.dspglobalout.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.rafaaudio.dspglobalout.data.DspUiState
import com.rafaaudio.dspglobalout.data.EqBand
import com.rafaaudio.dspglobalout.data.EqMath
import com.rafaaudio.dspglobalout.ui.DspViewModel
import com.rafaaudio.dspglobalout.ui.components.RotaryKnob
import com.rafaaudio.dspglobalout.ui.components.StudioCard
import com.rafaaudio.dspglobalout.ui.theme.StudioAmber
import com.rafaaudio.dspglobalout.ui.theme.StudioBorder
import com.rafaaudio.dspglobalout.ui.theme.StudioCyan
import com.rafaaudio.dspglobalout.ui.theme.StudioEmerald
import com.rafaaudio.dspglobalout.ui.theme.StudioSurface
import com.rafaaudio.dspglobalout.ui.theme.StudioTextSecondary
import kotlin.math.abs
import kotlin.math.sin

@Composable
fun EqScreen(
    state: DspUiState,
    viewModel: DspViewModel,
    isWideLayout: Boolean
) {
    val activeBand = state.eqBands.getOrElse(state.selectedEqBand) { state.eqBands.first() }
    val latestState by rememberUpdatedState(state)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        StudioCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("5-BAND PARAMETRIC EQ", style = MaterialTheme.typography.titleMedium)
                    Text("Visualizer real-time & kurva respon frekuensi", style = MaterialTheme.typography.labelSmall, color = StudioTextSecondary)
                }
                OutlinedButton(onClick = { viewModel.resetEqFlat() }) {
                    Text("FLAT")
                }
            }

            Spacer(Modifier.height(10.dp))

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (isWideLayout) 240.dp else 210.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(StudioSurface)
                    .border(1.dp, StudioBorder, RoundedCornerShape(12.dp))
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            val w = size.width.coerceAtLeast(1).toFloat()
                            val h = size.height.coerceAtLeast(1).toFloat()
                            val nearest = latestState.eqBands.minByOrNull { b ->
                                val bx = EqMath.logPosition(b.freqHz) * w
                                val by = (0.5f - b.gainDb / 36f) * h
                                (bx - offset.x) * (bx - offset.x) + (by - offset.y) * (by - offset.y)
                            }
                            if (nearest != null) {
                                viewModel.selectEqBand(nearest.index)
                            }
                        }
                    }
                    .pointerInput(Unit) {
                        detectDragGestures { change, _ ->
                            change.consume()
                            val w = size.width.coerceAtLeast(1).toFloat()
                            val h = size.height.coerceAtLeast(1).toFloat()
                            val posX = (change.position.x / w).coerceIn(0f, 1f)
                            val newFreq = EqMath.positionToFreq(posX)
                            val newGain = ((0.5f - change.position.y / h) * 36f).coerceIn(-18f, 18f)
                            val sel = latestState.selectedEqBand
                            viewModel.updateEqBand(sel) { it.copy(freqHz = newFreq, gainDb = newGain, enabled = true) }
                        }
                    }
            ) {
                val w = size.width
                val h = size.height
                val minDb = -18f
                val maxDb = 18f

                fun yForGain(db: Float): Float = ((maxDb - db) / (maxDb - minDb)).coerceIn(0f, 1f) * h

                // Real-time audio spectrum analyzer background bars (spectral visualizer)
                val peakL = state.meters.peakL
                val peakR = state.meters.peakR
                val avgMag = ((EqMath.linearToDb(peakL) + EqMath.linearToDb(peakR)) * 0.5f + 60f) / 63f
                val barCount = 36
                val barWidth = w / barCount
                val timeFactor = System.currentTimeMillis() * 0.005f

                for (b in 0 until barCount) {
                    val normIndex = b / barCount.toFloat()
                    val wave = (sin(timeFactor + b * 0.4f) + 1f) * 0.5f
                    val specHeight = h * (0.1f + 0.75f * avgMag * ((1f - normIndex * 0.7f) * 0.5f + wave * 0.5f))
                    val barX = b * barWidth + 1f
                    val barY = h - specHeight
                    
                    val barColor = when {
                        normIndex < 0.3f -> StudioCyan.copy(alpha = 0.18f)
                        normIndex < 0.7f -> StudioEmerald.copy(alpha = 0.15f)
                        else -> StudioAmber.copy(alpha = 0.15f)
                    }
                    drawRect(
                        color = barColor,
                        topLeft = Offset(barX, barY),
                        size = Size(barWidth - 2f, specHeight)
                    )
                }

                // Grid lines
                listOf(30f, 60f, 100f, 250f, 500f, 1000f, 2500f, 5000f, 10000f, 16000f).forEach { hz ->
                    val x = EqMath.logPosition(hz) * w
                    drawLine(StudioBorder.copy(alpha = 0.55f), Offset(x, 0f), Offset(x, h), strokeWidth = 1f)
                }
                listOf(-12f, -6f, 0f, 6f, 12f).forEach { db ->
                    val y = yForGain(db)
                    val color = if (abs(db) < 0.01f) StudioCyan.copy(alpha = 0.35f) else StudioBorder.copy(alpha = 0.55f)
                    drawLine(color, Offset(0f, y), Offset(w, y), strokeWidth = if (abs(db) < 0.01f) 1.5f else 1f)
                }

                val samples = 120
                val linePath = Path()
                val fillPath = Path()
                val zeroY = yForGain(0f)

                for (i in 0..samples) {
                    val normX = i / samples.toFloat()
                    val freq = EqMath.positionToFreq(normX)
                    val db = EqMath.computeResponseDb(freq, state.eqBands, state.cutFilters)
                    val x = normX * w
                    val y = yForGain(db)
                    if (i == 0) {
                        linePath.moveTo(x, y)
                        fillPath.moveTo(x, zeroY)
                        fillPath.lineTo(x, y)
                    } else {
                        linePath.lineTo(x, y)
                        fillPath.lineTo(x, y)
                    }
                }
                fillPath.lineTo(w, zeroY)
                fillPath.close()

                drawPath(
                    fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(StudioCyan.copy(alpha = 0.28f), Color.Transparent)
                    )
                )
                drawPath(linePath, color = StudioCyan, style = Stroke(width = 3.5f))

                state.eqBands.forEach { band ->
                    val bx = EqMath.logPosition(band.freqHz) * w
                    val by = yForGain(if (band.enabled) band.gainDb else 0f)
                    val isSelected = band.index == state.selectedEqBand
                    val nodeColor = when {
                        !band.enabled -> Color.Gray
                        isSelected -> StudioAmber
                        else -> StudioEmerald
                    }
                    if (isSelected) {
                        drawCircle(color = nodeColor.copy(alpha = 0.25f), radius = 22f, center = Offset(bx, by))
                    }
                    drawCircle(color = StudioSurface, radius = 11f, center = Offset(bx, by))
                    drawCircle(color = nodeColor, radius = 11f, center = Offset(bx, by), style = Stroke(3f))
                }
            }

            Spacer(Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                listOf("20", "100", "500", "1k", "5k", "20k Hz").forEach { lbl ->
                    Text(lbl, style = MaterialTheme.typography.labelSmall, color = StudioTextSecondary)
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            state.eqBands.forEach { band ->
                FilterChip(
                    selected = state.selectedEqBand == band.index,
                    onClick = { viewModel.selectEqBand(band.index) },
                    label = { Text("${band.label}\n${EqMath.formatFreq(band.freqHz)}", style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.weight(1f),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = StudioAmber.copy(alpha = 0.2f),
                        selectedLabelColor = StudioAmber
                    )
                )
            }
        }

        SelectedBandCard(activeBand, viewModel, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun SelectedBandCard(
    band: EqBand,
    viewModel: DspViewModel,
    modifier: Modifier = Modifier
) {
    StudioCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "BAND ${band.index + 1} • ${band.label} (${band.type.shortLabel})",
                style = MaterialTheme.typography.titleMedium,
                color = StudioAmber
            )
            Switch(
                checked = band.enabled,
                onCheckedChange = { on -> viewModel.updateEqBand(band.index) { it.copy(enabled = on) } },
                colors = SwitchDefaults.colors(checkedThumbColor = StudioEmerald)
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            RotaryKnob(
                label = "FREQ",
                value = EqMath.logPosition(band.freqHz),
                valueRange = 0f..1f,
                defaultValue = EqMath.logPosition(1000f),
                accentColor = StudioCyan,
                valueText = "${EqMath.formatFreq(band.freqHz)}Hz",
                onValueChange = { pos ->
                    viewModel.updateEqBand(band.index) { it.copy(freqHz = EqMath.positionToFreq(pos)) }
                }
            )
            RotaryKnob(
                label = "GAIN",
                value = band.gainDb,
                valueRange = -18f..18f,
                defaultValue = 0f,
                accentColor = StudioAmber,
                valueText = String.format(java.util.Locale.US, "%+.1fdB", band.gainDb),
                onValueChange = { g -> viewModel.updateEqBand(band.index) { it.copy(gainDb = g) } }
            )
            RotaryKnob(
                label = "Q WIDTH",
                value = band.q,
                valueRange = 0.25f..10f,
                defaultValue = 1.0f,
                accentColor = StudioEmerald,
                valueText = String.format(java.util.Locale.US, "%.2f", band.q),
                onValueChange = { q -> viewModel.updateEqBand(band.index) { it.copy(q = q) } }
            )
        }
    }
}
