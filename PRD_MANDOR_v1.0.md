# PRODUCT REQUIREMENTS DOCUMENT (PRD)

# MANDOR -- Manajemen Absensi, Gaji, dan Tunjangan BBM

  Informasi          Detail
  ------------------ -------------------------------------------
  Nama produk        MANDOR
  Dokumen            Product Requirements Document
  Versi              1.0
  Tanggal            17 Desember 2026
  Platform           Android
  Bahasa aplikasi    Indonesia
  Mode operasional   Offline / lokal pada satu HP
  Target pengguna    Satu mandor per perangkat
  Status             Baseline kebutuhan untuk pengembangan MVP

------------------------------------------------------------------------

## 1. Ringkasan Produk

MANDOR adalah aplikasi Android untuk membantu satu mandor mengelola data
pekerja, absensi harian, riwayat perubahan gaji, transaksi tunjangan
BBM, serta rekap biaya tenaga kerja.

Aplikasi berjalan secara mandiri di satu perangkat Android. Seluruh data
disimpan di perangkat menggunakan SQLite melalui Room. Aplikasi tidak
membutuhkan koneksi internet, backend, server, cloud database, atau
sinkronisasi antarperangkat.

MANDOR tidak mengelola nama proyek maupun lokasi kerja. Jika pekerja
berpindah proyek atau lokasi beberapa kali dalam satu hari, pekerja
tetap dihitung hadir satu hari penuh dan hanya memiliki satu catatan
absensi pada tanggal tersebut.

## 2. Latar Belakang dan Masalah

Pengelolaan tenaga kerja secara manual dapat menimbulkan masalah
berikut:

1.  Absensi harian sulit direkap secara cepat.
2.  Perhitungan gaji membutuhkan pencocokan data kehadiran.
3.  Gaji pekerja dapat naik sewaktu-waktu.
4.  Perubahan gaji dapat menyebabkan perhitungan periode sebelumnya
    keliru apabila riwayat gaji tidak disimpan.
5.  Pekerja dapat berpindah lokasi atau proyek dalam satu hari.
6.  Transaksi BBM perlu dicatat dan direkap secara terpisah dari gaji.
7.  Mandor membutuhkan laporan yang mudah dibagikan melalui WhatsApp.

MANDOR menyediakan pencatatan terpusat pada satu HP agar pekerjaan
administrasi tersebut lebih sederhana dan konsisten.

## 3. Tujuan Produk

-   Menyediakan master data pekerja.
-   Memudahkan pencatatan absensi harian seluruh pekerja.
-   Menyimpan riwayat perubahan gaji dan tanggal efektifnya.
-   Menghitung gaji berdasarkan hari hadir dan gaji yang berlaku.
-   Memastikan kenaikan gaji tidak mengubah nilai hari kerja sebelumnya.
-   Mencatat transaksi BBM dalam jumlah transaksi yang tidak dibatasi
    per hari.
-   Menyediakan rekap gaji dan BBM berdasarkan periode.
-   Memungkinkan laporan dibagikan melalui WhatsApp atau aplikasi
    berbagi Android.
-   Menjaga aplikasi tetap dapat digunakan tanpa internet.

## 4. Target Pengguna dan Hak Akses

### 4.1 Pengguna utama: Mandor

Satu perangkat digunakan oleh satu mandor. Mandor dapat:

-   Mengelola data pekerja.
-   Mencatat dan mengoreksi absensi.
-   Mengubah gaji pekerja.
-   Melihat riwayat gaji.
-   Mencatat transaksi BBM.
-   Melihat rekap dan laporan.
-   Melakukan backup dan restore data.

### 4.2 Batasan multi-user

-   MVP tidak menyediakan multi-user atau pergantian akun mandor.
-   Tidak ada sinkronisasi data antara HP mandor yang berbeda.
-   Data yang ada di satu HP tidak otomatis tersedia di HP lain.
-   Jika aplikasi perlu dipindahkan ke perangkat lain, data dipindahkan
    melalui backup dan restore.

