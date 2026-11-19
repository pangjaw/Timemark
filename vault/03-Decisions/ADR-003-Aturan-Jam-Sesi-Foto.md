---
title: "ADR-003: Aturan Jam Sesi Foto, Pembagian Durasi, dan Batas 24:00"
tags:
  - adr
  - penjadwalan
  - aturan-bisnis
status: accepted
date: 2026-11-19
---

# ADR-003 — Aturan Jam Sesi Foto

## Konteks

Sesi foto perawatan tidak boleh berpindah tanggal. Sebelumnya [`ScheduleCalculator.slotDateTime`](../../android-app/app/src/main/java/com/sintelis/timemark/domain/ScheduleCalculator.kt) menambahkan `floorDiv(1440)` sehingga jam ≥ 24:00 otomatis bergeser ke tanggal berikutnya, dan `rechainRows` merantai baris tanpa batas jam sama sekali. Selain itu durasi spesifikasi aset diterapkan penuh pada setiap baris, padahal untuk sebagian aset durasi tersebut adalah **total** untuk seluruh baris aset itu dalam satu sesi.

Bukti kode: `MainActivity.kt:557-568` (`baseMinutes = spec.waktu_menit` per baris), `ScheduleCalculator.kt:54-60`, `ScheduleCalculator.kt:68-74`, `ScheduleCalculator.kt:102-116`.

## Keputusan

### 1. Durasi per baris

Kelompok = semua baris dengan `assetId` sama dalam satu sesi, tanpa memandang urutan baris.
Default jam mulai sesi: **06:00** (`globalStartMinuteOfDay = 360`), tetap dapat diubah User.

| Aset | `assetId` | Aturan |
| :--- | :--- | :--- |
| PDSE (420) | 5 | total ÷ jumlah baris |
| CTC/CTS (30) | 7 | total ÷ jumlah baris |
| Pintu Perlintasan (45) | 16 | total ÷ jumlah baris |
| Catu Daya (45) | 17 | total ÷ jumlah baris |
| PTDS (60) | 34 | total ÷ jumlah baris |
| PTLS (120) | 35 | total ÷ jumlah baris |
| PTPP (45) | 36 | total ÷ jumlah baris |
| Axle Counter Siemens (45) | 8 | tetap per baris |
| Axle Counter Frausher (45) | 10 | tetap per baris |
| Peraga Sinyal Elektrik (30) | 6 | tetap per baris |
| Penggerak Wesel Elektrik (45) | 18 | tetap per baris |
| Point Lock (30) | 15 | tetap per baris |
| Serat Optik | 37 | tetap 30 menit per baris (aturan `6 menit/core` dihapus) |

Pembagian: `base = total / n` (bulat ke bawah), baris terakhir menerima sisa.
Contoh: `45 ÷ 4 → 11, 11, 11, 12`.
Batasan: jumlah baris ≤ total menit aset (minimum 1 menit per baris).

### 2. Jendela jam dan siklus harian

- `WORK_START` = 06:00 (360), `CUTOFF` = 18:00 (1080), `DAY_END` = 24:00 (1440).
- Bila baris berikutnya (aset berbeda) akan mulai ≥ 18:00, jam dikembalikan ke 06:00 **pada tanggal yang sama**.
- Pengecualian: grup aset yang sudah berjalan sebelum 18:00 boleh melanjutkan lewat 18:00 sampai grup selesai.
- Bila hasilnya melewati 24:00, durasi baris dipotong sehingga 100% tepat 24:00 (ditampilkan `00:00`, tanggal tetap), lalu baris berikutnya mulai 06:00.
- Tanggal watermark selalu `SessionState.workDateIso`; tidak pernah bergeser.
- Baris dengan jam terkunci manual dihormati, tetap dipotong pada 24:00.

### 3. Stamp ulang foto — DIBATALKAN (User, 2026-11-19: foto lama dibiarkan; tidak diimplementasikan)

- `CapturedSlotPhoto` menyimpan `originalMediaUri` dari `Pictures/Timemark/Asli/<tanggal>/`.
- Bila durasi/jam baris berubah, foto yang sudah ada dirender ulang dari berkas asli (bukan dari foto ber-watermark), menggantikan berkas dan entri MediaStore.
- Foto tanpa berkas asli dilewati, diberi penanda, dan EXIF tidak diubah.

## Konsekuensi

- Jadwal bisa memiliki jam mundur/duplikat dalam satu tanggal; ini disengaja agar sesi tetap satu tanggal.
- Proses hitung ulang berjalan otomatis setelah perubahan jumlah baris dan memakan waktu sebanding jumlah foto.
- Sesi lama tidak dimigrasi (keputusan User).
- Tidak ada pemisahan sesi per tanggal dan tidak ada akun/jeda perjalanan tambahan.

## Alternatif yang ditolak

- **Pindah ke tanggal berikutnya** saat lewat 18:00/24:00 — melanggar aturan satu tanggal per sesi.
- **Memecah sesi per tanggal** — ditolak User.
- **Mempertahankan `6 menit/core` Serat Optik** — diganti 30 menit per baris.
- **Stamp ulang di atas foto ber-watermark** — menghasilkan watermark ganda.
- **Hanya memperbarui EXIF** — EXIF akan bertentangan dengan watermark yang tercetak.
