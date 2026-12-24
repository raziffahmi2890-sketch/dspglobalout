# DSP GlobalOut

DSP GlobalOut adalah mixer audio Android berbasis [Oboe](https://github.com/google/oboe) dan pemutar media Android. Aplikasi dapat mencampur file audio yang dipilih pengguna; layar DSP menyediakan kontrol konfigurasi dinamika, EQ, routing, dan efek.

## Screenshot

![Tampilan aplikasi DSP GlobalOut](docs/images/dspglobalout-app.webp)

## Fitur

- Mesin output native berbasis Oboe
- Mixer track audio lokal: impor beberapa file, kontrol level/pan, mute/solo, seek, dan master gain/balance
- Dynamic EQ empat band pada track lokal: crossover, threshold, ratio, attack/release, knee, dan post-gain melalui Android `DynamicsProcessing`
- EQ parametrik 5 band: Low Shelf, Bell/Peak, High Shelf, Low-cut/HPF, High-cut/LPF, frekuensi, gain, Q, dan slope filter
- Kontrol konfigurasi imager, tube, limiter, routing, serta preset
- Routing interaktif untuk mengaktifkan/menonaktifkan modul dan mengubah urutan tampilannya
- Preset `Bass Nonjok` dan `Vokal Jelas` dengan karakter dynamic EQ berbeda, plus preset mastering lainnya
- Kontrol imager, tube, dan limiter; konfigurasi kontrol disimpan dalam state aplikasi
- Catatan rilis otomatis di aplikasi untuk rilis GitHub yang baru dipublikasikan

## Batasan audio Android

Aplikasi memutar dan mencampur file audio yang dipilih pengguna; audio stream diputar oleh Android dan tidak dicapture dari aplikasi lain. Android mensyaratkan persetujuan pengguna melalui MediaProjection untuk Audio Playback Capture; Oboe di aplikasi ini membuka output stream tanpa sumber input. Karena itu, Mixer tidak mengubah volume global perangkat atau memproses audio aplikasi lain. Dynamic EQ diterapkan per track melalui sesi audio `MediaPlayer` jika implementasi efek perangkat mendukungnya; jika tidak, track tetap diputar tanpa efek dan Mixer menampilkan status. Bypass DSP juga menonaktifkan Dynamic EQ pada track impor, sementara kontrol master gain, balance, dan mute tetap berlaku. EQ statis, imager, tube, dan limiter belum memproses track impor. Pembacaan meter native bukan LUFS atau true-peak.

Referensi fitur audio:

- [Oboe: low-latency audio on Android](https://developer.android.com/games/sdk/oboe)
- [Audio Playback Capture](https://developer.android.com/media/platform/av-capture)
- [AudioTrack API](https://developer.android.com/reference/android/media/AudioTrack)
- [MediaPlayer API](https://developer.android.com/reference/android/media/MediaPlayer)
- [DynamicsProcessing API](https://developer.android.com/reference/android/media/audiofx/DynamicsProcessing)
- [Android DynamicsProcessing EQ bands](https://developer.android.com/reference/android/media/audiofx/DynamicsProcessing.EqBand)
- [Parametric EQ controls and filter types (iZotope)](https://www.izotope.com/en/learn/parametric-eq.html)

## Persyaratan

- Android Studio dengan Android SDK Platform 35
- JDK 17
- Android NDK dan CMake 3.22.1
- Android 9 (API 28) atau lebih baru

## Build dan pengujian

Linux atau macOS:

```sh
bash ./gradlew :app:testDebugUnitTest :app:assembleDebug
```

Windows:

```bat
gradlew.bat :app:testDebugUnitTest :app:assembleDebug
```

APK debug tersedia di `app/build/outputs/apk/debug/app-debug.apk`.

### Build dan publikasi rilis

`scripts/build-and-release.sh` menjalankan unit test, membangun APK release, menandatanganinya dengan kunci sementara, lalu membuat atau memperbarui GitHub Release beserta APK. Workflow `Release APK` memanggil skrip yang sama saat tag `v*` didorong. Saat dijalankan manual dari branch, isi input `release_tag` dengan versi yang cocok dengan `versionName`; skrip membangun dari branch terpilih, atau checkout tag jika tag itu sudah ada. Tag baru dibuat pada commit yang dibangun. Jika workflow dijalankan pada ref tag, input boleh dikosongkan. Gemini CLI membuat catatan dari commit sejak tag sebelumnya; jika tag belum dibuat, generator menggunakan commit workflow saat ini.

Untuk membangun dan menandatangani APK lokal tanpa menerbitkannya, jalankan:

```sh
bash scripts/build-and-release.sh --build-only
```

APK bertanda tangan disimpan sebagai `dspglobalout-v<versionName>.apk`. Kunci dibuat acak per proses dan dihapus setelah skrip selesai, sehingga APK tersebut tidak dapat menerima pembaruan yang ditandatangani dengan kunci sementara lain. Gunakan kunci rilis persisten yang disimpan aman sebagai GitHub Actions secret untuk distribusi jangka panjang.

## Catatan rilis di aplikasi

Saat aplikasi dibuka, aplikasi memeriksa GitHub Release terbaru di repositori ini. Jika tag rilis belum pernah ditampilkan pada instalasi tersebut, judul dan catatan rilis akan muncul otomatis. Tombol catatan rilis di header aplikasi dapat digunakan untuk memeriksa pembaruan dan membukanya kembali. Koneksi internet diperlukan untuk memeriksa rilis.

Untuk menerbitkan pembaruan, cantumkan perubahan fitur dan perbaikan yang terlihat pengguna di catatan rilis, lalu push tag versi, misalnya `v1.1`. Workflow `Release APK` akan membuat APK dan menerbitkan rilis dengan catatan yang dibuat GitHub. Aplikasi akan menampilkan catatan rilis tersebut saat pemeriksaan berikutnya.

### Catatan rilis dengan Gemini CLI

Workflow rilis dapat membuat ringkasan berbahasa Indonesia dengan Gemini CLI dari judul commit sejak tag sebelumnya. Agar aktif, tambahkan secret Actions bernama `GEMINI_API_KEY` di pengaturan repositori. Workflow memasang Gemini CLI versi `0.74.1` hanya saat secret tersedia dan mengirimkan judul commit saja. Jika secret tidak tersedia atau proses Gemini gagal, rilis tetap dibuat dengan catatan otomatis GitHub.

Untuk membuat catatan secara lokal, pasang dan autentikasi Gemini CLI sesuai [panduan resminya](https://geminicli.com/docs/get-started/installation/), lalu jalankan:

```sh
GEMINI_API_KEY=... bash scripts/generate-release-notes.sh v1.1
```

### Gemini CLI sebagai custom agent Copilot

Profil `Gemini CLI Release Assistant` tersedia di `.github/agents/gemini-cli.agent.md` untuk membuat draf catatan rilis dari judul commit. Untuk sesi Copilot yang berjalan di GitHub Actions, `.github/workflows/copilot-setup-steps.yml` memasang Gemini CLI versi `0.74.1`. Profil ini menggunakan skrip rilis yang sama dan tidak mengirim kode sumber ke Gemini. Model utama tetap dipilih oleh Copilot; Gemini CLI hanya dipakai untuk menghasilkan draf catatan rilis.

Autentikasi Gemini harus dikonfigurasi sebagai secret `GEMINI_API_KEY` di environment `copilot` agar tersedia bagi Copilot cloud agent. Untuk menggunakan profil ini di mesin lokal atau Copilot CLI, pasang Gemini CLI secara lokal dan sediakan secret yang sama di environment shell.

## Struktur proyek

- `app/src/main/java/` — aplikasi Android, UI Compose, dan state
- `app/src/main/cpp/` — mesin audio native C++
- `scripts/generate-release-notes.sh` — generator catatan rilis Gemini CLI
- `.github/agents/gemini-cli.agent.md` — custom agent Gemini CLI untuk Copilot
- `.github/workflows/copilot-setup-steps.yml` — instalasi Gemini CLI untuk Copilot cloud agent
- `.github/workflows/main.yml` — workflow build dan pengujian
- `.github/workflows/release-apk.yml` — workflow rilis APK berdasarkan tag
