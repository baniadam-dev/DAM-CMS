# DAM CMS

**DAM CMS** (*Central Management System*) adalah aplikasi Android untuk memantau kamera IP & CCTV multi-channel secara *real-time* melalui protokol **RTSP**, **HLS**, dan **HTTP**, lengkap dengan dukungan kamera wireless **V380**, pilihan kualitas streaming **HD / SD**, perekaman lokal, kontrol PTZ, serta kustomisasi warna tema.

## Fitur Utama

- **Monitor Multi-Channel**: Tampilan grid `1x1`, `2x2`, dan `3x3` dengan filter berdasarkan zona kamera.
- **Pemutar Ganda (LibVLC & Media3 ExoPlayer)**:
  - **RTSP** ditangani oleh **LibVLC** dengan latensi rendah, decoder hardware/software otomatis, serta watchdog fallback **TCP ↔ UDP** untuk kompatibilitas kamera wireless seperti **V380**.
  - **HLS & HTTP** ditangani oleh **Media3 ExoPlayer** dengan adaptasi resolusi/bitrate, fallback `HTTP 404`, serta pemulihan otomatis saat terjadi `BehindLiveWindowException`.
- **Kualitas Streaming HD / SD**: Beralih kualitas per kamera atau global; mendukung URL sub-stream manual maupun turunan otomatis untuk format umum (V380 `/live/ch00_1` ↔ `/live/ch00_0`, Hikvision, Dahua, dan Tapo/ONVIF).
- **Rekaman & Snapshot Lokal**: Rekam siaran dan simpan snapshot langsung ke penyimpanan aplikasi serta ekspor ke galeri perangkat melalui `MediaStore`.
- **Kontrol Kamera**: Mute/unmute audio, digital zoom & pan, serta perintah PTZ berbasis HTTP.
- **Tema Warna Kustom**: Antarmuka Material Design 3 dengan pilihan palet warna tema yang tersimpan otomatis.
- **Halaman Tentang Aplikasi**: Menampilkan informasi versi aplikasi, ringkasan fitur, pengembang, dan tahun hak cipta otomatis.

## Teknologi yang Digunakan

| Kategori | Teknologi / Library | Versi |
| :--- | :--- | :--- |
| Bahasa | Kotlin | `2.4.21` |
| UI Framework | Jetpack Compose (BOM) | `2024.09.00` |
| Desain | Material Design 3 & Material Icons Extended | via Compose BOM |
| Navigasi | Navigation Compose + Kotlinx Serialization | `2.8.9` / `1.8.0` |
| Arsitektur | MVVM + Repository + Kotlin Coroutines & `StateFlow` | `1.10.2` |
| Streaming RTSP | LibVLC Android (`org.videolan.android:libvlc-all`) | `3.6.0` |
| Streaming HLS/HTTP & Playback | AndroidX Media3 (ExoPlayer, HLS, RTSP, UI, Common) | `1.11.1` |
| Database Lokal | Room (SQLite, schema v2 dengan `MIGRATION_1_2`) | `2.7.0` |
| Preferensi | Jetpack DataStore Preferences | `1.1.7` |
| Jaringan | OkHttp | `4.10.0` |
| Pemuat Gambar | Coil Compose | `2.7.0` |
| Build System | Android Gradle Plugin / Gradle / KSP | `9.1.1` / `9.3.1` / `2.3.14` |
| Target Android | `minSdk 24`, `compileSdk 36.1`, `targetSdk 36` (Java `11`) | — |
| Pengujian | JUnit, Robolectric, Kotlinx Coroutines Test | `4.13.2` / `4.16.1` / `1.10.2` |

## Struktur Proyek

```text
app/src/main/java/com/example/
├── MainActivity.kt              # Entry point edge-to-edge & tema
├── data/
│   ├── local/                   # Room Database, DAO, Entity, migrasi v1 -> v2
│   ├── model/                   # Protokol kamera, kualitas HD/SD, status stream
│   ├── preferences/             # DataStore pengaturan & warna tema
│   └── repository/              # Repositori kamera, rekaman, dan ekspor MediaStore
├── media/                       # Engine LibVLC, factory ExoPlayer, perekam, guard error
├── network/                     # Kontrol PTZ melalui OkHttp
└── ui/
    ├── components/              # Surface live camera, tile channel, dialog, formatter
    ├── navigation/              # Route type-safe & NavGraph
    ├── screens/                 # Monitor, Rekaman, Kamera, Detail, Player, Setelan, Tentang
    ├── theme/                   # Palet warna, tipografi, dan bentuk Material 3
    └── viewmodel/               # State management ViewModel
```

## Build APK Otomatis (GitHub Actions)

Repositori ini dilengkapi workflow **`.github/workflows/build-apk.yml`** yang otomatis berjalan saat:
- Ada `push` ke branch `main` atau `master`
- Ada `pull_request` ke branch `main` atau `master`
- Dijalankan manual melalui tombol **Run workflow** (`workflow_dispatch`)
- Ada `push` tag versi berawalan `v*` (misalnya `v1.0.0`), yang juga otomatis melampirkan APK ke **GitHub Releases**

### Cara Mengunduh File APK dari GitHub
1. Buka tab **Actions** pada repositori GitHub Anda.
2. Pilih run terbaru dari workflow **Build DAM CMS APK**.
3. Gulir ke bagian **Artifacts**, lalu klik **DAM-CMS-APK** untuk mengunduh file `DAM-CMS-debug.apk`.
4. Untuk membuat rilis permanen beserta file APK, buat tag versi lalu push ke GitHub (contoh: `git tag v1.0.0 && git push origin v1.0.0`).

> **Catatan Keystore**: Jika `debug.keystore` tidak ikut ter-commit (karena berada di `.gitignore`), workflow otomatis memulihkannya dari `debug.keystore.base64` jika tersedia, atau membuat `debug.keystore` baru di runner CI agar proses build tetap sukses.

## Build Lokal

```bash
chmod +x gradlew
./gradlew :app:testDebugUnitTest --tests "com.example.ExampleUnitTest"
./gradlew :app:assembleDebug
```

Hasil APK lokal berada di: `app/build/outputs/apk/debug/app-debug.apk`.

## Identitas Aplikasi & Hak Cipta

- **Nama Aplikasi**: DAM CMS
- **Application ID**: `com.aistudio.sentracam.vkmqrx`
- **Dikembangkan oleh**: **BANI ADAM & Asisten AI Gemini**
