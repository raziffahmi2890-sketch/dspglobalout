# GEMINI.md — DSP Global Out (RAFA AUDIO)

## Identitas Proyek
- Nama Aplikasi: **DSP Global Out**
- Brand: **RAFA AUDIO**
- Package: `com.rafaaudio.dspglobalout`
- Stack: Kotlin, Jetpack Compose Material 3, C++17 NDK, Google Oboe `1.9.0` (Prefab), DataStore Preferences
- Toolchain Wajib: **JDK 17**, **Gradle 8.14.5**, **AGP 8.9.1**, `compileSdk 36`, `targetSdk 36`, `minSdk 28`, `build-tools 36.0.0`, `ANDROID_STL=c++_shared`

## Aturan Modifikasi
1. Jangan mengubah package `com.rafaaudio.dspglobalout` atau nama JNI di `NativeDspBridge.kt` tanpa menyinkronkan `app/src/main/cpp/dspglobalout.cpp`.
2. Di dalam `onAudioReady()` C++, **dilarang** melakukan alokasi heap (`new`, `malloc`, `std::vector::push_back`), mutex/lock, atau logging. Gunakan `std::atomic` dan SPSC ring buffer.
3. Jangan gunakan JVM 25 karena tidak kompatibel dengan Gradle 8.14.5; selalu kunci ke JDK 17.
4. Untuk kurva EQ (`logPosition`), selalu jaga batas frekuensi (`> 0f` dan `minFreq < maxFreq`) agar tidak menghasilkan `NaN`/`Infinity`.
5. Jalankan unit test (`./gradlew testDebugUnitTest`) sebelum merilis ke branch `main`/`master`.