Login lokal tidak wajib untuk MVP karena perangkat hanya digunakan oleh
satu mandor. Jika ditambahkan, login hanya menjadi pengunci lokal
perangkat, bukan autentikasi server.

## 5. Ruang Lingkup

### 5.1 Termasuk dalam MVP

1.  Dashboard.
2.  Master data pekerja.
3.  Riwayat perubahan gaji.
4.  Absensi harian.
5.  Perhitungan gaji.
6.  Transaksi tunjangan BBM.
7.  Rekap gaji dan BBM.
8.  Laporan absensi.
9.  Berbagi laporan melalui Android Share Intent.
10. Backup dan restore lokal.
11. Pengaturan aplikasi.

### 5.2 Tidak termasuk dalam MVP

-   Backend Go.
-   PostgreSQL atau database server.
-   Cloud storage.
-   Sinkronisasi otomatis maupun manual antarperangkat.
-   Pengelolaan proyek atau nama lokasi proyek.
-   GPS tracking.
-   Absensi biometrik atau pengenalan wajah.
-   Transfer gaji atau pembayaran bank otomatis.
-   Integrasi akuntansi atau ERP.
-   Perhitungan pajak payroll.
-   Portal web.
-   Pengelolaan shift, kecuali ditambahkan pada versi berikutnya.

## 6. Aturan Bisnis

### BR-001 -- Satu pekerja, satu absensi per tanggal

Setiap pekerja hanya boleh memiliki satu catatan absensi untuk satu
tanggal kalender.

Sistem harus mencegah duplikasi dengan constraint unik pada kombinasi
pekerja dan tanggal absensi.

### BR-002 -- Perpindahan proyek atau lokasi

-   Aplikasi tidak mencatat nama proyek atau lokasi.
-   Pekerja dapat berpindah lokasi beberapa kali dalam satu hari.
-   Perpindahan lokasi tidak membuat absensi baru.
-   Perpindahan lokasi tidak menambah jumlah hari kerja.
-   Jika status pekerja HADIR, pekerja dihitung satu hari kerja penuh.

### BR-003 -- Status absensi dan pembayaran

  Status   Kode internal           Nilai gaji
  -------- --------------- ------------------
  HADIR    PRESENT           100% gaji harian
  SAKIT    SICK                           Rp0
  IZIN     PERMIT                         Rp0
  ALPHA    ABSENT                         Rp0
  LIBUR    HOLIDAY                        Rp0

Hanya status HADIR yang menghasilkan pembayaran gaji harian.

### BR-004 -- Kenaikan gaji

-   Gaji dapat dinaikkan sewaktu-waktu.
-   Setiap perubahan gaji harus memiliki tanggal efektif.
-   Gaji baru berlaku mulai tanggal efektif yang ditentukan.
-   Hari kerja sebelum tanggal efektif tetap menggunakan gaji lama.
-   Hari kerja pada dan setelah tanggal efektif menggunakan gaji baru.
-   Kenaikan gaji tidak menghitung ulang atau mengubah nilai absensi
    terdahulu.
-   Sistem menyimpan riwayat gaji dan nominal gaji yang digunakan pada
    setiap absensi.

**Contoh:**

  Periode             Hari HADIR   Gaji per hari             Total
  ----------------- ------------ --------------- -----------------
  1--10 Desember              10       Rp100.000       Rp1.000.000
  11--17 Desember              5       Rp125.000         Rp625.000
  **Total**               **15**                   **Rp1.625.000**

Contoh tersebut mengasumsikan tanggal efektif kenaikan adalah 11
Desember. Hari SAKIT, IZIN, ALPHA, dan LIBUR tidak masuk hitungan hari
dibayar.

