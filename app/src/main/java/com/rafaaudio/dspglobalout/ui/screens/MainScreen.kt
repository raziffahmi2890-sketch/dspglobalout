package com.rafaaudio.dspglobalout.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.rafaaudio.dspglobalout.data.DynamicEqBand
import com.rafaaudio.dspglobalout.data.DspPreset
import com.rafaaudio.dspglobalout.data.DspUiState
import com.rafaaudio.dspglobalout.data.EqBand
import com.rafaaudio.dspglobalout.data.EqParams
import com.rafaaudio.dspglobalout.data.LocalTrackMixer

enum class DspScreen(val title: String, val icon: ImageVector) {
    DYNAMICS("Dynamics", Icons.Rounded.Compress),
    EQ("EQ", Icons.Rounded.Equalizer),
    MIXER("Mixer", Icons.Rounded.Tune),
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
    onMoveRoutingModule: (String, Int) -> Unit,
    onUpdateDynamicEqBand: (DynamicEqBand) -> Unit,
    onUpdateEqBand: (EqBand) -> Unit,
    onUpdateEqParams: (EqParams) -> Unit,
    onUpdateImager: (Float?, Float?, Float?) -> Unit,
    onUpdateTube: (Float?, Float?, Float?, String?) -> Unit,
    onUpdateLimiter: (Float?, Float?) -> Unit,
    onLoadPreset: (String) -> Unit,
    onStereoBalanceChange: (Float) -> Unit,
    onToggleOutputMute: (Boolean) -> Unit,
    onOpenReleaseNotes: () -> Unit,
    hasUnreadRelease: Boolean,
    isCheckingRelease: Boolean,
    trackMixer: LocalTrackMixer,
    modifier: Modifier = Modifier
) {
    var currentScreen by remember { mutableStateOf(DspScreen.MIXER) }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            topBar = {
                HeaderBar(
                    uiState = uiState,
                    onToggleGlobalBypass = onToggleGlobalBypass,
                    onOutputGainChange = onOutputGainChange,
                    onOpenReleaseNotes = onOpenReleaseNotes,
                    hasUnreadRelease = hasUnreadRelease,
                    isCheckingRelease = isCheckingRelease
                )
            },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar {
                        DspScreen.values().forEach { screen ->
                            NavigationBarItem(
                                selected = currentScreen == screen,
                                onClick = { currentScreen = screen },
                                icon = { Icon(screen.icon, contentDescription = screen.title) },
                                label = { Text(screen.title, maxLines = 1) }
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavigationRail) {
                    NavigationRail {
                        DspScreen.values().forEach { screen ->
                            NavigationRailItem(
                                selected = currentScreen == screen,
                                onClick = { currentScreen = screen },
                                icon = { Icon(screen.icon, contentDescription = screen.title) },
                                label = { Text(screen.title) }
                            )
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    when (currentScreen) {
                        DspScreen.DYNAMICS -> DynamicsScreen(
                            uiState = uiState,
                            onToggleDynamics = onToggleDynamics,
                            onUpdateBand = onUpdateDynamicEqBand
                        )
                        DspScreen.EQ -> EqScreen(
                            uiState = uiState,
                            onToggleEq = onToggleEq,
                            onUpdateEqBand = onUpdateEqBand,
                            onUpdateEqParams = onUpdateEqParams
                        )
                        DspScreen.MIXER -> MixerScreen(
                            uiState = uiState,
                            onToggleImager = onToggleImager,
                            onToggleTube = onToggleTube,
                            onToggleLimiter = onToggleLimiter,
                            onUpdateImager = onUpdateImager,
                            onUpdateTube = onUpdateTube,
                            onUpdateLimiter = onUpdateLimiter,
                            onOutputGainChange = onOutputGainChange,
                            onStereoBalanceChange = onStereoBalanceChange,
                            onToggleOutputMute = onToggleOutputMute,
                            trackMixer = trackMixer
                        )
                        DspScreen.ROUTING -> RoutingScreen(
                            uiState = uiState,
                            onMoveModule = onMoveRoutingModule,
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
    }
}
