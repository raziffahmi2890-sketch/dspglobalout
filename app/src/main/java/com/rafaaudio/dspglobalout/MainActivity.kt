package com.rafaaudio.dspglobalout

import android.content.Context
import android.content.Intent
import android.net.Uri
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rafaaudio.dspglobalout.data.ReleaseNotes
import com.rafaaudio.dspglobalout.data.ReleaseNotesRepository
import com.rafaaudio.dspglobalout.ui.components.ReleaseNotesDialog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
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
    fun safePeakL(): Float = if (isLoaded) getPeakLeft() else 0f
    fun safePeakR(): Float = if (isLoaded) getPeakRight() else 0f
    fun safeGrDb(): Float = if (isLoaded) getGainReductionDb() else 0f
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        DspBridge.safeStart()
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(background = BgDark, surface = CardDark)) {
                Surface(modifier = Modifier.fillMaxSize(), color = BgDark) {
                    DspGlobalOutScreen()
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        DspBridge.safeStop()
    }
}

@Composable
fun DspGlobalOutScreen() {
    var bypassEnabled by remember { mutableStateOf(false) }
    var dynamicsEnabled by remember { mutableStateOf(true) }
    var masterGainNorm by remember { mutableFloatStateOf(0.8f) } // ~0.0 dB
    var selectedTab by remember { mutableIntStateOf(2) }
    val context = LocalContext.current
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

    LaunchedEffect(Unit) {
        refreshReleaseNotes()
    }

    // 8 Rotary Knobs (0f..1f)
    var thrNorm by remember { mutableFloatStateOf(0.70f) }      // -18 dB
    var ratioNorm by remember { mutableFloatStateOf(0.12f) }    // 3.2:1
    var attackNorm by remember { mutableFloatStateOf(0.12f) }   // 12 ms
    var releaseNorm by remember { mutableFloatStateOf(0.22f) }  // 120 ms
    var ceilingNorm by remember { mutableFloatStateOf(0.98f) }  // -0.2 dB
    var gainNorm by remember { mutableFloatStateOf(0.58f) }     // +2.0 dB
    var kneeNorm by remember { mutableFloatStateOf(0.25f) }     // 1.5 dB
    var mixNorm by remember { mutableFloatStateOf(1.0f) }       // 100%

    // Konversi ke satuan audio asli
    val masterGainDb = -24f + (masterGainNorm * 30f) // -24 dB s/d +6 dB
    val thrDb = -60f + (thrNorm * 60f)
    val ratioVal = 1f + (ratioNorm * 19f)
    val attackMs = 0.1f + (attackNorm * 99.9f)
    val releaseMs = 10f + (releaseNorm * 490f)
    val ceilingDb = -12f + (ceilingNorm * 12f)
    val makeupGainDb = -12f + (gainNorm * 24f)
    val kneeDb = kneeNorm * 6f

    // Sinkronisasi otomatis setiap parameter berubah ke C++ Oboe
    LaunchedEffect(bypassEnabled) { DspBridge.safeSetBypass(bypassEnabled) }
    LaunchedEffect(dynamicsEnabled) { DspBridge.safeSetDynamicsEnabled(dynamicsEnabled) }
    LaunchedEffect(masterGainDb) { DspBridge.safeSetMasterGain(masterGainDb) }
    LaunchedEffect(thrDb, ratioVal, attackMs, releaseMs, ceilingDb, makeupGainDb, kneeDb, mixNorm) {
        DspBridge.safeSetParams(
            thrDb, ratioVal, attackMs, releaseMs, ceilingDb, makeupGainDb, kneeDb, mixNorm
        )
    }

    // Metering real-time dari C++
    var peakL by remember { mutableFloatStateOf(0.15f) }
    var peakR by remember { mutableFloatStateOf(0.15f) }
    var grDb by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        while (true) {
            peakL = DspBridge.safePeakL().coerceIn(0f, 1f)
            peakR = DspBridge.safePeakR().coerceIn(0f, 1f)
            grDb = DspBridge.safeGrDb().coerceIn(-12f, 0f)
            delay(40) // ~25 FPS update meter
        }
    }

    val thrText = String.format(Locale.US, "%.0f dB", thrDb)
    val ratioText = String.format(Locale.US, "%.1f:1", ratioVal)
    val attackText = String.format(Locale.US, "%.0f ms", attackMs)
    val releaseText = String.format(Locale.US, "%.0f ms", releaseMs)
    val ceilingText = String.format(Locale.US, "%.1f dB", ceilingDb)
    val gainText = String.format(Locale.US, "%+.1f dB", makeupGainDb)
    val kneeText = if (kneeDb < 0.4f) "Hard" else String.format(Locale.US, "Soft %.1f dB", kneeDb)
    val mixText = "${(mixNorm * 100).toInt()}%"
    val masterText = String.format(Locale.US, "%+.1f dB", masterGainDb)
    val grText = String.format(Locale.US, "%.1f dB", grDb)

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

    Scaffold(
        containerColor = BgDark,
        bottomBar = { DspBottomNavBar(selectedTab) { selectedTab = it } }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.GraphicEq, contentDescription = null, tint = AccentGreen, modifier = Modifier.size(28.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("DSP Global Out", color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    BadgedBox(
                        badge = {
                            if (hasUnreadRelease) {
                                Badge { Text("!") }
                            }
                        }
                    ) {
                        IconButton(
                            onClick = {
                                showReleaseNotes = true
                                if (!releaseNotesLoading) refreshReleaseNotes()
                            }
                        ) {
                            Icon(
                                Icons.Default.NewReleases,
                                contentDescription = "Catatan rilis",
                                tint = AccentCyan
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .border(1.dp, AccentAmber, RoundedCornerShape(50))
                            .background(if (bypassEnabled) AccentAmber.copy(alpha = 0.25f) else Color.Transparent)
                            .clickable { bypassEnabled = !bypassEnabled }
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("BYPASS", color = AccentAmber, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(if (bypassEnabled) AccentAmber else AccentAmber.copy(alpha = 0.5f))
                        )
                    }
                }
            }

            // 2. Status Chips & Master Out Slider
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StatusChip(
                            text = if (bypassEnabled) "Global Out: BYPASS" else "Global Out: ACTIVE",
                            dotColor = if (bypassEnabled) AccentAmber else AccentGreen,
                            textColor = if (bypassEnabled) AccentAmber else AccentGreen
                        )
                        StatusChip("48 kHz / 32-bit", null, AccentCyan)
                    }
                    Text("CPU: 6.4%  •  2.1 ms / 128 spl", color = TextSecondary, fontSize = 11.sp)
                }

                Column(
                    modifier = Modifier
                        .width(155.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(CardDark)
                        .border(1.dp, CardBorder, RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("MASTER OUT", color = TextSecondary, fontSize = 10.sp)
                        Text(masterText, color = TextPrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                    Slider(
                        value = masterGainNorm,
                        onValueChange = { masterGainNorm = it },
                        modifier = Modifier.height(22.dp),
                        colors = SliderDefaults.colors(
                            thumbColor = Color.LightGray,
                            activeTrackColor = AccentCyan,
                            inactiveTrackColor = CardBorder
                        )
                    )
                }
            }

            // 3. Audio Routing Flow
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(CardDark)
                    .border(1.dp, CardBorder, RoundedCornerShape(12.dp))
                    .padding(12.dp)
            ) {
                Text("AUDIO ROUTING FLOW", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FlowNode("System Apps", TextSecondary, CardBorder)
                    ArrowText()
                    FlowNode("EQ", AccentCyan, AccentCyan)
                    ArrowText()
                    FlowNode("4-Band Comp", AccentGreen, AccentGreen)
                    ArrowText()
                    FlowNode("Tube", AccentGreen, AccentGreen)
                    ArrowText()
                    FlowNode("Imager", AccentGreen, AccentGreen)
                    ArrowText()
                    FlowNode("Limiter", AccentGreen, AccentGreen)
                    ArrowText()
                    FlowNode("Output DAC / BT", TextSecondary, CardBorder)
                }
            }

            // 4. Dynamics & Master Limiter
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(CardDark)
                    .border(1.dp, CardBorder, RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Timeline, contentDescription = null, tint = AccentGreen, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("DYNAMICS & MASTER LIMITER", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                    Switch(
                        checked = dynamicsEnabled,
                        onCheckedChange = { dynamicsEnabled = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = AccentCyan)
                    )
                }

                // Meters & Curve
                Row(modifier = Modifier.fillMaxWidth().height(165.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Row(
                        modifier = Modifier.weight(1.3f),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            LedMeterBar("L", peakL)
                            LedMeterBar("R", peakR)
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("-14.0 LUFS", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            Text("Integrated LUFS", color = TextSecondary, fontSize = 9.sp)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(String.format(Locale.US, "%.1f dBFS", ceilingDb), color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            Text("TP: $ceilingText", color = TextSecondary, fontSize = 10.sp)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("Momentary: -13.2 LUFS", color = TextSecondary, fontSize = 9.sp)
                            Text("Short-Term: -13.8 LUFS", color = TextSecondary, fontSize = 9.sp)
                        }
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 6.dp)) {
                        Text("GR", color = TextSecondary, fontSize = 9.sp)
                        Spacer(modifier = Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .width(12.dp)
                                .weight(1f)
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color(0xFF0E1114)),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            val grFill = (-grDb / 12f).coerceIn(0f, 1f)
                            Box(modifier = Modifier.fillMaxWidth().fillMaxHeight(grFill).background(AccentAmber))
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(grText, color = AccentAmber, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    }

                    TransferCurveGraph(
                        thresholdNorm = thrNorm,
                        ratioNorm = ratioNorm,
                        modifier = Modifier
                            .weight(1.1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF121519))
                            .border(1.dp, CardBorder, RoundedCornerShape(8.dp))
                    )
                }

                HorizontalDivider(color = CardBorder)

                // 8 Rotary Knobs (Drag atas/bawah untuk memutar)
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        InteractiveRotaryKnob("THR", thrText, thrNorm, AccentCyan) { thrNorm = it }
                        InteractiveRotaryKnob("RATIO", ratioText, ratioNorm, AccentCyan) { ratioNorm = it }
                        InteractiveRotaryKnob("ATTACK", attackText, attackNorm, AccentCyan) { attackNorm = it }
                        InteractiveRotaryKnob("RELEASE", releaseText, releaseNorm, AccentCyan) { releaseNorm = it }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        InteractiveRotaryKnob("CEILING", ceilingText, ceilingNorm, AccentAmber) { ceilingNorm = it }
                        InteractiveRotaryKnob("GAIN", gainText, gainNorm, AccentCyan) { gainNorm = it }
                        InteractiveRotaryKnob("KNEE", kneeText, kneeNorm, AccentAmber) { kneeNorm = it }
                        InteractiveRotaryKnob("MIX", mixText, mixNorm, AccentAmber) { mixNorm = it }
                    }
                }
            }

            // 5. Modules Carousel
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("MODULES (SWIPE FOR MORE)", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ModuleCard("Parametric EQ", AccentGreen, true)
                    ModuleCard("4-Band Comp", AccentCyan, true)
                    ModuleCard("Stereo Imager", AccentCyan, true)
                    ModuleCard("Tube Warmth", AccentAmber, true)
                    ModuleCard("True-Peak", AccentAmber, false)
                }
            }
        }
    }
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