# Changelog & Bugfix (Log Agent)

> Entri terbaru di paling atas. Tahap A: tanggal, gejala, akar masalah. Tahap C: solusi, file diubah, status verifikasi. Lihat [AGENTS.md](../AGENTS.md).

---

## 2026-11-26 — Analisa menghilangkan box hitam di belakang tanggal watermark (Tahap A: rencana)

**Permintaan:** analisa apakah tanggal baru bisa tidak memakai box hitam di belakangnya.

**Akar masalah:** box hitam semi-transparan di belakang tanggal digambar langsung di dua titik: `WatermarkRenderer.drawBottomLeftBlock` (`WatermarkRenderer.kt:310-328`, `pillBg = Color.argb(148, 0, 0, 0)`) dan `WatermarkPreviewOverlay` (`WatermarkPreviewOverlay.kt:129-153`, `Color.Black.copy(alpha = 0.6f)`). Kedua tempat tersebut belum memiliki flag pengatur maupun `shadow` pada teks tanggal (berbeda dengan teks alamat di bawahnya yang sudah memakai `setShadowLayer` / `dropShadow`).

**Rencana (Opsi 3 — hapus permanen tanpa toggle):** hapus gambar `pillRect`/`pillBg` & padding pill di `WatermarkRenderer.drawBottomLeftBlock` dan `.background`/`.clip`/padding pill di `WatermarkPreviewOverlay`; tambah `setShadowLayer` pada `datePaint` dan `dropShadow` pada `Text` tanggal agar terbaca di latar terang serta sejajar rata kiri `contentLeft` dengan alamat. Tidak ada perubahan skema `WatermarkConfig`/`SessionStore`. Detail: [PLAN.md](../PLAN.md), checklist: [PROGRESS.md](../PROGRESS.md).

**Status (Tahap A):** rencana Opsi 3 selesai (hanya buat plan, menunggu perintah eksekusi User). Kode produksi belum diubah.

**Solusi (Tahap C — selesai 2026-11-26):**
- `WatermarkRenderer.drawBottomLeftBlock`: hapus `pillPadH`/`pillPadV`/`pillRect`/`pillBg` dan `drawRoundRect` pill; `datePaint` kini memakai `setShadowLayer(shortEdge * 0.008f, 0f, shortEdge * 0.002f, Color.argb(225, 0, 0, 0))` sama seperti `addrPaint`; `dateHeight` menggantikan `datePillH`, teks tanggal digambar di `x = contentLeft`, `y = blockTop - dateFm.ascent` (rata kiri sejajar alamat, garis oranye tetap dari puncak tanggal ke dasar alamat).
- `WatermarkPreviewOverlay`: `Box` tanggal hanya menyisakan `clickable` (saat `onClickDate != null`); `Text` tanggal memakai `TextStyle(..., shadow = dropShadow)` mengikuti teks alamat & branding. Tanpa toggle UI baru.
- Tidak ada perubahan model/sesi (`AssetModels`, `SessionStore`, `ScheduleCalculator`, `ManualAndSettingsScreens`); pill GPS kiri atas tidak disentuh.

**File diubah:** `camera/WatermarkRenderer.kt`, `ui/WatermarkPreviewOverlay.kt`, `PROGRESS.md`.

**Verifikasi:** `gradlew.bat compileDebugKotlin testDebugUnitTest assembleDebug` → BUILD SUCCESSFUL (25/25 tes). Build sempat gagal "Unable to delete directory" pada `build/test-results/testDebugUnitTest/binary`; diatasi dengan `gradlew --stop` + hapus direktori hasil tes, lalu build ulang sukses. Belum dipasang ke HP (plan tidak meminta instalasi).

---

## 2026-11-21 — Stempel jam per baris pada foto 0%/100% hasil sebar (Tahap A: rencana)

**Gejala:** foto 0%/100% yang disebar ke baris lain memakai stempel jam yang sama dengan baris sumber; seharusnya tiap baris memakai jam slot barisnya (mis. baris 1 0% = 06:00, baris 2 = 06:15).

