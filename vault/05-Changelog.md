# Changelog & Bugfix (Log Agent)

> Entri terbaru di paling atas. Tahap A: tanggal, gejala, akar masalah. Tahap C: solusi, file diubah, status verifikasi. Lihat [AGENTS.md](../AGENTS.md).

---

## 2026-12-15 — Pencarian nama tempat dan pemilih alamat di peta (Tahap A)

**Laporan:** editor menampilkan GPS aktif ±14 m tetapi `stasiun cigombong` tidak ditemukan. Pengguna meminta kolom lokasi dan pemilihan alamat dengan peta yang bisa digeser.

**Analisis:** pencarian sekarang hanya memakai Geocoder Android, dengan kotak sekitar 10 km saat ada fix. Tidak ada pencarian tanpa kotak setelah hasil lokal kosong. Error dan timeout muncul sebagai hasil kosong. Penyebab spesifik untuk kata kunci laporan belum terukur. Editor belum menyimpan titik hasil untuk ditampilkan di peta.

**Rencana:** perbaiki pencarian nama tempat, tambahkan layar peta dengan pin tengah, lalu uji hasil pencarian dan GPS EXIF di HP. Pin memilih teks watermark; GPS foto tetap dari perangkat. Sumber peta/tempat akan diuji untuk cakupan dan hak atribusi/penggunaan nama serta alamat pada hasil foto. [PLAN.md](../PLAN.md) · [PROGRESS.md](../PROGRESS.md).

---

## 2026-12-15 — Hapus kunci GPS dan ubah tombol Lokasi

**Permintaan:** hapus kunci GPS; tombol Lokasi membuka pengaturan lokasi/alamat, bukan input koordinat.

**Bukti:** sesi Infinix menyimpan `isManualLocked=true` meski lokasi Android aktif dan izin presisi diberikan. Kode melewati pembaruan dan pemeriksaan usia fix saat terkunci. Tombol kamera membuka halaman Koordinat; tombol Pengaturan membuka dialog kunci manual.

**Rencana:** hapus jalur koordinat manual untuk foto baru, migrasikan sesi lama tanpa mengubah foto historis, dan gunakan editor lokasi/alamat bersama. Alamat manual tetap independen dari GPS. [PLAN.md](../PLAN.md) · [PROGRESS.md](../PROGRESS.md).

**Implementasi:** `AssetModels.kt`, `CameraLocationPolicy.kt`, dan `SessionStore.kt` mengosongkan lokasi aktif lama, mempertahankan alamat manual, dan membatasi shutter ke fix perangkat yang segar. `MainActivity.kt`, `CameraCaptureScreen.kt`, `TemplateEditor.kt`, `ManualAndSettingsScreens.kt`, dan `Dialogs.kt` mengalihkan tombol Lokasi ke editor alamat bersama serta menghapus input dan kunci koordinat. Format dan satuan akurasi tetap ada di Edit Template.

**Verifikasi build:** `compileDebugKotlin testDebugUnitTest assembleDebug` lulus (50 unit test, termasuk fixture migrasi Gson dan snapshot historis).

**Verifikasi HP:** APK debug terpasang dengan `adb install -r` pada Infinix X6815D; hash APK di HP cocok. Setelah dibuka, kunci, titik lama, dan alamat otomatis lama dibersihkan; baris jadwal dan setelan tetap. Editor lokasi teruji di Pengaturan, Foto Langsung, Jadwal 0/50/100, dan Pemeriksaan. Verifikasi fisik dua titik dan EXIF masih terbuka pada L3.

---

## 2026-12-15 — Lokasi dua foto tetap sama setelah berpindah sekitar 1 km

**Laporan:** dua foto baru slot 0% memperlihatkan koordinat dan alamat yang sama pada watermark; label GPS dialog juga sama. Jam yang berbeda adalah waktu preset slot.

**Bukti kode:** cache awal diperiksa umur, tetapi fix otomatis yang sudah diterapkan tidak kedaluwarsa saat shutter. Penyimpanan membaca lokasi sesi lagi setelah shutter. Restamp jadwal juga mengambil lokasi sesi saat ini, bukan lokasi asal foto. Foto laporan belum bisa dibedakan antara kunci koordinat, fix tua, atau restamp; sambungan ADB lama ditolak (`10061`).

**Rencana:** pecah T7 menjadi kesegaran fix, snapshot lokasi foto, dan uji dua titik di HP. Lihat [PLAN.md](../PLAN.md) dan [PROGRESS.md](../PROGRESS.md).

