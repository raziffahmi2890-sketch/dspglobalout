package com.rafaaudio.dspglobalout

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.rafaaudio.dspglobalout.data.DynamicEqBand
import com.rafaaudio.dspglobalout.data.DspUiState
import com.rafaaudio.dspglobalout.data.EqParams
import com.rafaaudio.dspglobalout.data.LocalTrackMixer
import com.rafaaudio.dspglobalout.data.PresetRepository
import com.rafaaudio.dspglobalout.data.ReleaseNotes
import com.rafaaudio.dspglobalout.data.ReleaseNotesRepository
import com.rafaaudio.dspglobalout.data.moveRoutingModule
import com.rafaaudio.dspglobalout.data.withEqBand
import com.rafaaudio.dspglobalout.data.withDynamicEqBand
import com.rafaaudio.dspglobalout.ui.components.ReleaseNotesDialog
import com.rafaaudio.dspglobalout.ui.screens.MainScreen
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.log10

private val BgDark = Color(0xFF111417)

object DspBridge {
    private var isLoaded = false

    init {
        try {
            System.loadLibrary("dspglobalout")
            isLoaded = true
        } catch (_: UnsatisfiedLinkError) {
            isLoaded = false
        }
    }

    external fun startEngine(): Boolean
    external fun stopEngine()
    external fun setBypass(bypass: Boolean)
    external fun setDynamicsEnabled(enabled: Boolean)
    external fun setLimiterEnabled(enabled: Boolean)
    external fun setOutputMuted(muted: Boolean)
    external fun setStereoBalance(balance: Float)
    external fun setLimiterReleaseMs(releaseMs: Float)
    external fun setMasterGainDb(db: Float)
    external fun setDynamicsParams(
        thresholdDb: Float,
        ratio: Float,
        attackMs: Float,
        releaseMs: Float,
        ceilingDb: Float,
        makeupGainDb: Float,
        kneeDb: Float,
        mix: Float
    )
    external fun getPeakLeft(): Float
    external fun getPeakRight(): Float
    external fun getGainReductionDb(): Float

    fun safeStart(): Boolean = if (isLoaded) try {
        startEngine()
    } catch (_: UnsatisfiedLinkError) {
        false
    } else {
        false
    }

    fun safeStop() {
        if (isLoaded) try {
            stopEngine()
        } catch (_: UnsatisfiedLinkError) {
        }
    }

    fun safeSetBypass(bypass: Boolean) {
        if (isLoaded) try {
            setBypass(bypass)
        } catch (_: UnsatisfiedLinkError) {
        }
    }

    fun safeSetDynamicsEnabled(enabled: Boolean) {
        if (isLoaded) try {
            setDynamicsEnabled(enabled)
        } catch (_: UnsatisfiedLinkError) {
        }
    }

    fun safeSetLimiterEnabled(enabled: Boolean) {
        if (isLoaded) try {
            setLimiterEnabled(enabled)
        } catch (_: UnsatisfiedLinkError) {
        }
    }

    fun safeSetOutputMuted(muted: Boolean) {
        if (isLoaded) try {
            setOutputMuted(muted)
        } catch (_: UnsatisfiedLinkError) {
        }
    }

    fun safeSetStereoBalance(balance: Float) {
        if (isLoaded) try {
            setStereoBalance(balance)
        } catch (_: UnsatisfiedLinkError) {
        }
    }

    fun safeSetLimiterReleaseMs(releaseMs: Float) {
        if (isLoaded) try {
            setLimiterReleaseMs(releaseMs)
        } catch (_: UnsatisfiedLinkError) {
        }
    }

    fun safeSetMasterGain(db: Float) {
        if (isLoaded) try {
            setMasterGainDb(db)
        } catch (_: UnsatisfiedLinkError) {
        }
    }

    fun safeSetParams(
        thresholdDb: Float,
        ratio: Float,
        attackMs: Float,
        releaseMs: Float,
        ceilingDb: Float,
        makeupGainDb: Float,
        kneeDb: Float,
        mix: Float
    ) {
        if (isLoaded) try {
            setDynamicsParams(
                thresholdDb,
                ratio,
                attackMs,
                releaseMs,
                ceilingDb,
                makeupGainDb,
                kneeDb,
                mix
            )
        } catch (_: UnsatisfiedLinkError) {
        }
    }