Jika tanggal efektif perubahan gaji diatur mundur ke tanggal yang sudah
memiliki absensi, sistem harus meminta konfirmasi dan menjalankan proses
koreksi yang tercatat. Sistem tidak boleh diam-diam mengubah rekap lama.

### BR-005 -- Transaksi BBM

-   BBM dicatat sebagai transaksi terpisah dari gaji.
-   Satu pekerja dapat memiliki lebih dari satu transaksi BBM pada
    tanggal yang sama.
-   Tidak ada batas jumlah transaksi BBM per hari.
-   Setiap transaksi memiliki tanggal, pekerja, nominal, dan keterangan
    opsional.
-   Total BBM ditampilkan terpisah dari total gaji.

### BR-006 -- Pembayaran

MANDOR hanya menghasilkan rekap kewajiban gaji dan biaya BBM. Pembayaran
dilakukan secara manual di luar aplikasi. MVP tidak mencatat transfer
atau status pembayaran.

### BR-007 -- Data pekerja tidak aktif

Pekerja yang dinonaktifkan tidak ditampilkan sebagai pilihan default
pada absensi baru. Riwayat absensi, riwayat gaji, dan transaksi BBM
pekerja tersebut tetap tersimpan.

## 7. Kebutuhan Fungsional

### FR-001 -- Dashboard

Dashboard menampilkan ringkasan pada tanggal yang dipilih atau tanggal
hari ini:

-   Total pekerja aktif.
-   Jumlah HADIR.
-   Jumlah SAKIT.
-   Jumlah IZIN.
-   Jumlah ALPHA.
-   Jumlah LIBUR.
-   Estimasi total gaji hari tersebut.
-   Total transaksi BBM hari tersebut.

Dashboard menyediakan akses cepat ke Absensi, Data Pekerja, BBM, dan
Rekap.

### FR-002 -- Master Data Pekerja

Pengguna dapat menambah, melihat, mengubah, mencari, dan menonaktifkan
pekerja.

  Field               Wajib   Keterangan
  ------------------- ------- --------------------------
  Kode pekerja        Ya      Dibuat otomatis dan unik
  Nama                Ya      Nama pekerja
  Alamat              Tidak   Alamat pekerja
  Nomor HP            Tidak   Nomor kontak
  Tanggal bergabung   Tidak   Tanggal mulai bekerja
  Status aktif        Ya      Aktif / Tidak Aktif
  Catatan             Tidak   Informasi tambahan

Gaji harian dikelola melalui modul Riwayat Gaji agar setiap perubahan
tercatat.

### FR-003 -- Riwayat Gaji

Pengguna dapat menambahkan perubahan gaji untuk pekerja.

Data riwayat gaji:

-   ID riwayat.
-   Pekerja.
-   Nominal gaji harian.
-   Tanggal efektif.
-   Waktu pencatatan.
-   Catatan perubahan (opsional).

Ketentuan: - Nominal harus lebih besar dari atau sama dengan nol; nilai
nol hanya digunakan jika memang diizinkan sebagai konfigurasi bisnis. -
Tanggal efektif wajib diisi. - Riwayat ditampilkan berurutan berdasarkan
tanggal efektif. - Sistem mengambil riwayat dengan tanggal efektif
paling akhir yang tidak melewati tanggal absensi. - Riwayat yang telah
digunakan transaksi tidak dihapus permanen. - Perubahan retroaktif
memerlukan konfirmasi dan pencatatan koreksi.

### FR-004 -- Absensi Harian

Pengguna dapat memilih tanggal dan mengisi status semua pekerja aktif
dalam satu layar.

Fitur: - Menampilkan daftar pekerja aktif. - Mengisi status setiap
pekerja. - Menyimpan absensi per pekerja. - Mengubah absensi yang sudah
tersimpan dengan pencatatan waktu perubahan. - Mencari pekerja
berdasarkan nama atau kode. - Menampilkan ringkasan jumlah setiap
status. - Mencegah absensi ganda pada tanggal yang sama.

