package com.rafaaudio.dspglobalout

import android.app.Application
import com.rafaaudio.dspglobalout.audio.AudioEngineController
import com.rafaaudio.dspglobalout.data.PresetRepository

class DspApplication : Application() {
    lateinit var presetRepository: PresetRepository
        private set

    lateinit var audioController: AudioEngineController
        private set

    override fun onCreate() {
        super.onCreate()
        presetRepository = PresetRepository(applicationContext)
        audioController = AudioEngineController(applicationContext)
    }
}
