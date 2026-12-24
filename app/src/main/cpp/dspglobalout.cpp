#include <jni.h>
#include <oboe/Oboe.h>
#include <android/log.h>

#include <algorithm>
#include <array>
#include <atomic>
#include <cmath>
#include <cstdint>
#include <cstring>
#include <memory>
#include <string>

#define LOG_TAG "RafaDSP"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

namespace {

constexpr double kPi = 3.14159265358979323846;
constexpr int kNumEqBands = 5;
constexpr int kNumCompBands = 4;
constexpr int kNumModules = 5;
constexpr float kMinGainLinear = 1e-6f;
constexpr size_t kRingFrames = 65536; // ~1.36s stereo buffer at 48 kHz

inline float dbToLinear(float db) {
    return std::pow(10.0f, db / 20.0f);
}

inline float linearToDb(float lin) {
    return 20.0f * std::log10(std::max(lin, kMinGainLinear));
}

inline float sanitize(float x) {
    if (!std::isfinite(x)) return 0.0f;
    if (std::abs(x) < 1e-20f) return 0.0f;
    return std::clamp(x, -4.0f, 4.0f);
}

// RBJ Stereo Biquad Filter (Direct Form I — rock-solid stability)
struct Biquad {
    float b0 = 1.0f, b1 = 0.0f, b2 = 0.0f;
    float a1 = 0.0f, a2 = 0.0f;
    float x1L = 0.0f, x2L = 0.0f, y1L = 0.0f, y2L = 0.0f;
    float x1R = 0.0f, x2R = 0.0f, y1R = 0.0f, y2R = 0.0f;

    void resetState() {
        x1L = x2L = y1L = y2L = 0.0f;
        x1R = x2R = y1R = y2R = 0.0f;
    }

    void setBypass() {
        b0 = 1.0f; b1 = 0.0f; b2 = 0.0f; a1 = 0.0f; a2 = 0.0f;
    }

    // type: 0 = LowShelf, 1 = Peaking, 2 = HighShelf, 3 = LowPass, 4 = HighPass
    void configure(int type, double sampleRate, double freqHz, double gainDb, double q) {
        freqHz = std::clamp(freqHz, 15.0, sampleRate * 0.46);
        q = std::clamp(q, 0.2, 16.0);
        const double omega = 2.0 * kPi * freqHz / sampleRate;
        const double sn = std::sin(omega);
        const double cs = std::cos(omega);
        const double alpha = sn / (2.0 * q);
        const double A = std::pow(10.0, gainDb / 40.0);

        double rb0 = 1.0, rb1 = 0.0, rb2 = 0.0, ra0 = 1.0, ra1 = 0.0, ra2 = 0.0;

        switch (type) {
            case 0: { // Low Shelf
                const double beta = std::sqrt(A) / q;
                rb0 = A * ((A + 1.0) - (A - 1.0) * cs + beta * sn);
                rb1 = 2.0 * A * ((A - 1.0) - (A + 1.0) * cs);
                rb2 = A * ((A + 1.0) - (A - 1.0) * cs - beta * sn);
                ra0 = (A + 1.0) + (A - 1.0) * cs + beta * sn;
                ra1 = -2.0 * ((A - 1.0) + (A + 1.0) * cs);
                ra2 = (A + 1.0) + (A - 1.0) * cs - beta * sn;
                break;
            }
            case 1: { // Peaking EQ
                rb0 = 1.0 + alpha * A;
                rb1 = -2.0 * cs;
                rb2 = 1.0 - alpha * A;
                ra0 = 1.0 + alpha / A;
                ra1 = -2.0 * cs;
                ra2 = 1.0 - alpha / A;
                break;
            }
            case 2: { // High Shelf
                const double beta = std::sqrt(A) / q;
                rb0 = A * ((A + 1.0) + (A - 1.0) * cs + beta * sn);
                rb1 = -2.0 * A * ((A - 1.0) + (A + 1.0) * cs);
                rb2 = A * ((A + 1.0) + (A - 1.0) * cs - beta * sn);
                ra0 = (A + 1.0) - (A - 1.0) * cs + beta * sn;
                ra1 = 2.0 * ((A - 1.0) - (A + 1.0) * cs);
                ra2 = (A + 1.0) - (A - 1.0) * cs - beta * sn;
                break;
            }
            case 3: { // Low-Pass
                rb0 = (1.0 - cs) * 0.5;
                rb1 = 1.0 - cs;
                rb2 = (1.0 - cs) * 0.5;
                ra0 = 1.0 + alpha;
                ra1 = -2.0 * cs;
                ra2 = 1.0 - alpha;
                break;
            }
            case 4: { // High-Pass
                rb0 = (1.0 + cs) * 0.5;
                rb1 = -(1.0 + cs);
                rb2 = (1.0 + cs) * 0.5;
                ra0 = 1.0 + alpha;
                ra1 = -2.0 * cs;
                ra2 = 1.0 - alpha;
                break;
            }
            default:
                break;
        }

        b0 = static_cast<float>(rb0 / ra0);
        b1 = static_cast<float>(rb1 / ra0);
        b2 = static_cast<float>(rb2 / ra0);
        a1 = static_cast<float>(ra1 / ra0);
        a2 = static_cast<float>(ra2 / ra0);
    }

