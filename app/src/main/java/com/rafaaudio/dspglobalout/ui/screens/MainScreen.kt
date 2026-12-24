package com.rafaaudio.dspglobalout.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.rafaaudio.dspglobalout.data.DspPreset
import com.rafaaudio.dspglobalout.data.DspUiState

enum class DspScreen(val title: String, val icon: ImageVector) {
    DYNAMICS("Dynamics", Icons.Rounded.Compress),
    EQ("Param EQ", Icons.Rounded.Equalizer),
    MIXER("Mixer / FX", Icons.Rounded.Tune),
    ROUTING("Routing", Icons.Rounded.AccountTree),
    PRESETS("Presets", Icons.Rounded.Star)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    uiState: DspUiState,
    availablePresets: List<DspPreset>,
    onToggleGlobalBypass: (Boolean) -> Unit,
    onOutputGainChange: (Float) -> Unit,
    onToggleDynamics: (Boolean) -> Unit,
    onToggleEq: (Boolean) -> Unit,
    onToggleImager: (Boolean) -> Unit,
    onToggleTube: (Boolean) -> Unit,
    onToggleLimiter: (Boolean) -> Unit,
    onUpdateDynamics: (Float?, Float?, Float?, Float?, Float?) -> Unit,
    onUpdateEqBand: (Int, Float?, Float?, Float?) -> Unit,
    onUpdateEqCuts: (Float?, Float?) -> Unit,
    onUpdateImager: (Float?, Float?, Float?) -> Unit,
    onUpdateTube: (Float?, Float?, Float?, String?) -> Unit,
    onUpdateLimiter: (Float?, Float?, Boolean?) -> Unit,
    onLoadPreset: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var currentScreen by remember { mutableStateOf(DspScreen.DYNAMICS) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            HeaderBar(
                uiState = uiState,
                onToggleGlobalBypass = onToggleGlobalBypass,
                onOutputGainChange = onOutputGainChange
            )
        },
        bottomBar = {
            NavigationBar {
                DspScreen.values().forEach { screen ->
                    NavigationBarItem(
                        selected = currentScreen == screen,
                        onClick = { currentScreen = screen },
                        icon = { Icon(screen.icon, contentDescription = screen.title) },
                        label = { Text(screen.title) }
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (currentScreen) {
                DspScreen.DYNAMICS -> DynamicsScreen(
                    uiState = uiState,
                    onToggleDynamics = onToggleDynamics,
                    onUpdateDynamics = onUpdateDynamics
                )
                DspScreen.EQ -> EqScreen(
                    uiState = uiState,
                    onToggleEq = onToggleEq,
                    onUpdateEqBand = onUpdateEqBand,
                    onUpdateEqCuts = onUpdateEqCuts
                )
                DspScreen.MIXER -> MixerScreen(
                    uiState = uiState,
                    onToggleImager = onToggleImager,
                    onToggleTube = onToggleTube,
                    onToggleLimiter = onToggleLimiter,
                    onUpdateImager = onUpdateImager,
                    onUpdateTube = onUpdateTube,
                    onUpdateLimiter = onUpdateLimiter
                )
                DspScreen.ROUTING -> RoutingScreen(
                    uiState = uiState,
                    onToggleModule = { id ->
                        when (id) {
                            "dynamics" -> onToggleDynamics(!uiState.dynamics.isEnabled)
                            "eq" -> onToggleEq(!uiState.eq.isEnabled)
                            "imager" -> onToggleImager(!uiState.imager.isEnabled)
                            "tube" -> onToggleTube(!uiState.tube.isEnabled)
                            "limiter" -> onToggleLimiter(!uiState.limiter.isEnabled)
                        }
                    }
                )
                DspScreen.PRESETS -> PresetsScreen(
                    uiState = uiState,
                    availablePresets = availablePresets,
                    onLoadPreset = onLoadPreset
                )
            }
        }
    }
}