**Pembaruan rencana:** mulai GPS bersamaan dengan preview di semua mode kamera. Pakai posisi segar langsung saat shutter; tunggu terbatas dan tawarkan foto tanpa GPS jika perlu. Pembaruan setelah shutter hanya berlaku untuk foto berikutnya. Pengukuran waktu tunggu GPS dipisahkan dari waktu buka preview dan respons shutter.

**Implementasi T7a–T7b:** `LocationController.kt`, `MainActivity.kt`, `CameraCaptureScreen.kt`, dan `CameraLocationPolicy.kt` menyatukan listener kamera, memeriksa kesegaran fix, dan membekukan snapshot saat shutter. Alamat otomatis dikaitkan dengan titik Geocoder; perpindahan bertahap tidak memperpanjang pemakaian alamat lama. `AssetModels.kt` dan `PhotoStorageManager.kt` menyimpan lokasi tiap foto dan memulihkan EXIF foto lama saat restamp, bila tersedia.

**Verifikasi:** `compileDebugKotlin testDebugUnitTest assembleDebug` lulus (48 unit test). Pairing ulang menyelesaikan penolakan sertifikat; APK terpasang di Infinix X6815D dengan `adb install -r` dan paket terverifikasi. Lokasi Android aktif dan izin presisi diberikan; sesi tersimpan masih memakai kunci koordinat manual. Uji fisik dua titik, EXIF hasil capture, dan waktu preview/shutter masih terbuka di T7c.

---

## 2026-12-15 — Editor Template Timemark per komponen (Tahap A: analisa)

**Permintaan:** ikuti alur gambar 1–4: panel Edit Template, sakelar, editor tiap komponen, terutama penggantian alamat.

**Bukti:** koordinat dan alamat sekarang memakai dialog dan callback yang sama; edit tanggal pada preview hanya di Foto Langsung. Geocoder saat ini meminta satu alamat; kemampuan daftar tempat sekitar pada referensi memerlukan verifikasi sumber data terpisah.

**Rencana gabungan:** benahi GPS/Bogor, pisahkan alamat pilihan/manual dari GPS, tambah panel dengan editor komponen dan logo KAI, lalu uji preview, foto, EXIF, Asli, sebar dan restamp. Detail di [PLAN.md](../PLAN.md) dan [PROGRESS.md](../PROGRESS.md). Menunggu persetujuan implementasi.

**Revisi cakupan:** panel berisi Alamat, Koordinat, Logo, dan Waktu, dengan tombol Color, Share, dan Done. Brand, Judul, Styled Note, Cuaca, Kompas, Peta, Pemeriksa, Catatan, dan Ketinggian tidak masuk panel; pencarian tempat tetap bagian editor Alamat.

**Tahap B, batch T1–T3:** refresh posisi baru, koordinat tidak menunggu Geocoder, sesi otomatis tanpa fallback Bogor, dan panel Alamat manual/otomatis dengan pencarian bawaan Android serta favorit. `compileDebugKotlin testDebugUnitTest assembleDebug` lulus (33 tes) dengan output build terpisah karena folder output biasa terkunci di Windows. Fitur lanjutan editor dan uji HP tetap di task berikutnya.

**Tahap B, batch T4–T6:** editor menambah logo KAI bawaan/pilihan gambar HP, format koordinat termasuk UTM/MGRS/UTM band, akurasi GPS, kontrol tanggal/jam, serta warna aksen. Share membagikan setelan tampilan tanpa koordinat, alamat, atau gambar. `compileDebugKotlin testDebugUnitTest assembleDebug` lulus; 45 tes termasuk format koordinat dan edit koordinat dalam draft. Alamat sekitar memakai hasil Geocoder Android; daftar usaha/tempat khusus dan uji fisik masih tertunda.

---

## 2026-12-15 — GPS dan alamat tertahan di Bogor (Tahap A: analisa)

**Gejala:** GPS dan alamat Timemark terus menunjukkan Bogor.

**Bukti kode:** Bogor diisi sejak `LocationState` dibuat dan tetap dirender/ditulis ke EXIF meski belum ada fix. Tombol ambil GPS membuka kunci dan memulai listener lagi, tetapi tidak meminta fix baru secara khusus. Jika `Geocoder` gagal, koordinat baru mendapat alamat lama dan filter 25 m bisa mencegah lookup ulang. Belum ada konfirmasi pemicu di HP; `adb devices` kosong.

**Rencana:** perbaiki refresh, pisahkan koordinat dari lookup alamat, representasikan keadaan tanpa fix, dan jaga kompatibilitas sesi/manual serta foto. Lihat [PLAN.md](../PLAN.md) dan [PROGRESS.md](../PROGRESS.md). Menunggu persetujuan implementasi.