    inline void processStereo(float& l, float& r) {
        const float outL = b0 * l + b1 * x1L + b2 * x2L - a1 * y1L - a2 * y2L;
        x2L = x1L; x1L = l; y2L = y1L; y1L = sanitize(outL);
        l = y1L;

        const float outR = b0 * r + b1 * x1R + b2 * x2R - a1 * y1R - a2 * y2R;
        x2R = x1R; x1R = r; y2R = y1R; y1R = sanitize(outR);
        r = y1R;
    }
};

struct LR4Crossover {
    Biquad lp1, lp2, hp1, hp2;

    void configure(double sampleRate, double freqHz) {
        constexpr double qButterworth = 0.7071067811865476;
        lp1.configure(3, sampleRate, freqHz, 0.0, qButterworth);
        lp2.configure(3, sampleRate, freqHz, 0.0, qButterworth);
        hp1.configure(4, sampleRate, freqHz, 0.0, qButterworth);
        hp2.configure(4, sampleRate, freqHz, 0.0, qButterworth);
    }

    void reset() {
        lp1.resetState(); lp2.resetState();
        hp1.resetState(); hp2.resetState();
    }

    inline void split(float inL, float inR, float& lowL, float& lowR, float& highL, float& highR) {
        lowL = inL; lowR = inR;
        lp1.processStereo(lowL, lowR);
        lp2.processStereo(lowL, lowR);

        highL = inL; highR = inR;
        hp1.processStereo(highL, highR);
        hp2.processStereo(highL, highR);
    }
};

struct EqBandParamsAtomic {
    std::atomic<bool> enabled{true};
    std::atomic<float> freqHz{1000.0f};
    std::atomic<float> gainDb{0.0f};
    std::atomic<float> q{1.0f};
    std::atomic<int> type{1};
};

struct EqBandCached {
    bool enabled = true;
    float freqHz = -1.0f;
    float gainDb = 0.0f;
    float q = 1.0f;
    int type = 1;
};

struct CompBandParamsAtomic {
    std::atomic<bool> enabled{true};
    std::atomic<float> thresholdDb{-18.0f};
    std::atomic<float> ratio{3.0f};
    std::atomic<float> attackMs{12.0f};
    std::atomic<float> releaseMs{120.0f};
    std::atomic<float> makeupDb{0.0f};
    std::atomic<float> kneeDb{4.0f};
};

struct CompBandState {
    float envLinear = 0.0f;
    float lastGrDb = 0.0f;
};

// Lock-free SPSC stereo float ring buffer
struct StereoRingBuffer {
    std::array<float, kRingFrames * 2> data{};
    std::atomic<size_t> writePos{0};
    std::atomic<size_t> readPos{0};

    int push(const float* interleavedStereo, int frames) {
        if (frames <= 0) return 0;
        const size_t wp = writePos.load(std::memory_order_relaxed);
        const size_t rp = readPos.load(std::memory_order_acquire);
        const size_t freeFrames = (kRingFrames - 1) - ((wp - rp) & (kRingFrames - 1));
        const size_t toWrite = std::min(static_cast<size_t>(frames), freeFrames);
        for (size_t i = 0; i < toWrite; ++i) {
            const size_t idx = ((wp + i) & (kRingFrames - 1)) * 2;
            data[idx] = interleavedStereo[i * 2];
            data[idx + 1] = interleavedStereo[i * 2 + 1];
        }
        writePos.store((wp + toWrite) & (kRingFrames - 1), std::memory_order_release);
        return static_cast<int>(toWrite);
    }

    bool pop(float& l, float& r) {
        const size_t rp = readPos.load(std::memory_order_relaxed);
        const size_t wp = writePos.load(std::memory_order_acquire);
        if (rp == wp) return false;
        const size_t idx = rp * 2;
        l = data[idx];
        r = data[idx + 1];
        readPos.store((rp + 1) & (kRingFrames - 1), std::memory_order_release);
        return true;
    }

    void clear() {
        readPos.store(0, std::memory_order_relaxed);
        writePos.store(0, std::memory_order_relaxed);
    }
};

class RafaDspEngine : public oboe::AudioStreamDataCallback, public oboe::AudioStreamErrorCallback {
public:
    bool start(int requestedRate, int requestedBurst) {
        stop();

        oboe::AudioStreamBuilder builder;
        builder.setDirection(oboe::Direction::Output)
               ->setPerformanceMode(oboe::PerformanceMode::LowLatency)
               ->setSharingMode(oboe::SharingMode::Shared)
               ->setFormat(oboe::AudioFormat::Float)
               ->setChannelCount(oboe::ChannelCount::Stereo)
               ->setDataCallback(this)
               ->setErrorCallback(this);

        if (requestedRate > 0) builder.setSampleRate(requestedRate);
        if (requestedBurst > 0) builder.setFramesPerDataCallback(requestedBurst);

        const oboe::Result result = builder.openStream(mStream);
        if (result != oboe::Result::OK || !mStream) {
            LOGE("Failed to open Oboe stream: %s", oboe::convertToText(result));
            mLastError = std::string(oboe::convertToText(result));
            return false;
        }

        mSampleRate.store(static_cast<float>(mStream->getSampleRate()), std::memory_order_relaxed);
        reconfigureFilters(mStream->getSampleRate());

        const oboe::Result startResult = mStream->requestStart();
        if (startResult != oboe::Result::OK) {
            LOGE("Failed to start Oboe stream: %s", oboe::convertToText(startResult));
            mLastError = std::string(oboe::convertToText(startResult));
            mStream->close();
            mStream.reset();
            return false;
        }

        mRunning.store(true, std::memory_order_release);
        mLastError.clear();
        LOGI("Oboe stream started: %d Hz, burst %d", mStream->getSampleRate(), mStream->getFramesPerBurst());
        return true;
    }

