# DSP Global Out — RAFA AUDIO™

Aplikasi pengolahan audio output real-time berlatensi rendah menggunakan **Kotlin**, **Jetpack Compose Material 3**, dan **C++17 NDK + Google Oboe 1.9.0**.

## Daftar Perbaikan & Pembaruan Sistem Terbaru
1. **Penyatuan Model Data**:
   - Menjadikan `data/DspModels.kt` sebagai *Single Source of Truth* untuk seluruh model data (`EqFilterType`, `EqBand`, `DspPreset`, `DspUiState`, `MixerTrack`), membersihkan deklarasi duplikat pada `DspState.kt` dan `LocalTrackMixer.kt`, serta menyelaraskan `PresetRepository.kt` dan `DspApplication.kt`.
2. **Kompilasi & Kompatibilitas Toolchain**:
   - Menjaga konsistensi target toolchain ke **JDK 17**, **Gradle 8.14.5**, **AGP 8.7.3 / 8.9.1**, `compileSdk 36`, dan `targetSdk 36`.
3. **Penyederhanaan Fokus Aplikasi (Audio Output Processing Murni)**:
   - Menghapus fitur *Sumber Audio Lokal & Generator Uji*, fitur *Tube Saturation*, fitur filter *High-Pass & Low-Pass (Cut Filters)*, serta *Master Stereo Bus* dan *Quick Rack* pada layar Mixer. Aplikasi kini sepenuhnya fokus murni sebagai pengolah/pemroses master audio output real-time.
   - Memfokuskan layar EQ sepenuhnya pada **5-Band Parametric EQ** dengan kanvas interaktif.
4. **Visualizer & Master Meters Real-Time**:
   - **Real-Time Spectrum Analyzer Background**: Menambahkan animasi spektrum frekuensi dinamis pada background kurva EQ yang merespons secara langsung sinyal audio output aktif.
   - **Master Output Meters Vertikal Penuh**: Mengubah layout meter audio master menjadi vertikal penuh (*vertical standing segment bars*) untuk kanal Kiri (L), Kanan (R), dan Gain Reduction (GR) Limiter dengan pembaharuan polling real-time dari C++ Oboe engine setiap ~33 ms.
5. **Optimasi UI & Kontrol**:
   - Memperkecil dan merapikan ukuran tombol putar (*rotary knobs*) menjadi 58.dp agar lebih presisi, responsif, dan nyaman dioperasikan.
   - Menyempurnakan status saklar (*toggle switches*) dan tombol chip filter di seluruh layar.

## Fitur Utama & Struktur Layar
- **EQ**: 5-Band Parametric EQ dengan kurva respons frekuensi interaktif (sentuh & geser langsung node EQ) dan spektrum analyzer background real-time.
- **Dynamics**: 4-Band Crossover Compressor berbasis filter Linkwitz-Riley 4th-order (LR4) dengan kurva transfer dinamis (`DynamicsCurve`) dan indikator Gain Reduction (GR) per band, Stereo Imager, serta Peak Limiter.
- **Presets**: Preset bawaan RAFA AUDIO (*Flat Reference*, *Live Karaoke Vocal*, *Broadcast Loudness*, *Bass Boost Cek Sound*, *Podcast Clear*), simpan/hapus preset kustom via Jetpack DataStore.
- **Routing**: Diagram alur sinyal interaktif, manajemen modul, metrik Oboe (sample rate, buffer burst, underruns).
- **Master Meters**: Pemantauan level output real-time vertikal penuh satu layar untuk kanal Kiri, Kanan, dan Limiter GR.

## Persyaratan Build Lokal (Windows / Android Studio)
- **JDK 17** (Eclipse Temurin / Android Studio JBR 17).
- **Android Studio** dengan SDK Platform **36**, Build-Tools **36.0.0**, **NDK 27.0.12077973**, dan **CMake 3.22.1**.
- Jalankan `./gradlew :app:assembleDebug` atau buka proyek di Android Studio untuk membangun APK debug/release.
