# PratamaMotorJava — Commercial 3-Tier Workshop & POS Ecosystem

Ekosistem perangkat lunak manajemen bengkel otomotif dan Point-of-Sale (POS) komersial untuk **Bengkel Motor Pratama Motor**, dirancang dengan arsitektur **3-Tier Modern Java 21**, keamanan **Stateless JWT RBAC**, kontrol transaksi atomik **SQL Server Row-Level Locking**, pencetakan struk thermal **80mm + PDF export**, serta aplikasi **Owner Mobile PWA** untuk pemantauan real-time oleh pemilik (**Ananda Dewa Pratama**).

---

## 1. Ringkasan Eksekutif & Studi Kasus Migrasi

Sistem operasional bengkel sebelumnya berjalan sebagai aplikasi **VB.NET Monolith Desktop** yang menghubungkan client kasir langsung ke database melalui string koneksi lokal. Model lama menyulitkan kontrol akses terpusat, tidak mendukung akses mobile untuk owner secara aman, serta rentan terhadap anomali pembaruan stok saat transaksi bersamaan.

**PratamaMotorJava** memodernisasi sistem tersebut menjadi ekosistem **3-Tier Terdistribusi** tanpa membuang data historis dan skema inti di database SQL Server **`db_pratama_motor`**:

| Aspek Arsitektur | Sistem Lama (VB.NET Monolith) | Sistem Baru (PratamaMotorJava 3-Tier) |
| :--- | :--- | :--- |
| **Runtime & Bahasa** | .NET Framework Windows-only | **Java 21 LTS** (`backend-api` + `desktop-client`) & Web Standards PWA |
| **Topologi Akses DB** | Direct Client-to-DB (Kredensial tersebar di tiap PC) | **Terpusat di REST API** (`NamedParameterJdbcTemplate` + HikariCP) |
| **Otentikasi & Otorisasi** | State UI lokal | **Stateless JWT** (HMAC-SHA384) & RBAC (`ADMIN`, `SERVICE_ADVISOR`, `CASHIER`) |
| **Integritas Stok Part** | Query update standar | **`WITH (UPDLOCK, ROWLOCK)`** di SQL Server dalam batas `@Transactional` |
| **Alur Kasir Bengkel** | Layar SPK & Kasir terpisah | **Kasir & Servis Terpusat** (`[JASA]` + `[PART]` satu transaksi atomik) |
| **Audit Harga Beli (HPP)** | Perubahan manual tanpa jejak | **`tr_stock_inbound` + `tr_hpp_price_history`** + Owner Verification (`PATCH`) |
| **Pemantauan Pemilik** | Harus cek PC bengkel langsung | **Owner Mobile PWA** real-time via LAN / Cloudflare Tunnel |

---

## 2. Arsitektur Sistem & Tech Stack

### Arsitektur 3-Tier & Alur Deployment Produksi

```mermaid
flowchart LR
    subgraph Clients["Presentation Tier (Clients)"]
        DC["Desktop Workshop Client\nJavaFX 21 + Bento UI\n(PratamaMotorApp.exe)"]
        PWA["Owner Mobile PWA\nHTML5 / CSS3 / Vanilla JS\n(Lucide SVG + Service Worker)"]
        PRN["Printer Thermal 80mm / PDF\n(JavaFX PrinterJob + 80mm PDF)"]
    end

    subgraph SecurityEdge["Edge & Transport"]
        LAN["LAN Bengkel (HTTP)"]
        CFT["Cloudflare Tunnel (HTTPS)"]
    end

    subgraph BackendTier["Application Tier (Windows Service / Executable JAR)"]
        API["Spring Boot 3.4.2 REST API\nJava 21 • JWT RBAC • OpenAPI"]
        SVC["ACID Service Layer\n@Transactional • Audit HPP"]
    end

    subgraph DataTier["Data Tier"]
        DB["SQL Server\ndb_pratama_motor\nWITH (UPDLOCK, ROWLOCK)"]
    end

    DC -->|REST + JWT| LAN --> API
    DC --> PRN
    PWA -->|HTTPS + JWT| CFT --> API
    API --> SVC --> DB
```

