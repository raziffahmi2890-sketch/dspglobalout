#include <jni.h>
#include <oboe/Oboe.h>
#include <android/log.h>
#include <atomic>
#include <cmath>
#include <algorithm>
#include <cstddef>
#include <memory>

#define LOG_TAG "DSPGlobalOut"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

namespace {
    inline float dbToLinear(float db) {
        return std::pow(10.0f, db / 20.0f);
    }

    inline float linearToDb(float lin) {
        return 20.0f * std::log10(std::max(lin, 1e-6f));
    }
}

class DspGlobalOutEngine : public oboe::AudioStreamDataCallback {
public:
    DspGlobalOutEngine() = default;
    ~DspGlobalOutEngine() {
        stop();
    }

    bool start() {
        if (mStream && mStream->getState() == oboe::StreamState::Started) {
            return true;
        }

        oboe::AudioStreamBuilder builder;
        builder.setDirection(oboe::Direction::Output)
                ->setPerformanceMode(oboe::PerformanceMode::LowLatency)
                ->setSharingMode(oboe::SharingMode::Shared)
                ->setFormat(oboe::AudioFormat::Float)
                ->setChannelCount(oboe::ChannelCount::Stereo)
                ->setSampleRate(48000)
                ->setDataCallback(this);

        oboe::Result result = builder.openStream(mStream);
        if (result != oboe::Result::OK) {
            LOGE("Gagal membuka Oboe stream: %s", oboe::convertToText(result));
            return false;
        }

        mSampleRate = static_cast<float>(mStream->getSampleRate());
        updateTimeConstants();

        result = mStream->requestStart();
        if (result != oboe::Result::OK) {
            LOGE("Gagal memulai Oboe stream: %s", oboe::convertToText(result));
            mStream->close();
            mStream.reset();
            return false;
        }

        LOGI("DSP Global Out Engine dimulai pada %.0f Hz", mSampleRate);
        return true;
    }

    void stop() {
        if (mStream) {
            mStream->stop();
            mStream->close();
            mStream.reset();
            LOGI("DSP Global Out Engine dihentikan");
        }
    }

    // Parameter setter (thread-safe via std::atomic)
    void setBypass(bool bypass) { mBypass.store(bypass); }
    void setDynamicsEnabled(bool enabled) { mDynamicsEnabled.store(enabled); }
    void setLimiterEnabled(bool enabled) { mLimiterEnabled.store(enabled); }
    void setOutputMuted(bool muted) { mOutputMuted.store(muted); }
    void setStereoBalance(float balance) { mStereoBalance.store(std::clamp(balance, -1.0f, 1.0f)); }
    void setMasterGainDb(float db) { mMasterGainDb.store(std::clamp(db, -24.0f, 6.0f)); }
    void setThresholdDb(float db) { mThresholdDb.store(std::clamp(db, -60.0f, 0.0f)); }
    void setRatio(float ratio) { mRatio.store(std::clamp(ratio, 1.0f, 20.0f)); }
    void setAttackMs(float ms) {
        mAttackMs.store(std::clamp(ms, 0.1f, 100.0f));
        updateTimeConstants();
    }
    void setReleaseMs(float ms) {
        mReleaseMs.store(std::clamp(ms, 10.0f, 1000.0f));
        updateTimeConstants();
    }
    void setCeilingDb(float db) { mCeilingDb.store(std::clamp(db, -6.0f, 0.0f)); }
    void setLimiterReleaseMs(float ms) { mLimiterReleaseMs.store(std::clamp(ms, 5.0f, 500.0f)); }
    void setMakeupGainDb(float db) { mMakeupGainDb.store(std::clamp(db, 0.0f, 24.0f)); }
    void setKneeDb(float db) { mKneeDb.store(std::clamp(db, 0.0f, 6.0f)); }
    void setMix(float mix) { mMix.store(std::clamp(mix, 0.0f, 1.0f)); }

    // Getter untuk metering UI
    float getPeakLeft() const { return mPeakL.load(); }
    float getPeakRight() const { return mPeakR.load(); }
    float getGainReductionDb() const { return mGainReductionDb.load(); }

