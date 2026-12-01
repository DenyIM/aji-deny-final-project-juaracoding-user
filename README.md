# HADIR Magang Karyawan — Enterprise Test Automation Framework

Repositori **Enterprise Web UI & API Test Automation Framework** khusus untuk **Portal Karyawan & Mobile Mirroring** pada platform [magang.dikahadir.com](https://magang.dikahadir.com), mencakup **304 Test Cases** (**160 Web UI** + **144 REST Assured API**) sesuai matriks [docs/SIT_Scenario_Magang_Hadir.xlsx](docs/SIT_Scenario_Magang_Hadir.xlsx) (**SIT v5.2**).

---

## ⚠️ Aturan Wajib Eksekusi (Lingkungan Staging Bersama)

> [!CAUTION]
> **Eksekusi Sekuensial / Bergantian (`final-project-admin` vs `final-project-karyawan`)**
> 
> Suite **Admin** (`final-project-admin`) dan suite **Karyawan** (`final-project-karyawan`) **DILARANG dijalankan secara paralel / bersamaan**.
> Kedua repositori menggunakan server staging (`magang.dikahadir.com` & `api-dev.dikahadir.com`) dan akun referensi yang sama (`admin@hadir.com` serta `hadirsqa1@gmail.com`). Jalankan kedua proyek **secara bergantian** untuk mencegah konflik sesi login/cookie BFF (`hadir_web_magang`), tabrakan state data Clock-In/Out & Approval, maupun rate-limiting server.

---

## Tech Stack

| Komponen | Versi / Konfigurasi |
| :--- | :--- |
| **Java** | Java 21 LTS |
| **Build Tool** | Apache Maven (`maven-compiler-plugin` `3.13.0`, `maven-surefire-plugin` `3.5.0`) |
| **Web UI Automation** | Selenium WebDriver `4.52.0` (Chrome, Fake Media Stream + CDP Geolocation, default `headless = true`) |
| **API & Hybrid Testing** | REST Assured `6.3.0` + `json-path` + `json-schema-validator` |
| **Test Runner** | TestNG `7.12.0` |
| **Reporting** | ExtentReports `5.1.2` (`ExtentSparkReporter` Dark Theme + Base64 failure screenshot) |
| **Data & Utilities** | Apache POI `5.2.5`, Jackson Databind `2.17.2`, Commons IO `2.16.1`, SLF4J `2.0.16` |

---

## Pembagian Tugas & Cakupan Pengujian (304 Karyawan TCs)

| SDET / Group | Web UI & Hybrid E2E (`160 TCs`) | REST Assured API (`144 TCs`) | Total | Suite Runner |
| :--- | :--- | :--- | :---: | :--- |
| **Tester Deny** | **84 TCs**: Login (`001–012`), Register (`013–024`), Reset Password (`025–032`), Permit (`076–096`), Leave & Sick (`097–115`), Download Report (`139–144`), Cross-Module E2E Deny (`150–154`) | **71 TCs** (`UserGroupAApiTest`): Auth/JWT, Register/Reset, Permit/Leave/Sick, BFF Validation, Upload/Download Security, Tampered JWT & RBAC | **155 TCs** (`51.0%`) | `testng-deny.xml` |
| **Tester Aji** | **76 TCs**: Attendance (`033–053`), Correction (`054–064`), Activity History (`065–075`), Overtime (`116–126`), User Profile (`127–138`), Leader Staff (`145–149`), Cross-Module E2E Aji (`155–160`) | **73 TCs** (`UserGroupBApiTest`): Attendance Clock-In/Out, Correction, Activity History, Overtime, Profile, Leader Staff Approval & Security/IDOR | **149 TCs** (`49.0%`) | `testng-aji.xml` |

---

## Struktur Direktori

```text
final-project-karyawan/
├── pom.xml
├── .env.example
├── README.md
├── plan.md
├── reference.md
├── tasklist.md
├── WebKaryawanPrompt.md
├── docs/
│   └── SIT_Scenario_Magang_Hadir.xlsx       # Single Source of Truth SIT v5.2 (768 TCs: 464 Admin + 304 Karyawan)
├── reports/
│   ├── ExtentReport.html
│   └── screenshots/
└── src/
    ├── main/java/com/juaracoding/magang/
    │   ├── drivers/DriverFactory.java       # ThreadLocal WebDriver, headless=true default, fake camera & CDP geo
    │   ├── pages/
    │   │   ├── BasePage.java
    │   │   └── user/
    │   │       ├── deny/                    # UserLoginPage, RegisterPage, ResetPasswordPage, PermitPage, LeaveAndSickPage, DownloadReportPage
    │   │       └── aji/                     # AttendancePage, CorrectionPage, ActivityHistoryPage, OvertimePage, UserProfilePage, LeaderStaffPage
    │   ├── reports/{ExtentManager,ExtentTestManager}.java
    │   └── utils/{Constants,EnvConfig,SecurityUtil,ScreenshotUtil}.java
    └── test/
        ├── java/com/juaracoding/magang/
        │   ├── BaseTest.java
        │   ├── listeners/TestListener.java  # Auto-tag Tester Deny/Aji, UI/API, Base64 screenshot on failure
        │   ├── api/
        │   │   ├── BaseApiTest.java         # REST Assured + relaxedHTTPSValidation()
        │   │   ├── helper/AdminApiHelper.java
        │   │   └── user/{UserGroupAApiTest,UserGroupBApiTest}.java
        │   └── tests/user/
        │       ├── deny/{UserLoginTest,RegisterTest,ResetPasswordTest,PermitTest,LeaveAndSickTest,DownloadReportTest,UserCrossModuleDenyE2ETest}.java
        │       └── aji/{AttendanceTest,CorrectionTest,ActivityHistoryTest,OvertimeTest,UserProfileTest,LeaderStaffTest,UserCrossModuleAjiE2ETest}.java
        └── resources/
            ├── testng.xml                   # Master Suite (304 TCs)
            ├── testng-deny.xml              # Suite Tester Deny (155 TCs)
            ├── testng-aji.xml               # Suite Tester Aji (149 TCs)
            ├── testng-smoke.xml             # Smoke Critical Path Suite
            ├── testng-regression.xml        # Full Regression Suite
            ├── testng-positive.xml          # Positive Scenarios Suite
            ├── testng-negative.xml          # Negative & Security Scenarios Suite
            └── testdata/                    # Fixtures Foto (.jpg/.png) & Dokumen Uji
```

---

## Setup Environment & Kredensial (`.env`)

Seluruh kredensial staging tidak disimpan di dalam kode sumber (GitHub). Sebelum menjalankan test secara lokal:

1. Salin template environment menjadi file `.env` (file `.env` otomatis di-ignore oleh `.gitignore`):
   ```bash
   cp .env.example .env
   ```
2. Isi kredensial staging pada `.env` (mendukung **plaintext** standar maupun **`_B64` Base64**):
   - Plaintext: `USER_PASSWORD=...` & `HYBRID_ADMIN_PASSWORD=...`
   - Base64: `USER_PASSWORD_B64=...` & `HYBRID_ADMIN_PASSWORD_B64=...`
3. *(Opsional jika nanti diintegrasikan ke CI/CD seperti GitHub Actions / Jenkins)* Simpan nilai variabel di atas pada **Repository Secrets**, lalu ekspor sebagai environment variable pada workflow step:
   ```yaml
   env:
     USER_PASSWORD: ${{ secrets.USER_PASSWORD }}
     HYBRID_ADMIN_PASSWORD: ${{ secrets.HYBRID_ADMIN_PASSWORD }}
   ```

Urutan prioritas pembacaan konfigurasi oleh [EnvConfig.java](src/main/java/com/juaracoding/magang/utils/EnvConfig.java):
`JVM System Property (-D...)` → `OS Environment Variable` → `.env` lokal → default fallback.

---

## Cara Menjalankan Pengujian

### 1. Kompilasi Proyek
```bash
mvn clean test-compile
```

### 2. Menjalankan TestNG Suites (Headless Default)
```bash
# Master Suite (seluruh 304 TCs Karyawan)
mvn clean test

# Suite per Tester
mvn test -DsuiteXmlFile=src/test/resources/testng-deny.xml
mvn test -DsuiteXmlFile=src/test/resources/testng-aji.xml

# Suite per Kategori
mvn test -DsuiteXmlFile=src/test/resources/testng-smoke.xml
mvn test -DsuiteXmlFile=src/test/resources/testng-regression.xml
mvn test -DsuiteXmlFile=src/test/resources/testng-positive.xml
mvn test -DsuiteXmlFile=src/test/resources/testng-negative.xml
```

### 3. Menjalankan Satu Kelas Spesifik / Mode Browser Terlihat
```bash
# Jalankan 1 kelas test spesifik atau API saja
mvn test -Dtest=UserGroupAApiTest,UserGroupBApiTest
mvn test -Dtest=UserLoginTest -Dheadless=false
```

*(Catatan Windows PowerShell: bungkus argumen `-D...` yang mengandung titik dengan tanda kutip, misal `mvn test "-DsuiteXmlFile=src/test/resources/testng-smoke.xml"`.)*

---

## Keamanan Kredensial
- Seluruh password tidak disimpan hardcoded di dalam repositori. Nilai kredensial dibaca saat runtime melalui [EnvConfig.java](src/main/java/com/juaracoding/magang/utils/EnvConfig.java) (prioritas: `-D` System Property → OS Environment Variable → file `.env` lokal git-ignored), disalurkan lewat [Constants.java](src/main/java/com/juaracoding/magang/utils/Constants.java), dan didekode di memori oleh [SecurityUtil.java](src/main/java/com/juaracoding/magang/utils/SecurityUtil.java).
- Pengujian API menggunakan endpoint FeathersJS riil (`https://api-dev.dikahadir.com/hadir-api-magang`) dengan `RestAssured.useRelaxedHTTPSValidation()` pada [BaseApiTest.java](src/test/java/com/juaracoding/magang/api/BaseApiTest.java) serta hybrid seeding/cleanup via `AdminApiHelper`.

---

## Laporan Hasil Pengujian
- **ExtentReport HTML**: [reports/ExtentReport.html](reports/ExtentReport.html) — mendukung filter kategori `TesterDeny`, `TesterAji`, `SeleniumWebUI`, `RestAssuredAPI`, serta `smoke` / `regression` / `positive` / `negative`.
  - *Preview langsung di browser*: [Lihat ExtentReport via HTMLPreview](https://htmlpreview.github.io/?https://github.com/DenyIM/aji-deny-final-project-juaracoding-user/blob/main/reports/ExtentReport.html)
- **Ringkasan Verifikasi Karyawan (304 TCs)**: `231 Passed` | `73 Failed` *(Strict QA Known Defect / Security — broken image `/uploads/*`, bug DateTimePicker, IDOR, Self-Approval, Mass Assignment, NoSQL Operator Injection, & BFF No-Cookie HTTP 500)* | `0 Skipped`.
- **Failure Screenshots**: [reports/screenshots/](reports/screenshots/) (disematkan juga sebagai Base64 di dalam `ExtentReport.html`).
- **Maven Surefire XML**: `target/surefire-reports/`.
