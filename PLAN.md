# PLAN.md — Scroll rail kontinu, dinamis, tidak melompat per baris

**Tanggal:** 2026-12-09  
**Status:** Tahap A — analisa selesai, menunggu persetujuan User. Kode produksi belum diubah.

## Goal

- Drag rail menggerakkan daftar **kontinu mengikuti jarak jari**, bukan melompat pada skala tetap seperti `40px/baris`.
- Thumb bergerak mengikuti posisi scroll aktual dan ukuran berdasarkan viewport/daftar.
- Tetap ringan untuk tinggi baris berbeda dan daftar panjang.

## Akar masalah & bukti

| Bukti | Dampak |
|---|---|
| `ScheduleCalculator.kt:325-334`: `scrollTargetForDrag` menghitung `step = (dragAmount / pixelsPerRow).roundToInt()` dengan default tetap `40f`. | Gerakan jari diterjemahkan ke bilangan bulat row index. Delta kecil bisa dibulatkan jadi 0; saat ambang terlewati, list meloncat satu atau lebih baris. |
| `ScheduleGridScreen.kt:345-359`: tiap drag event menghitung target dari `firstVisibleItemIndex` lalu `scrollToItem(target)`. | Posisi parsial dalam baris (`firstVisibleItemScrollOffset`) dibuang. Kontrol terpaku ke index, terasa kaku; tinggi kartu berbeda membuat rasio 40px/baris tidak konsisten. |
| `ScheduleGridScreen.kt:315-324`: thumb berdasarkan `firstVisibleItemIndex / rowCount`; ukuran thumb dari `trackHeight / rowCount`. | Thumb tidak memakai posisi/ukuran viewport aktual; representasi scroll tidak proporsional saat tinggi baris bervariasi. |

## Desain paling sederhana

- Buang helper berbasis `pixelsPerRow` untuk drag rail; pertahankan helper hanya bila dibutuhkan test lain.
- Ketika drag dimulai, simpan `initialFirstVisibleItemIndex` dan `initialFirstVisibleItemScrollOffset`.
- Setiap delta jari dikonversi ke piksel scroll menggunakan **jarak total konten aktual ÷ rentang rail**; panggil `listState.scrollBy(deltaPx)` pada scope drag, bukan `scrollToItem(index)`.
- Ambil total konten dari `LazyListLayoutInfo` (tinggi item terlihat + jumlah item) dengan estimasi rata-rata tinggi item; ini menghindari pemetaan berdasarkan jumlah baris saja. Verifikasi variasi tinggi item.
- Thumb pakai `firstVisibleItemScrollOffset` + index untuk posisi kontinu. Ukuran thumb gunakan `viewportSize / estimatedContentHeight`, clamp min 28dp.
- Drag handler punya coroutine scope tunggal selama gesture; jangan launch coroutine baru untuk tiap event. Gunakan `dispatchRawDelta` bila state/API Compose versi repo mendukung, jika tidak satu coroutine drag yang memanggil `scrollBy`.
- Panah atas/bawah tetap memakai `animateScrollToItem`; desain floating pill tetap.

## Task

| # | Task | Target | Verifikasi |
|---|---|---|---|
| 1 | Implementasi drag kontinu dalam pixel: `scrollBy`/`dispatchRawDelta`, tidak membulatkan ke row index; hitung rentang konten dengan estimasi tinggi item aktual. | `ScheduleGridScreen.kt:312-392`, helper `ScheduleCalculator.kt:324-334` (hapus bila tak terpakai), `gradle/libs.versions.toml`/Compose API hanya dibaca | `compileDebugKotlin` |
| 2 | Thumb posisi kontinu + ukuran proporsional berdasarkan scroll offset dan viewport/content estimate; perbarui saat user scroll biasa maupun drag rail. | `ScheduleGridScreen.kt:312-383` | `compileDebugKotlin` |
| 3 | Tes HP: drag pendek (sub-row), drag panjang, gerak dua arah, daftar dengan kartu inspeksi tinggi berbeda, 20+ baris, batas atas/bawah, tombol panah. | HP Android | uji lapangan User |
| 4 | Unit test hanya untuk fungsi mapping pixel/ratio bila diekstrak; build/install debug dan dokumentasi setelah persetujuan. | `ScheduleCalculatorTest.kt`, Gradle, `vault/` | `testDebugUnitTest assembleDebug` |

**Batas Tahap B:** maksimal 2–3 task per giliran. Tidak build rilis/signing atau push.

## Mitigasi risiko

- `LazyListState.scrollBy` harus berjalan dalam scroll mutator coroutine yang sama; jangan buat race dengan coroutine per-pointer-event.
- Layout info belum cukup saat viewport 0 / belum layout: tidak lakukan drag update sampai ukuran valid.
- Tinggi item bervariasi (inspection photos) → hitung rata-rata dari `visibleItemsInfo`, jangan asumsikan tinggi tetap. Uji daftar panjang.
- Jangan mengubah scroll utama, auto-scroll tambah row, rail touch target, atau aksi swipe hapus.

## Di luar cakupan

- Mengubah gestur scroll biasa LazyColumn.
- Menambah dependency.
- Build rilis/signing dan push.
