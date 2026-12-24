#include <jni.h>
#include <string>

extern "C" JNIEXPORT jstring JNICALL
Java_com_rafaaudio_dspglobalout_MainActivity_getDspEngineStatus(
        JNIEnv* env,
        jobject /* this */) {
    std::string status = "Oboe DSP Engine Ready";
    return env->NewStringUTF(status.c_str());
}