**Akar masalah:** `ScheduleCalculator.applySlotCapture` menyalin objek `CapturedSlotPhoto` yang sama ke semua baris (`ScheduleCalculator.kt:101-116`), dan `MainActivity` hanya melakukan satu `saveScheduledPhoto` dengan `presetDateTime` baris sumber (`MainActivity.kt:313-334`). Tidak ada render ulang per baris, sehingga file, EXIF, dan watermark identik.

**Rencana:** saat menyebar, decode foto Asli sekali lalu render ulang per baris dengan `slotDateTime` baris target, simpan ke folder baris masing-masing; perluas guard hapus ke `originalUri`. Detail: [PLAN.md](../PLAN.md), checklist: [PROGRESS.md](../PROGRESS.md).

**Status (Tahap A):** rencana selesai, menunggu konfirmasi User. Kode belum diubah.

**Solusi (Tahap C — selesai 2026-11-21):**
- `ScheduleCalculator`: `spreadTargetRowIds` (baris aset sama, slot kosong, bukan sumber); `applySlotCapture(..., spreadPhotos)` menulis salinan per baris; `isPhotoUsedElsewhere` diperluas ke `originalUri` + `isOriginalUsedElsewhere`.
- `PhotoStorageManager.stampForRows`: decode Asli sekali, render ulang per `slotDateTime` baris, simpan `0.jpg`/`100.jpg` per folder baris, `originalUri` ikut; `deleteCapturedPhoto(..., deleteOriginal)`.
- `MainActivity`: wiring capture (target → stamp → apply, toast jumlah baris & gagal); semua jalur hapus memakai `deleteOriginal = !isOriginalUsedElsewhere`.
- `restampPhotosForSchedule` tetap update per baris; pengaman "path dipakai >1 baris" dipertahankan untuk data lama.

**File diubah:** `domain/ScheduleCalculator.kt`, `data/PhotoStorageManager.kt`, `MainActivity.kt`, `test/.../ScheduleCalculatorTest.kt`, `vault/03-Decisions/ADR-004-Foto-Bersama-Slot-0-100.md`, `vault/04-Tasks/Backlog.md`, `PROGRESS.md`.

**Verifikasi:** `compileDebugKotlin`, `testDebugUnitTest` (25/25), `assembleDebug` → BUILD SUCCESSFUL. APK debug terpasang di `Infinix_X6815D` (`install -r` Success, `lastUpdateTime 2026-11-21 10:24:57`). Uji lapangan sesuai matriks [PLAN.md §5](../PLAN.md) masih perlu dilakukan User.

---

## 2026-11-21 — Foto 0%/100% sebar ke baris kosong + ganti hanya baris terpilih (Tahap A: rencana)

**Permintaan:** untuk aset "1 foto untuk semua" (semua kecuali Axle Counter, Peraga Sinyal, Wesel + Point Lock, Serat Optik), foto 0% yang diambil di satu baris mengisi slot 0% yang kosong di semua baris aset yang sama; foto 100% terpisah dan berperilaku sama. Bila slot 0%/100% sudah terisi lalu diganti, hanya slot itu di baris itu yang berubah. Setelah capture, tampilan kembali ke baris sumber.

**Akar masalah:** model lama `sharedPhotoMap` menyimpan satu foto per `assetId` untuk 0% **dan** 100%, lalu setiap capture menulis map dan `reconcileSharedPhotos` menimpa semua baris tanpa syarat dari `commitRows` — tidak ada konsep ganti per baris dan 0%/100% tidak bisa berbeda. `saveScheduledPhoto` menghapus foto lama sebelum menulis sehingga replace menghapus file bersama. Jalur hapus dialog edit dan preview tidak memeriksa file yang masih dipakai baris lain. Fokus grid hanya dipulihkan untuk slot shared.

