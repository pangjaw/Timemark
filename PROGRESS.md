# PROGRESS.md — Menghilangkan Box Hitam di Belakang Tanggal Watermark (Opsi 3)

**Sumber:** [PLAN.md](PLAN.md) · **Status:** Tahap C — semua task (T1–T2) selesai.

## Task

- [x] **T1 · Renderer JPEG** — `WatermarkRenderer.kt` (`drawBottomLeftBlock`: hapus `pillRect`/`pillBg`/`pillPadH`/`pillPadV`, tambah `setShadowLayer` pada `datePaint`, `dateHeight`, rata kiri `contentLeft`). Verifikasi: `compileDebugKotlin` BUILD SUCCESSFUL
- [x] **T2 · Live Preview Kamera** — `WatermarkPreviewOverlay.kt` (hapus `.clip`/`.background`/padding pill pada `Box` tanggal, pertahankan `clickable`, `Text` tanggal pakai `TextStyle(shadow = dropShadow)`). Verifikasi: `compileDebugKotlin testDebugUnitTest assembleDebug` BUILD SUCCESSFUL (setelah `gradlew --stop` + hapus `build/test-results/testDebugUnitTest` akibat direktori terkunci)

## Perintah Verifikasi

```powershell
cd android-app
cmd /c "gradlew.bat compileDebugKotlin --console=plain"
cmd /c "gradlew.bat testDebugUnitTest --console=plain"
cmd /c "gradlew.bat assembleDebug --console=plain"
```
