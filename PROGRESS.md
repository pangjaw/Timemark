# PROGRESS.md — Scroll rail kontinu

**Sumber:** [PLAN.md](PLAN.md) · **Status:** Tahap A selesai — menunggu persetujuan User.
**Kode produksi belum diubah.**

## Task

- [ ] **T1 · Drag kontinu** — delta pointer dikonversi ke pixel scroll konten; gunakan `scrollBy`/API Compose setara, bukan pembulatan ke row index
- [ ] **T2 · Thumb kontinu** — posisi dan tinggi ikut offset + viewport/content estimate, update saat scroll biasa dan drag
- [ ] **T3 · Uji HP** — drag pendek/panjang, dua arah, tinggi kartu berbeda, 20+ baris, batas, panah
- [ ] **T4 · Regresi/build/dokumen** — unit test mapping jika diekstrak; `testDebugUnitTest assembleDebug`; update vault

## Verifikasi

```powershell
cd android-app
cmd /c "gradlew.bat testDebugUnitTest --console=plain"
cmd /c "gradlew.bat assembleDebug --console=plain"
```

## Catatan

- Bug mekanis: `scrollTargetForDrag` membulatkan drag ke langkah row (`40px/baris`); `scrollToItem` membuang scroll offset dalam baris.
- Goal: rail bergerak dalam pixel secara kontinu, tidak snap ke row.
- Tidak ada perubahan kode pada Tahap A.
