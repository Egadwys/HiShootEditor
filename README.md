# HiShoot Editor

Aplikasi Android untuk membuat dan mengatur template [HiShoot3i](https://play.google.com/store/apps/details?id=com.pashapuma.hishoot3i) (`.htz`) langsung dari ponsel. Berjalan sepenuhnya offline, tanpa izin internet maupun penyimpanan.

## Fitur

- **Buka dan simpan `.htz`**: baca paket template, ubah, lalu simpan kembali sebagai `.htz` atau hanya `template.json`.
- **Deteksi sudut otomatis**: mencari lubang layar transparan pada `frame.png`. Tersedia mode *Kotak (bbox)* dan *Miring (diagonal)*. Jika lubang tidak ditemukan, batas alpha `glare.png` dipakai sebagai cadangan.
- **Edit sudut manual**: seret titik sudut di kanvas, atau geser per piksel dengan langkah 1 / 5 / 20 px. Dilengkapi lup (loupe) untuk presisi, serta tombol *Jadikan persegi panjang*.
- **Pratinjau langsung**: screenshot dipetakan ke empat sudut dengan transformasi perspektif, dengan urutan lapisan shadow, screenshot, frame, glare. Setiap lapisan bisa disembunyikan lewat toggle. Tersedia screenshot uji bawaan.
- **Validasi**: peringatan jika sudut keluar kanvas, urutan sudut janggal, atau ukuran di `template.json` berbeda dengan `frame.png`.
- **Editor JSON**: ubah `template.json` langsung, dengan tombol Rapikan dan Salin. Field di luar skema tetap dipertahankan saat disimpan ulang.
- **Lapisan opsional dibuat otomatis**: `shadow.png` dan `glare.png` kosong (transparan) serta `preview.png` dari komposit kanvas.
- **Tema**: mengikuti sistem, terang, gelap, atau AMOLED.


<p align="center">
  <img src="document/preview.jpg" alt="Pratinjau HiShoot Editor" width="240">
</p>


## Alur singkat

1. Buka `.htz` yang sudah ada, atau muat `frame.png` untuk membuat template baru.
2. Jalankan **Deteksi sudut**, lalu rapikan posisi keempat sudut.
3. Muat screenshot untuk memeriksa hasilnya.
4. Isi nama dan author, lalu **Simpan paket template** (`.htz`).

## Isi paket `.htz`

`.htz` adalah berkas ZIP biasa dengan isi berikut:

| Berkas | Keterangan |
| --- | --- |
| `template.json` | Nama, author, ukuran kanvas, dan empat sudut layar |
| `frame.png` | Bingkai perangkat. Area layar harus transparan |
| `glare.png` | Efek pantulan (opsional) |
| `shadow.png` | Bayangan (opsional) |
| `preview.png` | Gambar pratinjau |

Urutan sudut searah jarum jam: `left_top`, `right_top`, `right_bottom`, `left_bottom`. Koordinat dalam piksel, dihitung dari pojok kiri-atas kanvas.

## Build lokal

Butuh JDK 17 dan Android SDK (platform 34).

Persyaratan perangkat: Android 7.0 (API 24) ke atas.

```bash
./gradlew assembleDebug
# hasil: app/build/outputs/apk/debug/app-debug.apk
```

Untuk APK rilis: `./gradlew assembleRelease`. Jika variabel lingkungan `KEYSTORE_PATH`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, dan `KEY_PASSWORD` diisi, APK ditandatangani dengan keystore tersebut. Tanpa itu, kunci debug dipakai agar APK tetap bisa dipasang. Di GitHub, isi secret `KEYSTORE_BASE64` (keystore yang dikodekan base64) beserta tiga secret lainnya.

## Alat bantu CLI

[`tools/hishoot.py`](tools/hishoot.py) adalah skrip Python untuk mengerjakan template dari komputer atau Termux. Butuh Python 3.8+, Pillow, dan numpy.

```bash
pip install pillow numpy

python tools/hishoot.py init frame.png folder_template   # buat folder + deteksi sudut
python tools/hishoot.py detect frame.png                 # cetak sudut hasil deteksi
python tools/hishoot.py set folder_template --lt 1038,66 --shift 2,0
python tools/hishoot.py validate folder_template
python tools/hishoot.py preview folder_template --shot screenshot.png
python tools/hishoot.py build folder_template -o template.htz
python tools/hishoot.py unpack template.htz folder_template
```

Di Termux: `pkg install python python-numpy libjpeg-turbo libpng && pip install pillow`.

## Struktur proyek

```
app/src/main/java/com/egadwys/hishoot/editor/
  MainActivity.kt        Titik masuk, pemilih berkas (Storage Access Framework)
  StudioScreen.kt        Layar utama
  StudioViewModel.kt     State, buka/simpan, deteksi, zoom
  EditorCanvas.kt        Kanvas interaktif dan lup
  Panels.kt              Panel sudut, lapisan, JSON, ekspor
  Compositor.kt          Penyusunan lapisan dan transformasi perspektif
  CornerDetector.kt      Deteksi lubang layar
  HtzIo.kt               Baca/tulis paket .htz
  Template.kt            Model dan validasi template.json
  Sample.kt              Contoh bawaan yang digambar lewat kode
tools/hishoot.py         Alat bantu CLI
document/                Contoh template, screenshot uji, dan pratinjau
```

Dibangun dengan Kotlin, Jetpack Compose (Material 3), dan Gradle (AGP 8.5.2, Kotlin 2.0.21).

## Catatan

Proyek ini tidak berafiliasi dengan pengembang aplikasi [HiShoot3i](https://play.google.com/store/apps/details?id=com.pashapuma.hishoot3i).