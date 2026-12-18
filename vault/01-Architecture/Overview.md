---
title: Arsitektur Sistem Timemark
tags:
  - architecture
  - overview
status: active
updated: 2026-11-21
---

# Arsitektur Sistem Timemark

Dokumen ini memisahkan secara jelas antara **perilaku target yang diamati via REA** dan **desain aplikasi Android milik proyek ini**.

---

## 1. Ringkasan Target (Observed via REA)

* **Target:** `com.oceangalaxy.camera.new` (`base.apk` + `split_config.*.apk`, detail di [[02-Investigations/INV-001-timemark-apk-rea]]).
* **Stack Teramati:** React Native (`libreactnative.so`, `libhermes.so`) + engine media native (`libxheymediav8.so`) + proteksi `libDexHelper.so`.
* **Struktur Watermark Teramati:** JSON template `Time&Location` (`id=34`) + font `RobotoCondensed`; tata letak visual pada sampel `APRIL`: pill GPS kiri atas, bar oranye + pill jam + alamat 2 baris kiri bawah, branding kanan bawah.
* **Unknowns:** Logika internal di balik `libDexHelper.so` dan *network-verified timestamp* server Timemark tidak dibedah karena tidak diperlukan untuk app mandiri.

---

## 2. Arsitektur Aplikasi Android (`android-app/`)

