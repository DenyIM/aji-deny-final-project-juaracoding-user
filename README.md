# HADIR — Portal Karyawan Automation Framework (`final-project-karyawan`)

Enterprise QA Automation Framework untuk **Portal Karyawan & Mobile Mirroring HADIR** (`https://magang.dikahadir.com` & `https://api-dev.dikahadir.com/hadir-api-magang`), mencakup **304 Test Cases** (**160 Web UI Selenium** + **144 REST Assured API**) berdasarkan Single Source of Truth [docs/SIT_Scenario_Magang_Hadir.xlsx](docs/SIT_Scenario_Magang_Hadir.xlsx).

---

## ⚠️ Aturan Eksekusi Sekuensial (Wajib Dibaca)

> [!IMPORTANT]
> **DILARANG menjalankan suite `final-project-admin` dan `final-project-karyawan` secara bersamaan/paralel!**
>
> Kedua repositori berbagi lingkungan staging yang sama (`magang.dikahadir.com` & `api-dev.dikahadir.com`) serta akun uji bersama (`admin@hadir.com` / `hadirsqa1@gmail.com`). Eksekusi paralel lintas proyek dapat menyebabkan:
> - Konflik sesi login / invalidasi cookie BFF (`hadir_web_magang`)
> - Rate-limit / timeout pada server staging
> - Bentrok data Clock-In/Out & Approval antar skenario
>
> **Selalu jalankan secara bergantian/sekuensial** (tunggu satu suite selesai sebelum menjalankan suite lainnya).

---

## Arsitektur & Teknologi

- **Bahasa & Build**: Java 21, Maven 3.x
- **Web UI Automation**: Selenium WebDriver `4.52.0` (Chrome Headless + Fake Media Stream + CDP Geolocation/Permissions), Page Object Model (`src/main/java/com/juaracoding/magang/pages/user/{deny,aji}/`)
- **API Automation**: REST Assured (`BaseApiTest` + `AdminApiHelper` untuk hybrid seeding & `@AfterMethod`/`@AfterClass` cleanup)
- **Test Runner & Reporting**: TestNG `7.x` + ExtentReports 5 Dark Theme (`reports/ExtentReport.html` dengan Base64 failure screenshot & kategori `TesterDeny` / `TesterAji` / `SeleniumWebUI` / `RestAssuredAPI`)

---

## Daftar Suite TestNG (`src/test/resources/`)

| Suite XML | Cakupan | Estimasi Durasi | Perintah Eksekusi |
|---|---|---:|---|
| `testng.xml` | Master Sequential Suite (**304 TCs**: 160 UI + 144 API) | ~65–85 menit | `mvn clean test "-DsuiteXmlFile=src/test/resources/testng.xml"` |
| `testng-deny.xml` | Seluruh modul Tester Deny (**155 TCs**: 84 UI + 71 API) | ~35–45 menit | `mvn clean test "-DsuiteXmlFile=src/test/resources/testng-deny.xml"` |
| `testng-aji.xml` | Seluruh modul Tester Aji (**149 TCs**: 76 UI + 73 API) | ~30–40 menit | `mvn clean test "-DsuiteXmlFile=src/test/resources/testng-aji.xml"` |
| `testng-smoke.xml` | Critical Path (`groups: smoke`) | ~12–15 menit | `mvn clean test "-DsuiteXmlFile=src/test/resources/testng-smoke.xml"` |
| `testng-regression.xml` | Seluruh skenario `regression` | ~65–85 menit | `mvn clean test "-DsuiteXmlFile=src/test/resources/testng-regression.xml"` |
| `testng-positive.xml` | Skenario Positif (`groups: positive`) | ~35–45 menit | `mvn clean test "-DsuiteXmlFile=src/test/resources/testng-positive.xml"` |
| `testng-negative.xml` | Skenario Negatif & Security (`groups: negative`) | ~30–40 menit | `mvn clean test "-DsuiteXmlFile=src/test/resources/testng-negative.xml"` |

### Eksekusi Cepat API Saja (~9 menit)
```bash
mvn clean test "-Dtest=UserGroupAApiTest,UserGroupBApiTest"
```

---

## Ringkasan Cakupan & Hasil Verifikasi (`304 / 304 TCs`)

| Kategori | Total | Pass | Failed *(Strict QA Known Defect / Security)* | Skipped |
|---|---:|---:|---:|---:|
| **Web UI — Tester Deny** (`8 kelas`) | 84 | 75 | 9 | 0 |
| **Web UI — Tester Aji** (`6 kelas`) | 76 | 66 | 10 | 0 |
| **REST API — Tester Deny** (`UserGroupAApiTest`) | 71 | 45 | 26 | 0 |
| **REST API — Tester Aji** (`UserGroupBApiTest`) | 73 | 45 | 28 | 0 |
| **TOTAL** | **304** | **231** | **73** | **0** |

> **Catatan Strict QA**: Seluruh 73 status `FAILED` merupakan temuan bug/celah keamanan nyata pada aplikasi live (seperti broken image `/uploads/*`, bug status/reset DateTimePicker, IDOR, Self-Approval, Mass Assignment, NoSQL Operator Injection, & BFF No-Cookie HTTP 500) yang sengaja dipertahankan dengan assertion tegas (`[KNOWN DEFECT]` / `[KNOWN SECURITY]` / `[STRICT QA DEFECT]`) dan tercatat di [docs/SIT_Scenario_Magang_Hadir.xlsx](docs/SIT_Scenario_Magang_Hadir.xlsx).

---

## Konfigurasi Kredensial

Framework menggunakan `EnvConfig` untuk membaca konfigurasi secara berurutan dari System Properties (`-D`), Environment Variables, dan file `.env` lokal (atau `../.env`). Tidak ada password hardcoded di `Constants.java`.

1. Salin template environment:
   ```bash
   cp .env.example .env
   ```
2. Isi nilai pada `.env` (file `.env` di-ignore oleh Git dan tidak pernah di-commit):
   - `HADIR_BASE_URL` & `HADIR_API_BASE_URI`
   - `USER_EMAIL`, `USER_NAME`, `USER_NIK`, dan `USER_PASSWORD` (atau `USER_PASSWORD_B64`)
   - `HYBRID_ADMIN_EMAIL` dan `HYBRID_ADMIN_PASSWORD` (atau `HYBRID_ADMIN_PASSWORD_B64`) untuk hybrid API seeding & cleanup