**Rencana:** ganti model dengan aturan capture per-slot — slot kosong disebar ke slot kosong aset yang sama, slot terisi diganti hanya baris itu; hapus `sharedPhotoMap`/reconcile; hapus file hanya bila tidak dirujuk baris lain; fokus semua capture. Detail: [PLAN.md](../PLAN.md), checklist: [PROGRESS.md](../PROGRESS.md).

**Status (Tahap A):** rencana selesai, menunggu konfirmasi User. Kode shared photo lama di working tree belum commit dan akan diganti.

**Solusi (Tahap C — selesai 2026-11-21):**
- `ScheduleCalculator`: `perRowPhotoAssetIds` terpisah dari `perRowAssetIds` (durasi); `applySlotCapture` menyebar foto hanya ke slot kosong aset sama (0%/100%, 0% ≠ 100%); `isPhotoUsedElsewhere` + `photoRowUsageCount`; fokus selalu `rowId`. Hapus `sharedPhotoMap`, `reconcileSharedPhotos`, `clearSharedPhoto`, overload 3-arg `nextSlotAfterCapture`.
- `MainActivity`: capture Scheduled memakai `applySlotCapture`; fokus grid ke baris sumber; Reset Baris mengosongkan fokus; semua jalur hapus menjaga file yang masih dirujuk baris lain.
- `PhotoStorageManager`: `saveScheduledPhoto(deletePrevious)` + nama file unik saat replace file shared; restamp dilewati bila `localPath` dipakai >1 baris.
- `AssetModels` / `SessionStore`: field lama dihapus; Gson mengabaikan `sharedPhotoMap` pada sesi lama.

**File diubah:** `domain/AssetModels.kt`, `domain/ScheduleCalculator.kt`, `data/SessionStore.kt`, `data/PhotoStorageManager.kt`, `MainActivity.kt`, `test/.../ScheduleCalculatorTest.kt`, `vault/03-Decisions/ADR-004-Foto-Bersama-Slot-0-100.md`, `vault/01-Architecture/Overview.md`, `vault/04-Tasks/Backlog.md`, `PROGRESS.md`.

**Verifikasi:** `gradlew.bat compileDebugKotlin`, `gradlew.bat testDebugUnitTest` (23/23 tes), dan `gradlew.bat assembleDebug` → BUILD SUCCESSFUL. APK debug terpasang di `Infinix_X6815D` lewat `adb pair :42821` + `adb install -r` (Success, `versionName 1.0.0`). Uji lapangan di HP sesuai matriks [PLAN.md §5](../PLAN.md) masih perlu dilakukan User.

---

## 2026-11-19 — Stamp ulang, hapus baris, Reset Baris, tanggal ikut HP (selesai)

**Gejala:** thumbnail baris tidak berganti setelah stamp ulang; foto jam lama tetap di galeri; geser-hapus baris tidak menghapus foto/folder; tanggal/jam mulai sesi tidak ikut hari baru.

**Akar masalah:** `rememberAsyncBitmap` hanya di-key `path` (file ditimpa di path sama); stamp ulang publish entri MediaStore baru saat hapus lama gagal; `onDeleteRowDirect` memakai `deleteFromGallery = false`; `SessionStore.load` tidak cek pergantian hari.

**Solusi:**
- Stamp ulang otomatis aktif lagi (keputusan User, hanya foto baru): `CapturedSlotPhoto.originalUri`, `WatermarkRenderer.stampExisting`, `PhotoStorageManager.restampPhotosForSchedule`, `MainActivity.commitRows`. Slot berfoto menampilkan jam tercetak (`exifTimeHHmm`).
- `ThumbnailCache`: key ikut `lastModified` sehingga thumbnail langsung berganti.
- `restampOne`: timpa file internal + entri galeri (`openOutputStream(uri, "wt")`); fallback hapus + publish.
- Geser-hapus baris: hapus foto Timemark, Asli, periksa dari galeri + folder kosong (`deleteIfEmpty`).
- Tombol sampah diganti teks **"Reset Baris"**: hanya kosongkan daftar, foto tetap.
- `SessionState.lastOpenedIso`: hari baru → tanggal sesi = tanggal HP, mulai 06:00, jadwal dihitung ulang tanpa stamp ulang foto. Ubah manual tetap bisa.

