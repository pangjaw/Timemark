# PLAN.md — Pencarian tempat dan pemilih alamat di peta

**Tanggal:** 2026-12-15 · **Status:** Tahap A; menunggu persetujuan implementasi. [PROGRESS.md](PROGRESS.md)

## Goal

- **Lokasi** membuka editor **Ubah Alamat**: kolom nama tempat/alamat, hasil pencarian, kartu **Alamat yang dipilih**, peta zoom/geser dengan pin tetap di tengah, **Ke posisi saya**, dan **Konfirmasi**. Tetap ada alamat otomatis dan input manual offline. Pakai editor yang sama dari **Edit Template → Alamat**.
- Saat memilih hasil, peta menuju titik hasil itu; geser peta untuk memilih titik lain. Setelah peta berhenti, cari alamat di bawah pin. **Konfirmasi** menyimpan teks watermark setelah pengguna memilihnya; **Batal** membuang perubahan. Dari Edit Template, konfirmasi mengisi draft; **Done** tetap menyimpan template.
- Pin adalah titik pemilihan alamat. Koordinat watermark dan GPS EXIF foto baru tetap mengikuti perangkat. Tidak ada kunci GPS, dan peta tidak menjadi komponen watermark. Alamat pilihan bertahan saat HP bergerak; **Gunakan alamat otomatis** mengembalikan alamat ke posisi perangkat.

## Akar masalah & bukti

- Foto laporan menunjukkan **GPS aktif ±14 m** dan pencarian `stasiun cigombong` berakhir dengan **Alamat tidak ditemukan**. Akurasi GPS tidak menunjukkan apakah pencarian tempat berhasil.
- `LocationController.kt:355–439,476–478` hanya memakai `Geocoder` Android; saat ada fix, satu pencarian dilakukan dengan kotak sekitar 10 km tanpa percobaan ulang tanpa batas area. Hasil kosong, error provider, dan timeout 3 detik sama-sama menjadi daftar kosong. Penyebab spesifik kegagalan kata kunci ini belum terukur; batas area dan cakupan data nama tempat perlu diuji terpisah.
- `TemplateEditor.kt:52–68,229–251` memakai titik hasil untuk menghitung jarak saja; model hasil UI tidak menyimpan titik untuk peta. `AddressDraft.applyTo()` sudah membatasi perubahan pada teks/mode alamat. `app/build.gradle.kts:41–67` belum memuat SDK peta.

## Task berurutan

| Task | Perubahan | Verifikasi |
|---|---|---|
| P1 · Pencarian keyword | `location/LocationController.kt:355–439`, `ui/TemplateEditor.kt:210–251,289–299`. Pakai lokasi sebagai prioritas urutan, tanpa membatasi jarak hasil. Untuk Geocoder bawaan, coba tanpa kotak bila pencarian lokal kosong; bedakan kosong, gagal/timeout, dan layanan tidak tersedia. Uji sumber data nama tempat sebelum memilih integrasi; hasil membawa nama, alamat, dan titik valid bila tersedia. | `compileDebugKotlin testDebugUnitTest`; `stasiun cigombong`, `Cigombong`, alamat jalan, nama tempat jauh, tanpa fix, gagal jaringan, dan hasil usang. Hasil kecamatan saja tidak dihitung sebagai stasiun. |
| P2 · Pemilih alamat di peta | `ui/TemplateEditor.kt:96–134,210–299`, `MainActivity.kt:171–190,961–1019`, `location/LocationController.kt:317–353`, `app/build.gradle.kts:41–67` bila perlu renderer. Layar penuh dengan pin tengah, geser/zoom, tombol kembali ke posisi HP, dan resolusi alamat setelah peta berhenti. Pakai titik hasil pencarian atau posisi HP saat tersedia; tanpa keduanya tampilkan peta umum tanpa alamat terpilih. Ketikan manual tetap tersedia saat peta/jaringan gagal. | `testDebugUnitTest assembleDebug`; pilih hasil, geser cepat, callback terlambat, zoom, konfirmasi/batal, keyboard, alamat manual offline, dan draft Edit Template. |
| P3 · Uji perangkat dan regresi GPS | Infinix: cari stasiun dari posisi dekat dan jauh, pilih/geser pin, ambil foto ketika pin berbeda dari posisi HP, lalu pindah lokasi. Cek jalur Pengaturan, Foto Langsung, Jadwal 0/50/100 dan Pemeriksaan. Gabungkan dengan uji dua titik L3. | Build debug; install hanya jika diminta. Cocokkan watermark dan GPS EXIF pada JPEG, Asli, sebar, dan restamp. Uji tanpa fix, posisi sekitar 1 km berbeda, dan alamat pilihan tetap tersimpan. |

