package com.rafaaudio.dspglobalout.audio

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.rafaaudio.dspglobalout.data.CompressorBand
import com.rafaaudio.dspglobalout.data.CutFilterConfig
import com.rafaaudio.dspglobalout.data.DspModuleId
import com.rafaaudio.dspglobalout.data.DspUiState
import com.rafaaudio.dspglobalout.data.EqBand
import com.rafaaudio.dspglobalout.data.ImagerConfig
import com.rafaaudio.dspglobalout.data.LimiterConfig
import com.rafaaudio.dspglobalout.data.MeterLevels
import com.rafaaudio.dspglobalout.data.TubeConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.min

class AudioEngineController(private val context: Context) {
    val bridge = NativeDspBridge()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private val _activeOutputDevice = MutableStateFlow(detectActiveOutputDevice())
    val activeOutputDevice: StateFlow<String> = _activeOutputDevice.asStateFlow()

    private val _meters = MutableStateFlow(MeterLevels())
    val meters: StateFlow<MeterLevels> = _meters.asStateFlow()

    private val _engineRunning = MutableStateFlow(false)
    val engineRunning: StateFlow<Boolean> = _engineRunning.asStateFlow()

    private val _engineInfo = MutableStateFlow(
        if (bridge.isNativeLoaded) "Ready (Oboe C++17)" else "Preview Mode (Native libs unavailable)"
    )
    val engineInfo: StateFlow<String> = _engineInfo.asStateFlow()

