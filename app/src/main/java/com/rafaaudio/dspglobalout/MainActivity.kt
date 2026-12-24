package com.rafaaudio.dspglobalout

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rafaaudio.dspglobalout.data.DspUiState
import com.rafaaudio.dspglobalout.data.PresetRepository
import com.rafaaudio.dspglobalout.ui.screens.MainScreen
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

private val BgDark = Color(0xFF111417)
private val CardDark = Color(0xFF1A1E23)
private val CardBorder = Color(0xFF2B313A)
private val AccentCyan = Color(0xFF29C7E2)
private val AccentGreen = Color(0xFF2ECC71)
private val AccentAmber = Color(0xFFF3B23E)
private val TextPrimary = Color(0xFFF0F4F8)
private val TextSecondary = Color(0xFF8C97A6)

private fun linearToDb(value: Float): Float =
    if (value <= 0.000001f) -120f else (20f * kotlin.math.log10(value)).coerceIn(-120f, 12f)

// Jembatan JNI ke C++ Oboe Engine
object DspBridge {
    private var isLoaded = false

    init {
        try {
            System.loadLibrary("dspglobalout")
            isLoaded = true
        } catch (e: UnsatisfiedLinkError) {
            isLoaded = false
        }
    }

    external fun startEngine(): Boolean
    external fun stopEngine()
    external fun setBypass(bypass: Boolean)
    external fun setDynamicsEnabled(enabled: Boolean)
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

    fun safeStart(): Boolean = if (isLoaded) try { startEngine() } catch (_: UnsatisfiedLinkError) { false } else false
    fun safeStop() { if (isLoaded) try { stopEngine() } catch (_: UnsatisfiedLinkError) {} }
    fun safeSetBypass(bypass: Boolean) { if (isLoaded) try { setBypass(bypass) } catch (_: UnsatisfiedLinkError) {} }
    fun safeSetDynamicsEnabled(enabled: Boolean) { if (isLoaded) try { setDynamicsEnabled(enabled) } catch (_: UnsatisfiedLinkError) {} }
    fun safeSetMasterGain(db: Float) { if (isLoaded) try { setMasterGainDb(db) } catch (_: UnsatisfiedLinkError) {} }
    fun safeSetParams(
        thrDb: Float, ratio: Float, attMs: Float, relMs: Float,
        ceilDb: Float, gainDb: Float, kneeDb: Float, mix: Float
    ) {
        if (isLoaded) try {
            setDynamicsParams(thrDb, ratio, attMs, relMs, ceilDb, gainDb, kneeDb, mix)
        } catch (_: UnsatisfiedLinkError) {}
    }
    fun safePeakL(): Float = if (isLoaded) try { getPeakLeft() } catch (_: UnsatisfiedLinkError) { 0f } else 0f
    fun safePeakR(): Float = if (isLoaded) try { getPeakRight() } catch (_: UnsatisfiedLinkError) { 0f } else 0f
    fun safeGrDb(): Float = if (isLoaded) try { getGainReductionDb() } catch (_: UnsatisfiedLinkError) { 0f } else 0f
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(background = BgDark, surface = CardDark)) {
                Surface(modifier = Modifier.fillMaxSize(), color = BgDark) {
                    DspGlobalOutScreen()
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        DspBridge.safeStart()
    }

    override fun onStop() {
        DspBridge.safeStop()
        super.onStop()
    }
}