Pada saat absensi HADIR disimpan, sistem mengambil gaji yang berlaku
pada tanggal absensi dan menyimpannya sebagai snapshot nominal gaji
harian.

Untuk status selain HADIR, nominal gaji yang dibayarkan adalah nol.
Sistem tetap dapat menyimpan referensi gaji yang berlaku untuk kebutuhan
audit, tetapi nilai pembayaran harus nol.

### FR-005 -- Perhitungan Gaji

Formula dasar:

**Gaji pekerja dalam periode = jumlah nominal gaji snapshot dari seluruh
absensi HADIR dalam periode.**

Secara konseptual:

`Total Gaji = SUM(daily_salary_snapshot untuk absensi berstatus PRESENT)`

Status SICK, PERMIT, ABSENT, dan HOLIDAY menghasilkan nol.

Sistem menyediakan: - Total gaji per pekerja. - Total gaji seluruh
pekerja. - Jumlah hari dibayar. - Rekap per hari, minggu, bulan, dan
rentang tanggal. - Rincian tanggal dan gaji yang membentuk total.

Rekap harus menghitung berdasarkan tanggal absensi, bukan tanggal data
dibuat atau tanggal gaji terakhir diubah.

### FR-006 -- Transaksi Tunjangan BBM

Pengguna dapat menambahkan transaksi BBM kapan saja.

  Field               Wajib   Keterangan
  ------------------- ------- ---------------------
  ID transaksi        Ya      Dibuat otomatis
  Tanggal transaksi   Ya      Tanggal transaksi
  Pekerja             Ya      Pekerja penerima
  Nominal             Ya      Nilai rupiah
  Keterangan          Tidak   Tujuan atau catatan
  Waktu input         Ya      Dibuat otomatis

Fitur: - Tambah transaksi. - Lihat daftar transaksi. - Ubah transaksi. -
Hapus atau batalkan transaksi dengan konfirmasi. - Filter berdasarkan
pekerja dan periode. - Hitung total BBM per pekerja dan seluruh pekerja.

### FR-007 -- Rekap dan Laporan

Filter laporan: - Harian. - Mingguan. - Bulanan. - Rentang tanggal. -
Per pekerja. - Seluruh pekerja.

Kolom rekap minimal: - Kode pekerja. - Nama pekerja. - Jumlah HADIR. -
Jumlah SAKIT. - Jumlah IZIN. - Jumlah ALPHA. - Jumlah LIBUR. - Total
gaji. - Total BBM. - Total biaya.

**Total biaya = Total gaji + Total BBM.**

Gaji dan BBM harus tetap ditampilkan sebagai komponen terpisah.

### FR-008 -- Berbagi Laporan

Pengguna dapat membagikan laporan melalui Android Share Intent.

Jenis laporan: - Absensi satu pekerja. - Absensi seluruh pekerja. -
Rekap gaji satu pekerja. - Rekap gaji seluruh pekerja. - Rekap BBM. -
Ringkasan total biaya.

Contoh format:

``` text
REKAP GAJI PEKERJA
Periode: 01–07 Desember 2026

Nama: Budi
Hari Hadir: 5 hari
Total Gaji: Rp500.000
Total BBM: Rp50.000

Total Biaya: Rp550.000
```

Aplikasi menampilkan pilihan aplikasi berbagi yang tersedia. WhatsApp
dapat dipilih jika terpasang pada perangkat.

### FR-009 -- Backup dan Restore

Karena data hanya disimpan pada HP, backup merupakan fitur penting.

Kebutuhan: - Membuat backup seluruh data. - Memilih lokasi penyimpanan
file melalui Android Storage Access Framework. - Memulihkan data dari
file backup. - Memvalidasi format dan versi backup sebelum restore. -
Meminta konfirmasi sebelum data perangkat ditimpa. - Menampilkan hasil
backup atau restore. - Menyertakan data pekerja, riwayat gaji, absensi,
BBM, dan pengaturan.