    oboe::DataCallbackResult onAudioReady(
            oboe::AudioStream* audioStream,
            void* audioData,
            int32_t numFrames) override {

        auto* out = static_cast<float*>(audioData);
        const int32_t channelCount = audioStream->getChannelCount();
        std::fill_n(
                out,
                static_cast<std::size_t>(numFrames) * static_cast<std::size_t>(channelCount),
                0.0f);

        const bool bypass = mBypass.load();
        const bool dynEnabled = mDynamicsEnabled.load();
        const bool limiterEnabled = mLimiterEnabled.load();
        const bool outputMuted = mOutputMuted.load();
        const float masterLin = dbToLinear(mMasterGainDb.load());
        const float makeupLin = dbToLinear(mMakeupGainDb.load());
        const float ceilingLin = dbToLinear(mCeilingDb.load());
        const float balance = mStereoBalance.load();
        const float leftBalance = balance > 0.0f ? 1.0f - balance : 1.0f;
        const float rightBalance = balance < 0.0f ? 1.0f + balance : 1.0f;
        const float thresholdDb = mThresholdDb.load();
        const float ratio = mRatio.load();
        const float kneeDb = mKneeDb.load();
        const float mix = mMix.load();
        const float limiterReleaseSeconds = mLimiterReleaseMs.load() * 0.001f;
        const float limiterReleaseCoeff = std::exp(
                -1.0f / (mSampleRate * std::max(limiterReleaseSeconds, 0.001f)));
        const float attackCoeff = mAttackCoeff.load();
        const float releaseCoeff = mReleaseCoeff.load();

        float localPeakL = 0.0f;
        float localPeakR = 0.0f;
        float maxGrDb = 0.0f;

        for (int32_t i = 0; i < numFrames; ++i) {
            // This output-only stream has no audio source; never read uninitialized output memory.
            float inL = out[i * channelCount];
            float inR = (channelCount > 1) ? out[i * channelCount + 1] : inL;

            float processedL = inL;
            float processedR = inR;

            if (!bypass && dynEnabled) {
                float detector = std::max(std::fabs(inL), std::fabs(inR));
                if (detector > mEnvelope) {
                    mEnvelope = attackCoeff * (mEnvelope - detector) + detector;
                } else {
                    mEnvelope = releaseCoeff * (mEnvelope - detector) + detector;
                }

                float envDb = linearToDb(mEnvelope);
                float grDb = 0.0f;

                if (kneeDb > 0.0f && envDb > (thresholdDb - kneeDb * 0.5f) && envDb < (thresholdDb + kneeDb * 0.5f)) {
                    // Soft Knee
                    float x = envDb - thresholdDb + kneeDb * 0.5f;
                    grDb = ((1.0f / ratio - 1.0f) * x * x) / (2.0f * kneeDb);
                } else if (envDb > thresholdDb) {
                    // Hard Knee di atas threshold
                    grDb = (thresholdDb - envDb) * (1.0f - 1.0f / ratio);
                }

                float compGain = dbToLinear(grDb) * makeupLin;
                processedL = inL * (1.0f - mix) + (inL * compGain) * mix;
                processedR = inR * (1.0f - mix) + (inR * compGain) * mix;

                if (grDb < maxGrDb) {
                    maxGrDb = grDb;
                }
            }

            if (!bypass && limiterEnabled) {
                const float detector = std::max(std::fabs(processedL), std::fabs(processedR));
                const float targetGain = detector > ceilingLin ? ceilingLin / detector : 1.0f;
                if (targetGain < mLimiterGain) {
                    mLimiterGain = targetGain;
                } else {
                    mLimiterGain = limiterReleaseCoeff * (mLimiterGain - targetGain) + targetGain;
                }
                processedL *= mLimiterGain;
                processedR *= mLimiterGain;
            } else {
                mLimiterGain = 1.0f;
            }

            float outL = bypass ? inL : processedL * masterLin;
            float outR = bypass ? inR : processedR * masterLin;
            outL *= leftBalance;
            outR *= rightBalance;
            if (outputMuted) {
                outL = 0.0f;
                outR = 0.0f;
            }

            out[i * channelCount] = outL;
            if (channelCount > 1) {
                out[i * channelCount + 1] = outR;
            }

            localPeakL = std::max(localPeakL, std::fabs(outL));
            localPeakR = std::max(localPeakR, std::fabs(outR));
        }

        mPeakL.store(localPeakL);
        mPeakR.store(localPeakR);
        mGainReductionDb.store(maxGrDb);

        return oboe::DataCallbackResult::Continue;
    }

private:
    void updateTimeConstants() {
        float attSec = std::max(mAttackMs.load() * 0.001f, 0.0001f);
        float relSec = std::max(mReleaseMs.load() * 0.001f, 0.001f);
        mAttackCoeff.store(std::exp(-1.0f / (mSampleRate * attSec)));
        mReleaseCoeff.store(std::exp(-1.0f / (mSampleRate * relSec)));
    }

    std::shared_ptr<oboe::AudioStream> mStream;
    float mSampleRate = 48000.0f;
    float mEnvelope = 0.0f;
    float mLimiterGain = 1.0f;
    std::atomic<float> mAttackCoeff{0.99f};
    std::atomic<float> mReleaseCoeff{0.999f};

