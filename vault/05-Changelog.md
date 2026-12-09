# Changelog & Bugfix (Log Agent)

> Entri terbaru di paling atas. Tahap A: tanggal, gejala, akar masalah. Tahap C: solusi, file diubah, status verifikasi. Lihat [AGENTS.md](../AGENTS.md).

---

## 2026-12-09 — Scroll rail kaku karena snapping ke index baris (Tahap A: rencana)

**Gejala:** scroll rail terasa kaku/tidak dinamis dan terpaku pada baris.

**Akar masalah:** `ScheduleCalculator.scrollTargetForDrag` mengubah delta jari menjadi langkah bilangan bulat dengan skala tetap `40px/baris`; `ScheduleGridScreen` lalu memakai `scrollToItem(target)`, membuang `firstVisibleItemScrollOffset`. Kartu juga memiliki tinggi bervariasi.

**Rencana:** drag kontinu dalam pixel memakai `scrollBy`/API Compose setara; thumb mengikuti offset kontinu dengan estimasi viewport/tinggi konten; uji kartu tinggi bervariasi dan daftar panjang. Detail: [PLAN.md](../PLAN.md), checklist: [PROGRESS.md](../PROGRESS.md).

**Status:** Tahap A selesai, menunggu persetujuan User. Kode belum diubah.

---

## 2026-12-09 — Arah gesture scroll rail kanan & desain modern (Tahap B/C)

**Solusi:** helper murni `ScheduleCalculator.scrollTargetForDrag` memetakan jari naik (delta negatif) ke index turun dan sebaliknya, dengan clamp `0..rowCount-1`; dipakai rail baru dan diuji unit. Rail lama (track 120dp + tooltip permanen) diganti floating fast-scroll pill: track setinggi viewport daftar (min 160dp), thumb proporsional `track/rowCount` min 28dp, chip `Baris n/m` hanya saat drag, panah ▲/▼ tetap, ZIP dipindah ke tab Pengaturan agar header grid ramping. Coroutine hanya dibuat saat target berubah; tidak ada I/O disk di Composable.

**File diubah:** `ScheduleGridScreen.kt`, `ScheduleCalculator.kt`, `ScheduleCalculatorTest.kt`, `ManualAndSettingsScreens.kt`, `MainActivity.kt`.

**Status:** `testDebugUnitTest` 27/27 passed, `assembleDebug` BUILD SUCCESSFUL, APK debug di root repo. Uji gesture di HP menyusul (T3).

---

## 2026-12-09 — Arah gesture scroll rail kanan & desain modern (Tahap A: rencana)

**Permintaan:** gesture naik pada kontrol scroll kanan justru menggerakkan daftar ke bawah; User juga meminta tampilan kontrol yang lebih modern.

**Akar masalah:** `ScheduleGridScreen.kt:354-363` mengurangi `step` dari `firstVisibleItemIndex`; tanda `-` membalik arah jari. Rail saat ini track 120dp dengan thumb offset tetap 100dp (`:347-378`), sehingga tidak proporsional dengan tinggi track/list.

**Rencana:** betulkan mapping gesture, ganti rail dengan floating fast-scroll pill setinggi area daftar (thumb proporsional, chip posisi saat drag, panah cepat), hapus tombol ZIP di header, tanpa dependency baru. Detail: [PLAN.md](../PLAN.md), checklist: [PROGRESS.md](../PROGRESS.md).

**Status:** Tahap A selesai; menunggu persetujuan User. Kode belum diubah.

---

## 2026-12-09 — Foto 0/100 hasil sebar tidak terganti pada baris bawah (Tahap A: rencana)

**Gejala:** saat User mengganti foto 0/100 pada baris bawah yang menerima foto sebar, tampilan/data tetap menunjukkan foto salinan dari baris pertama.

**Bukti awal:** `spreadTargetRowIds` menyebar hanya ke slot kosong; `applySlotCapture` mengganti hanya rowId terpilih; `saveScheduledPhoto` menggunakan nama unik jika file lama masih dirujuk. Thumbnail `SlotCell` memakai cache hint dari `timeLabel.hashCode()`, berpotensi sama saat foto diganti pada waktu jadwal yang sama. Akar masalah belum dipastikan; harus direproduksi dengan memeriksa state/path/mtime/hash.

**Rencana:** reproduksi di HP, bedakan kegagalan menyimpan dari thumbnail stale, perbaiki minimum sesuai bukti, tambah regresi, lalu build/install debug setelah persetujuan. Detail: [PLAN.md](../PLAN.md), checklist: [PROGRESS.md](../PROGRESS.md).

**Status:** Tahap A selesai, menunggu konfirmasi User. Kode produksi belum diubah.

---

## 2026-11-30 — Temuan lapangan: duplikat (1), folder label lama, fokus pemeriksaan/aset, aturan sebar Serat Optik & Pintu Perlintasan/PTPP (Tahap A: rencana)

**Gejala/Permintaan (dari folder uji `tes\2026-11-30` & laporan tambahan):**
1. Setelah memfoto `0/50/100` lalu dihapus dan difoto ulang, file lama di folder tidak terhapus melainkan muncul `0 (1).jpg` / `100 (1).jpg` (`35_Catu Daya #2`, `36_Catu Daya #3`, `20–23_PDSE`, `30–33 & 46–47_PTDS`).
2. Foto `100.jpg`/`0.jpg` tersimpan di folder lama (`09_Peraga Sinyal Elektrik #5` vs `#j22B`, `#6` vs `#j12B`, `#22` vs `#22A`, `#9`/`#12A` vs `#J12A`, `#10` vs `#J22A`).
3. Scroll kembali ke baris setelah jepret tidak bekerja pada Foto Pemeriksaan maupun beberapa aset selain PDSE, PTLS, PTDS, Catu Daya.
4. Foto `0%`/`100%` `Serat Optik` (`id 37`) perlu diduplikasi/disebar; `Pintu Perlintasan` (`id 16`) dan `PTPP` (`id 36`) tidak perlu diduplikasi.
5. Scroll terasa lag saat baris > 20, dan perlu kontrol/tombol scroll di samping kanan agar tidak harus menggeser layar tengah.

