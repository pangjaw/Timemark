## 2026-11-20 — Foto aset sama di slot 0 dan 100 (shared untuk aset non-perRow)

**Gejala:** User minta foto aset sekali saja muncul di slot 0 dan 100 di semua baris sama. Setelah foto diambil, kembalikan ke baris itu. Ganti foto hanya mempengaruhi baris yang dipilih.

**Akar masalah:** slot 0/100 terpisah per baris.

**Solusi:** sharedPhotoMap di SessionState. splitDuration bagi ke slot 0 & 100 untuk aset non-perRow. nextSlotAfterCapture auto back ke baris foto terakhir. Ganti foto hanya mempengaruhi baris yang dipilih.

**File:** AssetModels.kt, ScheduleCalculator.kt, PhotoStorageManager.kt, MainActivity.kt, ScheduleGridScreen.kt, CameraCaptureScreen.kt.

**Verifikasi:** assembleDebug + testDebugUnitTest lulus; uji HP.

---

## 2026-11-19 — Stamp ulang, hapus baris, Reset Baris, tanggal ikut HP (selesai)
...
