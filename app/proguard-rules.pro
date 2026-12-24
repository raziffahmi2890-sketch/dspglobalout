-keep class com.rafaaudio.dspglobalout.audio.NativeDspBridge { *; }
-keepclasseswithmembernames class * {
    native <methods>;
}
-keep class com.google.oboe.** { *; }