    void stop() {
        mRunning.store(false, std::memory_order_release);
        if (mStream) {
            mStream->stop();
            mStream->close();
            mStream.reset();
        }
    }

    void setMasterParams(float inputGainDb, float outputGainDb, float balance, bool muted, bool bypassAll) {
        mInputGainDb.store(std::clamp(inputGainDb, -24.0f, 24.0f), std::memory_order_relaxed);
        mOutputGainDb.store(std::clamp(outputGainDb, -48.0f, 12.0f), std::memory_order_relaxed);
        mBalance.store(std::clamp(balance, -1.0f, 1.0f), std::memory_order_relaxed);
        mMuted.store(muted, std::memory_order_relaxed);
        mBypassAll.store(bypassAll, std::memory_order_relaxed);
    }

    void setTestTone(bool enabled, int mode, float freqHz, float levelDb) {
        mTestToneEnabled.store(enabled, std::memory_order_relaxed);
        mTestToneMode.store(mode, std::memory_order_relaxed);
        mTestToneFreq.store(std::clamp(freqHz, 30.0f, 16000.0f), std::memory_order_relaxed);
        mTestToneLevelDb.store(std::clamp(levelDb, -48.0f, 0.0f), std::memory_order_relaxed);
    }

    void setEqBand(int idx, bool enabled, float freqHz, float gainDb, float q, int type) {
        if (idx < 0 || idx >= kNumEqBands) return;
        mEqAtomic[idx].enabled.store(enabled, std::memory_order_relaxed);
        mEqAtomic[idx].freqHz.store(freqHz, std::memory_order_relaxed);
        mEqAtomic[idx].gainDb.store(std::clamp(gainDb, -18.0f, 18.0f), std::memory_order_relaxed);
        mEqAtomic[idx].q.store(std::clamp(q, 0.25f, 12.0f), std::memory_order_relaxed);
        mEqAtomic[idx].type.store(type, std::memory_order_relaxed);
    }

    void setCutFilters(bool hpfOn, float hpfFreq, int hpfOrder, bool lpfOn, float lpfFreq, int lpfOrder) {
        mHpfEnabled.store(hpfOn, std::memory_order_relaxed);
        mHpfFreq.store(std::clamp(hpfFreq, 20.0f, 600.0f), std::memory_order_relaxed);
        mHpfOrder.store(hpfOrder == 2 ? 2 : 1, std::memory_order_relaxed);
        mLpfEnabled.store(lpfOn, std::memory_order_relaxed);
        mLpfFreq.store(std::clamp(lpfFreq, 2500.0f, 20000.0f), std::memory_order_relaxed);
        mLpfOrder.store(lpfOrder == 2 ? 2 : 1, std::memory_order_relaxed);
    }

    void setCompBand(int idx, bool enabled, float thresh, float ratio, float attack, float release, float makeup, float knee) {
        if (idx < 0 || idx >= kNumCompBands) return;
        mCompAtomic[idx].enabled.store(enabled, std::memory_order_relaxed);
        mCompAtomic[idx].thresholdDb.store(std::clamp(thresh, -48.0f, 0.0f), std::memory_order_relaxed);
        mCompAtomic[idx].ratio.store(std::clamp(ratio, 1.0f, 20.0f), std::memory_order_relaxed);
        mCompAtomic[idx].attackMs.store(std::clamp(attack, 0.5f, 200.0f), std::memory_order_relaxed);
        mCompAtomic[idx].releaseMs.store(std::clamp(release, 10.0f, 1500.0f), std::memory_order_relaxed);
        mCompAtomic[idx].makeupDb.store(std::clamp(makeup, -12.0f, 18.0f), std::memory_order_relaxed);
        mCompAtomic[idx].kneeDb.store(std::clamp(knee, 0.0f, 12.0f), std::memory_order_relaxed);
    }

    void setTubeParams(bool enabled, float drive, float mix, float warmth) {
        mTubeEnabled.store(enabled, std::memory_order_relaxed);
        mTubeDrive.store(std::clamp(drive, 0.0f, 1.0f), std::memory_order_relaxed);
        mTubeMix.store(std::clamp(mix, 0.0f, 1.0f), std::memory_order_relaxed);
        mTubeWarmth.store(std::clamp(warmth, 0.0f, 1.0f), std::memory_order_relaxed);
    }

    void setImagerParams(bool enabled, float width, float monoBassHz) {
        mImagerEnabled.store(enabled, std::memory_order_relaxed);
        mImagerWidth.store(std::clamp(width, 0.0f, 2.0f), std::memory_order_relaxed);
        mImagerMonoBassHz.store(std::clamp(monoBassHz, 40.0f, 300.0f), std::memory_order_relaxed);
    }

    void setLimiterParams(bool enabled, float ceilingDb, float releaseMs, bool softClip) {
        mLimiterEnabled.store(enabled, std::memory_order_relaxed);
        mLimiterCeilingDb.store(std::clamp(ceilingDb, -12.0f, 0.0f), std::memory_order_relaxed);
        mLimiterReleaseMs.store(std::clamp(releaseMs, 10.0f, 800.0f), std::memory_order_relaxed);
        mLimiterSoftClip.store(softClip, std::memory_order_relaxed);
    }

    void setModuleOrder(const int* order, int len) {
        if (len != kNumModules) return;
        for (int i = 0; i < kNumModules; ++i) {
            mModuleOrder[i].store(std::clamp(order[i], 0, kNumModules - 1), std::memory_order_relaxed);
        }
    }

