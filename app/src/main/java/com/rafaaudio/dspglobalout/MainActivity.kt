package com.rafaaudio.dspglobalout

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AltRoute
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rafaaudio.dspglobalout.data.DspUiState
import com.rafaaudio.dspglobalout.ui.DspViewModel
import com.rafaaudio.dspglobalout.ui.components.MasterMeters
import com.rafaaudio.dspglobalout.ui.screens.DynamicsScreen
import com.rafaaudio.dspglobalout.ui.screens.EqScreen
import com.rafaaudio.dspglobalout.ui.screens.MixerScreen
import com.rafaaudio.dspglobalout.ui.screens.PresetsScreen
import com.rafaaudio.dspglobalout.ui.screens.RoutingScreen
import com.rafaaudio.dspglobalout.ui.theme.DSPGlobalOutTheme
import com.rafaaudio.dspglobalout.ui.theme.StudioAmber
import com.rafaaudio.dspglobalout.ui.theme.StudioBg
import com.rafaaudio.dspglobalout.ui.theme.StudioBorder
import com.rafaaudio.dspglobalout.ui.theme.StudioCyan
import com.rafaaudio.dspglobalout.ui.theme.StudioEmerald
import com.rafaaudio.dspglobalout.ui.theme.StudioSurface
import com.rafaaudio.dspglobalout.ui.theme.StudioTextPrimary
import com.rafaaudio.dspglobalout.ui.theme.StudioTextSecondary

enum class DspTab(val label: String, val icon: ImageVector) {
    MIXER("Mixer", Icons.Rounded.Tune),
    EQ("EQ", Icons.Rounded.Equalizer),
    DYN("Dyn", Icons.Rounded.Compress),
    PRESETS("Presets", Icons.Rounded.Bookmarks),
    ROUTING("Routing", Icons.Rounded.AltRoute)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            DSPGlobalOutTheme {
                DspGlobalOutApp()
            }
        }
    }
}

@Composable
fun DspGlobalOutApp(viewModel: DspViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var activeTab by rememberSaveable { mutableStateOf(DspTab.EQ) }
    val snackbarHostState = remember { SnackbarHostState() }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        viewModel.toggleEngine()
    }

    LaunchedEffect(state.statusMessage) {
        val msg = state.statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    fun requestStartStopEngine(context: Context) {
        if (!state.engineRunning && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                return
            }
        }
        viewModel.toggleEngine()
    }

    val context = LocalContext.current

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioBg)
    ) {
        val isWideLayout = maxWidth >= 600.dp

        Scaffold(
            containerColor = StudioBg,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                StudioTopBar(
                    state = state,
                    onToggleEngine = { requestStartStopEngine(context) },
                    onToggleBypass = { viewModel.toggleBypassAll() }
                )
            },
            bottomBar = {
                if (!isWideLayout) {
                    NavigationBar(containerColor = StudioSurface) {
                        DspTab.entries.forEach { tab ->
                            NavigationBarItem(
                                selected = activeTab == tab,
                                onClick = { activeTab = tab },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = StudioCyan,
                                    selectedTextColor = StudioCyan,
                                    indicatorColor = StudioCyan.copy(alpha = 0.16f),
                                    unselectedIconColor = StudioTextSecondary,
                                    unselectedTextColor = StudioTextSecondary
                                )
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
                if (isWideLayout) {
                    NavigationRail(
                        containerColor = StudioSurface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        DspTab.entries.forEach { tab ->
                            NavigationRailItem(
                                selected = activeTab == tab,
                                onClick = { activeTab = tab },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = StudioCyan,
                                    selectedTextColor = StudioCyan,
                                    indicatorColor = StudioCyan.copy(alpha = 0.16f),
                                    unselectedIconColor = StudioTextSecondary,
                                    unselectedTextColor = StudioTextSecondary
                                )
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    when (activeTab) {
                        DspTab.MIXER -> MixerScreen(state, viewModel, isWideLayout)
                        DspTab.EQ -> EqScreen(state, viewModel, isWideLayout)
                        DspTab.DYN -> DynamicsScreen(state, viewModel, isWideLayout)
                        DspTab.PRESETS -> PresetsScreen(state, viewModel)
                        DspTab.ROUTING -> RoutingScreen(state, viewModel)
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioTopBar(
    state: DspUiState,
    onToggleEngine: () -> Unit,
    onToggleBypass: () -> Unit
) {
    Surface(color = StudioSurface) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("DSP GLOBAL OUT", style = MaterialTheme.typography.titleLarge, color = StudioTextPrimary)
                    Text(
                        text = "RAFA AUDIO • ${(state.meters.sampleRate / 1000f).toInt()} kHz",
                        style = MaterialTheme.typography.labelSmall,
                        color = StudioCyan
                    )
                }

                MasterMeters(
                    meters = state.meters,
                    compact = true,
                    modifier = Modifier.width(68.dp)
                )
                Spacer(Modifier.width(8.dp))

                OutlinedButton(
                    onClick = onToggleBypass,
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = if (state.bypassAll) StudioAmber else StudioTextSecondary
                    )
                ) {
                    Text(if (state.bypassAll) "BYP ON" else "BYP")
                }
                Spacer(Modifier.width(6.dp))

                Button(
                    onClick = onToggleEngine,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (state.engineRunning) StudioEmerald else StudioCyan,
                        contentColor = StudioBg
                    )
                ) {
                    Icon(Icons.Rounded.PowerSettingsNew, contentDescription = "Power")
                    Spacer(Modifier.width(4.dp))
                    Text(if (state.engineRunning) "ON" else "OFF", fontWeight = FontWeight.Bold)
                }
            }
            HorizontalDivider(color = StudioBorder)
        }
    }
}
