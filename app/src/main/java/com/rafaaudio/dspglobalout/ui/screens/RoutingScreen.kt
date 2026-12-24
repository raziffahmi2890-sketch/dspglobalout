package com.rafaaudio.dspglobalout.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rafaaudio.dspglobalout.data.DspModuleId
import com.rafaaudio.dspglobalout.data.DspUiState
import com.rafaaudio.dspglobalout.data.LicenseManager
import com.rafaaudio.dspglobalout.ui.DspViewModel
import com.rafaaudio.dspglobalout.ui.components.StudioCard
import com.rafaaudio.dspglobalout.ui.theme.StudioAmber
import com.rafaaudio.dspglobalout.ui.theme.StudioBorder
import com.rafaaudio.dspglobalout.ui.theme.StudioCyan
import com.rafaaudio.dspglobalout.ui.theme.StudioEmerald
import com.rafaaudio.dspglobalout.ui.theme.StudioTextPrimary
import com.rafaaudio.dspglobalout.ui.theme.StudioTextSecondary

@Composable
fun RoutingScreen(
    state: DspUiState,
    viewModel: DspViewModel
) {
    var showLicenseDialog by remember { mutableStateOf(false) }
    var serialInput by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        StudioCard(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Memory, contentDescription = null, tint = StudioCyan)
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(state.backendMode.label, style = MaterialTheme.typography.titleMedium, color = StudioCyan)
                    Text(state.engineInfo, style = MaterialTheme.typography.labelSmall, color = StudioTextSecondary)
                }
                Text(
                    text = if (state.engineRunning) "ONLINE" else "OFFLINE",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (state.engineRunning) StudioEmerald else StudioAmber
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Headphones, contentDescription = null, tint = StudioEmerald)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Output: ${state.activeOutputDevice}  •  XRuns: ${state.meters.underruns}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = StudioTextPrimary
                )
            }
        }

        StudioCard(modifier = Modifier.fillMaxWidth(), borderColor = StudioCyan.copy(alpha = 0.5f)) {
            Text("RANTAI SINYAL AUDIO (BISA DIURUTKAN)", style = MaterialTheme.typography.labelSmall, color = StudioTextSecondary)
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Input / WAV / System → ${state.moduleOrder.joinToString(" → ") { it.displayName }} → Output DAC/BT",
                style = MaterialTheme.typography.labelMedium,
                color = StudioCyan
            )
        }

        state.moduleOrder.forEachIndexed { idx, mod ->
            val enabled = when (mod) {
                DspModuleId.EQ -> state.eqBands.any { it.enabled }
                DspModuleId.COMP -> state.compBands.any { it.enabled }
                DspModuleId.TUBE -> state.tube.enabled
                DspModuleId.IMAGER -> state.imager.enabled
                DspModuleId.LIMITER -> state.limiter.enabled
            }

            StudioCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = if (enabled) StudioEmerald.copy(alpha = 0.5f) else StudioBorder
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Text("${idx + 1}.", style = MaterialTheme.typography.titleMedium, color = StudioAmber)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(mod.displayName, style = MaterialTheme.typography.titleMedium, color = StudioTextPrimary)
                            Text(mod.shortDesc, style = MaterialTheme.typography.labelSmall, color = StudioTextSecondary)
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { viewModel.moveModule(idx, -1) }, enabled = idx > 0) {
                            Icon(Icons.Rounded.ArrowUpward, contentDescription = "Naik", tint = StudioCyan)
                        }
                        IconButton(
                            onClick = { viewModel.moveModule(idx, 1) },
                            enabled = idx < state.moduleOrder.lastIndex
                        ) {
                            Icon(Icons.Rounded.ArrowDownward, contentDescription = "Turun", tint = StudioCyan)
                        }
                        Switch(
                            checked = enabled,
                            onCheckedChange = { viewModel.toggleModuleEnabled(mod) }
                        )
                    }
                }
            }
        }

        StudioCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.Key, contentDescription = null, tint = StudioAmber)
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text("Lisensi RAFA AUDIO", style = MaterialTheme.typography.titleMedium)
                        Text(state.licenseStatus, style = MaterialTheme.typography.labelSmall, color = StudioTextSecondary)
                    }
                }
                OutlinedButton(onClick = { showLicenseDialog = true }) {
                    Text(if (state.licenseActivated) "Aktif" else "Aktivasi")
                }
            }
        }
    }

    if (showLicenseDialog) {
        val sample = remember { LicenseManager.generateExampleSerial() }
        AlertDialog(
            onDismissRequest = { showLicenseDialog = false },
            title = { Text("Aktivasi Serial RAFA AUDIO") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Masukkan serial number dari developer. Contoh uji checksum valid: $sample",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedTextField(
                        value = serialInput,
                        onValueChange = { serialInput = it },
                        label = { Text("RAFA-XXXX-XXXX-CCCC") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.activateSerial(serialInput)
                    showLicenseDialog = false
                }) {
                    Text("Verifikasi")
                }
            },
            dismissButton = {
                TextButton(onClick = { showLicenseDialog = false }) { Text("Tutup") }
            }
        )
    }
}