    int pushPcmStereo(const float* samples, int frames) {
        return mRingBuffer.push(samples, frames);
    }

    void readMeters(float* out12) const {
        out12[0] = mPeakL.load(std::memory_order_relaxed);
        out12[1] = mPeakR.load(std::memory_order_relaxed);
        out12[2] = mRmsL.load(std::memory_order_relaxed);
        out12[3] = mRmsR.load(std::memory_order_relaxed);
        out12[4] = mLufsApprox.load(std::memory_order_relaxed);
        for (int i = 0; i < kNumCompBands; ++i) {
            out12[5 + i] = mCompGrDb[i].load(std::memory_order_relaxed);
        }
        out12[9] = mLimiterGrDb.load(std::memory_order_relaxed);
        out12[10] = mSampleRate.load(std::memory_order_relaxed);
        out12[11] = static_cast<float>(mUnderruns.load(std::memory_order_relaxed));
    }

    std::string getEngineInfo() const {
        if (!mStream) {
            return mLastError.empty() ? "Stopped" : ("Error: " + mLastError);
        }
        return "Oboe " + std::string(oboe::convertToText(mStream->getAudioApi())) +
               " | " + std::to_string(mStream->getSampleRate()) + " Hz | Burst " +
               std::to_string(mStream->getFramesPerBurst());
    }

    oboe::DataCallbackResult onAudioReady(oboe::AudioStream* stream, void* audioData, int32_t numFrames) override {
        float* out = static_cast<float*>(audioData);
        const double sr = static_cast<double>(stream->getSampleRate());

        if (mStream) {
            auto xruns = mStream->getXRunCount();
            if (xruns) {
                mUnderruns.store(xruns.value(), std::memory_order_relaxed);
            }
        }

        syncFilterCoefficientsIfNeeded(sr);

        const float inputGain = dbToLinear(mInputGainDb.load(std::memory_order_relaxed));
        const float outputGain = dbToLinear(mOutputGainDb.load(std::memory_order_relaxed));
        const float balance = mBalance.load(std::memory_order_relaxed);
        const bool muted = mMuted.load(std::memory_order_relaxed);
        const bool bypass = mBypassAll.load(std::memory_order_relaxed);

        const bool toneOn = mTestToneEnabled.load(std::memory_order_relaxed);
        const int toneMode = mTestToneMode.load(std::memory_order_relaxed);
        const float toneFreq = mTestToneFreq.load(std::memory_order_relaxed);
        const float toneAmp = dbToLinear(mTestToneLevelDb.load(std::memory_order_relaxed));

        const float balL = balance > 0.0f ? (1.0f - balance) : 1.0f;
        const float balR = balance < 0.0f ? (1.0f + balance) : 1.0f;

        int order[kNumModules];
        for (int i = 0; i < kNumModules; ++i) {
            order[i] = mModuleOrder[i].load(std::memory_order_relaxed);
        }

        float blockPeakL = 0.0f, blockPeakR = 0.0f;
        double sumSqL = 0.0, sumSqR = 0.0;

        for (int32_t n = 0; n < numFrames; ++n) {
            float l = 0.0f, r = 0.0f;

            // Pull from local PCM ring buffer if available
            float ringL = 0.0f, ringR = 0.0f;
            const bool hasRing = mRingBuffer.pop(ringL, ringR);
            if (hasRing) {
                l += ringL;
                r += ringR;
            }

            // Internal audio audition / test signal generator
            if (toneOn) {
                float s = generateTestSample(toneMode, toneFreq, sr) * toneAmp;
                l += s;
                r += s * (toneMode == 2 ? 0.92f : 1.0f);
            }

            l *= inputGain;
            r *= inputGain;

            if (!bypass) {
                for (int step = 0; step < kNumModules; ++step) {
                    switch (order[step]) {
                        case 0: processEq(l, r); break;
                        case 1: processMultibandComp(l, r, sr); break;
                        case 2: processTube(l, r); break;
                        case 3: processImager(l, r); break;
                        case 4: processLimiter(l, r, sr); break;
                        default: break;
                    }
                }
            } else {
                mLimiterGrDb.store(0.0f, std::memory_order_relaxed);
                for (int i = 0; i < kNumCompBands; ++i) {
                    mCompGrDb[i].store(0.0f, std::memory_order_relaxed);
                }
            }

            l = sanitize(l * outputGain * balL);
            r = sanitize(r * outputGain * balR);

            if (muted) {
                l = 0.0f;
                r = 0.0f;
            }

            // Final absolute clip guard
            l = std::clamp(l, -1.0f, 1.0f);
            r = std::clamp(r, -1.0f, 1.0f);

            out[n * 2] = l;
            out[n * 2 + 1] = r;

            blockPeakL = std::max(blockPeakL, std::abs(l));
            blockPeakR = std::max(blockPeakR, std::abs(r));
            sumSqL += static_cast<double>(l) * l;
            sumSqR += static_cast<double>(r) * r;
        }

        const float rmsL = std::sqrt(static_cast<float>(sumSqL / std::max(numFrames, 1)));
        const float rmsR = std::sqrt(static_cast<float>(sumSqR / std::max(numFrames, 1)));
        const float rmsMono = 0.5f * (rmsL + rmsR);

        // Smooth decay for UI meters
        mPeakL.store(std::max(blockPeakL, mPeakL.load(std::memory_order_relaxed) * 0.85f), std::memory_order_relaxed);
        mPeakR.store(std::max(blockPeakR, mPeakR.load(std::memory_order_relaxed) * 0.85f), std::memory_order_relaxed);
        mRmsL.store(mRmsL.load(std::memory_order_relaxed) * 0.7f + rmsL * 0.3f, std::memory_order_relaxed);
        mRmsR.store(mRmsR.load(std::memory_order_relaxed) * 0.7f + rmsR * 0.3f, std::memory_order_relaxed);

        const float lufsNow = linearToDb(rmsMono) - 0.691f;
        mLufsApprox.store(mLufsApprox.load(std::memory_order_relaxed) * 0.8f + lufsNow * 0.2f, std::memory_order_relaxed);

        return oboe::DataCallbackResult::Continue;
    }