---

## 2026-12-15 — Logo KAI pada watermark Timemark (Tahap A: rencana)

**Permintaan:** tambahkan logo KAI transparan di kiri bawah, di atas tanggal/alamat, memakai ukuran mockup kecil yang disetujui (120 px pada foto 600 px).

**Bukti:** overlay foto dan overlay preview saat ini belum menggambar logo. Sumber JPEG berlatar putih; crop 182×80 px menjadi dasar aset PNG transparan. `drawOverlay` dipakai bersama pada capture dan restamp, termasuk sebar.

**Rencana:** siapkan aset, tambahkan ke renderer dan preview, cek posisi serta regresi foto Asli dan sebar. Detail di [PLAN.md](../PLAN.md) dan [PROGRESS.md](../PROGRESS.md). Menunggu persetujuan implementasi.

---

## 2026-12-11 — Analisa lag scroll dan waktu capture (Tahap A: rencana)

**Gejala:** scroll baris terasa lag; jeda shutter sampai foto tersimpan terasa lama.

**Bukti kode, belum hasil profiling:** scroll menghitung rata-rata ukuran item dari `visibleItemsInfo` saat recomposition (`ScheduleGridScreen.kt:312-336`) dan memuat thumbnail secara async dengan decode saat cache miss. Capture sudah memakai CameraX `CAPTURE_MODE_MINIMIZE_LATENCY`, tetapi sesudah shutter masih decode/transform/copy bitmap penuh dan render watermark (`CameraCaptureScreen.kt:501-516`, `WatermarkRenderer.kt:35-97`), encode JPEG foto stamped + Asli (`PhotoStorageManager.kt:31-73, 212-227, 526-546`), serta salin ke MediaStore (`:549-579`). Sebar foto menambah render dan write per baris secara berurutan (`MainActivity.kt:359-380`, `PhotoStorageManager.kt:100-146`). Bottleneck dominan belum diukur.

**Rencana:** ukur tahapan waktu serta scroll 20+ baris di HP; optimasi hanya setelah hasil ukur, tanpa menurunkan kualitas atau mengubah watermark/sebar. Detail: [PLAN.md](../PLAN.md), checklist: [PROGRESS.md](../PROGRESS.md).

**Hasil ukur (2026-12-11):** Infinix X6815D, 20 baris, 5 run × 8 swipe otomatis: jank 0–1.01%, p95 11–14 ms, p99 13–26 ms, GPU p95 5 ms. UI dump membuktikan foto kosong dan inspection nonaktif; scroll dengan thumbnail/inspection masih belum diukur. Capture biasa 3 run: kamera→file 3019/576/765 ms; decode+stamp 233/166/198 ms; stamped+Asli save 742/654/584 ms; spread 6/11/13 ms, 0 target. Median 765/198/654/11 ms. Satu 100% run awal: spread 2016 ms, 4 target. Timer awal belum memisahkan JPEG/EXIF, MediaStore atau handler end-to-end.

**Instrumentation debug sementara:** `CameraCaptureScreen.kt`, `MainActivity.kt`, `PhotoStorageManager.kt` log waktu monotonic kamera, decode+stamp, JPEG/EXIF, publish MediaStore, render target, storage/spread, kandidat/target, handler total. Tidak log path, koordinat, metadata isi, atau gambar. Instrumentation dibatasi APK debug.

**Status:** Tahap B, T1 parsial. `testDebugUnitTest assembleDebug` sukses; 31 tes lulus; debug APK terpasang ke Infinix X6815D pada 2026-12-11 04:45:45. Perlu capture biasa + sebar dengan timer rinci, serta scroll dengan thumbnail/inspection. Belum optimasi produksi; belum ada bukti ukur cukup untuk memilihnya.

---

## 2026-12-09 — Retake foto sebar 0/100 tidak terlihat pada baris target (Tahap A: rencana)

**Gejala:** retake foto 0%/100% pada baris yang menerima foto duplikat/sebar di PDSE, PTDS, Serat Optik, dan Catu Daya dilaporkan tidak mengganti foto.

**Bukti awal:** kode replace mengubah satu `rowId`; cache hint thumbnail berasal dari `timeLabel` (`HHmm`).

