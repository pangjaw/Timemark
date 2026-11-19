# PLAN.md — Aturan Jam Sesi Foto (06:00–18:00, pengecualian grup aset, batas 24:00)

**Tanggal:** 2026-11-19
**Status:** Tahap A (rencana) — menunggu konfirmasi User sebelum eksekusi.

---

## 1. Goal

1. Durasi tiap baris dihitung dari **total durasi aset dibagi jumlah baris** dalam satu sesi (kecuali 5 aset pengecualian).
2. Serat Optik tidak lagi memakai aturan `6 menit/core`; menjadi **30 menit per baris**.
3. Jam jadwal hanya boleh berada di jendela **06:00–18:00**; bila aset berikutnya akan mulai ≥ 18:00, jam **diulang dari 06:00 di tanggal yang sama** (bukan ganti tanggal).
4. Satu **grup aset** (`assetId` sama) yang sudah mulai sebelum 18:00 boleh melanjutkan lewat 18:00.
5. Jam **tidak boleh melewati 24:00**. Baris yang seharusnya lewat 24:00 dipotong sehingga 100% tepat `00:00` (ditampilkan `00:00`, tanggal tetap sama). Setelah itu baris berikutnya mulai 06:00.
6. Mengubah jumlah baris sebuah aset menghitung ulang durasi **semua** baris aset itu, lalu **menempel ulang watermark** foto yang sudah diambil dari berkas asli.

---

## 2. Fakta & Akar Masalah (bukti kode)

