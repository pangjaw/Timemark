---
title: "ADR-004: Foto slot 0%/100% — sebar per baris dengan stempel jam masing-masing"
tags:
  - adr
  - decision
  - android
status: accepted
date: 2026-11-21
---

# ADR-004: Foto slot 0%/100% — sebar per baris dengan stempel jam masing-masing

* **Status:** Accepted (revisi 2026-11-21 — mengganti `sharedPhotoMap`, lalu revisi stempel per baris)
* **Tanggal:** 2026-11-21

## Konteks

Desain awal memakai `SessionState.sharedPhotoMap` — satu foto per `assetId` untuk 0% **dan** 100% — lalu direvisi menjadi model per-slot: foto 0% mengisi slot 0% kosong di semua baris aset sama, 100% terpisah, replace hanya baris terpilih. Revisi itu masih menyalin **objek `CapturedSlotPhoto` yang sama** ke semua baris, sehingga seluruh salinan memakai satu file fisik dan **satu stempel waktu baris sumber**. Padahal tiap baris punya jam slot berbeda (mis. PDSE 5 baris × 15 menit: 06:00, 06:15, 06:30, 06:45, 07:00).

Permintaan revisi kedua: hasil sebar tetap berasal dari satu foto Asli, tetapi **stempel jam per baris mengikuti baris itu**; 100% memakai jam akhir baris; replace tetap lokal.

## Keputusan

1. **Tanpa peta bersama.** Tidak ada `sharedPhotoMap`/`reconcileSharedPhotos`/`clearSharedPhoto`. State foto tetap di `ScheduleRow.photos`.
2. **Kategori foto terpisah dari durasi (revisi 2026-11-30).** `perRowPhotoAssetIds = {2, 3, 6, 8, 9, 10, 11, 12, 15, 16, 18, 36}` — **Serat Optik (37) kini ikut menyebar**, **Pintu Perlintasan (16) & PTPP (36) jadi per-baris**. `usesSharedPhotos(assetId) = assetId !in perRowPhotoAssetIds`; `perRowAssetIds` (durasi: 6, 8, 10, 15, 18, 37) tidak diubah.
3. **Target sebar eksplisit.** `spreadTargetRowIds(session, rowId, slot)` = baris aset sama dengan slot masih kosong, kecuali sumber. Kosong untuk aset per-baris, slot `FIFTY`, dan saat replace.
4. **Satu Asli, banyak salinan berstempel.** `PhotoStorageManager.stampForRows(originalUri, workDateIso, slot, targets, location, config)`: bitmap Asli di-decode **sekali**, lalu `WatermarkRenderer.stampExisting` per `ScheduleCalculator.slotDateTime(workDateIso, baris, slot)`. Tiap salinan disimpan ke folder barisnya sebagai `0.jpg`/`100.jpg`, membawa `originalUri` yang sama. Baris gagal render dibiarkan kosong dan dihitung sebagai gagal; TIDAK ada file rusak yang ditulis.
5. **Capture wiring** — setelah `saveScheduledPhoto` sumber, `MainActivity` memanggil `spreadTargetRowIds` → `stampForRows` → `applySlotCapture(session, rowId, slot, photoSumber, spreadPhotos)`. Toast menyebut jumlah baris terisi dan jumlah gagal. Replace mengirim `spreadPhotos` kosong.
6. **Hapus aman (diperbaiki 2026-11-30).** `isPhotoUsedElsewhere` kini **hanya memeriksa `localPath`** — bukan `originalUri`. Sebelumnya salinan sebar yang berbagi `originalUri` dianggap "masih dipakai", sehingga file tidak pernah dihapus dan MediaStore membuat duplikat `0 (1).jpg` / `100 (1).jpg`. Proteksi Asli ditangani terpisah oleh `isOriginalUsedElsewhere` + `deleteOriginal = false`. Semua hapus foto dijalankan di `Dispatchers.IO` lewat helper `deletePhotoSafe`. `publishToMediaStore` juga membersihkan entri bentrok sebelum `insert`.
7. **Stamp ulang jadwal.** Tiap baris punya file sendiri → `restampPhotosForSchedule` meng-update ke jam barisnya. Pengaman lama "skip bila `localPath` dipakai >1 baris" tetap ada untuk data lama, tetapi tidak kena pada hasil sebar baru.
8. **Navigasi (diperluas 2026-11-30).** `focusRowAfterCapture(row) = row.rowId` untuk capture Scheduled maupun Inspection, juga saat Back kamera; `scheduleListState` di-hoist di root sehingga tidak reset saat kamera membuka/menutup; scroll hanya bila baris belum terlihat. Reset Baris mengosongkan `focusRowId`.
9. **Relokasi folder.** `relocateRowsIfFolderChanged` memindahkan file (internal + `RELATIVE_PATH` MediaStore) saat label/urutan baris berubah (mis. `#5` → `#j22B`) — dipanggil dari `commitRows`.
10. **Performa & kontrol scroll.** Tidak ada disk I/O sinkron di main thread (`File.exists()`/`lastModified()` dihapus dari Composable); `ThumbnailCache` 40 MB dengan `sizeOf` 2 byte/px (RGB_565) plus `cacheKeyHint`; rail drag ▲/▼ di tepi kanan saat `rows.size > 4`.
11. **Kompatibilitas.** Sesi lama dibaca apa adanya; tidak ada migrasi otomatis untuk stempel lama yang seragam. Gson mengabaikan field yang dihapus.

## Konsekuensi

* **Positif:** stempel 0%/100% tiap baris sesuai jam baris itu; 0% dan 100% terpisah; replace hanya baris sumber; Asli tetap satu berkas dan aman saat satu baris dihapus; jadwal bisa di-stamp ulang per baris.
* **Trade-off:** penyimpanan bertambah (satu file JPEG per baris per slot), dan N kali render watermark per capture — dijalankan di `Dispatchers.IO` dengan decode Asli sekali. Ekspor `.zip` tetap menyalin per baris.
* **Verifikasi:** `gradlew.bat compileDebugKotlin testDebugUnitTest assembleDebug` — BUILD SUCCESSFUL (25 tes). APK debug terpasang di `Infinix_X6815D` (`versionName 1.0.0`). Matriks skenario di [PLAN.md §5](../../PLAN.md) menjadi dasar uji lapangan oleh User.