@Composable
fun DspGlobalOutScreen() {
    var uiState by remember { mutableStateOf(DspUiState()) }

    LaunchedEffect(uiState.isBypassed) {
        DspBridge.safeSetBypass(uiState.isBypassed)
    }
    LaunchedEffect(uiState.dynamics.isEnabled) {
        DspBridge.safeSetDynamicsEnabled(uiState.dynamics.isEnabled)
    }
    LaunchedEffect(uiState.outputGainDb) {
        DspBridge.safeSetMasterGain(uiState.outputGainDb)
    }
    LaunchedEffect(uiState.dynamics, uiState.limiter) {
        val dynamics = uiState.dynamics
        DspBridge.safeSetParams(
            dynamics.thresholdDb,
            dynamics.ratio,
            dynamics.attackMs,
            dynamics.releaseMs,
            uiState.limiter.ceilingDb,
            dynamics.makeupGainDb,
            1.5f,
            1f
        )
    }

    LaunchedEffect(Unit) {
        while (true) {
            val peakL = DspBridge.safePeakL().coerceIn(0f, 1f)
            val peakR = DspBridge.safePeakR().coerceIn(0f, 1f)
            val gainReductionDb = DspBridge.safeGrDb().coerceIn(-12f, 0f)
            uiState = uiState.copy(
                meters = uiState.meters.copy(
                    peakL = linearToDb(peakL),
                    peakR = linearToDb(peakR),
                    gainReductionDb = gainReductionDb,
                    truePeakMax = linearToDb(maxOf(peakL, peakR))
                )
            )
            delay(40)
        }
    }

    MainScreen(
        uiState = uiState,
        availablePresets = PresetRepository.defaultPresets,
        onToggleGlobalBypass = { bypass ->
            uiState = uiState.copy(isBypassed = bypass)
        },
        onOutputGainChange = { gain ->
            uiState = uiState.copy(outputGainDb = gain)
        },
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
        onUpdateDynamics = { threshold, ratio, attack, release, makeup ->
            uiState = uiState.copy(
                dynamics = uiState.dynamics.copy(
                    thresholdDb = threshold ?: uiState.dynamics.thresholdDb,
                    ratio = ratio ?: uiState.dynamics.ratio,
                    attackMs = attack ?: uiState.dynamics.attackMs,
                    releaseMs = release ?: uiState.dynamics.releaseMs,
                    makeupGainDb = makeup ?: uiState.dynamics.makeupGainDb
                )
            )
        },
        onUpdateEqBand = { id, frequency, gain, q ->
            val updatedBands = uiState.eq.bands.map { band ->
                if (band.id == id) band.copy(
                    frequencyHz = frequency ?: band.frequencyHz,
                    gainDb = gain ?: band.gainDb,
                    qFactor = q ?: band.qFactor
                ) else band
            }
            uiState = uiState.copy(eq = uiState.eq.copy(bands = updatedBands))
        },
        onUpdateEqCuts = { low, high ->
            uiState = uiState.copy(
                eq = uiState.eq.copy(
                    lowCutHz = low ?: uiState.eq.lowCutHz,
                    highCutHz = high ?: uiState.eq.highCutHz
                )
            )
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
        onUpdateLimiter = { ceiling, release, truePeak ->
            uiState = uiState.copy(
                limiter = uiState.limiter.copy(
                    ceilingDb = ceiling ?: uiState.limiter.ceilingDb,
                    releaseMs = release ?: uiState.limiter.releaseMs,
                    truePeak = truePeak ?: uiState.limiter.truePeak
                )
            )
        },
        onLoadPreset = { presetId ->
            val preset = PresetRepository.defaultPresets.firstOrNull { it.id == presetId }
            if (preset != null) {
                uiState = uiState.copy(
                    activePreset = preset.name,
                    dynamics = preset.dynamics,
                    eq = preset.eq,
                    imager = preset.imager,
                    tube = preset.tube,
                    limiter = preset.limiter
                )
            }
        }
    )
}

@Composable
fun StatusChip(text: String, dotColor: Color?, textColor: Color) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(CardDark)
            .border(1.dp, CardBorder, RoundedCornerShape(50))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (dotColor != null) {
            Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(dotColor))
            Spacer(modifier = Modifier.width(5.dp))
        }
        Text(text = text, color = textColor, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun FlowNode(label: String, textColor: Color, borderColor: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Color(0xFF1F242B))
            .border(1.dp, borderColor, RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 5.dp)
    ) {
        Text(text = label, color = textColor, fontSize = 10.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun ArrowText() {
    Text(text = "→", color = AccentCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
}

@Composable
fun LedMeterBar(label: String, level: Float) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, color = TextSecondary, fontSize = 9.sp)
        Spacer(modifier = Modifier.height(3.dp))
        Canvas(modifier = Modifier.width(10.dp).height(135.dp)) {
            val segments = 20
            val gap = 3f
            val segHeight = (size.height - (segments - 1) * gap) / segments
            for (i in 0 until segments) {
                val fraction = (segments - i).toFloat() / segments
                val isLit = fraction <= level
                val color = when {
                    !isLit -> Color(0xFF1E242B)
                    fraction > 0.85f -> Color(0xFFE74C3C)
                    fraction > 0.65f -> AccentAmber
                    else -> AccentGreen
                }
                drawRoundRect(
                    color = color,
                    topLeft = Offset(0f, i * (segHeight + gap)),
                    size = Size(size.width, segHeight),
                    cornerRadius = CornerRadius(2f, 2f)
                )
            }
        }
    }
}

