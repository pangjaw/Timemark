# PROGRESS.md — Aturan Jam Sesi Foto

**Sumber:** [PLAN.md](PLAN.md) · **Status:** Tahap A selesai, menunggu konfirmasi User.
**Verifikasi umum:** `cmd /c "cd android-app && gradlew.bat testDebugUnitTest"` lalu `compileDebugKotlin`.

## Task

- [ ] **T1 · Serat Optik 30 mnt/baris** — `android-app/app/src/main/assets/data_acuan_tenaga_gabungan.json` (`id: 37`), `ui/Dialogs.kt:119-123,183-205`, `MainActivity.kt:565`
  Verifikasi: `gradlew.bat testDebugUnitTest` (tes 38 aset lulus)
- [ ] **T2 · Pembagian durasi grup** — `domain/ScheduleCalculator.kt:54-60`, `ScheduleCalculatorTest.kt`
  Verifikasi: tes 45÷4 = 11,11,11,12 dan PDSE 420÷5 = 84
- [ ] **T3 · Rantai jam 06:00/18:00/24:00** — `domain/ScheduleCalculator.kt:62-116`
  Verifikasi: tes skenario §5 PLAN (grup lewat 18:00, potong 24:00, wrap 06:00, tanggal tetap)
- [ ] **T4 · Dialog wajib jumlah baris** — `ui/Dialogs.kt:64-232`
  Verifikasi: `compileDebugKotlin`; tombol Tambah nonaktif tanpa jumlah baris
- [ ] **T5 · Pembuatan baris terbagi** — `MainActivity.kt:544-578`
  Verifikasi: `compileDebugKotlin`; PDSE 5 baris → 84 mnt/baris
- [ ] **T6 · Simpan tautan berkas asli** — `domain/AssetModels.kt:38-43`, `data/PhotoStorageManager.kt:123-138`, `MainActivity.kt:259-316,394-408`
  Verifikasi: `compileDebugKotlin`; JSON sesi memuat `originalMediaUri`
- [ ] **T7 · Render ulang tanpa crop/rotasi** — `camera/WatermarkRenderer.kt`
  Verifikasi: `compileDebugKotlin`
- [ ] **T8 · Pipeline stamp ulang** — `data/PhotoStorageManager.kt`
  Verifikasi: manual 1 foto, file + MediaStore tergantikan
- [ ] **T9 · Trigger otomatis stamp ulang** — `MainActivity.kt:544-578,620-640`
  Verifikasi: tambah baris PDSE → foto lama berubah jam, toast ringkasan
- [ ] **T10 · Badge grid** — `ui/ScheduleGridScreen.kt`
  Verifikasi: badge lewat 18:00 / dipotong 24:00 / tidak bisa stamp ulang
- [ ] **T11 · Regresi & matriks manual** — `ScheduleCalculatorTest.kt` + perangkat
  Verifikasi: seluruh baris tabel §5 PLAN lulus
- [ ] **T12 · Auto-scroll baris terbaru** — `ui/ScheduleGridScreen.kt:237-242`
  Verifikasi: manual tambah 1 baris & 5 baris → daftar berhenti di baris terakhir; buka sesi lama/hapus baris tidak melompat
- [ ] **T13 · Dokumentasi vault** — `vault/03-Decisions/ADR-003-*.md`, `vault/05-Changelog.md`, `vault/04-Tasks/Backlog.md`
  Verifikasi: review isi + link `vault/00-Index.md`

## Catatan

- Jangan menjalankan build rilis/signing (aturan `AGENTS.md`).
- Sesi lama tidak dimigrasi.
