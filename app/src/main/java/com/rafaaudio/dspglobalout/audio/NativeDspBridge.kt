package com.rafaaudio.dspglobalout.audio

/**
 * JNI bridge ke mesin audio real-time C++17 / Google Oboe (libdspglobalout.so).
 * Nama metode WAJIB sinkron persis dengan app/src/main/cpp/dspglobalout.cpp.
 */
class NativeDspBridge {
    var isNativeLoaded: Boolean = false
        private set

    init {
        isNativeLoaded = try {
            System.loadLibrary("dspglobalout")
            true
        } catch (_: UnsatisfiedLinkError) {
            false
        }
    }

    external fun nativeStart(sampleRate: Int, framesPerBurst: Int): Boolean
    external fun nativeStop()
    external fun nativeSetMasterParams(
        inputGainDb: Float,
        outputGainDb: Float,
        balance: Float,
        muted: Boolean,
        bypassAll: Boolean
    )
    external fun nativeSetTestTone(
        enabled: Boolean,
        mode: Int,
        frequencyHz: Float,
        levelDb: Float
    )
    external fun nativeSetEqBand(
        index: Int,
        enabled: Boolean,
        freqHz: Float,
        gainDb: Float,
        q: Float,
        filterType: Int
    )
    external fun nativeSetCutFilters(
        hpfEnabled: Boolean,
        hpfFreqHz: Float,
        hpfSlopeOrder: Int,
        lpfEnabled: Boolean,
        lpfFreqHz: Float,
        lpfSlopeOrder: Int
    )
    external fun nativeSetCompBand(
        index: Int,
        enabled: Boolean,
        thresholdDb: Float,
        ratio: Float,
        attackMs: Float,
        releaseMs: Float,
        makeupDb: Float,
        kneeDb: Float
    )
    external fun nativeSetTubeParams(
        enabled: Boolean,
        drive: Float,
        mix: Float,
        warmth: Float
    )
    external fun nativeSetImagerParams(
        enabled: Boolean,
        width: Float,
        monoBassHz: Float
    )
    external fun nativeSetLimiterParams(
        enabled: Boolean,
        ceilingDb: Float,
        releaseMs: Float,
        softClip: Boolean
    )
    external fun nativeSetModuleOrder(order: IntArray)
    external fun nativePushPcmStereo(interleavedStereo: FloatArray, frameCount: Int): Int
    external fun nativeGetMeters(outMeters: FloatArray)
    external fun nativeGetEngineInfo(): String
}