| # | Bukti | Dampak |
| :- | :--- | :--- |
| 1 | [`MainActivity.kt:557-568`](../../android-app/app/src/main/java/com/sintelis/timemark/MainActivity.kt#L557-L568) — `baseMinutes = spec.waktu_menit` untuk setiap baris batch | PDSE 5 baris = 5 × 420 menit, bukan 420 dibagi 5 |
| 2 | [`ScheduleCalculator.kt:54-60`](../../android-app/app/src/main/java/com/sintelis/timemark/domain/ScheduleCalculator.kt#L54-L60) — `effectiveDurationMinutes` hanya mengalikan `coreCount` | Tidak ada pembagian per jumlah baris |
| 3 | [`ScheduleCalculator.kt:102-116`](../../android-app/app/src/main/java/com/sintelis/timemark/domain/ScheduleCalculator.kt#L102-L116) — `rechainRows` merantai tanpa batas jam | Tidak ada aturan 18:00 / 24:00 |
| 4 | [`ScheduleCalculator.kt:68-74`](../../android-app/app/src/main/java/com/sintelis/timemark/domain/ScheduleCalculator.kt#L68-L74) — `floorDiv(1440)` + `plusSeconds` | Tanggal watermark otomatis bergeser ke hari berikutnya |
| 5 | [`Dialogs.kt:183-201`](../../android-app/app/src/main/java/com/sintelis/timemark/ui/Dialogs.kt#L183-L201) — `batchCountText` default `"1"`, field core tetap tampil | Jumlah baris tidak wajib ditentukan; input core membingungkan |
| 6 | [`PhotoStorageManager.kt:123-138`](../../android-app/app/src/main/java/com/sintelis/timemark/data/PhotoStorageManager.kt#L123-L138) + [`MainActivity.kt:271`](../../android-app/app/src/main/java/com/sintelis/timemark/MainActivity.kt#L271) — foto asli disimpan ke `Pictures/Timemark/Asli/...` tetapi hanya `Uri` yang dibuang | Tidak ada tautan asli → foto, sehingga stamp ulang tidak mungkin |
| 7 | [`AssetModels.kt:38-43`](../../android-app/app/src/main/java/com/sintelis/timemark/domain/AssetModels.kt#L38-L43) — `CapturedSlotPhoto` tanpa field berkas asli | Sama seperti #6 |

**Catatan:** data sesi lama **tidak dimigrasi** (keputusan User); sesi lama dibiarkan apa adanya.

---

## 3. Aturan Final

### 3.1 Durasi per baris

Kelompok = semua baris dengan `assetId` sama dalam satu sesi.

| Kelompok aset | `assetId` | Aturan durasi |
| :--- | :--- | :--- |
| PDSE | 5 | `420 ÷ jumlah baris` |
| CTC/CTS | 7 | `30 ÷ jumlah baris` |
| Pintu Perlintasan | 16 | `45 ÷ jumlah baris` |
| Catu Daya | 17 | `45 ÷ jumlah baris` |
| PTDS | 34 | `60 ÷ jumlah baris` |
| PTLS | 35 | `120 ÷ jumlah baris` |
| PTPP | 36 | `45 ÷ jumlah baris` |
| Axle Counter Siemens | 8 | tetap `45` per baris |
| Axle Counter Frausher | 10 | tetap `45` per baris |
| Peraga Sinyal Elektrik | 6 | tetap `30` per baris |
| Penggerak Wesel Elektrik | 18 | tetap `45` per baris |
| Point Lock / Perintang / Pelalau | 15 | tetap `30` per baris |
| Serat Optik | 37 | tetap `30` per baris (aturan core dihapus) |

**Pembagian:** `base = total / n` (bulat ke bawah), baris terakhir = `base + (total % n)`.
Contoh: 45 ÷ 4 → `11, 11, 11, 12`; 420 ÷ 5 → `84, 84, 84, 84, 84`.

**Validasi:** jumlah baris aset terbagi tidak boleh melebihi total menitnya (mis. PDSE maks. 420 baris, minimum 1 menit/baris). Bila dilanggar, tampilkan error dan tolak.

### 3.2 Rantai jam

Konstanta: `WORK_START = 360` (06:00), `CUTOFF = 1080` (18:00), `DAY_END = 1440` (24:00).

```
cursor = globalStartMinuteOfDay ; prevAssetId = null
for row in rows:
    start = row.startTimeLocked ? row.startMinuteOfDay : cursor
    if (!row.startTimeLocked && start >= CUTOFF && row.assetId != prevAssetId) start = WORK_START
    dur = durasiBaris(row)                       // §3.1
    if (start + dur > DAY_END) dur = DAY_END - start   // potong; 100% = 24:00
    cursor = start + dur ; prevAssetId = row.assetId
```

- Baris terkunci manual (`startTimeLocked`) dihormati apa adanya, tetap dipotong pada 24:00.
- Baris bisa punya jam yang sama/mundur dalam satu tanggal (keputusan User: boleh).
- `slotDateTime` memakai tanggal sesi untuk semua baris; menit `1440` ditampilkan `00:00`, bukan berganti tanggal.

### 3.3 Stamp ulang foto

- `CapturedSlotPhoto` mendapat `originalMediaUri` (nullable). `saveOriginalPhoto` mengembalikan URI yang disimpan.
- Bila berkas asli hilang/dihapus user → foto dilewati, diberi penanda "jam tidak disesuaikan", EXIF tidak diubah (agar EXIF tidak bertentangan dengan watermark yang sudah terlanjur tercetak).
- Stamp ulang memakai jalur render baru tanpa crop/rotasi ulang (`WatermarkRenderer`), mengganti file ber-watermark lama + entri MediaStore, memperbarui `capturedAtTimestamp`.
- Dijalankan otomatis (tanpa dialog) di `Dispatchers.IO`, satu foto per iterasi, lalu toast ringkasan.

---

## 4. Daftar Task Berurutan

| # | Task | File target | Verifikasi |
| :- | :--- | :--- | :--- |
| 1 | Serat Optik → 30 mnt/baris; hapus pemakaian `isPerCore` di UI | `assets/data_acuan_tenaga_gabungan.json` (entri `id: 37`), `ui/Dialogs.kt:119-123,183-205`, `MainActivity.kt:565` | `gradlew.bat testDebugUnitTest` (tes 38 aset) |
| 2 | Helper `groupDurationMinutes(total, n)` + `rowDurationMinutes(row, groupRows)` + tes | `domain/ScheduleCalculator.kt:54-60`, `ScheduleCalculatorTest.kt` | unit test baru |
| 3 | `rechainRows` aturan 06:00/18:00/24:00 + `slotDateTime` tanggal tetap | `domain/ScheduleCalculator.kt:62-116` | unit test skenario §5 |
| 4 | Dialog: jumlah baris wajib, tanpa input core, preview durasi/baris | `ui/Dialogs.kt:64-232` | `compileDebugKotlin` |
| 5 | Pembuatan baris memakai durasi terbagi + validasi jumlah baris | `MainActivity.kt:544-578` | `compileDebugKotlin` |
| 6 | Simpan tautan berkas asli di data foto | `domain/AssetModels.kt:38-43`, `data/PhotoStorageManager.kt:123-138`, `MainActivity.kt:259-316,394-408` | `compileDebugKotlin` |
| 7 | Jalur render ulang tanpa crop/rotasi | `camera/WatermarkRenderer.kt` (fungsi baru) | `compileDebugKotlin` |
| 8 | Pipeline stamp ulang + ganti file/MediaStore | `data/PhotoStorageManager.kt` (fungsi baru) | unit/manual |
| 9 | Trigger otomatis saat jumlah baris berubah (diff jadwal) | `MainActivity.kt:544-578`, `620-640` | manual + `compileDebugKotlin` |
| 10 | Badge grid: lewat 18:00, dipotong 24:00, foto tidak bisa di-stamp ulang | `ui/ScheduleGridScreen.kt` | manual |
| 11 | Tes regresi + matriks manual | `ScheduleCalculatorTest.kt` | lihat §5 |
| 12 | Auto-scroll ke baris terbaru saat baris ditambah (tanpa lompat saat buka sesi/hapus) | `ui/ScheduleGridScreen.kt:237-242` | manual: tambah 1 & 5 baris |
| 13 | Dokumentasi: ADR + changelog + backlog | `vault/03-Decisions/ADR-003-*.md`, `vault/05-Changelog.md`, `vault/04-Tasks/Backlog.md` | review |

**Batas Tahap B:** maks. 3 task per giliran, verifikasi tiap task, update `PROGRESS.md`.

---

## 5. Matriks Verifikasi (wajib lulus)

| Skenario | Ekspektasi |
| :--- | :--- |
| PDSE 5 baris, mulai 06:00 | tiap baris 84 mnt; 06:00→13:00 total |
| PDSE 4 baris (420÷4 = 105) | 06:00–07:45, 07:45–09:30, 09:30–11:15, 11:15–13:00 |
| Serat Optik 4 baris | 4 × 30 mnt, tanpa input core |
| Grup PDSE 2 baris mulai 17:00 | baris 1 17:00–20:30 (grup, boleh lewat 18:00), baris 2 20:30–24:00 (dipotong, 100% = 00:00) |
| Grup selesai 19:00, aset berikutnya 45 mnt | aset berikutnya mulai 06:00 tanggal sama, 100% 06:45 |
| Baris apa pun | 100% tidak pernah > 24:00 |
| 45 ÷ 4 baris | 11, 11, 11, 12 (total 45) |
| Baris terkunci 13:00 | dihormati, rantai lanjut dari 13:xx |
| Tambah 2 baris PDSE setelah 3 baris dibuat | kelima baris jadi 84 mnt, foto lama di-stamp ulang |
| Foto tanpa berkas asli | dilewati + badge, EXIF tidak diubah |

---

## 6. Risiko & Mitigasi

| Risiko | Mitigasi |
| :--- | :--- |
| Foto asli di galeri dihapus user | Deteksi gagal decode → lewati + badge; tidak merusak foto ber-watermark |
| Stamp ulang menurunkan kualitas (JPEG generasi 2) | Render hanya dari berkas asli, bukan dari foto ber-watermark |
| Proses stamp ulang berat (banyak foto) | Satu foto per iterasi, `Dispatchers.IO`, batalkan bila sesi berubah |
| Jam mundur/duplikat membingungkan di lapangan | Badge "siklus 2" pada baris yang mulai 06:00 karena lompatan |
| Sesi lama tidak bisa di-stamp ulang | Tidak disentuh; hanya peringatan saat dibuka |
| Default jam mulai sesi saat ini 08:00 | **Disetujui 2026-11-19:** default menjadi 06:00 agar sesuai jendela 06:00–18:00 (tetap bisa diubah User) |

---

## 7. Di Luar Cakupan

- **Stamp ulang foto lama (T6–T9)** — dibatalkan 2026-11-19 atas keputusan User; foto yang sudah ada dibiarkan. Durasi baris yang sudah difoto tetap dihitung ulang di jadwal, tetapi file foto tidak diubah.
- Migrasi otomatis sesi lama (keputusan User: abaikan).
- Sesi terpisah per tanggal (keputusan User: satu sesi, jam diulang).
- Build rilis/signing (dilakukan User manual).
