package com.rafaaudio.dspglobalout.ui

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.rafaaudio.dspglobalout.DspApplication
import com.rafaaudio.dspglobalout.audio.DspEngineService
import com.rafaaudio.dspglobalout.data.AudioBackendMode
import com.rafaaudio.dspglobalout.data.AutoEqParser
import com.rafaaudio.dspglobalout.data.CompressorBand
import com.rafaaudio.dspglobalout.data.CutFilterConfig
import com.rafaaudio.dspglobalout.data.DspModuleId
import com.rafaaudio.dspglobalout.data.DspPreset
import com.rafaaudio.dspglobalout.data.DspUiState
import com.rafaaudio.dspglobalout.data.EqBand
import com.rafaaudio.dspglobalout.data.FactoryPresets
import com.rafaaudio.dspglobalout.data.ImagerConfig
import com.rafaaudio.dspglobalout.data.LicenseManager
import com.rafaaudio.dspglobalout.data.LimiterConfig
import com.rafaaudio.dspglobalout.data.TestSignalMode
import com.rafaaudio.dspglobalout.data.TubeConfig
import com.rafaaudio.dspglobalout.data.defaultEqBands
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

class DspViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as DspApplication
    private val controller = app.audioController
    private val repository = app.presetRepository

    private var userPresetsCache: List<DspPreset> = emptyList()

    private val _uiState = MutableStateFlow(DspUiState())
    val uiState: StateFlow<DspUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                controller.engineRunning,
                controller.engineInfo,
                controller.activeOutputDevice,
                controller.meters
            ) { running, info, device, meters ->
                Quad(running, info, device, meters)
            }.collect { (running, info, device, meters) ->
                _uiState.update {
                    it.copy(
                        engineRunning = running,
                        engineInfo = info,
                        activeOutputDevice = device,
                        meters = meters
                    )
                }
            }
        }

        viewModelScope.launch {
            combine(
                repository.userPresetsFlow,
                repository.activePresetIdFlow
            ) { userPresets, activeId ->
                userPresetsCache = userPresets
                Pair(FactoryPresets.all + userPresets, activeId)
            }.collect { (allPresets, activeId) ->
                _uiState.update {
                    it.copy(presets = allPresets, activePresetId = activeId)
                }
            }
        }
    }

    fun toggleEngine() {
        val current = _uiState.value
        if (current.engineRunning) {
            controller.stopEngine()
            DspEngineService.stop(getApplication())
            setStatus("Mesin DSP dihentikan.")
        } else {
            val ok = controller.startEngine(current)
            if (ok) {
                DspEngineService.start(getApplication())
                setStatus("Mesin DSP Oboe aktif.")
            } else {
                setStatus("Gagal membuka Oboe stream.")
            }
        }
    }

    fun toggleBypassAll() {
        _uiState.update { state ->
            val next = !state.bypassAll
            controller.pushMaster(state.inputGainDb, state.outputGainDb, state.masterBalance, state.masterMuted, next)
            state.copy(
                bypassAll = next,
                backendMode = if (next) AudioBackendMode.BYPASS_SAFE else AudioBackendMode.PREVIEW_NATIVE
            )
        }
    }

    fun setInputGain(db: Float) {
        val clamped = db.coerceIn(-24f, 24f)
        _uiState.update { state ->
            controller.pushMaster(clamped, state.outputGainDb, state.masterBalance, state.masterMuted, state.bypassAll)
            state.copy(inputGainDb = clamped)
        }
    }

    fun setOutputGain(db: Float) {
        val clamped = db.coerceIn(-48f, 12f)
        _uiState.update { state ->
            controller.pushMaster(state.inputGainDb, clamped, state.masterBalance, state.masterMuted, state.bypassAll)
            state.copy(outputGainDb = clamped)
        }
    }

    fun setMasterBalance(balance: Float) {
        val clamped = balance.coerceIn(-1f, 1f)
        _uiState.update { state ->
            controller.pushMaster(state.inputGainDb, state.outputGainDb, clamped, state.masterMuted, state.bypassAll)
            state.copy(masterBalance = clamped)
        }
    }

    fun toggleMasterMute() {
        _uiState.update { state ->
            val next = !state.masterMuted
            controller.pushMaster(state.inputGainDb, state.outputGainDb, state.masterBalance, next, state.bypassAll)
            state.copy(masterMuted = next)
        }
    }

    fun toggleTestSignal() {
        if (!_uiState.value.engineRunning) {
            toggleEngine()
        }
        _uiState.update { state ->
            val next = !state.testSignalEnabled
            controller.pushTestTone(next, state.testSignalMode.nativeCode, state.testSignalFreqHz, state.testSignalLevelDb)
            state.copy(testSignalEnabled = next)
        }
    }

    fun setTestSignalMode(mode: TestSignalMode) {
        _uiState.update { state ->
            controller.pushTestTone(state.testSignalEnabled, mode.nativeCode, state.testSignalFreqHz, state.testSignalLevelDb)
            state.copy(testSignalMode = mode)
        }
    }

    fun setTestSignalLevel(db: Float) {
        val clamped = db.coerceIn(-48f, 0f)
        _uiState.update { state ->
            controller.pushTestTone(state.testSignalEnabled, state.testSignalMode.nativeCode, state.testSignalFreqHz, clamped)
            state.copy(testSignalLevelDb = clamped)
        }
    }

    fun loadAndPlayAudioUri(uri: Uri) {
        val name = resolveDisplayName(uri) ?: "track.wav"
        if (!_uiState.value.engineRunning) {
            toggleEngine()
        }
        val result = controller.playWavUri(uri) {
            _uiState.update { it.copy(isPlayingFile = false, statusMessage = "Pemutaran selesai.") }
        }
        result.onSuccess { msg ->
            _uiState.update { it.copy(loadedFileName = name, isPlayingFile = true, statusMessage = "$name • $msg") }
        }.onFailure { err ->
            _uiState.update { it.copy(isPlayingFile = false, statusMessage = err.message ?: "Gagal memutar file.") }
        }
    }

    fun stopLocalTrack() {
        controller.stopFilePlayback()
        _uiState.update { it.copy(isPlayingFile = false, statusMessage = "Track lokal dihentikan.") }
    }

    fun selectEqBand(index: Int) {
        _uiState.update { it.copy(selectedEqBand = index.coerceIn(0, 4)) }
    }

    fun updateEqBand(index: Int, transform: (EqBand) -> EqBand) {
        _uiState.update { state ->
            val updated = state.eqBands.map { b ->
                if (b.index == index) {
                    val nb = transform(b)
                    controller.pushEqBand(nb)
                    nb
                } else b
            }
            state.copy(eqBands = updated)
        }
    }

    fun updateCutFilters(transform: (CutFilterConfig) -> CutFilterConfig) {
        _uiState.update { state ->
            val next = transform(state.cutFilters)
            controller.pushCutFilters(next)
            state.copy(cutFilters = next)
        }
    }

    fun resetEqFlat() {
        val flat = defaultEqBands()
        flat.forEach { controller.pushEqBand(it) }
        val cuts = CutFilterConfig()
        controller.pushCutFilters(cuts)
        _uiState.update { it.copy(eqBands = flat, cutFilters = cuts, statusMessage = "EQ di-reset ke Flat.") }
    }

    fun selectCompBand(index: Int) {
        _uiState.update { it.copy(selectedCompBand = index.coerceIn(0, 3)) }
    }

    fun updateCompBand(index: Int, transform: (CompressorBand) -> CompressorBand) {
        _uiState.update { state ->
            val updated = state.compBands.map { c ->
                if (c.index == index) {
                    val nc = transform(c)
                    controller.pushCompBand(nc)
                    nc
                } else c
            }
            state.copy(compBands = updated)
        }
    }

    fun updateTube(transform: (TubeConfig) -> TubeConfig) {
        _uiState.update { state ->
            val next = transform(state.tube)
            controller.pushTube(next)
            state.copy(tube = next)
        }
    }

    fun updateImager(transform: (ImagerConfig) -> ImagerConfig) {
        _uiState.update { state ->
            val next = transform(state.imager)
            controller.pushImager(next)
            state.copy(imager = next)
        }
    }

    fun updateLimiter(transform: (LimiterConfig) -> LimiterConfig) {
        _uiState.update { state ->
            val next = transform(state.limiter)
            controller.pushLimiter(next)
            state.copy(limiter = next)
        }
    }

    fun moveModule(index: Int, direction: Int) {
        _uiState.update { state ->
            val target = index + direction
            if (target !in state.moduleOrder.indices) return@update state
            val mutable = state.moduleOrder.toMutableList()
            val item = mutable.removeAt(index)
            mutable.add(target, item)
            controller.pushModuleOrder(mutable)
            state.copy(moduleOrder = mutable, statusMessage = "Urutan modul diperbarui.")
        }
    }

    fun toggleModuleEnabled(module: DspModuleId) {
        when (module) {
            DspModuleId.EQ -> _uiState.update { state ->
                val anyOn = state.eqBands.any { it.enabled }
                val updated = state.eqBands.map { b -> b.copy(enabled = !anyOn).also { controller.pushEqBand(it) } }
                state.copy(eqBands = updated)
            }
            DspModuleId.COMP -> _uiState.update { state ->
                val anyOn = state.compBands.any { it.enabled }
                val updated = state.compBands.map { c -> c.copy(enabled = !anyOn).also { controller.pushCompBand(it) } }
                state.copy(compBands = updated)
            }
            DspModuleId.TUBE -> updateTube { it.copy(enabled = !it.enabled) }
            DspModuleId.IMAGER -> updateImager { it.copy(enabled = !it.enabled) }
            DspModuleId.LIMITER -> updateLimiter { it.copy(enabled = !it.enabled) }
        }
    }

    fun applyPreset(preset: DspPreset) {
        _uiState.update { state ->
            val updated = state.copy(
                eqBands = preset.eqBands,
                cutFilters = preset.cutFilters,
                compBands = preset.compBands,
                tube = preset.tube,
                imager = preset.imager,
                limiter = preset.limiter,
                moduleOrder = preset.moduleOrder,
                activePresetId = preset.id,
                statusMessage = "Preset aktif: ${preset.name}"
            )
            controller.syncAllState(updated)
            updated
        }
        viewModelScope.launch { repository.setActivePresetId(preset.id) }
    }

    fun saveCurrentAsPreset(name: String, category: String = "Custom") {
        val cleanName = name.trim().ifBlank { "Preset RAFA" }
        val state = _uiState.value
        val preset = DspPreset(
            id = "user_${UUID.randomUUID().toString().take(8)}",
            name = cleanName,
            category = category,
            isFactory = false,
            eqBands = state.eqBands,
            cutFilters = state.cutFilters,
            compBands = state.compBands,
            tube = state.tube,
            imager = state.imager,
            limiter = state.limiter,
            moduleOrder = state.moduleOrder
        )
        viewModelScope.launch {
            repository.saveUserPreset(preset, userPresetsCache)
            setStatus("Preset '$cleanName' disimpan.")
        }
    }

    fun deleteUserPreset(presetId: String) {
        viewModelScope.launch {
            repository.deleteUserPreset(presetId, userPresetsCache)
            setStatus("Preset kustom dihapus.")
        }
    }

    fun importAutoEqText(rawText: String) {
        val parsed = AutoEqParser.parseToFiveBands(rawText, _uiState.value.eqBands)
        parsed.forEach { controller.pushEqBand(it) }
        _uiState.update { it.copy(eqBands = parsed, statusMessage = "Profil AutoEQ diterapkan ke 5-Band EQ.") }
    }

    fun activateSerial(serial: String) {
        val valid = LicenseManager.verifyOfflineSerial(serial)
        _uiState.update {
            if (valid) {
                it.copy(licenseActivated = true, licenseStatus = "Lisensi PRO Aktif ($serial)", statusMessage = "Serial valid! Terima kasih.")
            } else {
                it.copy(statusMessage = "Format serial tidak valid. Contoh uji: ${LicenseManager.generateExampleSerial()}")
            }
        }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    private fun setStatus(msg: String) {
        _uiState.update { it.copy(statusMessage = msg) }
    }

    private fun resolveDisplayName(uri: Uri): String? = runCatching {
        getApplication<Application>().contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (cursor.moveToFirst() && idx >= 0) cursor.getString(idx) else null
        }
    }.getOrNull()

    private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)
}
