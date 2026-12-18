---
title: Backlog Tugas Timemark
tags:
  - tasks
  - backlog
updated: 2026-12-09
---

# Backlog Tugas Timemark

## Selesai (Done)

- [x] Setup REA (`rea-agents@6.8.0`) dengan Node.js `v24.22.2` terisolasi (`~/.local/node-rea`)
- [x] Registrasi MCP server REA untuk Antigravity (`~/.gemini/config/mcp_config.json`) dan skill lokal (`.agents/skills/reverse-engineer-anything/`)
- [x] Penyusunan [AGENTS.md](../AGENTS.md) dan struktur knowledge vault di `vault/` — [[03-Decisions/ADR-001-REA-Isolated-Runtime]]
- [x] Pull APK asli `com.oceangalaxy.camera.new` via ADB dan inspeksi statis REA — [[02-Investigations/INV-001-timemark-apk-rea]]
- [x] Implementasi proyek Android Native `android-app/` (`com.sintelis.timemark`) berbasis Kotlin + Jetpack Compose + CameraX + ExifInterface
- [x] **Perbaikan *Timestamp* Galeri, Rasio `1:1`, & Tipografi:** publikasi salinan *stamped* via `MediaStore`, *center crop* `1:1` sebelum render *watermark*, font `RobotoCondensed`, penghapusan teks bawaan `"Sintelis 1.21"` pada sub-brand, ikon app `ic_launcher`, label `Nama Aset (Optional)`, dan kredit **Dika Armansyah · NIPP 72347** — [[03-Decisions/ADR-002-Android-App-Fixes-And-UX-Decisions]]
- [x] **Navigasi, `BackHandler`, & Pemeriksaan Multi-Foto:** penataan 3 tab (`Foto Langsung` | `Jadwal Baris` | `Pengaturan`), `BackHandler` sistem HP agar kamera kembali ke menu sebelumnya, kamera kembali ke grid setelah foto terjadwal, tombol tambah baris di bawah daftar, serta opsi *toggle* & galeri multi-foto **Pemeriksaan** (`pemeriksaan_N.jpg`, tanpa jam)
- [x] **Perbaikan *Crash* & Optimasi Performa:** normalisasi skema JSON `Gson` (`SessionStore.normalizeLoadedSession`), `ThumbnailCache` (`LruCache` ~16 MB + `Dispatchers.IO` + `RGB_565`), penyimpanan sesi asinkron, filter GPS `< 25 m`, dan `assembleRelease` dengan *debug signing*
- [x] **Pembaruan UI v3 & `Foto Langsung`:** ubah teks `"Siap Foto"` → `"Ambil Foto"`, tombol hapus baris langsung di sebelah ikon pensil, dan mode kamera tertanam pada tab `Foto Langsung` dengan *tap-to-edit* Tanggal (tanpa jam), GPS/Alamat, serta Brand (`BrandEditDialog`)
- [x] Verifikasi unit test (`ScheduleCalculatorTest`: 8/8 passed), build `assembleRelease`, instalasi, dan uji *cold start* (`PID: 17147`, tanpa crash) di perangkat Android (`192.168.0.4:38191`)- [x] **Aturan Jam Sesi Foto:** durasi total ÷ jumlah baris, Serat Optik 30 mnt/baris, wrap 06:00, grup boleh lewat 18:00, potong 24:00 (tanggal tetap), jumlah baris wajib, auto-scroll baris terbaru — [[03-Decisions/ADR-003-Aturan-Jam-Sesi-Foto]] (12/12 tes)
- [x] **Foto slot 0%/100% per-slot (aset "1 foto untuk semua"):** foto 0% mengisi slot 0% kosong di semua baris aset sama; 100% terpisah; replace hanya baris terpilih; 50% & aset perRow selalu per baris; fokus grid ke baris sumber; tanpa `sharedPhotoMap` — [[03-Decisions/ADR-004-Foto-Bersama-Slot-0-100]] (23/23 tes)
- [x] **Stempel jam per baris pada hasil sebar:** satu foto Asli di-decode sekali lalu di-render per `slotDateTime` baris; tiap baris punya `0.jpg`/`100.jpg` berjam sendiri; guard hapus diperluas ke `originalUri` agar Asli tidak terhapus; replace tetap lokal — [[03-Decisions/ADR-004-Foto-Bersama-Slot-0-100]] (25/25 tes)
- [x] **Watermark tanpa box hitam di belakang tanggal:** hapus pill gelap di `WatermarkRenderer` & `WatermarkPreviewOverlay`; teks tanggal rata kiri dengan drop shadow yang sama seperti alamat; konsisten 1:1 preview vs JPEG final; tanpa toggle UI (Opsi 3, KISS/YAGNI)
- [x] **Bug lapangan 2026-11-30 — hapus bersih & relokasi folder:** `isPhotoUsedElsewhere` hanya cek `localPath` (hilangkan ` (1).jpg`), MediaStore dibersihkan sebelum insert, hapus di `Dispatchers.IO`, `relocateRowsIfFolderChanged` saat edit/renumber label — [[03-Decisions/ADR-004-Foto-Bersama-Slot-0-100]]
- [x] **Aturan sebar direvisi:** Serat Optik (37) kini menyebar 0%/100%; Pintu Perlintasan (16) & PTPP (36) per baris — [[03-Decisions/ADR-004-Foto-Bersama-Slot-0-100]] (25/25 tes)
- [x] **Fokus & scroll >20 baris:** `scheduleListState` di-hoist, fokus Inspection/Back, tanpa disk I/O sinkron di UI, `ThumbnailCache` 40 MB RGB_565, rail drag + tombol ▲/▼ di sisi kanan
- [x] **Arah gesture & rail modern:** jari naik → index turun via `scrollTargetForDrag` (unit test), floating pill setinggi viewport dengan thumb proporsional & chip posisi saat drag; tombol ZIP pindah ke tab Pengaturan (ekspor tetap ada)
- [x] **Rail scroll kontinu:** `dispatchRawDelta` proporsional `maxScroll/track` (tanpa snap per baris), thumb pakai `firstVisibleItemScrollOffset` + `viewport/content estimate` — [[05-Changelog]] (28/28 tes)
- [x] Hapus kunci GPS aktif, migrasikan sesi lama, dan gunakan satu editor lokasi di kamera/Pengaturan — [[03-Decisions/ADR-005-GPS-Perangkat-dan-Editor-Lokasi]] (50 tes).

