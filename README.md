# JagaAnak

Aplikasi Android *parental control* (pendamping orang tua) berbasis **Kotlin** dan **Jetpack Compose (Material 3)** untuk memantau dan membimbing kebiasaan digital anak secara aman, transparan, dan *real-time*.

Satu aplikasi mendukung dua mode perangkat — **Mode Orang Tua** dan **Mode Anak** — yang terhubung melalui kode *pairing* keluarga 6 karakter dan dilindungi PIN.

---

## Author

- **Nama:** Ariel
- **Instagram:** [@zmrlvz_](https://instagram.com/zmrlvz_)
- **TikTok:** [@ariel.gh](https://www.tiktok.com/@ariel.gh)

---

## Fitur Utama

1. **Pemantauan Layar Berizin** — Orang tua dapat melihat tampilan layar perangkat anak secara langsung setelah izin berbagi layar (`MediaProjection`) diaktifkan secara transparan di HP anak.
2. **Batas Waktu Harian & Bonus Cepat** — Atur kuota layar harian anak, pantau pemakaian melalui ring kuota, jeda perangkat seketika, atau tambahkan bonus waktu +15 menit.
3. **Jadwal Belajar, Tidur & Akhir Pekan** — Aktifkan jam belajar dan jam tidur otomatis serta atur batas waktu berbeda untuk hari sekolah (Senin–Jumat) dan akhir pekan (Sabtu–Minggu).
4. **Persetujuan Instal APK** — Mendeteksi upaya pemasangan aplikasi/APK baru di perangkat anak melalui `AccessibilityService` sehingga harus mendapat persetujuan orang tua terlebih dahulu.
5. **Misi & Hadiah Waktu (*Task-to-Earn*)** — Orang tua dapat membuat misi harian (seperti merapikan kamar atau mengerjakan PR) yang otomatis memberi hadiah menit tambahan saat disetujui.
6. **Batas & Blokir per Aplikasi** — Atur batas durasi harian atau blokir penuh aplikasi tertentu berdasarkan kategori (Game, Sosial, Video, Edukasi, Lainnya).
7. **Filter Konten & Kata Kunci Aman** — Kelola daftar kata kunci atau domain yang diblokir untuk membantu melindungi anak dari konten yang tidak sesuai usia.
8. **GPS, Zona Aman & Riwayat Perjalanan** — Pantau lokasi terakhir anak, buat zona aman (Rumah/Sekolah) dengan peringatan otomatis saat keluar zona, serta lihat linimasa perpindahan lokasi.
9. **Tombol Darurat SOS** — Anak dapat mengirim sinyal darurat instan beserta koordinat GPS terakhir ke dashboard orang tua.
10. **Pesan Pengingat Cepat** — Kirim pesan pengingat singkat dari HP orang tua yang tampil mencolok di layar anak dengan tombol konfirmasi **Sudah Dibaca**.
11. **Dering Pencari HP (*Find Device*)** — Bunyikan alarm dan getaran pada perangkat anak dari jarak jauh agar ponsel mudah ditemukan saat terselip.
12. **Peringatan Baterai & Anti-Bypass Izin** — Mengirim peringatan otomatis ketika baterai anak tersisa ≤ 15% atau jika ada izin perlindungan yang tiba-tiba dimatikan.
13. **Anti-Uninstall & PIN Orang Tua** — Dilengkapi *Device Admin* dan PIN terenkripsi (salted SHA-256) agar pengaturan tidak dapat diubah atau dihapus tanpa izin orang tua.
14. **Laporan 7 Hari & Ekspor PDF / Teks** — Grafik pemakaian layar 7 hari terakhir serta fitur berbagi ringkasan mingguan dalam format PDF atau teks melalui `FileProvider`.

---

## Teknologi

- **Bahasa & UI:** Kotlin, Jetpack Compose, Material Design 3
- **Arsitektur:** MVVM (`ViewModel`, `StateFlow`, `collectAsStateWithLifecycle`)
- **Backend & Sinkronisasi:** Firebase Authentication (Google Sign-In via Jetpack Credential Manager) & Cloud Firestore
- **Layanan Android:** `MediaProjection`, `AccessibilityService`, `DeviceAdminReceiver`, `FusedLocationProviderClient`, `UsageStatsManager`, `PdfDocument`, `FileProvider`, `DataStore Preferences`
- **Keamanan Data:** `firestore.rules` dengan validasi skema ketat, pembatasan berbasis `memberUids`, serta pengujian otomatis via `firestore.test.js`

---

## Menjalankan Proyek

1. *Clone* repository ini dan buka di **Android Studio**.
2. Siapkan proyek **Firebase** (Authentication dengan Google Sign-In & Cloud Firestore), lalu letakkan `google-services.json` di folder `app/`.
3. Daftarkan SHA-1 *debug keystore* Anda pada proyek Firebase agar Google Sign-In berfungsi.
4. *Deploy* aturan keamanan Firestore menggunakan file `firestore.rules`:
   ```bash
   firebase deploy --only firestore:rules
   ```
5. Jalankan *unit test* aturan Firestore (opsional, membutuhkan Firebase Emulator):
   ```bash
   firebase emulators:start --only firestore --project demo-no-project
   FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js
   ```
6. *Sync* Gradle dan jalankan aplikasi di perangkat Android (minSdk 24).
