# PROGRESS.md — Pencarian tempat dan pemilih alamat di peta

**Sumber:** [PLAN.md](PLAN.md) · **Status:** Tahap A selesai; menunggu persetujuan implementasi.

- [ ] **P1 · Pencarian keyword** — `location/LocationController.kt`, `ui/TemplateEditor.kt`; `compileDebugKotlin testDebugUnitTest`, cek `stasiun cigombong` dan hasil di luar area GPS.
- [ ] **P2 · Pemilih alamat di peta** — `ui/TemplateEditor.kt`, `MainActivity.kt`, `location/LocationController.kt`, `app/build.gradle.kts` bila perlu; `testDebugUnitTest assembleDebug`, cek geser pin, konfirmasi/batal, dan input offline. Peta dan sumber POI menunggu validasi cakupan dan izin penggunaan.
- [ ] **P3 · Uji perangkat dan regresi GPS** — Infinix, semua mode, foto dengan pin pilihan berbeda dari posisi HP, dua titik sekitar 1 km, GPS EXIF/Asli/sebar/restamp, tanpa fix.

---

## Batch sebelumnya — Hapus kunci GPS dan ubah tombol Lokasi

**Sumber:** [PLAN.md](PLAN.md) · **Status:** L1–L2 selesai dengan DeepSeek; build debug dan 50 unit test lulus. APK terpasang di Infinix; migrasi sesi lulus. Uji lapangan dua titik masih terbuka.

- [x] **L1 · GPS otomatis dan migrasi sesi** — `domain/AssetModels.kt`, `domain/CameraLocationPolicy.kt`, `data/SessionStore.kt`, `MainActivity.kt`; `compileDebugKotlin testDebugUnitTest` lulus, termasuk fixture Gson sesi terkunci dan lokasi historis.
- [x] **L2 · Tombol Lokasi dan editor** — `MainActivity.kt`, `ui/CameraCaptureScreen.kt`, `ui/TemplateEditor.kt`, `ui/ManualAndSettingsScreens.kt`, `ui/Dialogs.kt`; `testDebugUnitTest assembleDebug` lulus.
- [ ] **L3 · Uji upgrade dan dua titik (T7c)** — Infinix, sesi lama terkunci, GPS aktif, watermark/EXIF/Asli/sebar/restamp, alamat manual, serta waktu preview dan shutter.

**Baseline sebelum upgrade:** Infinix X6815D terhubung lewat ADB. GPS Android aktif; sesi berisi kunci koordinat aktif, tanpa alamat manual, satu baris jadwal, dan tanpa foto pada baris itu.

**Verifikasi upgrade:** `adb install -r` sukses, hash APK di perangkat cocok, aplikasi berhasil dibuka. Kunci, titik aktif lama, dan alamat otomatis lama terhapus dari sesi. Satu baris jadwal, setelan watermark, dan data Foto Langsung cocok dengan baseline. Editor dari Pengaturan membuka pilihan alamat dan menampilkan status GPS beserta akurasi.

**Verifikasi UI di HP:** Editor lokasi terbuka dari Pengaturan, pill GPS Foto Langsung, Jadwal 0/50/100, dan Pemeriksaan. Edit Template menampilkan Alamat, Koordinat, Logo, Waktu, Color, Share, dan Done. Panel Koordinat menampilkan format/satuan akurasi tanpa input titik manual. Uji fisik perpindahan sekitar 1 km, EXIF hasil foto, dan waktu preview/shutter masih terbuka.

**APK debug:** `%LOCALAPPDATA%\Temp\opencode\timemark-lock-ds\app\outputs\apk\debug\app-debug.apk` · SHA-256 `c4b17b29cf1182a3c2f8f9c74d7d28911b31f1a83a73807760c32b2a70aaf51c`.

---

## Batch sebelumnya — GPS tertahan setelah pindah titik

**Sumber:** [PLAN.md](PLAN.md) · **Status:** T7a–T7b lulus build debug dan 48 unit test. Pairing ulang berhasil; APK debug terpasang di Infinix X6815D (`adb install -r`, paket terverifikasi). T7c menunggu uji dua titik.

- [x] **T7a · GPS berjalan saat kamera dibuka** — preview langsung, batas usia fix 10 detik, tunggu maksimal 5 detik saat shutter hanya bila perlu, pilihan setelah timeout. `location/LocationController.kt`, `MainActivity.kt`, `ui/CameraCaptureScreen.kt`; `compileDebugKotlin testDebugUnitTest` lulus.
- [x] **T7b · Snapshot foto dan restamp** — `ui/CameraCaptureScreen.kt`, `MainActivity.kt`, `data/PhotoStorageManager.kt`; `testDebugUnitTest assembleDebug` lulus.
- [ ] **T7c · Uji dua titik dan kecepatan di HP** — lokasi live, foto Jadwal/Pemeriksaan/Foto Langsung, EXIF JPEG, Asli, sebar, restamp, waktu preview, dan waktu respons shutter dengan fix siap.

