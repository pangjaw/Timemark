# PROGRESS.md — Perbaikan Bug Lapangan, Performa Scroll & Kontrol Scroll Kanan

**Sumber:** [PLAN.md](PLAN.md) · **Status:** Tahap C — semua task (T1–T6) selesai; menunggu uji lapangan oleh User.

## Task

- [x] **T1 · Aturan Sebar & Fix Guard Hapus** — `perRowPhotoAssetIds` = `{2,3,6,8,9,10,11,12,15,16,18,36}` (37 shared, 16/36 per baris); `isPhotoUsedElsewhere` hanya cek `localPath`; tes kategori & guard diperbarui + skenario baru. Verifikasi: `testDebugUnitTest` BUILD SUCCESSFUL (setelah `gradlew --stop` + hapus `build/test-results/testDebugUnitTest`)
- [x] **T2 · Anti-Duplikat `(1)` & Relokasi Folder** — `publishToMediaStore` hapus entri bentrok sebelum insert; `nextAvailableSlotFileName` & `nextAvailableInspectionFileName` cek MediaStore; `relocateRowsIfFolderChanged` dipanggil dari `commitRows`; semua hapus foto lewat helper `deletePhotoSafe` di `Dispatchers.IO`. Verifikasi: `compileDebugKotlin` BUILD SUCCESSFUL
- [x] **T3 · Fokus & Scroll Semua Mode/Aset** — `scheduleListState` di-hoist di root; `focusRowId` diset saat Inspection & Back kamera; `ScheduleGridScreen` terima `listState` & scroll hanya bila baris belum terlihat. Verifikasi: `compileDebugKotlin` BUILD SUCCESSFUL
- [x] **T4 · Optimasi Performa Scroll >20 Baris** — `ThumbnailCache`: kapasitas 40 MB + `sizeOf` 2 byte/px (RGB_565), `cacheKeyHint` tanpa `lastModified()` di main thread, thumbnail 160 px; `SlotCell` tanpa `File.exists()`; `remember` subtitle/slotTime; `key` stabil di `LazyRow`. Verifikasi: `compileDebugKotlin` BUILD SUCCESSFUL
- [x] **T5 · Kontrol Scroll Samping Kanan** — `Box` + `LazyColumn` dengan padding kanan 40 dp; rail `detectVerticalDragGestures` + thumb & tooltip "Baris x/n"; tombol ▲/▼; aktif saat `rows.size > 4`, tidak menimpa kartu. Verifikasi: `testDebugUnitTest assembleDebug` BUILD SUCCESSFUL
- [x] **T6 · Dokumentasi Vault** — `ADR-004` (aturan sebar, guard hapus, navigasi, relokasi, performa), `Overview.md` (ScheduleCalculator, ThumbnailCache, PhotoStorageManager, ScheduleGridScreen), `Backlog.md` (3 entri selesai + uji lapangan), `05-Changelog.md` (Tahap C: solusi, file, verifikasi).

## Perintah Verifikasi

```powershell
cd android-app
cmd /c "gradlew.bat compileDebugKotlin --console=plain"
cmd /c "gradlew.bat testDebugUnitTest --console=plain"
cmd /c "gradlew.bat assembleDebug --console=plain"
```