## Berikutnya (Next / Uji Lapangan)

- [ ] Uji GPS T7c di dua titik sekitar 1 km: Jadwal 0/50/100, Pemeriksaan, Foto Langsung, EXIF, Asli, sebar, restamp, dan waktu preview/shutter. Skenario di [PROGRESS.md](../../PROGRESS.md).
- [ ] Uji lapangan aturan jam (skenario di `PROGRESS.md`)
- [ ] Uji lapangan foto slot 0%/100% — sebar ke baris kosong, 100% terpisah, replace satu baris, hapus aman, aset perRow, dan fokus grid (skenario di `PROGRESS.md`)
- [ ] Uji lapangan stempel per baris — mis. PDSE 5 baris: 0% = 06:00/06:15/06:30/06:45/07:00; cek galeri per folder & restamp setelah ubah jam (skenario di `PROGRESS.md`)
- [ ] Uji visual watermark — pastikan tidak ada box hitam di preview kamera maupun JPEG, teks tanggal terbaca di latar terang, dan posisi preview = hasil foto
- [ ] Uji lapangan bug 2026-11-30 — hapus/foto ulang tanpa ` (1).jpg`, edit label memindahkan foto ke folder baru, fokus Pemeriksaan & Back kamera, Serat Optik menyebar vs 16/36 per baris, scroll lancar >20 baris & rail kanan (skenario di `PROGRESS.md`)
- [ ] Uji gesture rail baru — geser naik → daftar naik, geser turun → daftar turun, batas baris pertama/terakhir, ▲/▼, chip posisi saat drag, daftar 5 vs 20+ baris, swipe-hapus/edit tidak tertutup rail; ekspor ZIP dari tab Pengaturan
- [ ] Uji rail kontinu — drag pendek (sub-row) tidak boleh diam/snap, drag panjang, dua arah bergantian, kartu inspeksi tinggi berbeda, 20+ baris, batas atas/bawah, thumb mengikuti posisi saat scroll biasa
- [x] Pasang APK debug ke HP — pair ulang `adb pair 100.86.70.83:42821`, perangkat `Infinix_X6815D` terhubung via mDNS, `adb install -r` sukses (`versionName 1.0.0`)
- [ ] Uji pengambilan foto langsung (`0%`, `50%`, `100%`, `Pemeriksaan`) dan tab `Foto Langsung` (*tap-to-edit* tanggal/GPS/brand), *rollback* saat hapus foto, serta ekspor `.zip` di perangkat Android
- [ ] Manajemen data dan *cache* aplikasi (ditunda sesuai arahan pengguna)
- [ ] Penyesuaian tampilan atau penambahan fitur lanjutan (mis. integrasi langsung folder `BTP BD`/`BTP JAK` bila diperlukan)