**APK debug:** `%LOCALAPPDATA%\Temp\opencode\timemark-t7-verify\app\outputs\apk\debug\app-debug.apk` · SHA-256 `e1ad428270a765dfa00fb8351d0bba490d3342a7276552319b97e2d4143d896f`.

**Uji T7c:** Ambil foto baru pada dua titik sekitar 1 km terpisah dalam mode koordinat otomatis. Cocokkan koordinat pada watermark dengan GPS EXIF pada JPEG hasil, Asli, dan sebar. Ubah jam jadwal setelah berpindah dan pastikan lokasi kedua foto tetap berbeda. Ulangi dengan alamat manual dan tanpa fix. Catat waktu preview dan respons shutter terpisah dari waktu tunggu GPS; simpan hanya umur fix, jarak, dan hasil lulus/gagal.

**Temuan sebelum L1:** Lokasi Android dan izin presisi aktif, tetapi sesi mengunci koordinat manual. Upgrade L1 menghapus kunci itu; hasil ada di verifikasi upgrade di atas.

---

## Batch sebelumnya — Editor Template, GPS/Alamat, dan logo KAI

**Sumber:** [PLAN.md](PLAN.md) · **Status:** Tahap B, T4–T5 dan bagian format koordinat/kandidat alamat T6 lulus build debug dan 45 unit test. Daftar usaha/POI T6 menunggu sumber yang disetujui. Verifikasi perangkat menunggu T7; tidak ada HP terhubung ke ADB.

- [x] **T1 · Fix perangkat dan pencarian alamat** — `location/LocationController.kt`, `MainActivity.kt`, `ui/Dialogs.kt`; `compileDebugKotlin`.
- [x] **T2 · Lokasi belum valid dan sesi lama** — `domain/AssetModels.kt`, `data/SessionStore.kt`, `ui/ManualAndSettingsScreens.kt`, `ui/WatermarkPreviewOverlay.kt`, `camera/WatermarkRenderer.kt`, `data/PhotoStorageManager.kt`; `testDebugUnitTest assembleDebug`.
- [x] **T3 · Panel Edit Template dan editor Alamat** — `MainActivity.kt`, `ui/TemplateEditor.kt`, `ui/CameraCaptureScreen.kt`, `ui/WatermarkPreviewOverlay.kt`, `ui/Dialogs.kt`, `location/LocationController.kt`, `domain/AssetModels.kt`, `data/SessionStore.kt`; `compileDebugKotlin`.
- [x] **T4 · Logo KAI, Koordinat, Waktu, Warna** — `res/drawable-nodpi/kai_logo.png`, `domain/AssetModels.kt`, `data/SessionStore.kt`, `ui/CameraCaptureScreen.kt`, `ui/WatermarkPreviewOverlay.kt`, `camera/WatermarkRenderer.kt`; `testDebugUnitTest assembleDebug`.
- [x] **T5 · Share setelan template** — editor T3, `domain/AssetModels.kt`; `compileDebugKotlin`.
- [ ] **T6 · Tempat sekitar, UTM/MGRS/UTM band** — format grid dan kandidat alamat Geocoder lulus `testDebugUnitTest assembleDebug`; daftar usaha/POI menunggu sumber berizin yang disetujui.
- [ ] **T7 · Regresi perangkat dan foto** — `ui/CameraCaptureScreen.kt`, `MainActivity.kt`, `data/PhotoStorageManager.kt`, HP; `testDebugUnitTest assembleDebug`, uji HP setelah izin pemasangan.

Perintah dari `android-app`: `cmd /c "gradlew.bat compileDebugKotlin --console=plain"` atau `cmd /c "gradlew.bat testDebugUnitTest assembleDebug --console=plain"`.

---

## Tugas sebelumnya — Optimasi scroll dan waktu capture

**Sumber:** [PLAN.md](PLAN.md) · **Status:** Tahap B, T1 parsial: capture biasa 3 run tercatat; timer rinci baru terpasang, perlu 1 capture biasa + sebar. Scroll foto/inspection belum diukur.

## Task

- [ ] **T1 · Ukur bottleneck di HP** — capture biasa 3 run median: kamera 765 ms, decode+stamp 198 ms, storage stamped+Asli 654 ms, sebar 11 ms (0 target); 100% sebar satu run: 4 target, spread 2016 ms. Timer rinci JPEG/EXIF, MediaStore, render target, total handler baru terpasang; perlu 1 capture biasa + sebar untuk data terpisah. Scroll 5 run daftar kosong: jank 0–1.01%, p95 11–14 ms; thumbnail/inspection belum diuji. Jangan baca/rekam isi foto.
- [ ] **T2 · Optimasi berbasis hasil ukur** — target file ditentukan T1; jaga kualitas, watermark, state dan semantik sebar. Verifikasi dengan test/compile.
- [ ] **T3 · Uji regresi lapangan** — scroll, capture normal/sebar, EXIF, MediaStore, respons UI. Target: HP Android.
- [ ] **T4 · Build & dokumentasi** — `testDebugUnitTest assembleDebug`; install hanya bila User meminta.

## Perintah verifikasi

```powershell
cd android-app
cmd /c "gradlew.bat testDebugUnitTest assembleDebug --console=plain"
```
