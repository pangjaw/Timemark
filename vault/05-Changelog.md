# Changelog & Bugfix (Log Agent)

> Entri terbaru di paling atas. Tahap A: tanggal, gejala, akar masalah. Tahap C: solusi, file diubah, status verifikasi. Lihat [AGENTS.md](../AGENTS.md).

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
