# PLAN.md — Menghilangkan Box Hitam di Belakang Tanggal Watermark (Opsi 3)

**Tanggal:** 2026-11-26
**Status:** Tahap A (rencana final Opsi 3) — **hanya rencana**, menunggu perintah eksekusi. Kode produksi belum diubah.
**Baseline:** `WatermarkRenderer.kt` dan `WatermarkPreviewOverlay.kt` selalu menggambar pill/box hitam semi-transparan di belakang teks tanggal untuk kedua `DateFormatStyle`.

---

## 1. Goal

1. Menghilangkan box/pill hitam di belakang teks tanggal secara permanen (tanpa toggle UI di Pengaturan maupun `BrandEditDialog` — KISS/YAGNI) untuk seluruh format tanggal (`PILL_SHORT_MONTH` dan `DAY_COMMA_MONTH`).
2. Menambahkan *drop shadow* pada teks tanggal agar tetap terbaca jelas di atas latar foto terang, serta meratakan posisi teks tanggal rata kiri sejajar alamat di bawahnya.
3. Menjaga konsistensi visual 1:1 antara *live preview* kamera (`WatermarkPreviewOverlay`) dan hasil JPEG final (`WatermarkRenderer`).

---

## 2. Analisa & Bukti Kode

| # | Lokasi & Bukti | Kondisi Saat Ini |
| :- | :--- | :--- |
| 1 | [`WatermarkRenderer.kt:270-328`](android-app/app/src/main/java/com/sintelis/timemark/camera/WatermarkRenderer.kt#L270-L328) | `drawBottomLeftBlock` menggambar `pillRect` dengan `pillBg` (`Color.argb(148, 0, 0, 0)`), menggeser teks tanggal sebesar `pillPadH` (`shortEdge * 0.02f`) dan `pillPadV` (`shortEdge * 0.01f`), dan `datePaint` belum memakai `setShadowLayer`. |
| 2 | [`WatermarkRenderer.kt:280-285`](android-app/app/src/main/java/com/sintelis/timemark/camera/WatermarkRenderer.kt#L280-L285) | `addrPaint` sudah memakai `setShadowLayer(shortEdge * 0.008f, 0f, shortEdge * 0.002f, Color.argb(225, 0, 0, 0))` tanpa box hitam — pola yang sama dipakai untuk `datePaint`. |
| 3 | [`WatermarkPreviewOverlay.kt:129-153`](android-app/app/src/main/java/com/sintelis/timemark/ui/WatermarkPreviewOverlay.kt#L129-L153) | `Box` pembungkus teks tanggal memakai `.clip(RoundedCornerShape(6.dp)).background(Color.Black.copy(alpha = 0.6f)).padding(horizontal = 8.dp, vertical = 3.dp)`, dan `Text` tanggal belum memakai `shadow = dropShadow` seperti baris alamat di baris 165 & 176. |

---

## 3. Daftar Task Berurutan

- **T1 · Renderer JPEG ([`WatermarkRenderer.kt:266-333`](android-app/app/src/main/java/com/sintelis/timemark/camera/WatermarkRenderer.kt#L266-L333)):**
  - Hapus variabel `pillPadH`, `pillPadV`, `pillRect`, `pillBg`, dan pemanggilan `canvas.drawRoundRect(pillRect, ...)` pada `drawBottomLeftBlock`.
  - Tambah `setShadowLayer(shortEdge * 0.008f, 0f, shortEdge * 0.002f, Color.argb(225, 0, 0, 0))` pada `datePaint` (sama dengan `addrPaint`).
  - Hitung `dateHeight = dateFm.descent - dateFm.ascent` untuk `totalHeight` dan `currentY` alamat; gambar `dateText` di `x = contentLeft` dan `y = blockTop - dateFm.ascent` agar sejajar rata kiri dengan alamat dan garis vertikal oranye (`barRect`) tetap pas dari puncak tanggal sampai dasar alamat.
  - Verifikasi: `cmd /c "cd android-app && gradlew.bat compileDebugKotlin"`.

- **T2 · Live Preview Kamera ([`WatermarkPreviewOverlay.kt:129-153`](android-app/app/src/main/java/com/sintelis/timemark/ui/WatermarkPreviewOverlay.kt#L129-L153)):**
  - Hapus `.clip(RoundedCornerShape(6.dp))`, `.background(Color.Black.copy(alpha = 0.6f))`, dan `.padding(horizontal = 8.dp, vertical = 3.dp)` pada elemen tanggal (pertahankan `clickable` saat `onClickDate != null` untuk tab `Foto Langsung`).
  - Tambahkan `style = TextStyle(shadow = dropShadow)` pada `Text` tanggal agar seragam dengan teks alamat di bawahnya dan hasil JPEG final.
  - Verifikasi: `cmd /c "cd android-app && gradlew.bat compileDebugKotlin && gradlew.bat testDebugUnitTest && gradlew.bat assembleDebug"`.

---

## 4. Mitigasi Risiko

1. **Keterbacaan teks putih pada latar terang (langit/beton/pantulan cahaya):**
   - Mitigasi: `datePaint` memakai `setShadowLayer` dan `Text` preview memakai `dropShadow` dengan ketebalan & opasitas yang sama dengan teks alamat dan branding.
2. **Dampak ke model/sesi & fitur lain:**
   - Tidak ada perubahan pada `AssetModels.kt`, `SessionStore.kt`, `ScheduleCalculator.kt`, maupun `ManualAndSettingsScreens.kt` — risiko regresi pada `timemark_session.json` dan unit test jadwal nol.
   - Pill koordinat GPS di kiri atas (`drawGpsPill`) tetap tidak disentuh.
3. **Foto lama yang sudah tersimpan:**
   - Foto yang sudah di-stamp sebelumnya tetap memakai piksel lama kecuali di-restamp ulang dari `Asli` saat jadwal diubah; semua foto baru otomatis tampil tanpa box hitam.
