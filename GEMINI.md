# GEMINI.md — DSP Global Out (RAFA AUDIO)

## Identitas Proyek
- Nama Aplikasi: **DSP Global Out**
- Brand: **RAFA AUDIO**
- Package: `com.rafaaudio.dspglobalout`
- Stack: Kotlin, Jetpack Compose Material 3, C++17 NDK, Google Oboe `1.9.0` (Prefab), DataStore Preferences
- Toolchain Wajib: **JDK 17**, **Gradle 8.14.5**, **AGP 8.7.3 / 8.9.1**, `compileSdk 36`, `targetSdk 36`, `minSdk 28`, `build-tools 36.0.0`, `ANDROID_STL=c++_shared`

## Arsitektur & Fokus Aplikasi (Audio Output Processing Murni)
- **Fokus Utama**: Pengolahan audio output master secara real-time (5-Band Parametric EQ dengan spectrum visualizer background, 4-Band Multiband Dynamics / Compressor, Stereo Imager, dan Peak Limiter).
- **Fitur yang Dihilangkan**: Sumber audio lokal, generator uji audio, Tube Saturation, High-Pass/Low-Pass Cut Filters, serta kontrol master bus cepat pada layar Mixer demi performa dan fokus pengolahan audio output yang bersih.
- **Master Meters**: Ditampilkan secara vertikal penuh satu layar untuk pemantauan real-time level Peak L/R, RMS, LUFS, dan Limiter GR.

## Aturan Modifikasi
1. Jangan mengubah package `com.rafaaudio.dspglobalout` atau nama JNI di `NativeDspBridge.kt` tanpa menyinkronkan `app/src/main/cpp/dspglobalout.cpp`.
2. Di dalam `onAudioReady()` C++, **dilarang** melakukan alokasi heap (`new`, `malloc`, `std::vector::push_back`), mutex/lock, atau logging. Gunakan `std::atomic` dan SPSC ring buffer.
3. Jangan gunakan JVM 25 karena tidak kompatibel dengan Gradle 8.14.5; selalu kunci ke JDK 17.
4. Untuk kurva EQ (`logPosition`), selalu jaga batas frekuensi (`> 0f` dan `minFreq < maxFreq`) agar tidak menghasilkan `NaN`/`Infinity`.
5. Jalankan unit test (`./gradlew testDebugUnitTest`) sebelum merilis ke branch `main`/`master`.