### Rincian Modul & Tech Stack

| Modul | Teknologi Utama | Tanggung Jawab |
| :--- | :--- | :--- |
| **`backend-api/`** | Java 21, Spring Boot 3.4.2, Spring Security (JWT), Spring Data JDBC (`NamedParameterJdbcTemplate`), HikariCP, `mssql-jdbc`, Springdoc OpenAPI 3 | REST API terpusat, validasi RBAC, logika komisi mekanik, kalkulasi HPP & laba kotor, tutup shift kasir, serta audit mutasi stok & harga beli. |
| **`desktop-client/`** | Java 21, JavaFX 21, Jackson, CSS Bento Theme, Vector `LucideIcons`, `ThermalReceiptService`, `jpackage` | Aplikasi operasional kasir & SA dengan navigasi T-Code (`DB01`, `HR01`, `POS01`, `FIN01`, `INB01`, `MST01`, `RPT01`), cetak struk thermal 80mm (`226.77pt`), dan ekspor nota PDF. |
| **`owner-mobile-web/`** | Mobile-First PWA (HTML5, CSS3, Vanilla ES6, Service Worker, Lucide Inline SVG Icons) | Dashboard eksekutif smartphone untuk Owner (`ADMIN`): omzet hari ini, laba kotor bersih, transaksi kasir & servis, alert HPP, komisi mekanik, dan stok kritis. |

### Model Deployment Produksi

1. **Backend Executable JAR sebagai Windows Service:** `backend-api` dibungkus melalui `mvn clean package` menjadi executable JAR (`backend-api-1.0.0.jar`) dan dijalankan sebagai Windows Service (mis. via NSSM / Task Scheduler) menggunakan konfigurasi eksternal (`DB_URL`, `JWT_SECRET`, `CORS_ALLOWED_ORIGINS`).
2. **Desktop Standalone Installer (`PratamaMotorApp.exe`):** `desktop-client` dipaketkan dengan `jpackage` (JDK 21) sehingga membawa runtime Java terbundel untuk PC kasir tanpa instalasi Java terpisah.
3. **Akses Mobile Owner Aman via Cloudflare Tunnel:** `owner-mobile-web` dan endpoint API diekspos ke smartphone pemilik melalui **Cloudflare Tunnel (`*.trycloudflare.com` atau custom domain HTTPS)** tanpa perlu membuka *port forwarding* pada router bengkel, dilindungi pembatasan CORS origin terpercaya.

---

## 3. Keunggulan Teknis & Keamanan Data

### A. Pessimistic Row-Level Locking (`WITH (UPDLOCK, ROWLOCK)`)
Pada kondisi kasir sibuk atau multi-terminal yang memproses sparepart yang sama secara bersamaan, pemotongan stok wajib bersifat serial per baris agar tidak terjadi *overselling* atau *lost update*. Repository `SparepartRepository` mengunci baris sparepart target di SQL Server dalam satu batas `@Transactional`:

```sql
SELECT part_id, sku, part_name, purchase_price, selling_price, stock_qty, min_stock_qty
FROM dbo.ms_spareparts WITH (UPDLOCK, ROWLOCK)
WHERE part_id = :partId AND is_active = 1
```

Jika stok tidak mencukupi (`stock_qty < qty`), transaksi langsung di-*rollback* atomik sehingga catatan invoice, item transaksi, mutasi stok (`tr_stock_movements`), dan komisi mekanik tetap konsisten 100%.

