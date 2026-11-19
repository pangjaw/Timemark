# AGENTS.md — SOP Agent & Indeks Project Timemark

> **Wajib untuk seluruh AI Agent (Hermes / Gemini / Claude / Antigravity / OpenCode).**
> Melengkapi [GEMINI.md](GEMINI.md) (Zero Assumptions, Zero Regression, KISS/YAGNI). Setiap laporan bug, permintaan fitur, atau sesi baru **wajib** mengikuti alur Tahap A → B → C di bawah.

---

## 1. Tujuan & Ruang Lingkup

1. **Investigasi Target (REA):** Membedah arsitektur, protokol, API, struktur paket, dan perilaku *runtime* target Timemark (`targets/com.oceangalaxy.camera.new`) berbasis bukti (*evidence-first*).
2. **Rekonstruksi & Implementasi:** Aplikasi Android (`android-app/`, Kotlin/Gradle) dan layanan server pendukung — bersih, teruji, minimal.
3. **Dokumentasi Terpusat (`vault/`):** Temuan, arsitektur, keputusan, backlog, dan changelog di [`vault/00-Index.md`](vault/00-Index.md).

---

## 2. Alur Kerja Otomatis (Bug / Update / Fitur Baru)

### Tahap A: Analisa & Rencana (Jangan Langsung Ubah Kode)
1. **Investigasi hemat context:** Maks. 2–3 sub-agent bila perlu. Baca file hanya pada rentang relevan (`grep` / `read` ±30 baris). Dilarang membuat skrip eksperimen berulang (`probe_v*.py`). Untuk artefak biner/APK gunakan REA (lihat §4).
2. **File rencana di root repo:** `PLAN.md` dan `PROGRESS.md` (`D:\02. Sintelis\UPT Resor Sintelis 1.21 Bogor\Server\Timemark\`). Tulis ulang dengan tool write (overwrite); jangan `del /f` manual.
3. **Tulis `PLAN.md` (maks. ~150–200 baris):** **Goal**, **Akar Masalah & Bukti**, **Daftar Task Berurutan** (file + rentang baris + cara verifikasi), **Mitigasi Risiko**. Pilihan desain ambigu: ambil default paling aman sesuai pola kode eksisting (jangan blok menunggu pertanyaan).
4. **Reset `PROGRESS.md`:** Checkbox `[ ] Task 1`, `[ ] Task 2`, dst. + path file target + perintah verifikasi.
5. **Catat analisa ke vault:** Entri baru paling atas di [`vault/05-Changelog.md`](vault/05-Changelog.md) (tanggal, gejala/permintaan, ringkasan akar masalah). Temuan REA signifikan → `vault/02-Investigations/INV-xxx-*.md`.
6. **BERHENTI & LAPOR:** Setelah PLAN/PROGRESS/vault ditulis, **jangan edit kode produksi**; minta konfirmasi User.

### Tahap B: Eksekusi Bertahap (Saat User Bilang Lanjut)
1. Baca `PROGRESS.md` dan **hanya** bagian Task aktif di `PLAN.md`.
2. Kerjakan maks. **2–3 Task per giliran**:
   - Baca teks aktual file sebelum edit (cegah `oldString` mismatch).
   - Verifikasi tiap perubahan: Android → `cmd /c "cd android-app && gradlew.bat compileDebugKotlin"` (atau `assembleDebug` bila menyentuh resource/manifest); kode lain → uji sintaks/unit test sesuai bahasa.
   - Ubah `[ ]` → `[x]` di `PROGRESS.md` tiap Task lulus.
3. **BERHENTI setelah maks. 3 Task**, laporkan: ringkasan + `git diff --stat`, Task pending, dan indikator beban context (sarankan sesi baru bila berat).

### Tahap C: Penutupan & Dokumentasi
1. Pastikan semua Task di `PROGRESS.md` `[x]`.
2. **Update vault:**
   - Lengkapi entri `vault/05-Changelog.md`: solusi, file diubah, status verifikasi.
   - Perbarui `vault/04-Tasks/Backlog.md`; `vault/01-Architecture/Overview.md` bila alur/arsitektur berubah; ADR baru di `vault/03-Decisions/` untuk keputusan penting.
3. Tampilkan `git status --short` dan `git diff --stat` sebagai laporan akhir.

---

## 3. Lingkungan & Tooling (Windows)

* **Node.js global (`v24.16.0`):** `C:\Program Files\nodejs\node.exe`. **Jangan ubah/upgrade.**
* **Runtime REA terisolasi (`v24.22.2`):**
  * Node: `C:\Users\dikarm\.local\node-rea\node.exe`
  * REA (`rea-agents@6.8.0`): `C:\Users\dikarm\.local\rea-agents\node_modules\rea-agents\scripts\rea.mjs`
  * MCP Antigravity: `C:\Users\dikarm\.gemini\config\mcp_config.json` (`mcpServers.rea`)
  * Skill lokal: [`.agents/skills/reverse-engineer-anything/SKILL.md`](.agents/skills/reverse-engineer-anything/SKILL.md)
* **PowerShell:** Jika `npm`/`npx` terblokir `ExecutionPolicy`, pakai `npm.cmd`/`npx.cmd` atau path absolut.
* **Diagnosis REA:**
  ```powershell
  & "$HOME\.local\node-rea\node.exe" "$HOME\.local\rea-agents\node_modules\rea-agents\scripts\rea.mjs" doctor --client antigravity --skill --json
  ```

---

## 4. Aturan Reverse Engineering (REA)

1. **REA vs tool biasa:** REA hanya untuk artefak biner/terkompilasi (APK, ASAR, EXE/PE, ELF, .NET, Web/HAR), hasil dekompilasi, atau perilaku *runtime* tanpa sumber. Kode sendiri di repo → tool baca/cari biasa; jangan *readiness check* REA berulang tanpa indikasi error.
2. **Evidence-first:** Kesimpulan REA wajib menyertakan bukti (path artefak, hash/versi, simbol/alamat/endpoint/payload, output tool) + `unknowns`. Pisahkan **fakta teramati** dan **hipotesis**.
3. **Hukum & keamanan:** Hanya target milik sendiri/berizin (interoperabilitas, riset, pemeliharaan). **Dilarang** menyimpan kredensial, token, API key, kunci privat, atau data sensitif pengguna ke `vault/` atau kode.

---

## 5. Peta Dokumen Vault (`vault/`)

Baca **hanya bagian relevan** dengan tugas aktif. Format Markdown kompatibel Obsidian (`[[wiki-link]]` / link relatif). Jangan duplikasi kode panjang; simpan ringkasan kontrak, alur, skema, dan link file.

| Berkas | Peran | Kapan |
| :--- | :--- | :--- |
| `vault/00-Index.md` | Indeks utama vault. | Tautkan setiap dokumen baru. |
| `vault/05-Changelog.md` | Log agent: analisa akar masalah, perbaikan, update per tanggal. | Wajib di Tahap A dan C. |
| `vault/01-Architecture/Overview.md` | Arsitektur sistem & alur. | Perubahan desain/alur. |
| `vault/02-Investigations/` | Temuan REA (`INV-xxx`, pakai `_Template-Investigation.md`). | Investigasi target. |
| `vault/03-Decisions/` | ADR (pakai `_Template-ADR.md`). | Keputusan teknis penting. |
| `vault/04-Tasks/Backlog.md` | Status backlog tugas. | Tahap C. |
| `GEMINI.md` | Prinsip & etika coding. | Metodologi kerja. |

---

## 6. Aturan Build & Release

* **AI dilarang** menjalankan build rilis/signing (`gradlew assembleRelease`, `bundleRelease`) atau deploy/instal ke perangkat tanpa perintah eksplisit User.
* **Batas toleransi:** Hanya `compileDebugKotlin` / `assembleDebug` untuk cek galat; build rilis dilakukan User manual.