**Hasil diagnosis read-only (2026-12-11):** snapshot sesi, file metadata via `run-as`, dan MediaStore pada HP menunjukkan foto 100% retake baris target tersimpan di path per baris dengan file/entri baru. `saveScheduledPhoto` dapat menulis ulang path yang sama, sedangkan cache key memakai path + hint jam slot. Dengan path dan `HHmm` tetap, `produceState` tidak reload dan `ThumbnailCache` mengembalikan bitmap lama. Akar gejala tampilan terkonfirmasi sebagai thumbnail stale; isi foto tidak dibaca. Temuan keselamatan tambahan: jalur retake langsung hanya melindungi `localPath` shared, sedangkan penyimpanan menghapus `originalUri` lama secara default; belum terbukti terpicu di HP, tetapi perlu dijaga saat perbaikan.

**Rencana:** versi capture jadi cache hint, pertahankan fallback `lastModified` untuk data lama, lindungi Asli yang masih shared, tambah regresi dan uji aset/baris terkait. Detail: [PLAN.md](../PLAN.md), checklist: [PROGRESS.md](../PROGRESS.md).

**Status:** Tahap A selesai; menunggu persetujuan User. Kode produksi belum diubah.

---

## 2026-12-09 — Scroll rail kaku karena snapping ke index baris (Tahap A: rencana)

**Gejala:** scroll rail terasa kaku/tidak dinamis dan terpaku pada baris.

**Akar masalah:** `ScheduleCalculator.scrollTargetForDrag` mengubah delta jari menjadi langkah bilangan bulat dengan skala tetap `40px/baris`; `ScheduleGridScreen` lalu memakai `scrollToItem(target)`, membuang `firstVisibleItemScrollOffset`. Kartu juga memiliki tinggi bervariasi.

**Rencana:** drag kontinu dalam pixel memakai `scrollBy`/API Compose setara; thumb mengikuti offset kontinu dengan estimasi viewport/tinggi konten; uji kartu tinggi bervariasi dan daftar panjang. Detail: [PLAN.md](../PLAN.md), checklist: [PROGRESS.md](../PROGRESS.md).

**Status:** Tahap A selesai, menunggu persetujuan User. Kode belum diubah.

---

## 2026-12-09 — Rail scroll kontinu (menggantikan snap per baris)

**Permintaan:** drag rail masih melompat per baris karena pembulatan `40px/baris`; User minta gerak kontinu mengikuti jari dan thumb mengikuti posisi scroll aktual.

**Solusi:** hapus `scrollTargetForDrag`. Drag kini memanggil `listState.dispatchRawDelta(dragPx * maxScrollPx / trackPx)` langsung di handler gesture — tanpa coroutine per event dan tanpa index bulat. Thumb memakai `firstVisibleItemIndex + firstVisibleItemScrollOffset` untuk posisi dan `viewport/content estimate` untuk ukuran (min 28dp). Helper murni `railScrollDeltaPx`, `railScrollFraction`, `railThumbFraction` ditambahkan beserta regresi.

**File diubah:** `ScheduleGridScreen.kt`, `ScheduleCalculator.kt`, `ScheduleCalculatorTest.kt`, `PLAN.md`, `PROGRESS.md`, `vault/`.

**Status:** `testDebugUnitTest` 28/28, `assembleDebug` sukses, APK debug di root repo. Install HP via WiFi (`100.86.70.83:38999`) menyusul bila diminta; uji gesture (T3) menunggu User.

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

**Diagnosis read-only (2026-12-11):** snapshot sesi, metadata file via `run-as`, dan MediaStore pada HP membuktikan foto retake target tersimpan benar di path per baris. Path dan hint thumbnail `HHmm` tetap sama, sehingga `produceState`/`ThumbnailCache` mengembalikan bitmap lama. Isi foto privat tidak dibaca. Ditemukan risiko tambahan: jalur retake dapat menghapus `originalUri` yang masih dipakai baris lain.

**Solusi (Tahap B — 2026-12-11):** `CapturedSlotPhoto.captureVersion` menjadi versi cache untuk foto scheduled, hasil sebar, inspection, preview, dan restamp; data lama (`0`) tetap memakai `File.lastModified()`. Retake mempertahankan `originalUri` yang masih dirujuk baris lain. Regresi mencakup cache key pada path/jam sama, schema lama, dan Asli shared.

**File diubah:** `AssetModels.kt`, `PhotoStorageManager.kt`, `ThumbnailCache.kt`, `ScheduleGridScreen.kt`, `Dialogs.kt`, `MainActivity.kt`, `ScheduleCalculatorTest.kt`.

**Verifikasi:** `testDebugUnitTest assembleDebug` sukses (31/31 unit test); APK debug terpasang ke Infinix X6815D pada 2026-12-11 01:20:22. Versi aplikasi tetap `1.0.0` / versionCode 1. Uji retake manual untuk T3 masih menunggu.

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