**Sumber peta dan tempat:** gambar referensi menentukan alur UI. Kandidat awal: [Geoapify](https://apidocs.geoapify.com/docs/geocoding/address-autocomplete/) untuk nama tempat/alamat dan [MapLibre](https://maplibre.org/maplibre-native/) untuk menampilkan tile berizin. Sebelum integrasi, uji cakupan Stasiun Cigombong dan cek hak memakai nama/alamat pada watermark JPEG yang disimpan dan dibagikan, atribusi, kuota, dan konfigurasi kunci. [Kebijakan Google Places](https://developers.google.com/maps/documentation/places/android-sdk/policies) membatasi penyimpanan/ekspor nama dan alamat POI, jadi jangan menganggap hasilnya bisa langsung dicetak ke JPEG. Bila layanan belum disetujui, perbaikan pencarian Geocoder dan input manual tetap bisa dikerjakan.

## Mitigasi risiko

- Simpan titik pin sementara di editor; kirim hanya teks pilihan melalui `AddressDraft`. Jangan memasukkan pin ke `LocationState`, timestamp fix, EXIF, atau foto lama. Pertahankan batas 10 detik untuk usia fix dan 5 detik tunggu shutter; peta/pencarian tidak menahan shutter.
- Batalkan pencarian lama saat kata kunci berubah; abaikan alamat untuk pin lama saat pin bergeser. Jangan mengganti ketikan manual dengan respons telat atau mengonfirmasi alamat basi saat lookup titik baru masih berjalan; sediakan edit manual saat gagal.
- Muat peta hanya saat editor dibuka. Pertahankan setelan, logo KAI, kualitas JPEG, foto Asli, dan sebar. Jangan log kata kunci atau koordinat pribadi, serta jangan menyimpan kunci layanan di repo.

---

## Rencana sebelumnya — Hapus kunci GPS dan ubah tombol Lokasi

L1 menghapus jalur kunci koordinat aktif dan migrasi membuang titik terkunci/alamat otomatis lama sambil menjaga alamat manual serta snapshot historis. L2 mengganti dialog koordinat dengan editor alamat bersama; **Koordinat** hanya mengubah tampilan. L1–L2 lulus 50 tes dan terpasang di Infinix tanpa hapus data; uji fisik L3 masih terbuka. Bukti dan rincian: [PROGRESS.md](PROGRESS.md), [changelog](vault/05-Changelog.md), dan [ADR-005](vault/03-Decisions/ADR-005-GPS-Perangkat-dan-Editor-Lokasi.md).

---

## Rencana sebelumnya — GPS tertahan setelah pindah titik

**Tanggal:** 2026-12-15 · **Status:** Tahap B. T7a–T7b diimplementasikan; lihat hasil verifikasi dan status ADB di [PROGRESS.md](PROGRESS.md).

## Goal

- Foto baru dalam mode otomatis memakai posisi perangkat yang cukup baru; bila tidak tersedia, tampilkan status dan jangan menempelkan titik lama sebagai posisi baru.
- Watermark, GPS EXIF, foto Asli, dan sebar memakai satu snapshot lokasi per shutter. Restamp jadwal mempertahankan lokasi foto saat diambil.

## Akar masalah & bukti

- **Laporan:** dua foto Jadwal slot 0% dari titik yang dilaporkan terpisah sekitar 1 km menampilkan koordinat dan alamat yang sama. Label GPS di dialog merupakan metadata `CapturedSlotPhoto`, bukan pembacaan EXIF langsung (`ui/Dialogs.kt:448`). Jam 06:00/12:00 adalah jam preset slot, bukan umur fix atau selang perjalanan.
- **Celah terkonfirmasi:** `location/LocationController.kt:77–96,113–135,155–170` membatasi usia cache saat awal membaca cache saja. `MainActivity.kt:276–303,378–391` menahan lokasi otomatis terakhir di memori tanpa masa kedaluwarsa bila tidak ada fix pengganti. `ui/CameraCaptureScreen.kt:499–534` memakai lokasi yang sudah tampil saat shutter tanpa memeriksa umur fix. Kunci koordinat manual juga sengaja mengabaikan fix bergerak.
- **Jalur foto lain:** `MainActivity.kt:495–553,585–601,683–694` membaca `session.location` lagi setelah shutter, sehingga metadata dan sebar bisa berbeda dari watermark. `data/PhotoStorageManager.kt:252–307` memakai lokasi sesi saat restamp jadwal; ini bisa mengganti lokasi historis apabila jam foto berubah. Kedua jalur terbukti di kode, tetapi belum terbukti terjadi pada foto laporan.
- **Belum terkonfirmasi di HP:** status kunci manual, izin lokasi presisi, usia/akurasi fix, provider aktif, dan apakah foto pernah di-restamp. `adb connect` pada port sebelumnya ditolak (`10061`); `adb mdns services` kosong. Tidak ada pengambilan foto atau perubahan setelan untuk diagnosis ini.

## Alur GPS dan shutter

1. **Buka kamera:** tampilkan preview sambil mulai meminta pembaruan lokasi di latar belakang. Berlaku untuk Jadwal 0/50/100, Foto Langsung, dan Pemeriksaan. Gunakan satu listener pembaruan selama kamera aktif; pindah slot tidak memulai ulang. Kembalikan ke pemantauan biasa ketika kamera ditutup; lepas listener saat aplikasi berhenti di depan layar.
2. **Siap foto:** untuk foto pertama, tunggu pembaruan yang diukur sejak kamera dibuka; cache sebelum buka kamera tidak dianggap siap untuk shutter. Pakai koordinat valid berusia maksimal **10 detik** saat kamera siap mengambil foto. Callback baru di titik yang sama tetap memperbarui waktu/akurasi; filter 25 m hanya mengatur lookup alamat. Tampilkan status bila lokasi mati, izin ditolak, atau Android hanya memberi lokasi perkiraan.
3. **Tekan shutter:** jika posisi siap, panggil `takePicture` langsung dan kunci snapshot. Jika posisi tua atau kosong, tampilkan **Menunggu GPS** sambil menunggu maksimal **5 detik**. Saat fix layak tersedia, kunci snapshot tepat sebelum `takePicture`. Jika gagal, beri pilihan **Coba lagi**, **Foto tanpa GPS**, atau **Batal**; foto tanpa GPS tidak mengisi koordinat/EXIF atau alamat otomatis dari titik lama. Pembatalan menutup permintaan; callback terlambat tidak boleh mengambil foto. Angka 10/5 detik adalah nilai awal untuk diuji di HP.
4. **Setelah foto:** lanjutkan listener jika kamera tetap aktif supaya foto berikutnya siap. Fix yang datang setelah shutter hanya berlaku untuk foto berikutnya. Foto yang sudah diambil memakai snapshot yang sama untuk watermark, GPS EXIF, Asli, dan hasil sebar.

**Alamat dan mode manual:** lookup alamat berjalan terpisah dan tidak menahan shutter. Jika alamat otomatis untuk titik yang dipakai belum siap, foto tetap menyimpan koordinat valid; alamat otomatis dikosongkan. Alamat manual tetap boleh tampil saat offline atau saat memilih **Foto tanpa GPS**. Kunci koordinat manual tetap dipakai bila disengaja, tanpa menunggu fix otomatis.

## Task berurutan (rincian T7)

| Task | Target dan perubahan | Verifikasi |
|---|---|---|
| T7a · Lokasi segar tanpa memblokir preview | `location/LocationController.kt:77–96,113–135,154–239`, `MainActivity.kt:260–333,378–391`, `ui/CameraCaptureScreen.kt:499–534`. Sambungkan pembaruan kamera, usia fix dengan jam monotonik, status lokasi, dan pilihan saat timeout sesuai alur di atas. | Unit test batas umur, fix di titik sama, callback usang/terlambat, timeout/batal, dan kunci manual; `compileDebugKotlin testDebugUnitTest`. |
| T7b · Jaga lokasi per foto | `ui/CameraCaptureScreen.kt:499–534`, `MainActivity.kt:495–553,585–601,683–694`, `data/PhotoStorageManager.kt:252–332`. Teruskan snapshot yang sama ke watermark, EXIF, Asli dan sebar. Restamp perubahan jadwal gunakan lokasi foto asal, termasuk untuk foto lama; jika informasi lama tak bisa dipulihkan, pertahankan metadata GPS yang ada dan jangan isi dari posisi perangkat sekarang. | `testDebugUnitTest assembleDebug`; uji perubahan lokasi saat simpan dan restamp dua foto dari titik berbeda. |
| T7c · Uji lokasi dan kecepatan di HP | Infinix: ambil foto baru di dua titik berjarak sekitar 1 km. Bandingkan lokasi live, watermark, dan EXIF JPEG untuk slot 0/50/100, Foto Langsung, Pemeriksaan, dan sebar. Uji tanpa fix, batal, dan alamat manual. Bandingkan waktu buka kamera sampai preview dan shutter sampai kamera menerima perintah pada build lama dan baru saat fix sudah siap; ukur waktu tunggu GPS secara terpisah. | ADB tersambung; pasang APK debug hanya atas permintaan. Catat hasil tiap mode, umur fix dan jarak antar titik tanpa menyimpan koordinat atau alamat pribadi. |

## Mitigasi risiko

- Alamat otomatis hanya tampil jika terkait dengan fix foto yang dipakai. Lookup alamat tidak menghalangi koordinat; apabila belum tersedia, jangan pinjam alamat titik sebelumnya.
- Kunci koordinat dan alamat manual tetap eksplisit serta independen. Jangan mengubah foto laporan, jam preset, kualitas JPEG, atau aturan sebar saat diagnosis.

---

## Rencana sebelumnya — Editor Template Timemark, GPS/Alamat, dan logo KAI

**Tanggal:** 2026-12-15 · **Status:** Tahap B, batch T4–T6. Lihat hasil verifikasi dan tugas berikutnya di [PROGRESS.md](PROGRESS.md).

## Goal

- Mode otomatis mengikuti lokasi perangkat. Koordinat valid tampil segera; alamat menyusul dan harus sesuai dengan titik tersebut.
- Jika belum ada lokasi atau alamat, tampilkan status yang sesuai. Jangan pakai Bogor sebagai koordinat/alamat otomatis, termasuk pada watermark dan EXIF.
- Komponen yang dipilih bisa diatur lewat panel **Edit Template** dan editor masing-masing, mengikuti alur gambar 1–4. Prioritas: mengganti alamat tanpa mengubah koordinat GPS. Pertahankan kunci koordinat manual, data sesi lama, dan perilaku foto/sebar/restamp.

## Akar masalah & bukti

**Gejala dilaporkan:** GPS dan alamat selalu Bogor. **Batas verifikasi:** penelusuran sumber working tree (`HEAD cd7fe49`); `adb devices` tidak menemukan perangkat. Izin, status lokasi Android, kunci manual, usia fix, dan hasil `Geocoder` di HP belum terkonfirmasi.

| Gejala | Bukti dari kode |
|---|---|
| Koordinat dan alamat tetap Bogor | `AssetModels.kt:103–112` mengisi koordinat dan alamat Bogor meski `hasGpsFix=false`. `SessionStore.kt:53–67` memuat lokasi lama (termasuk kunci manual) dan mengisi alamat Bogor untuk field lama yang kosong karena `null`. Preview dan renderer menampilkan nilai itu tanpa cek fix (`WatermarkPreviewOverlay.kt:67–90,159–176`, `WatermarkRenderer.kt:144–173`). `PhotoStorageManager.kt:532–553` juga menulis koordinat itu ke EXIF tanpa cek fix. |
| Tombol ambil GPS tidak menjamin fix baru | `MainActivity.kt:182–222,239–252,694–706` hanya membuka kunci dan memulai ulang listener; tanpa izin, controller langsung berhenti. `LocationController.kt:39–66,76–87` langsung mengirim cache tanpa batas umur, mendaftar hanya ke provider yang aktif saat itu, dan tidak melaporkan kegagalan registrasi. Pembaruan normal di bawah 25 m juga dibuang setelah ada fix, termasuk saat tombol ditekan. |
| Koordinat berubah, alamat tetap Bogor | `MainActivity.kt:194–207` menunggu `Geocoder` sebelum menerapkan koordinat; `LocationController.kt:89–112,142–155` mempertahankan alamat sebelumnya jika lookup gagal, tetapi tetap menandai `hasGpsFix=true`. Filter 25 m kemudian bisa menahan lookup ulang saat diam. Beberapa lookup bisa berjalan bersamaan; respons lama bisa menimpa fix yang lebih baru. |

**Pembeda di HP:** kartu **Lokasi GPS & Alamat** (`ManualAndSettingsScreens.kt:350–359`) menampilkan `Default`, `Terkunci Manual`, atau `GPS Aktif`. `Default` menunjukkan belum ada fix yang diterapkan; `GPS Aktif` pada build saat ini tidak menjamin titik segar atau alamat berhasil ditemukan. Teks nama UPT di footer adalah identitas aplikasi, terpisah dari alamat watermark.

### Editor sekarang vs referensi

- Gambar 1 dan 3 menunjukkan panel bawah yang bisa digulir: daftar komponen dengan sakelar, ringkasan nilai, editor per baris, **Color**, **Share**, dan **Done**. Gambar 2 menunjukkan editor format koordinat/akurasi. Gambar 4 menunjukkan editor alamat dengan refresh, pencarian sekitar, pilihan aktif, jarak, dan penanda favorit. Bukti ini dari tangkapan layar yang diberikan; sumber layanan tempat aplikasi asli tidak diketahui.
- `CameraCaptureScreen.kt:396–445` dan `WatermarkPreviewOverlay.kt:49–90,123–195` mengirim ketukan koordinat dan alamat ke callback yang sama; tanggal pada overlay hanya dapat diketuk di Foto Langsung. `MainActivity.kt:281–303,489–510,694–717` membuka dialog terpisah untuk lokasi dan brand. `Dialogs.kt:231–315,513–580` mencampur input koordinat, alamat, dan kunci GPS dalam satu dialog, serta mencampur brand, GPS, dan format tanggal dalam dialog lain. Belum ada satu editor template, logo, daftar tempat sekitar, atau format koordinat pilihan.
- `AssetModels.kt:103–139` baru menyimpan lokasi dua baris dan konfigurasi sederhana. `LocationController.kt:39–51,89–112` meneruskan latitude/longitude saja dan meminta satu alamat; belum ada data akurasi untuk editor atau indeks tempat sekitar. `app/build.gradle.kts:41–67` sudah punya Material 3; belum ada SDK peta/tempat/cuaca. `WatermarkRenderer.kt:129–186` belum menggambar logo. Aset awal: crop transparan 182×80 px dari JPEG yang diberikan; ukuran yang disetujui **20% sisi pendek foto**, kiri bawah di atas tanggal/alamat.

## Perilaku editor

| Komponen | Rancangan |
|---|---|
| **Edit Template** | Panel bawah Material 3, preview kamera tetap terlihat, daftar sakelar dan ringkasan, **Color** untuk aksen, **Done** untuk simpan. Ketuk watermark untuk langsung membuka editor komponennya. Tombol **Edit Template** tetap bisa diakses saat semua komponen disembunyikan. Draft dipratinjau; kembali dari editor ke daftar menjaga draft; tutup/batal tidak menyimpan. **Share** memakai lembar berbagi Android untuk setelan template; lokasi dan alamat pengguna tidak ikut secara default. |
| **Alamat — prioritas** | Sakelar tampil, pilihan **Otomatis** atau **Alamat pilihan/manual**, dua baris teks yang bisa diganti tanpa internet, **Refresh GPS**, kolom pencarian, hasil yang bisa dipilih dengan tanda centang dan penanda favorit lokal. Tampilkan estimasi akurasi GPS dan jarak kandidat hanya jika datanya tersedia. Pilihan/manual bertahan setelah simpan dan tidak ditimpa callback GPS; **Gunakan alamat otomatis** kembali mengikuti titik perangkat. Pencarian gagal tidak menghapus teks manual. Memilih tempat tidak memindahkan titik GPS/EXIF. |
| **Koordinat** | Editor terpisah: sakelar tampil, pilihan format dengan contoh dan centang, akurasi `off` / `ft` / `m` dari fix asli. Tetap sediakan input dan kunci koordinat manual yang eksplisit. Format hanya mengubah tampilan, bukan angka mentah EXIF; tidak menampilkan akurasi palsu pada koordinat manual. |
| **Logo, Waktu, Warna** | Logo KAI transparan bawaan, sakelar tampil dan pilih/ganti gambar lokal. Waktu punya sakelar, format tanggal, dan jalur ubah waktu yang sudah ada: Foto Langsung memilih tanggal, Jadwal memakai jam slot, Pemeriksaan tetap mengikuti tanggal jadwal. Warna memakai pilihan aksen sederhana. |
| **Photo Code** | Tampak pada preview referensi, tetapi kemampuan edit tidak terlihat. Bila ditambahkan nanti, gunakan ID foto lokal yang dibuat aplikasi dan opsi tampil; jangan menyalin kode atau klaim verifikasi aplikasi asli. |

Brand, Judul, Styled Note, Cuaca, Kompas, Peta, Pemeriksa, Catatan dan Ketinggian tidak masuk panel. Fitur brand yang sudah ada tetap dipertahankan di luar panel.

## Task berurutan

| # | Task | Target (baris saat analisa) | Verifikasi |
|---|---|---|---|
| 1 | Benahi cara memperoleh fix otomatis. Tombol ambil GPS benar-benar meminta posisi baru, dengan hasil terbatas waktu dan status jelas bila izin/provider tidak tersedia. Untuk pembaruan normal, hanya pakai cache yang layak, tangani provider/izin yang aktif kembali, dan jaga urutan fix. Terapkan koordinat tanpa menunggu alamat; abaikan hasil lookup kedaluwarsa dan izinkan lookup ulang saat alamat belum tersedia tanpa membanjiri geocoder. | `LocationController.kt:25–113,142–155`; `MainActivity.kt:182–223,239–253,694–707`; `Dialogs.kt:231–261,295–315` | `compileDebugKotlin`; cek izin ditolak/diberi lagi, lokasi mati/aktif lagi, refresh ketika diam, cache lama, lookup gagal/lambat, dan kunci manual. |
| 2 | Bedakan lokasi otomatis yang belum valid dari lokasi manual yang sengaja dipilih. Jangan wariskan alamat titik lama ke titik baru; preview, foto dan EXIF tidak boleh menganggap fallback Bogor sebagai GPS. Normalisasi sesi lama tanpa menghapus lokasi yang dikunci. | `AssetModels.kt:103–113`; `SessionStore.kt:53–67,92–100`; `ManualAndSettingsScreens.kt:350–359`; `WatermarkPreviewOverlay.kt:67–90,159–176`; `WatermarkRenderer.kt:144–173`; `PhotoStorageManager.kt:532–553` | `testDebugUnitTest assembleDebug`; cek sesi baru dan sesi lama, lokasi manual Bogor yang sah, fix valid tanpa alamat, serta EXIF saat belum ada fix. |
| 3 | Buat panel **Edit Template** dan selesaikan editor **Alamat** lebih dulu. Pisahkan sumber alamat dari kunci koordinat; pakai `Geocoder` bawaan untuk alamat titik dan pencarian nama yang dibatasi area jika tersedia. Sambungkan tombol template dan ketukan komponennya di semua mode kamera. | `MainActivity.kt:281–303,489–510,694–717`; `CameraCaptureScreen.kt:396–445`; `WatermarkPreviewOverlay.kt:49–90,123–195`; `Dialogs.kt:231–315`; `LocationController.kt:89–112`; `AssetModels.kt:103–139`, `SessionStore.kt:53–75` | `compileDebugKotlin`; cek simpan/batal, buka kembali, alamat manual offline, pilih hasil pencarian, GPS bergerak tanpa menimpa alamat manual, kembali ke otomatis dan respons pencarian usang. |
| 4 | Lengkapi editor **Logo KAI, Koordinat, Waktu, Warna**. Kemas PNG di `drawable-nodpi/kai_logo.png`; pilih logo lokal lewat picker Android, simpan aset internal yang tetap tersedia setelah restart, dan batasi decode. Koordinat dasar: derajat dengan arah mata angin, DMS, derajat-menit desimal, dan desimal 6/4 digit, plus akurasi. Gunakan formatter dan aturan tampil yang sama untuk preview dan hasil foto. | `res/drawable-nodpi/`; `AssetModels.kt:103–139`, `SessionStore.kt:53–75`; `CameraCaptureScreen.kt:151–162,396–415`; `WatermarkPreviewOverlay.kt:67–195`, `WatermarkRenderer.kt:129–186,260–324` | `testDebugUnitTest assembleDebug`; cek tanda/rounding format, akurasi hanya jika ada, pilihan logo setelah restart, orientasi, sakelar, dan posisi logo 20% sisi pendek pada preview/foto. |
| 5 | Tambah **Share** untuk berbagi setelan template melalui lembar berbagi Android. | Editor T3; `AssetModels.kt:120–139` | `compileDebugKotlin`; cek setelan yang dibagikan dan pastikan koordinat/alamat pribadi tidak ikut secara default. |
| 6 | Lengkapi kandidat tempat sekitar seperti gambar 4, serta format **UTM, MGRS, UTM band** seperti gambar 2. Verifikasi sumber tempat yang berizin, cakupan lokasi dan ketentuan akses sebelum integrasi; `Geocoder` bawaan tidak menjamin daftar usaha/POI terdekat. Pilih konversi koordinat teruji dan normalkan format zona/hemisfer. Editor alamat manual dan format dasar tetap bisa dipakai tanpa integrasi ini. | `LocationController.kt:89–112`; editor Alamat/Koordinat T3–4; `app/build.gradle.kts:41–67` bila sumber memerlukan dependensi | `testDebugUnitTest assembleDebug`; cek contoh konversi independen, batas zona dan hemisfer, hasil sekitar, offline/timeout dan status sumber tidak tersedia. Persetujuan sumber diperlukan bila memakai akun, biaya, atau layanan eksternal baru. |
| 7 | Uji perangkat di luar Bogor untuk semua mode: cek GPS/Alamat, editor, preview, watermark, EXIF, foto Asli, sebar dan restamp. Pastikan satu snapshot template/lokasi pada shutter mengalir ke render dan metadata capture, termasuk sebar, meski GPS atau setelan berubah saat menyimpan. Save template tidak memicu restamp massal. | HP Android; `CameraCaptureScreen.kt:488–534`; `MainActivity.kt:155–172,323–392,512–527`; `PhotoStorageManager.kt:247–328,532–553` | `testDebugUnitTest assembleDebug`; uji HP setelah izin pemasangan; catat hasil tanpa koordinat/alamat pribadi. |

**Batas T6:** [Geocoder Android](https://developer.android.com/reference/android/location/Geocoder#getFromLocation(double,double,int,android.location.Geocoder.GeocodeListener)) menyediakan kandidat alamat sekitar sesuai hasil perangkat, tanpa jaminan daftar usaha/POI. Daftar POI berizin masih menunggu sumber yang disetujui. Format UTM, MGRS dan UTM band memakai WGS84 dalam rentang UTM; di luar rentang tampilkan desimal dengan label.

## Mitigasi risiko

- Pertahankan filter jarak untuk fix normal yang sudah punya alamat. Refresh eksplisit dan retry alamat tidak bergantung pada perpindahan 25 m.
- Jangan hapus sesi, ubah foto lama secara massal, atau ubah kualitas JPEG, tanggal, MediaStore dan aturan sebar. Regresi restamp harus mencakup lokasi yang berubah saat pekerjaan asinkron berjalan (`MainActivity.kt:155–172` masih menerapkan snapshot sesi lama).
- Pertahankan pilihan manual yang sah, termasuk Bogor. Pisahkan status belum ada fix dari koordinat yang memang valid; jangan gunakan `(0, 0)` sebagai pengganti GPS.
- Sakelar hanya mengubah tampilan watermark; tidak menghapus GPS EXIF yang memang valid. Isian alamat manual tidak mengubah posisi EXIF. Pertahankan nilai sesi lama saat menambah field; jangan menyalakan komponen baru selain logo KAI bawaan yang telah disetujui.
- Preview dan foto memakai aturan penempatan yang sama. Jaga jarak logo dari koordinat dan alamat, dan batasi panjang/tinggi teks agar blok tidak menimpa branding. Foto Asli tetap tanpa watermark.

---

## Rencana sebelumnya — Optimasi scroll jadwal dan waktu ambil foto

**Tanggal:** 2026-12-11

**Status:** Tahap B — T1 capture biasa parsial; instrumentation terpisah internal/MediaStore/sebar perlu satu capture biasa + sebar lagi. Scroll berbukti saat daftar kosong saja; foto/inspection belum terukur.

## Goal

- Kurangi lag saat scroll daftar baris, termasuk baris dengan foto thumbnail.
- Kurangi jeda dari shutter ditekan sampai foto tersimpan dan layar siap dipakai lagi.
- Pertahankan kualitas foto, watermark, data, dan perilaku scroll/capture.

## Akar masalah & bukti

Belum ada pengukuran frame/capture di HP, jadi penyebab di bawah adalah bottleneck yang terlihat dari kode, bukan hasil profiling.

**Scroll (2026-12-11):** Infinix X6815D, 20 baris, 5 run × 8 swipe otomatis: jank 0–1.01%, p95 11–14 ms, p99 13–26 ms, GPU p95 5 ms. UI dump menunjukkan foto kosong dan inspection nonaktif; belum mengukur scroll dengan thumbnail/inspection. Tidak ada bukti cukup untuk optimasi scroll.

**Capture biasa (3 run, 2026-12-11; APK timer pertama):** kamera→file 3019/576/765 ms; decode+stamp 233/166/198 ms; simpan stamped+Asli 742/654/584 ms; spread 6/11/13 ms, 0 target. Median masing-masing 765/198/654/11 ms. Run pertama warmup/outlier. Satu 100% sebelumnya: kamera 725 ms, stamp 152 ms, storage 843 ms, spread 2016 ms, 4 target. Instrumen awal gabungkan JPEG+EXIF+MediaStore dan belum catat handler sampai session update. Angka tidak cukup untuk optimasi berdasarkan satu run sebar.

### Scroll

| Bukti kode | Dampak potensial |
|---|---|
| `ScheduleGridScreen.kt:244-285`: `LazyColumn` memakai key stabil `rowId`, tetapi tiap `ScheduleRowCard` membangun beberapa slot dan foto; baris pemeriksaan juga memiliki `LazyRow`. | Komposisi/layout per item cukup berat; tinggi inspection bervariasi menambah biaya layout saat scroll. |
| `ScheduleGridScreen.kt:312-336`: setiap recomposition rail mengambil `visibleItemsInfo`, membuat `map { it.size }`, lalu menghitung `average()`. | Alokasi/perhitungan berulang pada UI thread; kecil, tetapi terjadi pada jalur scroll. |
| `ScheduleGridScreen.kt:675-687`: `LazyRow` foto pemeriksaan memakai key, dan tile memanggil loader async thumbnail. `ThumbnailCache.kt:30-50` melakukan pemeriksaan file, decode bounds, decode bitmap dan cache pada IO. | Decode tidak memblokir UI, tetapi banyak decode/cache miss saat item muncul dapat membebani IO/CPU dan bersaing dengan capture. |
| `ThumbnailCache.kt:9-22, 39-50`: cache dibatasi LRU; ukuran/cache hit aktual serta jumlah decode belum diukur. | Eviction/decode ulang mungkin menambah stutter; perlu catat metrik sebelum mengubah ukuran cache. |

### Ambil foto

| Bukti kode | Dampak potensial |
|---|---|
| `CameraCaptureScreen.kt:167-172`: `ImageCapture` memakai `CAPTURE_MODE_MINIMIZE_LATENCY`. | Capture request sudah memilih mode latensi rendah; sisa waktu kemungkinan setelah JPEG tersedia. |
| `CameraCaptureScreen.kt:501-516`: setelah file kamera selesai, `decodeAndStamp` berjalan di `Dispatchers.Default`. `WatermarkRenderer.kt:45-97` decode ukuran penuh, orientasi/crop/rotasi, salin ke `ARGB_8888`, lalu render watermark. | Decode + beberapa salinan bitmap penuh resolusi berpotensi memakai CPU/memori besar dan memakan waktu. Kandidat bottleneck utama pasca-shutter. |
| `MainActivity.kt:335-351`: penyimpanan foto ber-watermark dan foto Asli di `Dispatchers.IO`; `PhotoStorageManager.kt:526-546` JPEG quality 94 dan tulis EXIF. | Dua encode JPEG penuh menambah waktu CPU/I/O setelah render. |
| `MainActivity.kt:359-380`: bila foto 0/100 disebar, `stampForRows` memuat Asli, merender dan menyimpan satu copy per target secara berurutan (`PhotoStorageManager.kt:111-146`). | Capture sebar dengan banyak baris bisa jauh lebih lambat; ini kerja tambahan yang memang diperlukan bila watermark/jam berbeda per baris. |
| `PhotoStorageManager.kt:549-579`: salinan setiap gambar ke MediaStore disalin sinkron dalam proses `Dispatchers.IO`. | I/O publik tambahan; total jumlah byte dan latensi MediaStore belum diukur. |

## Task berurutan

| # | Task | Target | Verifikasi |
|---|---|---|---|
| 1 | Ukur waktu tahap shutter→file kamera, decode/stamp, penyimpanan internal/Asli/MediaStore, serta jumlah/ukuran file foto sebar. Ukur scroll dengan daftar foto normal dan inspection; gunakan metrik sederhana `elapsedRealtimeNanos`/trace sementara atau profiler tanpa menyimpan isi foto. | `CameraCaptureScreen.kt:493-540`, `MainActivity.kt:321-398`, `PhotoStorageManager.kt:31-73, 100-146, 526-579`, HP Android | Catat median dan rentang untuk 5 capture: aset biasa, capture sebar 5 baris; scroll 20+ baris. Hapus logging diagnostik setelah ukurannya cukup. |
| 2 | Optimasi berdasarkan hasil ukur. Prioritas awal: hilangkan alokasi `visibleItemsInfo.map/average` berulang dari jalur recomposition; kurangi bitmap salinan/decode hanya jika hasil ukur buktikan dominan; jangan menurunkan resolusi/kualitas secara diam-diam. | `ScheduleGridScreen.kt:312-336`, `WatermarkRenderer.kt:35-97`, storage hanya jika terbukti | Tes yang sesuai + bandingkan waktu/frame drop sebelum-sesudah; foto tetap beresolusi/kualitas sama dan watermark benar. |
| 3 | Uji regresi di HP: scroll daftar 20+ baris (termasuk inspection), capture normal dan sebar 5 baris, cek hasil foto/EXIF/MediaStore dan respons UI. | HP Android | Tidak ada kehilangan foto/slot; catat hasil ukur sebelum-sesudah. |
| 4 | Build debug, update dokumen dan backlog jika solusi mengubah alur/kontrak. | Gradle, `PROGRESS.md`, `vault/05-Changelog.md`, `vault/04-Tasks/Backlog.md` | `testDebugUnitTest assembleDebug`; install hanya atas instruksi User. |

## Mitigasi risiko

- Jangan mengubah kualitas/resolusi foto, format, watermark, atau jumlah salinan sebar tanpa persetujuan eksplisit.
- Jangan parallel-kan render sebar sebelum mengukur puncak memori; bitmap penuh dapat memicu GC/OOM.
- Jangan menghapus worker thread, cache, ataupun mengubah pola scroll hanya berdasarkan dugaan.
- Task ini tahap analisa/rencana saja; tidak ada perubahan kode produksi sebelum persetujuan User.
- Tidak build rilis/signing/deploy.