Backup tidak boleh hanya berupa ekspor sebagian tabel. Proses restore
harus menjaga relasi dan integritas data.

### FR-010 -- Pengaturan

Pengaturan minimal: - Format tanggal. - Format mata uang Rupiah. -
Pengaturan awal minggu untuk laporan. - Informasi versi aplikasi. -
Backup dan restore.

Zona waktu aplikasi: Asia/Jakarta.

## 8. Kebutuhan Non-Fungsional

### NFR-001 -- Operasional Offline

Seluruh fungsi inti harus berjalan tanpa koneksi internet. Aplikasi
tidak boleh bergantung pada API eksternal untuk absensi, penggajian,
BBM, atau laporan.

### NFR-002 -- Performa

-   Navigasi dan input data harus responsif.
-   Pencarian pekerja harus tetap nyaman pada jumlah data yang besar.
-   Rekap harus dapat dihitung dari database tanpa memuat seluruh data
    transaksi ke memori sekaligus.
-   Operasi tulis penting harus menggunakan transaksi database.

### NFR-003 -- Keamanan dan Privasi

-   Data tidak dikirim ke server.
-   Password atau PIN lokal, jika diterapkan, tidak disimpan dalam
    bentuk teks biasa.
-   Backup perlu diperlakukan sebagai data sensitif.
-   Akses file backup mengikuti izin dan mekanisme penyimpanan Android.
-   Aplikasi menyediakan konfirmasi untuk tindakan yang berisiko
    menghilangkan data.

### NFR-004 -- Integritas Data

-   Foreign key diaktifkan.
-   Constraint unik mencegah absensi ganda.
-   Nominal uang menggunakan tipe numerik yang aman untuk nilai mata
    uang, bukan floating point.
-   Penghapusan data master yang sudah memiliki transaksi dilakukan
    dengan penonaktifan, bukan penghapusan permanen.
-   Perubahan penting dapat ditelusuri melalui audit log.

### NFR-005 -- Kompatibilitas

-   Platform: Android.
-   Bahasa UI: Indonesia.
-   Mata uang: IDR.
-   Zona waktu: Asia/Jakarta.
-   Layout menyesuaikan ukuran layar HP Android.

## 9. Rancangan Menu dan Navigasi

1.  **Dashboard** -- ringkasan operasional.
2.  **Data Pekerja** -- master pekerja dan status aktif.
3.  **Absensi** -- input dan riwayat absensi.
4.  **Riwayat Gaji** -- daftar perubahan gaji per pekerja.
5.  **BBM** -- input dan riwayat transaksi BBM.
6.  **Rekap Gaji** -- perhitungan gaji berdasarkan periode.
7.  **Laporan** -- laporan absensi, gaji, dan BBM.
8.  **Backup & Restore** -- pencadangan dan pemulihan.
9.  **Pengaturan** -- preferensi aplikasi.

## 10. Rancangan Data Konseptual

Database lokal menggunakan SQLite dengan Room.

### 10.1 `employees`

Menyimpan master pekerja.

-   `id` -- primary key.
-   `employee_code` -- kode unik.
-   `name`.
-   `address`.
-   `phone`.
-   `join_date`.
-   `is_active`.
-   `notes`.
-   `created_at`.
-   `updated_at`.

### 10.2 `employee_salary_history`

Menyimpan riwayat gaji.

-   `id` -- primary key.
-   `employee_id` -- foreign key ke employees.
-   `daily_salary` -- nominal gaji harian.
-   `effective_date` -- tanggal mulai berlaku.
-   `created_at`.
-   `notes`.

Indeks diperlukan pada `employee_id` dan `effective_date`.

### 10.3 `attendances`

Menyimpan absensi harian.