    std::atomic<bool> mBypass{false};
    std::atomic<bool> mDynamicsEnabled{true};
    std::atomic<bool> mLimiterEnabled{true};
    std::atomic<bool> mOutputMuted{false};
    std::atomic<float> mStereoBalance{0.0f};
    std::atomic<float> mMasterGainDb{0.0f};
    std::atomic<float> mThresholdDb{-18.0f};
    std::atomic<float> mRatio{3.2f};
    std::atomic<float> mAttackMs{12.0f};
    std::atomic<float> mReleaseMs{120.0f};
    std::atomic<float> mCeilingDb{-0.3f};
    std::atomic<float> mLimiterReleaseMs{50.0f};
    std::atomic<float> mMakeupGainDb{2.0f};
    std::atomic<float> mKneeDb{1.5f};
    std::atomic<float> mMix{1.0f};

    std::atomic<float> mPeakL{0.0f};
    std::atomic<float> mPeakR{0.0f};
    std::atomic<float> mGainReductionDb{0.0f};
};

static DspGlobalOutEngine gEngine;

// JNI Bridge untuk MainActivity / DspBridge (com.rafaaudio.dspglobalout)
extern "C" {

JNIEXPORT jboolean JNICALL
Java_com_rafaaudio_dspglobalout_DspBridge_startEngine(JNIEnv*, jobject) {
    return gEngine.start() ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_rafaaudio_dspglobalout_DspBridge_stopEngine(JNIEnv*, jobject) {
    gEngine.stop();
}

JNIEXPORT void JNICALL
Java_com_rafaaudio_dspglobalout_DspBridge_setBypass(JNIEnv*, jobject, jboolean bypass) {
    gEngine.setBypass(bypass == JNI_TRUE);
}

JNIEXPORT void JNICALL
Java_com_rafaaudio_dspglobalout_DspBridge_setDynamicsEnabled(JNIEnv*, jobject, jboolean enabled) {
    gEngine.setDynamicsEnabled(enabled == JNI_TRUE);
}

JNIEXPORT void JNICALL
Java_com_rafaaudio_dspglobalout_DspBridge_setLimiterEnabled(JNIEnv*, jobject, jboolean enabled) {
    gEngine.setLimiterEnabled(enabled == JNI_TRUE);
}

JNIEXPORT void JNICALL
Java_com_rafaaudio_dspglobalout_DspBridge_setOutputMuted(JNIEnv*, jobject, jboolean muted) {
    gEngine.setOutputMuted(muted == JNI_TRUE);
}

JNIEXPORT void JNICALL
Java_com_rafaaudio_dspglobalout_DspBridge_setStereoBalance(JNIEnv*, jobject, jfloat balance) {
    gEngine.setStereoBalance(balance);
}

JNIEXPORT void JNICALL
Java_com_rafaaudio_dspglobalout_DspBridge_setLimiterReleaseMs(JNIEnv*, jobject, jfloat releaseMs) {
    gEngine.setLimiterReleaseMs(releaseMs);
}

JNIEXPORT void JNICALL
Java_com_rafaaudio_dspglobalout_DspBridge_setMasterGainDb(JNIEnv*, jobject, jfloat db) {
    gEngine.setMasterGainDb(db);
}

JNIEXPORT void JNICALL
Java_com_rafaaudio_dspglobalout_DspBridge_setDynamicsParams(
        JNIEnv*, jobject,
        jfloat thresholdDb,
        jfloat ratio,
        jfloat attackMs,
        jfloat releaseMs,
        jfloat ceilingDb,
        jfloat makeupGainDb,
        jfloat kneeDb,
        jfloat mix) {
    gEngine.setThresholdDb(thresholdDb);
    gEngine.setRatio(ratio);
    gEngine.setAttackMs(attackMs);
    gEngine.setReleaseMs(releaseMs);
    gEngine.setCeilingDb(ceilingDb);
    gEngine.setMakeupGainDb(makeupGainDb);
    gEngine.setKneeDb(kneeDb);
    gEngine.setMix(mix);
}

JNIEXPORT jfloat JNICALL
Java_com_rafaaudio_dspglobalout_DspBridge_getPeakLeft(JNIEnv*, jobject) {
    return gEngine.getPeakLeft();
}

JNIEXPORT jfloat JNICALL
Java_com_rafaaudio_dspglobalout_DspBridge_getPeakRight(JNIEnv*, jobject) {
    return gEngine.getPeakRight();
}

JNIEXPORT jfloat JNICALL
Java_com_rafaaudio_dspglobalout_DspBridge_getGainReductionDb(JNIEnv*, jobject) {
    return gEngine.getGainReductionDb();
}

} // extern "C"