@Composable
fun TransferCurveGraph(
    thresholdNorm: Float,
    ratioNorm: Float,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.padding(8.dp)) {
        val w = size.width
        val h = size.height
        val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)

        for (i in 1..4) {
            drawLine(Color(0xFF232830), Offset(w * i / 5f, 0f), Offset(w * i / 5f, h), 1f)
            drawLine(Color(0xFF232830), Offset(0f, h * i / 5f), Offset(w, h * i / 5f), 1f)
        }

        val tx = (w * thresholdNorm).coerceIn(w * 0.15f, w * 0.85f)
        val ty = (h * (1f - thresholdNorm)).coerceIn(h * 0.15f, h * 0.85f)
        val slopeAfter = 1f / (1f + ratioNorm * 19f)
        val endY = (ty - (w - tx) * slopeAfter).coerceIn(0f, h)

        drawLine(AccentAmber.copy(alpha = 0.65f), Offset(0f, ty), Offset(w, ty), 1.5f, pathEffect = dash)
        drawLine(AccentAmber.copy(alpha = 0.65f), Offset(tx, 0f), Offset(tx, h), 1.5f, pathEffect = dash)

        val path = Path().apply {
            moveTo(0f, h)
            lineTo(tx, ty)
            lineTo(w, endY)
        }
        drawPath(path, color = AccentCyan, style = Stroke(width = 3f, cap = StrokeCap.Round))
        drawCircle(color = AccentAmber, radius = 5.5f, center = Offset(tx, ty))
    }
}

@Composable
fun InteractiveRotaryKnob(
    label: String,
    valueText: String,
    value: Float,
    accentColor: Color,
    onValueChange: (Float) -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(74.dp)) {
        Box(
            modifier = Modifier
                .size(50.dp)
                .pointerInput(Unit) {
                    detectVerticalDragGestures { _, dragAmount ->
                        onValueChange((value - dragAmount * 0.004f).coerceIn(0f, 1f))
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeWidth = 6f
                val startAngle = 135f
                val sweepTotal = 270f

                drawArc(
                    color = Color(0xFF2A313B),
                    startAngle = startAngle,
                    sweepAngle = sweepTotal,
                    useCenter = false,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
                drawArc(
                    color = accentColor,
                    startAngle = startAngle,
                    sweepAngle = sweepTotal * value,
                    useCenter = false,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
                drawCircle(color = Color(0xFF232830), radius = size.minDimension / 2.6f)

                val angleRad = Math.toRadians((startAngle + sweepTotal * value).toDouble())
                val r = size.minDimension / 3.2f
                drawLine(
                    color = accentColor,
                    start = center,
                    end = Offset(
                        x = center.x + (r * cos(angleRad)).toFloat(),
                        y = center.y + (r * sin(angleRad)).toFloat()
                    ),
                    strokeWidth = 3f,
                    cap = StrokeCap.Round
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(label, color = TextSecondary, fontSize = 10.sp, textAlign = TextAlign.Center)
        Text(valueText, color = TextPrimary, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
    }
}

@Composable
fun ModuleCard(title: String, accent: Color, active: Boolean) {
    var isOn by remember { mutableStateOf(active) }
    Column(
        modifier = Modifier
            .width(122.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(CardDark)
            .border(1.dp, CardBorder, RoundedCornerShape(10.dp))
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Equalizer, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
            Box(
                modifier = Modifier
                    .width(28.dp)
                    .height(16.dp)
                    .clip(RoundedCornerShape(50))
                    .background(if (isOn) accent else Color(0xFF333B46))
                    .clickable { isOn = !isOn }
                    .padding(2.dp),
                contentAlignment = if (isOn) Alignment.CenterEnd else Alignment.CenterStart
            ) {
                Box(modifier = Modifier.size(12.dp).clip(CircleShape).background(Color.White))
            }
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Color(0xFF121519))
        ) {
            val path = Path().apply {
                moveTo(0f, size.height * 0.7f)
                lineTo(size.width * 0.3f, size.height * 0.45f)
                lineTo(size.width * 0.6f, size.height * 0.6f)
                lineTo(size.width, size.height * 0.35f)
            }
            drawPath(path, color = if (isOn) accent else Color.DarkGray, style = Stroke(width = 2.5f))
        }
        Text(title, color = TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun DspBottomNavBar(selectedTab: Int, onSelect: (Int) -> Unit) {
    val items = listOf(
        Pair("Mixer", Icons.Default.Tune),
        Pair("EQ", Icons.Default.GraphicEq),
        Pair("Dynamics", Icons.Default.Timeline),
        Pair("Routing", Icons.Default.DeviceHub),
        Pair("Presets", Icons.Default.Settings)
    )
    NavigationBar(containerColor = CardDark, tonalElevation = 0.dp) {
        items.forEachIndexed { index, pair ->
            NavigationBarItem(
                selected = selectedTab == index,
                onClick = { onSelect(index) },
                icon = { Icon(pair.second, contentDescription = pair.first) },
                label = { Text(pair.first, fontSize = 10.sp) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = AccentCyan,
                    selectedTextColor = AccentCyan,
                    unselectedIconColor = TextSecondary,
                    unselectedTextColor = TextSecondary,
                    indicatorColor = AccentCyan.copy(alpha = 0.15f)
                )
            )
        }
    }
}