    private var meterJob: Job? = null
    private var filePlaybackJob: Job? = null
    private val meterBuffer = FloatArray(12)

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            _activeOutputDevice.value = detectActiveOutputDevice()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            _activeOutputDevice.value = detectActiveOutputDevice()
        }
    }

    init {
        audioManager.registerAudioDeviceCallback(deviceCallback, Handler(Looper.getMainLooper()))
    }

    fun startEngine(state: DspUiState): Boolean {
        if (!bridge.isNativeLoaded) {
            _engineRunning.value = true
            _engineInfo.value = "Preview UI Mode (no native .so)"
            startMeterPolling()
            return true
        }
        val preferredRate = audioManager.getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE)?.toIntOrNull() ?: 48000
        val framesPerBurst = audioManager.getProperty(AudioManager.PROPERTY_OUTPUT_FRAMES_PER_BUFFER)?.toIntOrNull() ?: 192
        val ok = bridge.nativeStart(preferredRate, framesPerBurst)
        _engineRunning.value = ok
        _engineInfo.value = bridge.nativeGetEngineInfo()
        if (ok) {
            syncAllState(state)
            startMeterPolling()
        }
        return ok
    }

    fun stopEngine() {
        stopFilePlayback()
        meterJob?.cancel()
        meterJob = null
        if (bridge.isNativeLoaded) {
            bridge.nativeStop()
            _engineInfo.value = bridge.nativeGetEngineInfo()
        } else {
            _engineInfo.value = "Stopped"
        }
        _engineRunning.value = false
        _meters.value = MeterLevels()
    }

    fun syncAllState(state: DspUiState) {
        if (!bridge.isNativeLoaded) return
        bridge.nativeSetMasterParams(
            state.inputGainDb,
            state.outputGainDb,
            state.masterBalance,
            state.masterMuted,
            state.bypassAll
        )
        bridge.nativeSetTestTone(
            state.testSignalEnabled,
            state.testSignalMode.nativeCode,
            state.testSignalFreqHz,
            state.testSignalLevelDb
        )
        state.eqBands.forEach { pushEqBand(it) }
        pushCutFilters(state.cutFilters)
        state.compBands.forEach { pushCompBand(it) }
        pushTube(state.tube)
        pushImager(state.imager)
        pushLimiter(state.limiter)
        pushModuleOrder(state.moduleOrder)
    }

    fun pushMaster(inputGainDb: Float, outputGainDb: Float, balance: Float, muted: Boolean, bypassAll: Boolean) {
        if (bridge.isNativeLoaded) bridge.nativeSetMasterParams(inputGainDb, outputGainDb, balance, muted, bypassAll)
    }

    fun pushTestTone(enabled: Boolean, modeCode: Int, freqHz: Float, levelDb: Float) {
        if (bridge.isNativeLoaded) bridge.nativeSetTestTone(enabled, modeCode, freqHz, levelDb)
    }

    fun pushEqBand(band: EqBand) {
        if (bridge.isNativeLoaded) {
            bridge.nativeSetEqBand(band.index, band.enabled, band.freqHz, band.gainDb, band.q, band.type.nativeCode)
        }
    }

    fun pushCutFilters(cfg: CutFilterConfig) {
        if (bridge.isNativeLoaded) {
            bridge.nativeSetCutFilters(
                cfg.hpfEnabled, cfg.hpfFreqHz, cfg.hpfSlope.nativeOrder,
                cfg.lpfEnabled, cfg.lpfFreqHz, cfg.lpfSlope.nativeOrder
            )
        }
    }

    fun pushCompBand(band: CompressorBand) {
        if (bridge.isNativeLoaded) {
            bridge.nativeSetCompBand(
                band.index, band.enabled, band.thresholdDb, band.ratio,
                band.attackMs, band.releaseMs, band.makeupDb, band.kneeDb
            )
        }
    }

    fun pushTube(tube: TubeConfig) {
        if (bridge.isNativeLoaded) bridge.nativeSetTubeParams(tube.enabled, tube.drive, tube.mix, tube.warmth)
    }

    fun pushImager(imager: ImagerConfig) {
        if (bridge.isNativeLoaded) bridge.nativeSetImagerParams(imager.enabled, imager.width, imager.monoBassHz)
    }

    fun pushLimiter(limiter: LimiterConfig) {
        if (bridge.isNativeLoaded) {
            bridge.nativeSetLimiterParams(limiter.enabled, limiter.ceilingDb, limiter.releaseMs, limiter.softClip)
        }
    }

    fun pushModuleOrder(order: List<DspModuleId>) {
        if (bridge.isNativeLoaded) {
            bridge.nativeSetModuleOrder(order.map { it.nativeId }.toIntArray())
        }
    }

    fun playWavUri(uri: Uri, onFinished: () -> Unit): Result<String> {
        stopFilePlayback()
        return runCatching {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: error("Gagal membuka file audio.")
            require(bytes.size > 44 && String(bytes, 0, 4) == "RIFF" && String(bytes, 8, 4) == "WAVE") {
                "Format yang didukung saat ini: PCM 16-bit .WAV"
            }

            val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            var channels = 2
            var sampleRate = 48000
            var bitsPerSample = 16
            var dataOffset = 44
            var dataLength = bytes.size - 44

            var pos = 12
            while (pos + 8 <= bytes.size) {
                val chunkId = String(bytes, pos, 4)
                val chunkSize = buf.getInt(pos + 4)
                if (chunkSize < 0) break
                if (chunkId == "fmt " && pos + 8 + 16 <= bytes.size) {
                    channels = buf.getShort(pos + 10).toInt().coerceIn(1, 2)
                    sampleRate = buf.getInt(pos + 12).coerceAtLeast(8000)
                    bitsPerSample = buf.getShort(pos + 22).toInt()
                } else if (chunkId == "data") {
                    dataOffset = pos + 8
                    dataLength = min(chunkSize, bytes.size - dataOffset)
                    break
                }
                pos += 8 + chunkSize + (chunkSize and 1)
            }
            require(bitsPerSample == 16) { "Gunakan file WAV PCM 16-bit (ditemukan ${bitsPerSample}-bit)." }

            val bytesPerFrame = channels * 2
            val totalFrames = dataLength / bytesPerFrame
            val interleavedStereo = FloatArray(totalFrames * 2)
            for (f in 0 until totalFrames) {
                val base = dataOffset + f * bytesPerFrame
                val l = buf.getShort(base) / 32768f
                val r = if (channels == 2) buf.getShort(base + 2) / 32768f else l
                interleavedStereo[f * 2] = l
                interleavedStereo[f * 2 + 1] = r
            }

            filePlaybackJob = scope.launch {
                val chunkFrames = 1024
                val temp = FloatArray(chunkFrames * 2)
                var cursor = 0
                while (isActive && cursor < totalFrames) {
                    val remaining = totalFrames - cursor
                    val count = min(chunkFrames, remaining)
                    System.arraycopy(interleavedStereo, cursor * 2, temp, 0, count * 2)
                    val pushed = if (bridge.isNativeLoaded) {
                        bridge.nativePushPcmStereo(temp, count)
                    } else count
                    cursor += pushed
                    if (pushed == 0) delay(12) else delay(4)
                }
                onFinished()
            }
            "Memutar WAV (${totalFrames / sampleRate}s @ $sampleRate Hz)"
        }
    }

    fun stopFilePlayback() {
        filePlaybackJob?.cancel()
        filePlaybackJob = null
    }

    private fun startMeterPolling() {
        meterJob?.cancel()
        meterJob = scope.launch {
            while (isActive) {
                if (bridge.isNativeLoaded && _engineRunning.value) {
                    bridge.nativeGetMeters(meterBuffer)
                    _meters.value = MeterLevels(
                        peakL = meterBuffer[0],
                        peakR = meterBuffer[1],
                        rmsL = meterBuffer[2],
                        rmsR = meterBuffer[3],
                        lufsApprox = meterBuffer[4],
                        compGrDb = listOf(meterBuffer[5], meterBuffer[6], meterBuffer[7], meterBuffer[8]),
                        limiterGrDb = meterBuffer[9],
                        sampleRate = meterBuffer[10],
                        underruns = meterBuffer[11].toInt()
                    )
                }
                delay(33)
            }
        }
    }

    private fun detectActiveOutputDevice(): String {
        val outputs = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        val priority = listOf(
            AudioDeviceInfo.TYPE_USB_DEVICE,
            AudioDeviceInfo.TYPE_USB_HEADSET,
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_WIRED_HEADSET,
            AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
        )
        val selected = priority.firstNotNullOfOrNull { type -> outputs.firstOrNull { it.type == type } }
            ?: return "Speaker / Internal Audio"
        val kind = when (selected.type) {
            AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET -> "USB DAC"
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> "Bluetooth A2DP"
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET -> "Wired Audio"
            else -> "Internal Speaker"
        }
        val product = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            selected.productName?.toString()?.takeIf { it.isNotBlank() }
        } else null
        return if (product != null) "$kind • $product" else kind
    }

    fun release() {
        stopEngine()
        audioManager.unregisterAudioDeviceCallback(deviceCallback)
    }
}
