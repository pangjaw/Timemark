# PLAN.md — Perbaikan Bug Lapangan, Performa Scroll >20 Baris & Kontrol Scroll Kanan

**Tanggal:** 2026-11-30
**Status:** Tahap A (analisa & rencana lengkap) — menunggu konfirmasi User ("lanjut"). Kode produksi belum diubah.
**Sumber Bukti:** Folder uji `Server\tes\2026-11-30`, logika kode `android-app/`, dan investigasi sub-agent.

---

## 1. Goal

1. **Hapus foto bersih (hilangkan ` (1)`):** Saat foto `0%`/`50%`/`100%` dihapus lalu difoto ulang (atau diganti/disebar), file lama (internal + `MediaStore`) benar-benar terhapus sehingga tidak muncul file `0 (1).jpg` / `100 (1).jpg`.
2. **Relokasi folder saat edit/renumber baris:** Foto yang sudah diambil berpindah dari folder lama (`09_Peraga Sinyal Elektrik #5`) ke folder baru (`09_Peraga Sinyal Elektrik #j22B`) saat label/urutan baris berubah.
3. **Kembali ke baris untuk semua aset & Foto Pemeriksaan:** Setelah jepret `Scheduled` maupun `Inspection` (atau Back kamera), posisi grid kembali/bertahan di baris terakhir untuk **semua** aset.
4. **Aturan sebar `0%`/`100%`:** **Serat Optik** (ID `37`) **aktif** duplikasi `0%`/`100%` (durasi tetap 30 mnt/baris); **Pintu Perlintasan** (ID `16`) dan **PTPP** (ID `36`) **nonaktif** (per baris).
5. **Scroll lancar pada >20 baris:** Hilangkan disk I/O sinkron di main thread, perbaiki `ThumbnailCache`, dan kurangi rekomposisi kartu saat scroll.
6. **Kontrol scroll di samping kanan:** Tambah rail *fast-scroll* + tombol cepat naik/turun di tepi kanan `ScheduleGridScreen` agar User bisa scroll tanpa menyentuh kartu tengah (`SwipeToRevealDeleteRow`).

---

## 2. Akar Masalah & Bukti