### B. Stateless JWT RBAC & Hardened Production Config
- **Stateless Session (`SessionCreationPolicy.STATELESS`):** Setiap request API diverifikasi melalui `JwtAuthFilter` sebelum menyentuh controller.
- **Role-Based Access Control (RBAC):** Pembatasan endpoint ketat per peran (`ADMIN`, `SERVICE_ADVISOR`, `CASHIER`) dengan respon JSON terstruktur `401 Unauthorized` dan `403 Forbidden`.
- **Zero Default Security Password Warning:** `UserDetailsServiceAutoConfiguration` dikecualikan pada `PratamaMotorApiApplication` karena otentikasi murni berbasis JWT + tabel `dbo.ms_users`.
- **Eksternalisasi Kredensial & CORS Terbatas:** `application.yml` menggunakan placeholder environment variable (`${DB_URL}`, `${JWT_SECRET}`, `${CORS_ALLOWED_ORIGINS}`) dan `CorsConfig` menolak pola wildcard terbuka `*` di konfigurasi produksi.

### C. HPP Price Change Audit Trail (`tr_stock_inbound` & `tr_hpp_price_history`)
Setiap penerimaan barang masuk melalui modul **Barang Masuk (Restock)** mencatat `old_hpp` dan `new_hpp`. Apabila harga modal supplier berubah, sistem otomatis menulis log ke `dbo.tr_hpp_price_history` lengkap dengan selisih nominal, persentase kenaikan/penurunan, catatan supplier, dan user pengubah. Owner (`ADMIN`) menerima alert real-time di **Desktop Dashboard** maupun **Owner Mobile PWA** dan dapat menekan **"Tandai Sudah Dicek"** (`PATCH /api/v1/hpp-history/{id}/acknowledge`).

---

## 4. Galeri Antarmuka (UI/UX Showcase)

> Desain antarmuka mengadopsi tata letak **Bento UI** yang bersih, tipografi modern, ikon vektor **Lucide SVG**, dan palet warna korporat terstandar (`#1B365D`, `#005A9C`, `#60C1E5`, `#A0E0EF`).

### Desktop Workshop & POS Client (`desktop-client/`)

| Login Desktop | Beranda Bento UI (`DB01`) |
| :---: | :---: |
| ![Login Desktop](docs/screenshots/login.png) | ![Beranda Bento UI](docs/screenshots/beranda.png) |
| Layar otentikasi JWT RBAC untuk Owner, Service Advisor, dan Kasir. | Ringkasan omzet, laba kotor, kehadiran mekanik, grafik mingguan, & peringatan stok minimum. |

| Kasir & Servis Terpusat (`POS01`) | Barang Masuk & Audit HPP (`INB01`) |
| :---: | :---: |
| ![Kasir POS](docs/screenshots/kasir-pos.png) | ![Barang Masuk & Stok](docs/screenshots/barang-masuk-stok.png) |
| Input cepat `[JASA]` + `[PART]` dengan barcode `F2`, checkout `F12`, cetak thermal 80mm & PDF. | Penerimaan restock sparepart dan jejak audit perubahan HPP otomatis. |

| Master Data Tersentralisasi (`MST01`) | Laporan Keuangan (`RPT01`) |
| :---: | :---: |
| ![Master Data](docs/screenshots/master-data.png) | ![Laporan Keuangan](docs/screenshots/laporan-keuangan.png) |
| Pengelolaan terpusat Katalog Sparepart, Jasa Servis, Mekanik, Pengguna & Kategori. | Rekapitulasi omzet, HPP sparepart, komisi mekanik, dan laba kotor bersih per periode. |

### Owner Mobile PWA (`owner-mobile-web/` — Ananda Dewa Pratama)

| Ringkasan Dashboard PWA | Alert Perubahan HPP |
| :---: | :---: |
| ![Dashboard PWA](docs/screenshots/dashboard-pwa.png) | ![Alert HPP PWA](docs/screenshots/alert-hpp-pwa.png) |
| Pemantauan real-time omzet, laba kotor bersih, piutang tempo, & transaksi hari ini. | Notifikasi perubahan harga modal supplier beserta aksi verifikasi **"Tandai Sudah Dicek"**. |