    fun safePeakL(): Float = if (isLoaded) getPeakLeft() else 0f
    fun safePeakR(): Float = if (isLoaded) getPeakRight() else 0f
    fun safeGrDb(): Float = if (isLoaded) getGainReductionDb() else 0f
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        DspBridge.safeStart()
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(background = BgDark, surface = Color(0xFF1A1E23))) {
                Surface(color = BgDark) {
                    DspGlobalOutScreen()
                }
            }
        }
    }

    override fun onDestroy() {
        DspBridge.safeStop()
        super.onDestroy()
    }
}

@Composable
fun DspGlobalOutScreen() {
    val context = LocalContext.current
    val trackMixer = remember(context) { LocalTrackMixer(context) }
    DisposableEffect(trackMixer) {
        onDispose { trackMixer.releaseAll() }
    }

    val initialPreset = remember {
        PresetRepository.defaultPresets.first { it.id == "transparent" }
    }
    var uiState by remember {
        mutableStateOf(
            DspUiState(
                dynamics = initialPreset.dynamics,
                eq = initialPreset.eq,
                imager = initialPreset.imager,
                tube = initialPreset.tube,
                limiter = initialPreset.limiter,
                activePreset = initialPreset.name
            )
        )
    }

    val releaseRepository = remember { ReleaseNotesRepository() }
    val releasePreferences = remember(context) {
        context.getSharedPreferences("release_notes", Context.MODE_PRIVATE)
    }
    val coroutineScope = rememberCoroutineScope()
    var releaseNotes by remember { mutableStateOf<ReleaseNotes?>(null) }
    var releaseNotesLoading by remember { mutableStateOf(false) }
    var releaseNotesError by remember { mutableStateOf<String?>(null) }
    var showReleaseNotes by remember { mutableStateOf(false) }
    var hasUnreadRelease by remember { mutableStateOf(false) }

    fun refreshReleaseNotes() {
        if (releaseNotesLoading) return
        coroutineScope.launch {
            releaseNotesLoading = true
            releaseNotesError = null
            try {
                val latestRelease = releaseRepository.fetchLatestRelease()
                releaseNotes = latestRelease
                if (latestRelease != null &&
                    releasePreferences.getString("last_seen_tag", null) != latestRelease.tagName
                ) {
                    hasUnreadRelease = true
                    showReleaseNotes = true
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                releaseNotesError = error.message ?: "Periksa koneksi internet Anda."
            } finally {
                releaseNotesLoading = false
            }
        }
    }

    fun dismissReleaseNotes() {
        releaseNotes?.let { notes ->
            releasePreferences.edit().putString("last_seen_tag", notes.tagName).apply()
        }
        hasUnreadRelease = false
        showReleaseNotes = false
    }

    LaunchedEffect(Unit) { refreshReleaseNotes() }

    LaunchedEffect(uiState.isBypassed) {
        DspBridge.safeSetBypass(uiState.isBypassed)
    }
    LaunchedEffect(uiState.dynamics) {
        trackMixer.setDynamics(uiState.dynamics)
    }
    LaunchedEffect(uiState.limiter) {
        DspBridge.safeSetLimiterEnabled(uiState.limiter.isEnabled)
        DspBridge.safeSetLimiterReleaseMs(uiState.limiter.releaseMs)
    }
    LaunchedEffect(uiState.outputGainDb) {
        DspBridge.safeSetMasterGain(uiState.outputGainDb)
    }
    LaunchedEffect(uiState.stereoBalance) {
        DspBridge.safeSetStereoBalance(uiState.stereoBalance)
    }
    LaunchedEffect(uiState.isOutputMuted) {
        DspBridge.safeSetOutputMuted(uiState.isOutputMuted)
    }
    LaunchedEffect(uiState.outputGainDb, uiState.stereoBalance, uiState.isOutputMuted) {
        trackMixer.setMaster(
            gainDb = uiState.outputGainDb,
            balance = uiState.stereoBalance,
            muted = uiState.isOutputMuted
        )
    }

    LaunchedEffect(Unit) {
        while (true) {
            val left = DspBridge.safePeakL().coerceIn(0f, 1f)
            val right = DspBridge.safePeakR().coerceIn(0f, 1f)
            val gainReduction = kotlin.math.abs(DspBridge.safeGrDb())
            fun toDb(level: Float) =
                if (level <= 0.001f) -60f else (20f * log10(level)).coerceIn(-60f, 6f)

            uiState = uiState.copy(
                meters = uiState.meters.copy(
                    outputLfs = toDb(left),
                    outputRfs = toDb(right),
                    peakL = toDb(left),
                    peakR = toDb(right),
                    gainReductionDb = gainReduction,
                    samplePeakMax = maxOf(toDb(left), toDb(right))
                )
            )
            delay(40)
        }
    }

    if (showReleaseNotes) {
        ReleaseNotesDialog(
            releaseNotes = releaseNotes,
            isLoading = releaseNotesLoading,
            error = releaseNotesError,
            onRetry = ::refreshReleaseNotes,
            onOpenRelease = {
                releaseNotes?.let { notes ->
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(notes.url)))
                }
            },
            onDismiss = ::dismissReleaseNotes
        )
    }

    MainScreen(
        uiState = uiState,
        availablePresets = PresetRepository.defaultPresets,
        onToggleGlobalBypass = { uiState = uiState.copy(isBypassed = it) },
        onOutputGainChange = { uiState = uiState.copy(outputGainDb = it) },
        onToggleDynamics = { enabled ->
            uiState = uiState.copy(dynamics = uiState.dynamics.copy(isEnabled = enabled))
        },
        onToggleEq = { enabled ->
            uiState = uiState.copy(eq = uiState.eq.copy(isEnabled = enabled))
        },
        onToggleImager = { enabled ->
            uiState = uiState.copy(imager = uiState.imager.copy(isEnabled = enabled))
        },
        onToggleTube = { enabled ->
            uiState = uiState.copy(tube = uiState.tube.copy(isEnabled = enabled))
        },
        onToggleLimiter = { enabled ->
            uiState = uiState.copy(limiter = uiState.limiter.copy(isEnabled = enabled))
        },
        onMoveRoutingModule = { id, offset ->
            uiState = uiState.copy(routingOrder = moveRoutingModule(uiState.routingOrder, id, offset))
        },
        onUpdateDynamicEqBand = { band ->
            uiState = uiState.copy(dynamics = withDynamicEqBand(uiState.dynamics, band))
        },
        onUpdateEqBand = { band ->
            uiState = uiState.copy(eq = withEqBand(uiState.eq, band))
        },
        onUpdateEqParams = { eqParams: EqParams ->
            uiState = uiState.copy(eq = eqParams)
        },
        onUpdateImager = { width, crossover, bassWidth ->
            uiState = uiState.copy(
                imager = uiState.imager.copy(
                    widthPercent = width ?: uiState.imager.widthPercent,
                    bassCrossoverHz = crossover ?: uiState.imager.bassCrossoverHz,
                    bassWidthPercent = bassWidth ?: uiState.imager.bassWidthPercent
                )
            )
        },
        onUpdateTube = { drive, bias, mix, type ->
            uiState = uiState.copy(
                tube = uiState.tube.copy(
                    drive = drive ?: uiState.tube.drive,
                    bias = bias ?: uiState.tube.bias,
                    mix = mix ?: uiState.tube.mix,
                    tubeType = type ?: uiState.tube.tubeType
                )
            )
        },
        onUpdateLimiter = { ceiling, release ->
            uiState = uiState.copy(
                limiter = uiState.limiter.copy(
                    ceilingDb = ceiling ?: uiState.limiter.ceilingDb,
                    releaseMs = release ?: uiState.limiter.releaseMs
                )
            )
        },
        onLoadPreset = { id ->
            PresetRepository.defaultPresets.firstOrNull { it.id == id }?.let { preset ->
                uiState = uiState.copy(
                    dynamics = preset.dynamics,
                    eq = preset.eq,
                    imager = preset.imager,
                    tube = preset.tube,
                    limiter = preset.limiter,
                    activePreset = preset.name
                )
            }
        },
        onStereoBalanceChange = { uiState = uiState.copy(stereoBalance = it) },
        onToggleOutputMute = { uiState = uiState.copy(isOutputMuted = it) },
        onOpenReleaseNotes = {
            showReleaseNotes = true
            if (!releaseNotesLoading) refreshReleaseNotes()
        },
        hasUnreadRelease = hasUnreadRelease,
        isCheckingRelease = releaseNotesLoading,
        trackMixer = trackMixer,
        modifier = Modifier
    )
}