-   `id` -- primary key.
-   `employee_id` -- foreign key ke employees.
-   `attendance_date`.
-   `status`.
-   `daily_salary_snapshot`.
-   `notes`.
-   `created_at`.
-   `updated_at`.

Constraint: - `UNIQUE(employee_id, attendance_date)`.

### 10.4 `fuel_transactions`

Menyimpan transaksi BBM.

-   `id` -- primary key.
-   `employee_id` -- foreign key ke employees.
-   `transaction_date`.
-   `amount`.
-   `description`.
-   `created_at`.
-   `updated_at`.

Tidak boleh ada constraint unik pada pekerja dan tanggal karena
transaksi BBM dapat lebih dari satu kali sehari.

### 10.5 `audit_logs`

Menyimpan riwayat perubahan penting.

-   `id`.
-   `entity_type`.
-   `entity_id`.
-   `action`.
-   `old_value`.
-   `new_value`.
-   `created_at`.

### 10.6 `app_settings`

Menyimpan pengaturan aplikasi.

-   `id`.
-   `setting_key`.
-   `setting_value`.

### 10.7 Catatan implementasi database

-   Gunakan UUID atau ID lokal yang stabil untuk primary key.
-   Gunakan integer dalam satuan Rupiah untuk nominal IDR agar tidak
    terkena masalah presisi floating point.
-   Tanggal bisnis disimpan dalam format tanggal lokal `YYYY-MM-DD`.
-   Timestamp teknis disimpan konsisten, misalnya UTC epoch atau
    ISO-8601.
-   Aktifkan foreign key pada konfigurasi Room/SQLite.
-   Setiap migrasi database harus diuji agar data pengguna tidak hilang.

## 11. Aturan Perhitungan dan Contoh Uji

### Contoh 1 -- Status absensi

Gaji harian pekerja Rp120.000.

  Status         Hasil
  -------- -----------
  HADIR      Rp120.000
  SAKIT            Rp0
  IZIN             Rp0
  ALPHA            Rp0
  LIBUR            Rp0

### Contoh 2 -- Kenaikan gaji

-   1--10 Desember: 8 hari HADIR dengan gaji Rp100.000.
-   Mulai 11 Desember: gaji naik menjadi Rp125.000.
-   11--17 Desember: 5 hari HADIR.

Hasil: - 8 × Rp100.000 = Rp800.000. - 5 × Rp125.000 = Rp625.000. - Total
gaji = Rp1.425.000.

Hari yang berstatus selain HADIR tidak menambah jumlah hari dibayar.

### Contoh 3 -- Pekerja berpindah lokasi

Pekerja hadir dan bekerja di tiga lokasi dalam satu hari.

Hasil: - Absensi: satu catatan HADIR. - Hari dibayar: satu hari. - Gaji:
satu kali gaji harian.

### Contoh 4 -- Beberapa transaksi BBM

Pekerja menerima transaksi BBM Rp20.000, Rp15.000, dan Rp25.000 pada
tanggal yang sama.

Hasil: - Jumlah transaksi: tiga. - Total BBM: Rp60.000. - Gaji harian
tidak berubah.

## 12. Kriteria Penerimaan MVP

MVP dinyatakan memenuhi kebutuhan apabila:

1.  Pengguna dapat menambah, mengubah, mencari, dan menonaktifkan
    pekerja.
2.  Pengguna dapat membuat riwayat perubahan gaji.
3.  Gaji yang berlaku dipilih berdasarkan tanggal efektif.
4.  Kenaikan gaji tidak mengubah gaji hari kerja sebelumnya.
5.  Pengguna dapat mengisi absensi seluruh pekerja per tanggal.
6.  Sistem menolak absensi ganda untuk pekerja dan tanggal yang sama.
7.  HADIR dihitung satu hari penuh.
8.  SAKIT, IZIN, ALPHA, dan LIBUR menghasilkan gaji nol.
9.  Perpindahan lokasi tidak menghasilkan hari kerja tambahan.
10. Pengguna dapat mencatat beberapa transaksi BBM dalam satu hari.
11. Rekap gaji dan BBM ditampilkan terpisah.
12. Laporan dapat dibagikan melalui Android Share Intent.
13. Aplikasi dapat digunakan tanpa internet.
14. Backup dan restore dapat dilakukan dan diuji.
15. Data tetap tersedia setelah aplikasi ditutup dan dibuka kembali.