| Komisi Mekanik PWA | Peringatan Stok Kritis PWA |
| :---: | :---: |
| ![Komisi Mekanik PWA](docs/screenshots/komisi-mekanik-pwa.png) | ![Stok Kritis PWA](docs/screenshots/stok-kritis-pwa.png) |
| Akumulasi komisi mekanik otomatis per periode dari transaksi jasa servis. | Daftar sparepart di bawah batas stok minimum lengkap dengan lokasi rak penyimpanan. |

---

## 5. Panduan Instalasi & Menjalankan Lokal

### Prasyarat
- **JDK 21 LTS** (`JAVA_HOME` mengarah ke JDK 21)
- **Apache Maven 3.9+** (`mvn -version`)
- **Microsoft SQL Server** (`localhost:1433`) dengan database **`db_pratama_motor`**

### Langkah 1: Konfigurasi Environment (Opsional untuk Produksi)
Template konfigurasi produksi tersedia di [`backend-api/src/main/resources/application.yml.example`](backend-api/src/main/resources/application.yml.example). Untuk pengembangan lokal, `application.yml` sudah memiliki nilai fallback Windows Authentication (`integratedSecurity=true`) dengan native DLL yang tersedia di `backend-api/lib/native/`.

Jika ingin menggunakan SQL Server Authentication via environment variables (PowerShell):
```powershell
$env:DB_URL = "jdbc:sqlserver://localhost:1433;databaseName=db_pratama_motor;encrypt=true;trustServerCertificate=true"
$env:DB_USERNAME = "sa"
$env:DB_PASSWORD = "PasswordAnda"
$env:JWT_SECRET = "GantiDenganSecretProduksiMinimal32KarakterAcak!"
```

### Langkah 2: Build & Jalankan Backend API (`backend-api/`)
```powershell
mvn -f backend-api/pom.xml clean package -DskipTests
mvn -f backend-api/pom.xml spring-boot:run
```
- **API Base URL:** `http://localhost:8080/api/v1`
- **Swagger OpenAPI UI:** `http://localhost:8080/swagger-ui.html`

### Langkah 3: Kompilasi & Jalankan Desktop Client (`desktop-client/`)
```powershell
mvn -f desktop-client/pom.xml clean compile
mvn -f desktop-client/pom.xml javafx:run
```
- **Pintasan Cepat:** `Ctrl + T` (T-Code Bar), `F2` (Scan Barcode), `F12` (Bayar & Cetak Struk).
- **Ekspor Nota PDF:** Tersimpan otomatis di `%USERPROFILE%\Documents\PratamaMotor_Receipts\`.
- **Build Standalone Windows `.exe`:** Jalankan `desktop-client\build-windows-exe.bat` untuk menghasilkan `PratamaMotorApp.exe`.

### Langkah 4: Jalankan Owner Mobile PWA (`owner-mobile-web/`)
```powershell
& "$env:JAVA_HOME\bin\jwebserver.exe" -b 0.0.0.0 -p 3000 -d "$PWD\owner-mobile-web"
```
Buka `http://localhost:3000` (atau IP LAN / URL Cloudflare Tunnel) di browser smartphone dan login menggunakan akun Owner (`ADMIN`).

---

## 6. Lisensi & Hak Cipta

**Copyright © 2026 Alfino Firmansyah. All Rights Reserved.**

Repositori ini bersifat **Proprietary & Confidential — Portfolio & Technical Evaluation Only**. Izin diberikan terbatas untuk peninjauan teknis dan evaluasi rekrutmen; penyalinan, modifikasi, deployment komersial/pribadi, redistribusi, atau penggunaan produksi dilarang tanpa izin tertulis dari pemegang hak cipta. Lihat detail lengkap pada berkas [`LICENSE`](LICENSE).
