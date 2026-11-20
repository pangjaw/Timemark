# PLAN.md — Foto aset sama di slot 0 dan 100 (shared untuk aset non-perRow, ganti hanya baris yang dipilih)

## Goal
- Buat foto aset (kecuali Axle Counter, Peraga Sinyal, Wesel, Serat Optik) sekali saja muncul di slot foto 0 dan 100 di semua baris aset yang sama.
- Setelah foto diambil di baris tertentu, kembalikan tampilan langsung ke baris itu.
- Kalau user mengganti foto 0/100 di baris tertentu, maka foto yang terganti HANYA pada baris yang dipilih (bukan shared ke semua baris).
- Tanggal foto tetap ikut baris.

## Akar Masalah & Bukti
Saat ini slot 0/100 terpisah per baris. User minta shared untuk slot 0/100, tapi hanya setelah kedua slot itu diambil di baris yang sama. Ganti foto hanya mempengaruhi baris yang dipilih.

## Daftar Task Berurutan
1. read AssetModels.kt, ScheduleCalculator.kt, PhotoStorageManager.kt, MainActivity.kt, ScheduleGridScreen.kt, CameraCaptureScreen.kt
2. buat sharedPhotoMap: Map<Int, CapturedSlotPhoto> di SessionState (hanya untuk slot 0 & 100)
3. ubah splitDuration agar bagi ke slot 0 & 100 (hanya aset non-perRow)
4. ubah nextSlotAfterCapture agar setelah slot 0/100 diambil, auto back ke baris foto terakhir
5. update foto replace logic agar hanya mempengaruhi baris yang dipilih
6. update test dan verifikasi di HP

## Mitigasi Risiko
- Aset perRow (6,8,10,15,18,37) tetap terpisah
- Foto lama tidak di-stamp ulang
- Shared photo simpan di SessionState
- Ganti foto hanya mempengaruhi baris yang dipilih
