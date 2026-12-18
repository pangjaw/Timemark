---
title: "ADR-005: GPS Perangkat dan Editor Lokasi"
tags:
  - adr
  - decision
status: accepted
date: 2026-12-15
---

# ADR-005: GPS Perangkat dan Editor Lokasi

## Konteks

Sesi yang menyimpan kunci koordinat mengabaikan perpindahan HP dan bisa menempelkan titik lama ke foto baru.

## Keputusan

Foto baru memakai fix perangkat yang segar. Tombol **Lokasi** membuka editor alamat bersama; pilihan alamat hanya mengubah teks. **Edit Template → Koordinat** mengatur tampilan watermark.

## Konsekuensi

Saat upgrade, lokasi aktif lama dikosongkan dan alamat manual dipertahankan. Lokasi historis foto, termasuk koordinat manual dari versi lama, tetap dipakai saat restamp. Bila fix belum siap, shutter menunggu maksimal 5 detik lalu menawarkan coba lagi, foto tanpa GPS, atau batal.