    void onErrorAfterClose(oboe::AudioStream*, oboe::Result error) override {
        LOGE("Oboe stream error after close: %s. Re-initializing...", oboe::convertToText(error));
        if (mRunning.load(std::memory_order_acquire) && error == oboe::Result::ErrorDisconnected) {
            start(static_cast<int>(mSampleRate.load(std::memory_order_relaxed)), 0);
        }
    }

private:
    void reconfigureFilters(double sr) {
        mSplitMid.configure(sr, 800.0);
        mSplitLow.configure(sr, 160.0);
        mSplitHigh.configure(sr, 4000.0);
        mBassSplit.configure(sr, mImagerMonoBassHz.load(std::memory_order_relaxed));
        mCachedMonoBassHz = mImagerMonoBassHz.load(std::memory_order_relaxed);

        for (int i = 0; i < kNumEqBands; ++i) {
            mEqFilters[i].resetState();
            mEqCached[i].freqHz = -1.0f;
        }
        mHpf1.resetState(); mHpf2.resetState();
        mLpf1.resetState(); mLpf2.resetState();
        mCachedHpfFreq = -1.0f;
        mCachedLpfFreq = -1.0f;
        syncFilterCoefficientsIfNeeded(sr);
    }

    void syncFilterCoefficientsIfNeeded(double sr) {
        for (int i = 0; i < kNumEqBands; ++i) {
            const bool en = mEqAtomic[i].enabled.load(std::memory_order_relaxed);
            const float freq = mEqAtomic[i].freqHz.load(std::memory_order_relaxed);
            const float gain = mEqAtomic[i].gainDb.load(std::memory_order_relaxed);
            const float q = mEqAtomic[i].q.load(std::memory_order_relaxed);
            const int type = mEqAtomic[i].type.load(std::memory_order_relaxed);
            auto& c = mEqCached[i];
            if (en != c.enabled || std::abs(freq - c.freqHz) > 0.1f ||
                std::abs(gain - c.gainDb) > 0.01f || std::abs(q - c.q) > 0.01f || type != c.type) {
                c = {en, freq, gain, q, type};
                if (en) {
                    mEqFilters[i].configure(type, sr, freq, gain, q);
                } else {
                    mEqFilters[i].setBypass();
                }
            }
        }

        const float hpfF = mHpfFreq.load(std::memory_order_relaxed);
        if (std::abs(hpfF - mCachedHpfFreq) > 0.5f) {
            mCachedHpfFreq = hpfF;
            mHpf1.configure(4, sr, hpfF, 0.0, 0.7071);
            mHpf2.configure(4, sr, hpfF, 0.0, 0.7071);
        }

        const float lpfF = mLpfFreq.load(std::memory_order_relaxed);
        if (std::abs(lpfF - mCachedLpfFreq) > 0.5f) {
            mCachedLpfFreq = lpfF;
            mLpf1.configure(3, sr, lpfF, 0.0, 0.7071);
            mLpf2.configure(3, sr, lpfF, 0.0, 0.7071);
        }

        const float mbHz = mImagerMonoBassHz.load(std::memory_order_relaxed);
        if (std::abs(mbHz - mCachedMonoBassHz) > 1.0f) {
            mCachedMonoBassHz = mbHz;
            mBassSplit.configure(sr, mbHz);
        }
    }

    inline void processEq(float& l, float& r) {
        if (mHpfEnabled.load(std::memory_order_relaxed)) {
            mHpf1.processStereo(l, r);
            if (mHpfOrder.load(std::memory_order_relaxed) == 2) {
                mHpf2.processStereo(l, r);
            }
        }
        for (int i = 0; i < kNumEqBands; ++i) {
            if (mEqCached[i].enabled) {
                mEqFilters[i].processStereo(l, r);
            }
        }
        if (mLpfEnabled.load(std::memory_order_relaxed)) {
            mLpf1.processStereo(l, r);
            if (mLpfOrder.load(std::memory_order_relaxed) == 2) {
                mLpf2.processStereo(l, r);
            }
        }
    }

