# PROGRESS.md — Aturan Jam Sesi Foto

**Sumber:** [PLAN.md](PLAN.md) · **Status:** selesai, siap dipakai (APK debug).
**Verifikasi:** `cmd /c "cd android-app && gradlew.bat assembleDebug testDebugUnitTest"` — BUILD SUCCESSFUL, 12/12 tes lulus.

## Task

- [x] **T1 · Serat Optik 30 mnt/baris** — JSON `id: 37`, input core dihapus dari dialog
- [x] **T2 · Pembagian durasi grup** — `ScheduleCalculator.splitDuration` / `isDurationSplit`
- [x] **T3 · Rantai jam 06:00/18:00/24:00** — `rechainRows` + `slotDateTime` tanggal tetap; default mulai 06:00
- [x] **T4 · Dialog wajib jumlah baris** — preview menit/baris, tombol nonaktif bila tidak valid
- [x] **T5 · Pembuatan baris terbagi** — tambah baris aset sama → hitung ulang seluruh grup, nomor `#n` lanjut
- [~] **T6–T9 · Stamp ulang foto lama** — **dibatalkan** (keputusan User 2026-11-19: foto lama dibiarkan)
- [x] **T10 · Penanda grid** — subtitle "dipotong 24:00"
- [x] **T11 · Tes regresi** — `ScheduleCalculatorTest` 12 tes
- [x] **T12 · Auto-scroll baris terbaru**
- [x] **T13 · Dokumentasi vault**

## Uji manual di HP (disarankan sebelum dipakai)

1. Tambah PDSE 4 baris mulai 06:00 → 06:00, 07:45, 09:30, 11:15; selesai 13:00.
2. Set mulai 17:00, PDSE 2 baris + Axle Counter → 17:00, 20:30 (100% = 00:00, label "dipotong 24:00"), Axle Counter 06:00 tanggal sama.
3. Serat Optik 3 baris → 30 mnt per baris.
4. Tambah baris → daftar scroll ke baris terbaru.
