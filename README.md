# DSP Global Out — RAFA AUDIO™

Aplikasi audio mastering & DSP rack Android berlatensi rendah menggunakan **Kotlin**, **Jetpack Compose Material 3**, dan **C++17 NDK + Google Oboe 1.9.0**.

## Fitur Utama (5 Layar Lengkap + Adaptive UI)
- **Mixer**: Import file audio lokal (`.wav` PCM 16-bit), generator sinyal uji internal (*Beat Loop Sim*, *Pink Noise*, *Sine Wave*), fader/gain master stereo, balance, mute, bypass global, dual stereo peak/RMS/LUFS meter real-time, serta kontrol cepat Tube Saturation, Stereo Imager, dan Peak Limiter.
- **EQ**: 5-Band Parametric EQ (Low Shelf, 3× Peaking, High Shelf) dengan kanvas kurva respons frekuensi interaktif (sentuh & geser langsung node EQ), High-Pass & Low-Pass Cut Filters, serta pemilih slope (`12 dB/oct` / `24 dB/oct`). Guard `logPosition` mencegah error `NaN`/`Infinity`.
- **Dynamics**: 4-Band Crossover Compressor (`LOW`, `L-MID`, `H-MID`, `HIGH`) berbasis filter Linkwitz-Riley 4th-order (LR4), kanvas kurva transfer dinamis (`DynamicsCurve`), indikator Gain Reduction (GR) per band, kontrol Threshold/Ratio/Attack/Release/Knee/Makeup, Tube Saturation (drive/warmth/mix), Stereo Imager (width/mono bass), dan Peak Limiter (ceiling/release/soft clip).
- **Presets**: 6 preset bawaan RAFA AUDIO (*Flat Reference*, *Live Karaoke Vocal*, *Broadcast Loudness*, *Warm Tube Master*, *Bass Boost Cek Sound*, *Podcast Clear*), simpan/hapus preset kustom via Jetpack DataStore, dan **AutoEQ Parser** (tempel teks format `Filter N: ON PK Fc ... Gain ... Q ...`).
- **Routing**: Diagram alur sinyal interaktif (`Input / System / File` → 5 modul yang bisa diurutkan ulang & di-toggle ON/OFF → `Output DAC / BT`), kontrol Foreground Service (`mediaPlayback`), metrik Oboe (sample rate, buffer burst, underruns), dan dialog aktivasi serial RAFA AUDIO opsional.
- **Adaptive Layout**: Otomatis berpindah dari *Bottom Navigation Bar* (HP portrait `< 600dp`) ke *Navigation Rail* & tata letak dua kolom (tablet / landscape `>= 600dp`).
- **Pratinjau UI Cepat**: Buka file `preview/dsp_global_out_ui_preview.html` langsung di browser untuk mencoba seluruh 5 layar UI tanpa menunggu kompilasi Android Studio.

## Persyaratan Build Lokal (Windows 10 / Android Studio)
- **JDK 17** (Eclipse Temurin / Android Studio JBR 17) — *hindari JDK 25 karena tidak kompatibel dengan Gradle 8.14.5*.
- **Android Studio** terbaru dengan SDK Platform **36**, Build-Tools **36.0.0**, **NDK 27.0.12077973**, dan **CMake 3.22.1**.
- Buka folder `DSPGlobalOut` di Android Studio → tunggu Gradle Sync (otomatis menyiapkan `gradle-wrapper.jar` & Oboe Prefab `1.9.0`) → klik **Run** ke HP/emulator Android minimal API 28 (Android 9+).

## Build Otomatis via GitHub Actions (`.github/workflows/release.yml`)
1. Push folder ini ke repository GitHub branch `main` atau `master`.
2. (Opsional) Untuk tanda tangan APK release (`release.jks` / alias `rafa-audio-key`), tambahkan Repository Secrets:
   - `KEYSTORE_BASE64`: hasil encode Base64 dari file `release.jks`
   - `KEYSTORE_PASSWORD`: password keystore
   - `KEY_ALIAS`: `rafa-audio-key`
   - `KEY_PASSWORD`: password key alias
3. Jika secrets belum diisi, skrip `scripts/build-and-release.sh` tetap berhasil membangun APK dengan debug signing dan mengunggahnya ke GitHub Release tag **`latest`** serta tab *Actions Artifacts*.

## Catatan Pengolahan Audio Global di Android
Sesuai batasan sistem operasi Android non-root, pemrosesan audio sistem secara penuh bergantung pada dukungan OEM/izin sesi audio. Aplikasi ini menyediakan:
1. Mesin DSP **Oboe C++17 real-time** penuh untuk playback file WAV lokal & generator sinyal uji internal (*Preview Mode*).
2. Fondasi `DspEngineService` (`FOREGROUND_SERVICE_MEDIA_PLAYBACK`) untuk menjaga mesin tetap aktif di latar belakang & otomatis beradaptasi saat DAC/Bluetooth tersambung.