    inline void applySingleComp(float& l, float& r, int bandIdx, double sr) {
        const auto& p = mCompAtomic[bandIdx];
        auto& st = mCompState[bandIdx];
        if (!p.enabled.load(std::memory_order_relaxed)) {
            st.lastGrDb *= 0.8f;
            mCompGrDb[bandIdx].store(st.lastGrDb, std::memory_order_relaxed);
            return;
        }

        const float threshDb = p.thresholdDb.load(std::memory_order_relaxed);
        const float ratio = p.ratio.load(std::memory_order_relaxed);
        const float attackCoeff = std::exp(-1.0f / (static_cast<float>(sr) * p.attackMs.load(std::memory_order_relaxed) * 0.001f));
        const float releaseCoeff = std::exp(-1.0f / (static_cast<float>(sr) * p.releaseMs.load(std::memory_order_relaxed) * 0.001f));
        const float makeupLin = dbToLinear(p.makeupDb.load(std::memory_order_relaxed));
        const float knee = p.kneeDb.load(std::memory_order_relaxed);

        const float peak = std::max(std::abs(l), std::abs(r));
        if (peak > st.envLinear) {
            st.envLinear = attackCoeff * st.envLinear + (1.0f - attackCoeff) * peak;
        } else {
            st.envLinear = releaseCoeff * st.envLinear + (1.0f - releaseCoeff) * peak;
        }

        const float envDb = linearToDb(st.envLinear);
        float grDb = 0.0f;
        const float diff = envDb - threshDb;
        const float slope = 1.0f - (1.0f / ratio);

        if (knee > 0.01f && std::abs(diff) < knee * 0.5f) {
            const float x = diff + knee * 0.5f;
            grDb = -slope * (x * x) / (2.0f * knee);
        } else if (diff >= knee * 0.5f) {
            grDb = -slope * diff;
        }

        const float gainLin = dbToLinear(grDb) * makeupLin;
        l *= gainLin;
        r *= gainLin;

        st.lastGrDb = st.lastGrDb * 0.9f + grDb * 0.1f;
        mCompGrDb[bandIdx].store(st.lastGrDb, std::memory_order_relaxed);
    }

    inline void processMultibandComp(float& l, float& r, double sr) {
        float lowHalfL, lowHalfR, highHalfL, highHalfR;
        mSplitMid.split(l, r, lowHalfL, lowHalfR, highHalfL, highHalfR);

        float b0L, b0R, b1L, b1R, b2L, b2R, b3L, b3R;
        mSplitLow.split(lowHalfL, lowHalfR, b0L, b0R, b1L, b1R);
        mSplitHigh.split(highHalfL, highHalfR, b2L, b2R, b3L, b3R);

        applySingleComp(b0L, b0R, 0, sr);
        applySingleComp(b1L, b1R, 1, sr);
        applySingleComp(b2L, b2R, 2, sr);
        applySingleComp(b3L, b3R, 3, sr);

        l = b0L + b1L + b2L + b3L;
        r = b0R + b1R + b2R + b3R;
    }

    inline void processTube(float& l, float& r) {
        if (!mTubeEnabled.load(std::memory_order_relaxed)) return;
        const float drive = 1.0f + mTubeDrive.load(std::memory_order_relaxed) * 5.0f;
        const float mix = mTubeMix.load(std::memory_order_relaxed);
        const float bias = mTubeWarmth.load(std::memory_order_relaxed) * 0.14f;
        const float norm = 1.0f / std::tanh(drive);

        auto saturate = [drive, bias, norm](float x) {
            return (std::tanh((x + bias) * drive) - std::tanh(bias * drive)) * norm;
        };

        l = l * (1.0f - mix) + saturate(l) * mix;
        r = r * (1.0f - mix) + saturate(r) * mix;
    }

    inline void processImager(float& l, float& r) {
        if (!mImagerEnabled.load(std::memory_order_relaxed)) return;
        const float width = mImagerWidth.load(std::memory_order_relaxed);

        float lowL, lowR, hiL, hiR;
        mBassSplit.split(l, r, lowL, lowR, hiL, hiR);

        // Keep bass coherent mono, widen mids/highs
        const float lowMid = 0.5f * (lowL + lowR);
        const float mid = 0.5f * (hiL + hiR);
        const float side = 0.5f * (hiL - hiR) * width;

        l = lowMid + mid + side;
        r = lowMid + mid - side;
    }

    inline void processLimiter(float& l, float& r, double sr) {
        if (!mLimiterEnabled.load(std::memory_order_relaxed)) {
            mLimiterGrDb.store(0.0f, std::memory_order_relaxed);
            return;
        }
        const float ceilLin = dbToLinear(mLimiterCeilingDb.load(std::memory_order_relaxed));
        const float relCoeff = std::exp(-1.0f / (static_cast<float>(sr) * mLimiterReleaseMs.load(std::memory_order_relaxed) * 0.001f));
        const bool softClip = mLimiterSoftClip.load(std::memory_order_relaxed);

        const float peak = std::max(std::abs(l), std::abs(r));
        const float desiredGain = (peak > ceilLin) ? (ceilLin / std::max(peak, kMinGainLinear)) : 1.0f;

        if (desiredGain < mLimiterEnvGain) {
            mLimiterEnvGain = desiredGain; // instant attack peak limiter
        } else {
            mLimiterEnvGain = relCoeff * mLimiterEnvGain + (1.0f - relCoeff) * desiredGain;
        }

        l *= mLimiterEnvGain;
        r *= mLimiterEnvGain;

        if (softClip) {
            l = std::tanh(l / std::max(ceilLin, 0.05f)) * ceilLin;
            r = std::tanh(r / std::max(ceilLin, 0.05f)) * ceilLin;
        }

        const float grDb = linearToDb(mLimiterEnvGain);
        mLimiterGrDb.store(grDb, std::memory_order_relaxed);
    }

