# Panduan Menjalankan Ekosistem **PratamaMotorJava**

Ekosistem perangkat lunak komersial **Bengkel Motor Pratama Motor** terdiri dari 3 modul terpisah:

1. **`backend-api/`** — Java 21 + Spring Boot 3.4 REST API + SQL Server (`db_pratama_motor`) + JWT RBAC + Swagger OpenAPI.
2. **`desktop-client/`** — Java 21 + JavaFX 21 Desktop Workshop & POS Client (Bento UI + cetak struk thermal 80mm + paket standalone `.exe` via `jpackage`).
3. **`owner-mobile-web/`** — Responsive Mobile-First PWA untuk pemantauan Owner (`ADMIN`) melalui smartphone.

---

## Prasyarat Lingkungan

- **JDK 21** (terpasang di `C:\Program Files\Java\jdk-21`, pastikan `JAVA_HOME` mengarah ke JDK 21).
- **Apache Maven 3.9+** (`mvn -version`).
- **SQL Server (`localhost:1433`)** dengan database **`db_pratama_motor`** aktif.
  - **Windows Authentication (`integratedSecurity=true`):** Library native `mssql-jdbc_auth-12.8.1.x64.dll` sudah disertakan di `backend-api/lib/native/` dan otomatis dimuat oleh `mvn spring-boot:run`. Jika menjalankan via JAR, sertakan `-Djava.library.path=backend-api/lib/native` (atau isi `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` untuk SQL Login).

---

## 1. Menjalankan Backend Core API (`backend-api/`)

### Konfigurasi Database & JWT (Opsional via Environment Variables)
Secara default, `backend-api/src/main/resources/application.yml` terhubung ke:
- `DB_URL`: `jdbc:sqlserver://localhost:1433;databaseName=db_pratama_motor;integratedSecurity=true;encrypt=true;trustServerCertificate=true`
- `SERVER_PORT`: `8080`
- `JWT_SECRET`: Minimal 32 karakter (disarankan override di production).

Contoh jika menggunakan SQL Login (PowerShell):
```powershell
$env:DB_URL = "jdbc:sqlserver://localhost:1433;databaseName=db_pratama_motor;encrypt=true;trustServerCertificate=true"
$env:DB_USERNAME = "sa"
$env:DB_PASSWORD = "PasswordAnda"
```

### Menjalankan API
```powershell
cd backend-api
mvn spring-boot:run
```

Atau build JAR executable:
```powershell
mvn -f backend-api/pom.xml clean package -DskipTests
java -jar backend-api/target/backend-api-1.0.0.jar
```

- **Swagger OpenAPI UI:** `http://localhost:8080/swagger-ui.html`
- **API Base Path:** `http://localhost:8080/api/v1`

---

## 2. Menjalankan & Mem-package Desktop Client (`desktop-client/`)

### A. Menjalankan Langsung dalam Mode Development
Pastikan `backend-api` sudah berjalan di `http://localhost:8080` (atau ubah `desktop-client/src/main/resources/config.properties`).
```powershell
mvn -f desktop-client/pom.xml javafx:run
```

### B. Build Standalone Windows `.exe` (`PratamaMotorApp.exe`)
Jalankan skrip `build-windows-exe.bat` (menggunakan `jpackage` JDK 21 untuk membundel JRE sehingga PC kasir/SA tidak perlu instalasi Java manual):
```cmd
cd desktop-client
build-windows-exe.bat
```
Hasil aplikasi standalone siap distribusi akan terbentuk di:
- `desktop-client\dist\PratamaMotorApp\PratamaMotorApp.exe`
- Konfigurasi server API berada di `desktop-client\dist\PratamaMotorApp\config.properties`.

### Pintasan Keyboard Desktop Client
- **`Ctrl + T`**: Fokus cepat ke T-Code bar (`DSH01`, `HR01`, `SRV01`, `POS01`, `INV01`, `FIN01`).
- **`F2`**: Fokus langsung ke input scan barcode di layar Kasir POS.
- **`F12`**: Proses checkout pembayaran di layar Kasir POS.

---

## 3. Membuka Owner Mobile Dashboard PWA (`owner-mobile-web/`) di Smartphone via Wi-Fi

1. **Cari IP Lokal PC Server** di jaringan Wi-Fi yang sama:
   ```powershell
   ipconfig
   ```
   Catat alamat IPv4 LAN, misalnya `192.168.1.25`.

2. **Jalankan Web Server Statis untuk `owner-mobile-web/`** (cukup menggunakan `jwebserver` bawaan JDK 21):
   ```powershell
   & "$env:JAVA_HOME\bin\jwebserver.exe" -b 0.0.0.0 -p 3000 -d "$PWD\owner-mobile-web"
   ```
   *(Alternatif jika menggunakan Node.js: `npx serve -l 3000 owner-mobile-web`)*

3. **Izinkan Port `8080` dan `3000` di Windows Firewall** (jika diblokir jaringan lokal).

4. **Buka di Browser Smartphone (Chrome / Safari):**
   - Kunjungi: `http://192.168.1.25:3000`
   - Pada kolom **Alamat API Bengkel**, isi: `http://192.168.1.25:8080`
   - Login menggunakan akun **Owner (`ADMIN`)**, lalu pilih **Add to Home Screen / Install App** agar tampil seperti aplikasi native.

---

## Akun Bawaan (`db_pratama_motor`)

| Role | Username | Password | Hak Akses |
| :--- | :--- | :--- | :--- |
| `ADMIN` | `admin` | `123456` | Akses penuh Desktop + Finance + Owner Mobile PWA |
| `ADMIN` | `owner` | `admin123` | Akses penuh Desktop + Finance + Owner Mobile PWA |
| `SERVICE_ADVISOR` | `advisor_rina` | `123456` | Dashboard, Absensi Mekanik, SPK Servis, Inventaris |
| `CASHIER` | `kasir_dewi` | `123456` | Dashboard, Kasir POS, Piutang Tempo, Tutup Shift |