* **Stack & Runtime:** Native Android **Kotlin + Jetpack Compose (Material 3) + CameraX + ExifInterface + Gson**, `minSdk 26`, `targetSdk 36`, `compileSdk 37` (Android SDK lokal; varian `release` ditandatangani dengan konfigurasi *debug* agar kompatibel dengan instalasi pembaruan langsung dan mengaktifkan optimasi runtime Compose).
* **Struktur Modul (`com.sintelis.timemark`):**
  * `domain/`
    * [`AssetModels.kt`](../../android-app/app/src/main/java/com/sintelis/timemark/domain/AssetModels.kt) — Model katalog 38 aset, slot jadwal (`ZERO`, `FIFTY`, `HUNDRED`, dan `INSPECTION` tanpa jam), `ScheduleRow` (dengan `includeInspection` & multi-foto `inspectionPhotos`), `WatermarkConfig` (`brandSubText` default kosong `""`), dan `SessionState` (`watermarkSchemaVersion = 2`; foto tetap per baris di `ScheduleRow.photos`, tanpa peta bersama — [[03-Decisions/ADR-004-Foto-Bersama-Slot-0-100]]).
    * [`ScheduleCalculator.kt`](../../android-app/app/src/main/java/com/sintelis/timemark/domain/ScheduleCalculator.kt) — Perhitungan durasi aset (Serat Optik 30 menit/baris), `rechainRows`, slot `0% / 50% / 100%`, *rollback* slot saat hapus foto, atur foto per-slot `applySlotCapture` (sebar 0%/100% hanya ke slot kosong aset sama; replace hanya baris sumber; 50% selalu per baris), `usesSharedPhotos` berbasis `perRowPhotoAssetIds` = `{2,3,6,8,9,10,11,12,15,16,18,36}` (37 Serat Optik ikut menyebar; 16/36 per baris) terpisah dari `perRowAssetIds` (durasi), `isPhotoUsedElsewhere` (hanya `localPath`) + `isOriginalUsedElsewhere` / `photoRowUsageCount` untuk hapus & restamp aman, fokus selalu ke baris sumber (`focusRowAfterCapture`), serta pemformatan tanggal-jam (`formatWatermarkDateTime`) dan tanggal saja (`formatWatermarkDateOnly`).
  * `data/`
    * [`AssetCatalogRepository.kt`](../../android-app/app/src/main/java/com/sintelis/timemark/data/AssetCatalogRepository.kt) — Pemuatan `data_acuan_tenaga_gabungan.json` bawaan maupun import JSON kustom.
    * [`SessionStore.kt`](../../android-app/app/src/main/java/com/sintelis/timemark/data/SessionStore.kt) — Persistensi `timemark_session.json` asinkron via `ioExecutor` (penulisan atomik `.tmp` → rename) serta `normalizeLoadedSession()` untuk mencegah *crash* akibat *null field* dari deserialisasi `Gson` (`Unsafe`) pada skema lama dan membersihkan `brandSubText == "Sintelis 1.21"` saat migrasi ke `watermarkSchemaVersion = 2`.
    * [`ThumbnailCache.kt`](../../android-app/app/src/main/java/com/sintelis/timemark/data/ThumbnailCache.kt) — Cache *in-memory* `LruCache` (~40 MB, `sizeOf` 2 byte/px untuk `RGB_565`) dengan decoding latar belakang `Dispatchers.IO`, `inSampleSize`, thumbnail 160 px, dan `cacheKeyHint` — tanpa `File.lastModified()` di main thread (`rememberAsyncBitmap`) untuk menjaga kelancaran scroll grid/dialog >20 baris.
    * [`PhotoStorageManager.kt`](../../android-app/app/src/main/java/com/sintelis/timemark/data/PhotoStorageManager.kt) — Penyimpanan JPEG + metadata EXIF (`DateTimeOriginal`, koordinat GPS), publikasi galeri Android lewat `MediaStore` (`IS_PENDING` Android Q+ / `MEDIA_SCANNER` fallback), struktur folder `Pictures/Timemark/<Tanggal>/<NN_NamaAset>/{0,50,100}.jpg` & `pemeriksaan_N.jpg`, mode langsung `Pictures/Timemark/FotoLangsung/<Tanggal>/TIMEMARK_<YYYYMMDD>_<HHmmss_SSS>.jpg`, ekspor `.zip` beserta `schedule_export.json`, `stampForRows` (decode Asli sekali → render per jam baris → file per baris), `saveScheduledPhoto(deletePrevious)`, `deleteCapturedPhoto(deleteOriginal)`, `relocateRowsIfFolderChanged` (pindah file + `RELATIVE_PATH` saat label/urutan berubah), pembersihan entri `MediaStore` bentrok sebelum `insert` (anti ` (1).jpg`), serta restamp per baris dengan pengaman "path dipakai >1 baris" untuk data lama.
  * `location/`
    * [`LocationController.kt`](../../android-app/app/src/main/java/com/sintelis/timemark/location/LocationController.kt) — Satu listener `LocationManager` berjalan paralel dengan preview kamera. Shutter memakai fix perangkat sejak kamera dibuka yang berusia maksimal 10 detik; bila perlu, tunggu hingga 5 detik lalu tawarkan coba lagi, foto tanpa GPS, atau batal. `Geocoder` berjalan terpisah; alamat otomatis hanya dipakai dalam 25 m dari titik lookup. Alamat manual mengubah teks saja. Lihat [[03-Decisions/ADR-005-GPS-Perangkat-dan-Editor-Lokasi]].
    * **Lokasi per foto:** shutter membekukan satu lokasi untuk watermark, EXIF, Asli, dan sebar. Restamp memakai lokasi dari metadata foto; untuk foto lama, pulihkan dari EXIF Asli atau JPEG tersimpan dan lewati restamp jika lokasi historis tidak bisa dipulihkan.
  * `camera/`
    * [`WatermarkRenderer.kt`](../../android-app/app/src/main/java/com/sintelis/timemark/camera/WatermarkRenderer.kt) — Koreksi orientasi EXIF, *center crop* rasio **`1:1`** sebelum rendering, dukungan `includeTime` (`true` untuk `0/50/100%`, `false` untuk `Pemeriksaan` & `Foto Langsung`), dan penggunaan font `RobotoCondensed` (`res/font/roboto_condensed_*.ttf`).
  * `ui/`
    * **Navigasi 3 Tab ([`MainActivity.kt`](../../android-app/app/src/main/java/com/sintelis/timemark/MainActivity.kt)):** Kiri = **`Foto Langsung`** (`Icons.Filled.GridView`), Tengah (default) = **`Jadwal Baris`** (`Icons.Filled.CameraAlt`), Kanan = **`Pengaturan`** (`Icons.Filled.Settings`), dilengkapi `BackHandler` sistem HP untuk menutup layar kamera/kembali ke tab `Jadwal Baris`.
    * **Jadwal Baris ([`ScheduleGridScreen.kt`](../../android-app/app/src/main/java/com/sintelis/timemark/ui/ScheduleGridScreen.kt)):** Kartu baris aset (`0% | 50% | 100%`), label tombol `"Ambil Foto"`, tombol hapus baris langsung (`Icons.Filled.Delete`) di sebelah tombol edit, opsi *toggle* **"Tambah Foto Pemeriksaan"** di bawah baris `0/50/100` dengan galeri horizontal multi-foto (`pemeriksaan_N.jpg`), tombol tambah baris tambahan di bagian bawah daftar, dialog kredit pembuat (**Dika Armansyah · NIPP 72347**), `LazyListState` yang di-hoist dari `MainActivity` (tidak reset saat kamera terbuka, scroll fokus hanya bila belum terlihat), serta **rail scroll kanan** dengan thumb draggable + tombol `▲`/`▼` (aktif saat `rows.size > 4`, tidak menimpa `SwipeToRevealDeleteRow`).
    * **Kamera & Live Template ([`CameraCaptureScreen.kt`](../../android-app/app/src/main/java/com/sintelis/timemark/ui/CameraCaptureScreen.kt), [`WatermarkPreviewOverlay.kt`](../../android-app/app/src/main/java/com/sintelis/timemark/ui/WatermarkPreviewOverlay.kt), [`TemplateEditor.kt`](../../android-app/app/src/main/java/com/sintelis/timemark/ui/TemplateEditor.kt)):** *Viewfinder* `1:1`; mode `Scheduled` & `Inspection` kembali ke grid setelah foto, sedangkan `Foto Langsung` tetap terbuka. Tombol **Lokasi** di kamera dan Pengaturan membuka editor alamat bersama: status dan akurasi GPS, perbarui GPS, alamat otomatis, pencarian, dan input manual. **Edit Template → Koordinat** mengatur tampilan GPS pada watermark.

---

## Tautan Terkait

* [[00-Index]]
* [[02-Investigations/INV-001-timemark-apk-rea]]
* [[03-Decisions/ADR-001-REA-Isolated-Runtime]]
* [[03-Decisions/ADR-002-Android-App-Fixes-And-UX-Decisions]]
* [[03-Decisions/ADR-003-Aturan-Jam-Sesi-Foto]]
* [[03-Decisions/ADR-004-Foto-Bersama-Slot-0-100]]
* [[04-Tasks/Backlog]]