    float generateTestSample(int mode, float freqHz, double sr) {
        // Mode 0: Sine tone, 1: Pink-ish noise, 2: Musical chord/loop simulation
        if (mode == 1) {
            // Simple linear congruential PRNG (real-time safe)
            mNoiseSeed = mNoiseSeed * 1664525u + 1013904223u;
            const float white = (static_cast<int32_t>(mNoiseSeed) / 2147483648.0f) * 0.35f;
            mPink0 = 0.99765f * mPink0 + white * 0.0990460f;
            mPink1 = 0.96300f * mPink1 + white * 0.2965164f;
            mPink2 = 0.57000f * mPink2 + white * 1.0526913f;
            return (mPink0 + mPink1 + mPink2 + white * 0.1848f) * 0.35f;
        } else if (mode == 2) {
            // Dynamic bass + harmonic chord pulse for EQ & compressor auditioning
            mPhase += 2.0 * kPi * 110.0 / sr;
            if (mPhase > 2.0 * kPi) mPhase -= 2.0 * kPi;
            mPhase2 += 2.0 * kPi * 220.0 / sr;
            if (mPhase2 > 2.0 * kPi) mPhase2 -= 2.0 * kPi;
            mPhase3 += 2.0 * kPi * 1320.0 / sr;
            if (mPhase3 > 2.0 * kPi) mPhase3 -= 2.0 * kPi;
            mLfoPhase += 2.0 * kPi * 2.0 / sr;
            if (mLfoPhase > 2.0 * kPi) mLfoPhase -= 2.0 * kPi;
            const float kickEnv = std::pow(0.5f + 0.5f * static_cast<float>(std::sin(mLfoPhase)), 6.0f);
            return static_cast<float>(
                0.55 * std::sin(mPhase) * (0.35 + 0.65 * kickEnv) +
                0.28 * std::sin(mPhase2) +
                0.15 * std::sin(mPhase3) * kickEnv
            );
        } else {
            mPhase += 2.0 * kPi * freqHz / sr;
            if (mPhase > 2.0 * kPi) mPhase -= 2.0 * kPi;
            return static_cast<float>(std::sin(mPhase));
        }
    }

    std::shared_ptr<oboe::AudioStream> mStream;
    std::atomic<bool> mRunning{false};
    std::atomic<float> mSampleRate{48000.0f};
    std::atomic<int32_t> mUnderruns{0};
    std::string mLastError;

    StereoRingBuffer mRingBuffer;

    std::atomic<float> mInputGainDb{0.0f};
    std::atomic<float> mOutputGainDb{0.0f};
    std::atomic<float> mBalance{0.0f};
    std::atomic<bool> mMuted{false};
    std::atomic<bool> mBypassAll{false};

    std::atomic<bool> mTestToneEnabled{false};
    std::atomic<int> mTestToneMode{2};
    std::atomic<float> mTestToneFreq{440.0f};
    std::atomic<float> mTestToneLevelDb{-14.0f};

    std::array<EqBandParamsAtomic, kNumEqBands> mEqAtomic{};
    std::array<EqBandCached, kNumEqBands> mEqCached{};
    std::array<Biquad, kNumEqBands> mEqFilters{};

    std::atomic<bool> mHpfEnabled{false};
    std::atomic<float> mHpfFreq{60.0f};
    std::atomic<int> mHpfOrder{1};
    float mCachedHpfFreq = -1.0f;
    Biquad mHpf1, mHpf2;

    std::atomic<bool> mLpfEnabled{false};
    std::atomic<float> mLpfFreq{18000.0f};
    std::atomic<int> mLpfOrder{1};
    float mCachedLpfFreq = -1.0f;
    Biquad mLpf1, mLpf2;

    LR4Crossover mSplitMid, mSplitLow, mSplitHigh, mBassSplit;
    float mCachedMonoBassHz = 120.0f;

    std::array<CompBandParamsAtomic, kNumCompBands> mCompAtomic{};
    std::array<CompBandState, kNumCompBands> mCompState{};

    std::atomic<bool> mTubeEnabled{true};
    std::atomic<float> mTubeDrive{0.25f};
    std::atomic<float> mTubeMix{0.35f};
    std::atomic<float> mTubeWarmth{0.4f};

    std::atomic<bool> mImagerEnabled{true};
    std::atomic<float> mImagerWidth{1.15f};
    std::atomic<float> mImagerMonoBassHz{120.0f};

    std::atomic<bool> mLimiterEnabled{true};
    std::atomic<float> mLimiterCeilingDb{-0.5f};
    std::atomic<float> mLimiterReleaseMs{80.0f};
    std::atomic<bool> mLimiterSoftClip{true};
    float mLimiterEnvGain = 1.0f;

    std::array<std::atomic<int>, kNumModules> mModuleOrder{0, 1, 2, 3, 4};

    // Meters
    std::atomic<float> mPeakL{0.0f}, mPeakR{0.0f};
    std::atomic<float> mRmsL{0.0f}, mRmsR{0.0f};
    std::atomic<float> mLufsApprox{-60.0f};
    std::array<std::atomic<float>, kNumCompBands> mCompGrDb{0.0f, 0.0f, 0.0f, 0.0f};
    std::atomic<float> mLimiterGrDb{0.0f};

    // Generator state
    double mPhase = 0.0, mPhase2 = 0.0, mPhase3 = 0.0, mLfoPhase = 0.0;
    uint32_t mNoiseSeed = 2463534242u;
    float mPink0 = 0.0f, mPink1 = 0.0f, mPink2 = 0.0f;
};

RafaDspEngine& getEngine() {
    static RafaDspEngine instance;
    return instance;
}

} // namespace