## 13. Tahapan Pengembangan

  Sprint   Ruang lingkup
  -------- ---------------------------------------------------
  1        Setup Android project, arsitektur, Room, navigasi
  2        Master pekerja
  3        Riwayat dan tanggal efektif gaji
  4        Absensi harian dan validasi duplikasi
  5        Perhitungan serta rekap gaji
  6        Transaksi BBM
  7        Laporan dan berbagi WhatsApp
  8        Backup, restore, pengujian, dan rilis MVP

## 14. Teknologi

  Komponen               Teknologi
  ---------------------- -------------------------------------
  Platform               Android
  Bahasa                 Kotlin
  UI                     Jetpack Compose
  Database               SQLite
  Abstraksi database     Room
  Arsitektur             MVVM
  State/UI               ViewModel dan Kotlin Flow
  Dependency Injection   Hilt (opsional sesuai kompleksitas)
  Preferensi             DataStore
  Berbagi laporan        Android Sharesheet / Intent
  IDE                    Android Studio
  Version control        Git

## 15. Risiko dan Mitigasi

  -----------------------------------------------------------------------
  Risiko                              Mitigasi
  ----------------------------------- -----------------------------------
  HP rusak atau hilang                Sediakan backup dan panduan backup
                                      berkala

  Aplikasi dihapus                    Ingatkan pengguna melakukan backup
                                      sebelum uninstall atau reset

  Salah input absensi                 Sediakan edit dengan konfirmasi dan
                                      audit

  Salah tanggal efektif gaji          Tampilkan konfirmasi sebelum
                                      menyimpan

  Perubahan gaji retroaktif           Gunakan proses koreksi yang
                                      tercatat

  Backup rusak                        Validasi file dan versi sebelum
                                      restore

  Data antar-HP berbeda               Jelaskan bahwa setiap HP memiliki
                                      database sendiri
  -----------------------------------------------------------------------

## 16. Asumsi dan Batasan

1.  Satu aplikasi digunakan oleh satu mandor pada satu HP.
2.  Tidak ada server atau sinkronisasi antarperangkat.
3.  Tidak ada pencatatan proyek maupun lokasi kerja.
4.  Satu pekerja maksimal memiliki satu absensi per tanggal.
5.  Hanya HADIR yang dibayar.
6.  SAKIT, IZIN, ALPHA, dan LIBUR tidak dibayar.
7.  Gaji berubah berdasarkan tanggal efektif.
8.  Akumulasi hari dan nilai gaji sebelumnya tetap menggunakan tarif
    yang berlaku pada saat itu.
9.  BBM merupakan komponen biaya terpisah dari gaji.
10. Pembayaran dilakukan di luar aplikasi.
11. Backup dan restore dilakukan oleh pengguna.

------------------------------------------------------------------------

## 17. Hal yang Tidak Diubah Tanpa Persetujuan

Perubahan berikut memengaruhi aturan inti dan harus mendapat persetujuan
pemilik produk:

-   Menambahkan proyek atau lokasi kerja.
-   Mengubah aturan satu absensi per pekerja per hari.
-   Mengubah status yang dibayar.
-   Mengubah mekanisme tanggal efektif gaji.
-   Menambahkan sinkronisasi antarperangkat atau server.
-   Mengubah BBM menjadi bagian dari gaji.

**Dokumen ini menjadi baseline kebutuhan produk MANDOR versi 1.0 untuk
desain UI/UX, desain database, dan implementasi MVP.**
