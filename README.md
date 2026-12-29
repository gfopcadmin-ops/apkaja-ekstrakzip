# Ekstrak ZIP — APK Aja

Aplikasi Android offline buatan [APK Aja](https://apkaja.com/apk/ekstrak-zip/). Tidak mendukung arsip RAR, 7z, TAR, atau ZIP yang dilindungi kata sandi; enkripsi/dekripsi bukan tujuan aplikasi ini. Tanpa iklan, tanpa pelacakan.

## Fitur

- **Lihat isi file ZIP** sebelum diekstrak: nama file, ukuran asli, ukuran terkompresi, dan rasio kompresi per entri, plus ringkasan jumlah file dan total ukuran.
- **Ekstrak semua ke folder pilihanmu** lewat pemilih folder Android (SAF) — tidak perlu izin penyimpanan sama sekali.
- **Kompres beberapa file menjadi satu ZIP**: pilih file sebanyak yang kamu mau, tentukan nama arsip, dan lihat berapa persen ukurannya menghemat.
- **Jalan di latar belakang** dengan laporan progres “mengekstrak 12/40…” dan ringkasan akhir (berhasil, gagal, ukuran).
- **Tanpa iklan, tanpa izin, tanpa internet**. Tidak mendukung RAR/7z atau ZIP terenkripsi/berkata sandi.

## Patokan perhitungan

| Bagian | Patokan |
|---|---|
| Format | ZIP (deflate/store) — java.util.zip bawaan Android |
| Ekstrak | Semua entri diekstrak ke folder yang dipilih lewat ACTION_OPEN_DOCUMENT_TREE; folder bersarang dibuat otomatis |
| Keamanan path | Nama entri dinormalisasi: “..” dan garis miring awal dibuang supaya tidak keluar dari folder tujuan (anti zip-slip) |
| Kompres | Pilih beberapa file lewat ACTION_OPEN_DOCUMENT (allow multiple), hasil ditulis lewat ACTION_CREATE_DOCUMENT |
| Rasio | (1 − ukuran terkompresi ÷ ukuran asli) × 100%; hemat ditampilkan dalam persen |
| Batas | Tidak membaca/menulis arsip terenkripsi atau terpecah (multi-volume); file sangat besar diproses streaming |

## Unduh

APK resmi hanya dirilis lewat **GitHub Releases** repositori ini:

- [Rilis terbaru](../../releases/latest) — `apkaja-ekstrakzip-1.0.0.apk` + `.sha256`
- Halaman informasi & tautan: https://apkaja.com/apk/ekstrak-zip/

Verifikasi file setelah diunduh:

```bash
sha256sum apkaja-ekstrakzip-1.0.0.apk
```

Bandingkan dengan isi `apkaja-ekstrakzip-1.0.0.apk.sha256` di halaman rilis.

## Kompatibilitas

| | |
|---|---|
| Paket | `com.apkaja.ekstrakzip` |
| Versi | 1.0.0 (versionCode 1) |
| Android minimal | 7.0 (API 24) |
| Target SDK | 35 (Android 15) |
| Lisensi | MIT |
| Izin | tidak ada |
| Ukuran APK | lihat aset rilis |

## Privasi

Aplikasi hanya membaca file yang kamu pilih lewat pemilih file sistem dan menulis ke folder/tujuan yang kamu pilih. Tidak ada izin, tidak ada internet, tidak ada data yang dikirim keluar.

## Struktur proyek

```
AndroidManifest.xml          manifest
app.json                     metadata build (versionCode/versionName/minSdk/targetSdk)
res/values/strings.xml       nama aplikasi
res/mipmap-*/ic_launcher.png ikon peluncur
src/com/apkaja/ekstrakzip/
```

Aplikasi ini ditulis dengan **Java 8 murni + Android framework** (tanpa AndroidX, tanpa Gradle) agar mudah diaudit dan APK-nya kecil. UI disusun programatik di `MainActivity.java`.

## Cara build

Prasyarat: JDK 17, Android SDK build-tools 35.0.0 + platform `android-35`. Skrip yang dipakai APK Aja ada di `tools/build_apk.py` (aapt2 → javac → d8 → zipalign → apksigner):

```bash
python build_apk.py path/ke/proyek-ini
# hasil: dist/ekstrakzip-1.0.0.apk + dist/ekstrakzip-1.0.0.apk.sha256
```

APK publik ditandatangani dengan kunci rilis APK Aja (bukan kunci debug). Jika kamu build sendiri, tanda tangan akan berbeda sehingga harus uninstall dulu sebelum memasang build lain.

## English

**Ekstrak ZIP** — offline ZIP viewer, extractor and compressor for Android using Storage Access Framework: list entries with size and compression ratio, extract everything into a folder you pick without storage permission, compress multiple files into a ZIP and see the space saved. No ads, no permissions, no internet. MIT.

## Lisensi

[MIT](LICENSE) © 2026 APK Aja (apkaja.com)