| # | Masalah | Bukti & Akar Penyebab |
| :- | :--- | :--- |
| 1 | Hapus lalu foto ulang muncul `(1)` (`35_Catu Daya #2`, `PDSE`, `PTDS`) | **Bug utama:** [`ScheduleCalculator.kt:135-144`](android-app/app/src/main/java/com/sintelis/timemark/domain/ScheduleCalculator.kt#L135-L144) (`isPhotoUsedElsewhere`) mengecek `usesPhotoUri(..., photo.originalUri)`. Karena salinan sebar `0%`/`100%` berbagi `originalUri`, `isPhotoUsedElsewhere` mengembalikan `true` → `if (!isPhotoUsedElsewhere)` di [`MainActivity.kt:316, 549, 570, 735, 771`](android-app/app/src/main/java/com/sintelis/timemark/MainActivity.kt#L549-L555) **melewati `deleteCapturedPhoto` sepenuhnya** (`50%` tidak pernah kena karena `originalUri`-nya unik). Selain itu [`publishToMediaStore`](android-app/app/src/main/java/com/sintelis/timemark/data/PhotoStorageManager.kt#L460-L476) langsung `insert` tanpa hapus entri `MediaStore` yang bentrok (mis. sisa `Reset Baris`). |
| 2 | Foto tertinggal di folder lama (`#5` vs `#j22B`, `#9` vs `#J12A`, `#22` vs `#22A`) | [`MainActivity.kt:719-731`](android-app/app/src/main/java/com/sintelis/timemark/MainActivity.kt#L719-L731) & [`ScheduleCalculator.kt:229`](android-app/app/src/main/java/com/sintelis/timemark/domain/ScheduleCalculator.kt#L229) (`rechainRows`) mengubah `labelName`/`orderNumber` tanpa memindahkan file internal & `RELATIVE_PATH` `MediaStore`. [`restampOne`](android-app/app/src/main/java/com/sintelis/timemark/data/PhotoStorageManager.kt#L280-L304) juga menulis ke `photo.localPath` lama. |
| 3 | Tidak kembali ke baris pada Pemeriksaan & aset lain | [`MainActivity.kt:386-430`](android-app/app/src/main/java/com/sintelis/timemark/MainActivity.kt#L386-L430) (`CameraMode.Inspection`) tidak menyetel `focusRowId`; [`MainActivity.kt:246`](android-app/app/src/main/java/com/sintelis/timemark/MainActivity.kt#L246) membongkar `ScheduleGridScreen` saat kamera terbuka sehingga `listState` ([`ScheduleGridScreen.kt:237`](android-app/app/src/main/java/com/sintelis/timemark/ui/ScheduleGridScreen.kt#L237)) reset ke index `0`. (Build HP juga masih versi `2026-11-21`). |
| 4 | Serat Optik & Pintu Perlintasan/PTPP | [`ScheduleCalculator.kt:74`](android-app/app/src/main/java/com/sintelis/timemark/domain/ScheduleCalculator.kt#L74): `37` (`Serat Optik`) masih di `perRowPhotoAssetIds`, sedangkan `16` (`Pintu Perlintasan`) dan `36` (`PTPP`) belum masuk `perRowPhotoAssetIds`. |
| 5 | Scroll lag saat baris >20 | Tidak ada crash error, melainkan bottleneck Compose + I/O main thread: (a) [`ScheduleGridScreen.kt:689`](android-app/app/src/main/java/com/sintelis/timemark/ui/ScheduleGridScreen.kt#L689) memanggil `File(photoPath).exists()` dan [`ThumbnailCache.kt:62`](android-app/app/src/main/java/com/sintelis/timemark/data/ThumbnailCache.kt#L62) memanggil `File(it).lastModified()` **sinkron di main thread** pada setiap `SlotCell`/`InspectionPhotoTile`; (b) [`ThumbnailCache.kt:17-20, 47-55`](android-app/app/src/main/java/com/sintelis/timemark/data/ThumbnailCache.kt#L17-L55) memakai batas 16 MB dengan hitungan `4 byte/px` (padahal `RGB_565` 2 byte/px) & decode ~375×375px sehingga cache cepat *evict* dan mendecode ulang JPEG >20 baris berulang kali; (c) `ScheduleRowCard` menghitung ulang waktu/subtitle tiap rekomposisi & `LazyRow` (`L581`) tanpa `key` stabil; (d) `assembleDebug` tidak teroptimasi R8. |

---

## 3. Daftar Task Berurutan

- **T1 · Aturan Sebar & Fix Guard Hapus ([`ScheduleCalculator.kt:70-75, 135-144`](android-app/app/src/main/java/com/sintelis/timemark/domain/ScheduleCalculator.kt#L70-L144), [`ScheduleCalculatorTest.kt`](android-app/app/src/test/java/com/sintelis/timemark/domain/ScheduleCalculatorTest.kt)):**
  - Ubah `perRowPhotoAssetIds = setOf(2, 3, 6, 8, 9, 10, 11, 12, 15, 16, 18, 36)` (keluar `37`, masuk `16, 36`; `perRowAssetIds` tetap).
  - Perbaiki `isPhotoUsedElsewhere`: cek **hanya `usesPhotoPath(row, photo.localPath)`** (jangan cek `originalUri`, karena proteksi `Asli` sudah ditangani `isOriginalUsedElsewhere`).
  - Sesuaikan unit test `ScheduleCalculatorTest.kt` (`L207-218`, `L332-342`, `L368`) + tambah skenario hapus/replace slot sebar.
  - Verifikasi: `cmd /c "cd android-app && gradlew.bat testDebugUnitTest --console=plain"`.

- **T2 · Anti-Duplikat `(1)` MediaStore & Relokasi Folder ([`PhotoStorageManager.kt`](android-app/app/src/main/java/com/sintelis/timemark/data/PhotoStorageManager.kt), [`MainActivity.kt:129-160, 547-587, 719-752`](android-app/app/src/main/java/com/sintelis/timemark/MainActivity.kt#L547-L587)):**
  - Tambah pembersihan entri `MediaStore` yang bentrok (`RELATIVE_PATH` + `DISPLAY_NAME`) sebelum `insert` di `publishToMediaStore`, dan cek `MediaStore` di `nextAvailableSlotFileName` / `nextAvailableInspectionFileName`.
  - Pindahkan pemanggilan `deleteCapturedPhoto` di handler hapus ke `Dispatchers.IO` (`scope.launch(Dispatchers.IO)`) agar I/O hapus tidak menahan UI thread.
  - Tambah `relocateRowsIfFolderChanged(workDateIso, oldRows, newRows)` di `PhotoStorageManager` & panggil di `commitRows` saat `labelName` / `orderNumber` berubah (pindah file internal + update `RELATIVE_PATH` `MediaStore` + update `localPath`), serta perbaiki `restampOne`.
  - Verifikasi: `cmd /c "cd android-app && gradlew.bat compileDebugKotlin --console=plain"`.

- **T3 · Hoist `LazyListState` & Fokus Semua Mode/Aset ([`MainActivity.kt:105, 235-270, 386-430, 505-509`](android-app/app/src/main/java/com/sintelis/timemark/MainActivity.kt#L386-L430), [`ScheduleGridScreen.kt:237-254`](android-app/app/src/main/java/com/sintelis/timemark/ui/ScheduleGridScreen.kt#L237-L254)):**
  - Hoist `scheduleListState = rememberLazyListState()` di `TimemarkAppRoot` dan teruskan ke `ScheduleGridScreen(listState = scheduleListState, ...)`.
  - Set `focusRowId = ScheduleCalculator.focusRowAfterCapture(mode.row)` pada cabang `CameraMode.Inspection` (`L423-429`) dan Back kamera.
  - Di `ScheduleGridScreen`, `LaunchedEffect(focusRowId)` hanya memanggil `animateScrollToItem` bila `focusRowId` belum terlihat di viewport.
  - Verifikasi: `cmd /c "cd android-app && gradlew.bat compileDebugKotlin --console=plain"`.

- **T4 · Optimasi Performa Scroll >20 Baris ([`ThumbnailCache.kt`](android-app/app/src/main/java/com/sintelis/timemark/data/ThumbnailCache.kt), [`ScheduleGridScreen.kt:416-700`](android-app/app/src/main/java/com/sintelis/timemark/ui/ScheduleGridScreen.kt#L416-L700), [`AssetModels.kt`](android-app/app/src/main/java/com/sintelis/timemark/domain/AssetModels.kt)):**
  - Hapus `File(photoPath).exists()` dari `SlotCell` (pakai `photoPath != null` + status `thumbnail != null`) dan hapus `File(it).lastModified()` sinkron dari `rememberAsyncBitmap` (pindahkan cek `lastModified` / cache key ke `Dispatchers.IO` atau gunakan `cacheKeyHint` dari `capturedAtTimestamp`/`thumbnail != null`).
  - Perbaiki `ThumbnailCache`: hitung `sizeOf` sesuai `RGB_565` (2 byte/px), naikkan batas cache ke ~32–48 MB (atau proporsional RAM), dan perkecil target `maxDimensionPx` thumbnail kartu (`160px`).
  - `remember` perhitungan `subtitle` & `slotTime` per `row`/`workDateIso`, tambah `key = { idx, p -> "${p.localPath}_$idx" }` pada `LazyRow` `InspectionPhotoTile`, dan anotasikan `@Immutable` pada model UI/domain bila perlu.
  - Verifikasi: `cmd /c "cd android-app && gradlew.bat compileDebugKotlin --console=plain"`.

- **T5 · Kontrol Scroll Samping Kanan ([`ScheduleGridScreen.kt:252-317`](android-app/app/src/main/java/com/sintelis/timemark/ui/ScheduleGridScreen.kt#L252-L317)):**
  - Bungkus `LazyColumn` dengan `Box`, tampilkan rail scrollbar kanan yang bisa diseret (*draggable thumb* + tooltip nomor baris saat drag) serta tombol cepat `▲` / `▼` kompak di sisi kanan (aktif saat `session.rows.size > 4`) menggunakan `scheduleListState`.
  - Pastikan area sentuh rail kanan tidak memicu `SwipeToRevealDeleteRow` di tengah layar dan tidak menutupi tombol `Edit`.
  - Verifikasi: `cmd /c "cd android-app && gradlew.bat testDebugUnitTest --console=plain && gradlew.bat assembleDebug --console=plain"`.

- **T6 · Dokumentasi Vault & Laporan Akhir:**
  - Perbarui `ADR-004`, `Overview.md`, `Backlog.md`, dan `vault/05-Changelog.md` (Tahap C).
  - *(Opsional sesuai konfirmasi User: gabung rencana Opsi 3 tanggal tanpa box hitam atau pisah; serta build `assembleRelease` jika User meminta dipasang ke HP).*

---

## 4. Mitigasi Risiko

1. **Hapus foto `0%`/`100%` pada aset sebar:** Hanya `localPath` baris bersangkutan (dan entri `MediaStore`-nya) yang dihapus; foto `Asli` tetap aman selama masih dirujuk baris lain lewat `isOriginalUsedElsewhere`.
2. **Relokasi folder & MediaStore Scoped Storage:** Seluruh operasi `MediaStore` dibungkus `runCatching` dengan fallback aman agar tidak crash jika User sudah memindahkan/menghapus foto di Galeri secara manual.
3. **Konflik gestur scroll kanan vs swipe hapus:** Rail scroll kanan memakai `detectVerticalDragGestures` di overlay terpisah di atas tepi kanan `Box` (dengan `padding(end = 22.dp)` pada daftar atau hit-target aman), sehingga tidak pernah bersaing dengan `detectHorizontalDragGestures` milik kartu baris.