**Akar masalah:**
1. `ScheduleCalculator.isPhotoUsedElsewhere` (`L135-144`) mengecek `originalUri`, sehingga pada aset sebar `0%`/`100%` yang berbagi `originalUri`, `if (!isPhotoUsedElsewhere)` di `MainActivity.kt` melewati `deleteCapturedPhoto` saat slot dihapus/diganti. Ditambah `publishToMediaStore` (`PhotoStorageManager.kt:460-476`) langsung `insert` tanpa menghapus entri `MediaStore` bentrok.
2. Edit `labelName` (`MainActivity.kt:719-731`) & `rechainRows` (`ScheduleCalculator.kt:229`) tidak merelokasi file internal maupun `RELATIVE_PATH` MediaStore; `restampOne` (`L280-304`) menulis ke `localPath` lama.
3. `listState` di `ScheduleGridScreen.kt:237` ter-dispose tiap kamera dibuka (`MainActivity.kt:246`), dan `CameraMode.Inspection` (`L386-430`) serta Back kamera tidak menyetel `focusRowId`; build terpasang di HP juga masih versi `2026-11-21`.
4. `ScheduleCalculator.perRowPhotoAssetIds` (`L74`) masih memasukkan `37` dan belum memasukkan `16` & `36`.
5. Lag scroll >20 baris (bukan crash): `SlotCell` (`ScheduleGridScreen.kt:689`) memanggil `File.exists()` dan `rememberAsyncBitmap` (`ThumbnailCache.kt:62`) memanggil `File.lastModified()` sinkron di main thread pada setiap item; `ThumbnailCache` (`L17-20, 47-55`) memakai `sizeOf` 4 byte/px untuk `RGB_565` & decode ~375px sehingga cache 16 MB terus *evict*; `ScheduleRowCard` menghitung ulang label tiap rekomposisi dan `LazyRow` (`L581`) tanpa `key`.

**Rencana:** ubah `perRowPhotoAssetIds`, hapus cek `originalUri` di `isPhotoUsedElsewhere`, bersihkan entri MediaStore bentrok sebelum `insert`, tambah relokasi folder saat edit/renumber, hoist `scheduleListState` + set `focusRowId` di `Inspection`, hilangkan disk I/O sinkron di UI & naikkan `ThumbnailCache`, serta tambah rail scroll + tombol cepat `▲`/`▼` di sisi kanan `ScheduleGridScreen`. Detail: [PLAN.md](../PLAN.md), checklist: [PROGRESS.md](../PROGRESS.md).

**Status (Tahap A):** analisa & rencana selesai, menunggu konfirmasi User. Kode produksi belum diubah.

**Solusi (Tahap C — selesai 2026-11-30):**
- `ScheduleCalculator`: `perRowPhotoAssetIds` = `{2,3,6,8,9,10,11,12,15,16,18,36}` (37 shared, 16/36 per baris); `isPhotoUsedElsewhere` hanya cek `localPath` (bukan `originalUri`), sehingga file foto benar-benar terhapus saat slot dihapus/diganti; Asli tetap dijaga `isOriginalUsedElsewhere`.
- `PhotoStorageManager`: `publishToMediaStore` hapus entri bentrok sebelum `insert`; `nextAvailableSlotFileName` cek MediaStore; `relocateRowsIfFolderChanged` pindah file internal + `RELATIVE_PATH` saat label/urutan berubah (dipanggil `commitRows`).
- `MainActivity`: semua hapus foto lewat `deletePhotoSafe` di `Dispatchers.IO`; `scheduleListState` di-hoist; `focusRowId` diset saat Inspection & Back kamera.
- `ScheduleGridScreen`: scroll hanya bila baris belum terlihat; tanpa `File.exists()`/`lastModified()` sinkron; `remember` subtitle/slotTime; `key` stabil di `LazyRow`; rail drag + tombol ▲/▼ di tepi kanan (aktif >4 baris).
- `ThumbnailCache`: 40 MB, `sizeOf` 2 byte/px (RGB_565), thumbnail 160 px, `cacheKeyHint` tanpa disk I/O di Composable.

**File diubah:** `domain/ScheduleCalculator.kt`, `data/PhotoStorageManager.kt`, `data/ThumbnailCache.kt`, `MainActivity.kt`, `ui/ScheduleGridScreen.kt`, `test/.../ScheduleCalculatorTest.kt`, `vault/03-Decisions/ADR-004-Foto-Bersama-Slot-0-100.md`, `vault/01-Architecture/Overview.md`, `vault/04-Tasks/Backlog.md`, `PROGRESS.md`.

**Verifikasi:** `gradlew.bat compileDebugKotlin`, `testDebugUnitTest` (25/25), `assembleDebug` → BUILD SUCCESSFUL. Build `testDebugUnitTest` sempat gagal "Unable to delete directory" → diatasi dengan `gradlew --stop` + hapus `build/test-results/testDebugUnitTest`. Belum dipasang ke HP; APK debug tersedia di root repo untuk dibagikan manual.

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