extern "C" {

JNIEXPORT jboolean JNICALL
Java_com_rafaaudio_dspglobalout_audio_NativeDspBridge_nativeStart(
        JNIEnv*, jobject, jint sampleRate, jint framesPerBurst) {
    return getEngine().start(sampleRate, framesPerBurst) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_rafaaudio_dspglobalout_audio_NativeDspBridge_nativeStop(JNIEnv*, jobject) {
    getEngine().stop();
}

JNIEXPORT void JNICALL
Java_com_rafaaudio_dspglobalout_audio_NativeDspBridge_nativeSetMasterParams(
        JNIEnv*, jobject, jfloat inputGainDb, jfloat outputGainDb, jfloat balance,
        jboolean muted, jboolean bypassAll) {
    getEngine().setMasterParams(inputGainDb, outputGainDb, balance, muted == JNI_TRUE, bypassAll == JNI_TRUE);
}

JNIEXPORT void JNICALL
Java_com_rafaaudio_dspglobalout_audio_NativeDspBridge_nativeSetTestTone(
        JNIEnv*, jobject, jboolean enabled, jint mode, jfloat frequencyHz, jfloat levelDb) {
    getEngine().setTestTone(enabled == JNI_TRUE, mode, frequencyHz, levelDb);
}

JNIEXPORT void JNICALL
Java_com_rafaaudio_dspglobalout_audio_NativeDspBridge_nativeSetEqBand(
        JNIEnv*, jobject, jint index, jboolean enabled, jfloat freqHz, jfloat gainDb,
        jfloat q, jint filterType) {
    getEngine().setEqBand(index, enabled == JNI_TRUE, freqHz, gainDb, q, filterType);
}

JNIEXPORT void JNICALL
Java_com_rafaaudio_dspglobalout_audio_NativeDspBridge_nativeSetCutFilters(
        JNIEnv*, jobject, jboolean hpfEnabled, jfloat hpfFreqHz, jint hpfSlopeOrder,
        jboolean lpfEnabled, jfloat lpfFreqHz, jint lpfSlopeOrder) {
    getEngine().setCutFilters(
        hpfEnabled == JNI_TRUE, hpfFreqHz, hpfSlopeOrder,
        lpfEnabled == JNI_TRUE, lpfFreqHz, lpfSlopeOrder
    );
}

JNIEXPORT void JNICALL
Java_com_rafaaudio_dspglobalout_audio_NativeDspBridge_nativeSetCompBand(
        JNIEnv*, jobject, jint index, jboolean enabled, jfloat thresholdDb, jfloat ratio,
        jfloat attackMs, jfloat releaseMs, jfloat makeupDb, jfloat kneeDb) {
    getEngine().setCompBand(
        index, enabled == JNI_TRUE, thresholdDb, ratio, attackMs, releaseMs, makeupDb, kneeDb
    );
}

JNIEXPORT void JNICALL
Java_com_rafaaudio_dspglobalout_audio_NativeDspBridge_nativeSetTubeParams(
        JNIEnv*, jobject, jboolean enabled, jfloat drive, jfloat mix, jfloat warmth) {
    getEngine().setTubeParams(enabled == JNI_TRUE, drive, mix, warmth);
}

JNIEXPORT void JNICALL
Java_com_rafaaudio_dspglobalout_audio_NativeDspBridge_nativeSetImagerParams(
        JNIEnv*, jobject, jboolean enabled, jfloat width, jfloat monoBassHz) {
    getEngine().setImagerParams(enabled == JNI_TRUE, width, monoBassHz);
}

JNIEXPORT void JNICALL
Java_com_rafaaudio_dspglobalout_audio_NativeDspBridge_nativeSetLimiterParams(
        JNIEnv*, jobject, jboolean enabled, jfloat ceilingDb, jfloat releaseMs, jboolean softClip) {
    getEngine().setLimiterParams(enabled == JNI_TRUE, ceilingDb, releaseMs, softClip == JNI_TRUE);
}

JNIEXPORT void JNICALL
Java_com_rafaaudio_dspglobalout_audio_NativeDspBridge_nativeSetModuleOrder(
        JNIEnv* env, jobject, jintArray orderArray) {
    if (!orderArray) return;
    const jsize len = env->GetArrayLength(orderArray);
    jint buf[kNumModules] = {0, 1, 2, 3, 4};
    if (len == kNumModules) {
        env->GetIntArrayRegion(orderArray, 0, kNumModules, buf);
        getEngine().setModuleOrder(buf, kNumModules);
    }
}

JNIEXPORT jint JNICALL
Java_com_rafaaudio_dspglobalout_audio_NativeDspBridge_nativePushPcmStereo(
        JNIEnv* env, jobject, jfloatArray interleavedStereo, jint frameCount) {
    if (!interleavedStereo || frameCount <= 0) return 0;
    jfloat* ptr = env->GetFloatArrayElements(interleavedStereo, nullptr);
    if (!ptr) return 0;
    const int pushed = getEngine().pushPcmStereo(ptr, frameCount);
    env->ReleaseFloatArrayElements(interleavedStereo, ptr, JNI_ABORT);
    return pushed;
}

JNIEXPORT void JNICALL
Java_com_rafaaudio_dspglobalout_audio_NativeDspBridge_nativeGetMeters(
        JNIEnv* env, jobject, jfloatArray outMeters) {
    if (!outMeters || env->GetArrayLength(outMeters) < 12) return;
    float tmp[12] = {};
    getEngine().readMeters(tmp);
    env->SetFloatArrayRegion(outMeters, 0, 12, tmp);
}

JNIEXPORT jstring JNICALL
Java_com_rafaaudio_dspglobalout_audio_NativeDspBridge_nativeGetEngineInfo(JNIEnv* env, jobject) {
    return env->NewStringUTF(getEngine().getEngineInfo().c_str());
}

} // extern "C"