**File:** `MainActivity.kt`, `PhotoStorageManager.kt`, `ThumbnailCache.kt`, `SessionStore.kt`, `AssetModels.kt`, `ScheduleCalculator.kt`, `WatermarkRenderer.kt`, `ScheduleGridScreen.kt`.

**Verifikasi:** `assembleDebug testDebugUnitTest` sukses (12/12); uji HP oleh User: folder terhapus sesuai baris, aplikasi sesuai.

---

## 2026-11-19 — Aturan jam sesi foto (Tahap C: selesai)

**Solusi:**
- `ScheduleCalculator`: `splitDuration`, `isDurationSplit`, `maxRowsFor`; `rechainRows` menerapkan wrap 06:00, pengecualian grup lewat 18:00, potong 24:00; `slotDateTime` tidak lagi menggeser tanggal.
- `ScheduleRow.durationMinutes` menyimpan durasi final; sesi lama (`0`) tetap memakai rumus lama.
- `SessionState.globalStartMinuteOfDay` default 06:00.
- JSON Serat Optik (`id 37`) → 30 menit per baris.
- `AddRowDialog`: jumlah baris wajib, tanpa input core, preview menit/baris; `MainActivity` menomori `#n` lanjutan.
- `ScheduleGridScreen`: auto-scroll ke baris terbaru, label "dipotong 24:00".
- Stamp ulang foto lama **dibatalkan** (User).

**Verifikasi:** `gradlew.bat assembleDebug testDebugUnitTest` sukses, 12/12 tes lulus.

**Revisi 2026-11-19:** batas 100% jadi 23:59 (`DAY_END_MINUTE = 1439`, label "dipotong 23:59"); jumlah baris default kembali `1`. 12/12 tes lulus.

## 2026-11-19 — Aturan jam sesi foto (Tahap A: analisa)

**Permintaan:** Jadwal foto perawatan (PDSE 420 menit, Serat Optik) menghabiskan slot waktu hingga melewati tengah malam, sehingga tanggal watermark bergeser ke hari berikutnya. Aturan yang diinginkan: satu sesi hanya satu tanggal, jam tidak melewati 18:00 kecuali satu grup aset, dan tidak melewati 24:00.

**Akar masalah (terverifikasi):**
- Durasi spesifikasi diterapkan penuh per baris (`MainActivity.kt:557-568`), padahal PDSE 420 menit adalah total untuk seluruh baris aset tersebut.
- `rechainRows` (`ScheduleCalculator.kt:102-116`) tidak memiliki batas 18:00/24:00.
- `slotDateTime` (`ScheduleCalculator.kt:68-74`) memakai `floorDiv(1440)`, sehingga tanggal otomatis bergeser.
- Serat Optik masih memakai aturan `6 menit/core` (`data_acuan_tenaga_gabungan.json` id 37, `ScheduleCalculator.effectiveDurationMinutes`).
- Foto asli sudah disimpan (`PhotoStorageManager.saveOriginalPhoto`) tetapi URI-nya dibuang, sehingga stamp ulang tidak mungkin dilakukan.

**Keputusan User:** durasi total dibagi jumlah baris untuk aset non-pengecualian (PDSE, CTC/CTS, Pintu Perlintasan, Catu Daya, PTDS, PTLS, PTPP); 5 aset tetap per baris; Serat Optik 30 menit per baris; jam diulang 06:00 pada tanggal yang sama; grup aset boleh lewat 18:00; baris yang lewat 24:00 dipotong ke `00:00`; jumlah baris wajib diisi; foto lama di-stamp ulang dari berkas asli; sesi lama diabaikan.

**Status:** rencana di [PLAN.md](../PLAN.md) + [PROGRESS.md](../PROGRESS.md), keputusan di [[03-Decisions/ADR-003-Aturan-Jam-Sesi-Foto]]. Belum ada kode produksi yang diubah.
