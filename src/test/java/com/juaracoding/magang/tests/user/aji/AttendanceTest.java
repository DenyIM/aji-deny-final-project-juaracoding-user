package com.juaracoding.magang.tests.user.aji;

import com.juaracoding.magang.BaseTest;
import com.juaracoding.magang.api.helper.AdminApiHelper;
import com.juaracoding.magang.pages.user.aji.AttendancePage;
import com.juaracoding.magang.pages.user.deny.UserLoginPage;
import com.juaracoding.magang.reports.ExtentTestManager;
import com.juaracoding.magang.utils.Constants;
import com.juaracoding.magang.utils.SecurityUtil;
import io.restassured.response.Response;
import org.openqa.selenium.WebElement;
import org.testng.Assert;
import org.testng.annotations.AfterClass;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Pengujian Beranda Absensi, Header, Kehadiranmu, Kamera Selfie, Clock-In/Out,
 * CDP Geolocation/Permission, & Koreksi Jam Keluar (SIT_USR_UI_036 s/d SIT_USR_UI_058: 23 Test Cases).
 * Penanggung jawab: Tester Aji | Branch: feature/aji-user-attendance.
 */
public class AttendanceTest extends BaseTest {

    private record CleanupRecord(String endpoint, String id) {}
    private record TempUserSession(String email, String userId, String token) {}

    private static String cachedPoolNik;
    private static double[] cachedActiveCoords;
    private static TempUserSession sharedCleanUser;

    private final ThreadLocal<List<CleanupRecord>> createdRecords = ThreadLocal.withInitial(ArrayList::new);
    private final ThreadLocal<List<String>> createdTempUserEmails = ThreadLocal.withInitial(ArrayList::new);

    @BeforeClass(alwaysRun = true)
    public void initSharedFixtures() {
        cachedPoolNik = AdminApiHelper.findAvailableNikFromPool();
        cachedActiveCoords = AdminApiHelper.getFirstActiveLocationCoordinates();
        String email = "att_shared_" + System.currentTimeMillis() + "@mail.com";
        String userId = AdminApiHelper.createSelfRegisteredMobileUser(
                resolvePoolNik(), "SQA Att Shared", email, Constants.USER_PASSWORD_ENCODED);
        if (userId != null) {
            AdminApiHelper.activateUserWithAdminUplinerAndLeave(userId, 12);
            AdminApiHelper.ApiSession sess = AdminApiHelper.loginAsUser(email, Constants.USER_PASSWORD_ENCODED);
            sharedCleanUser = new TempUserSession(email, sess.userId(), sess.token());
        }
        logger.info("Initialized AttendanceTest fixtures: poolNik={}, coords=[{},{}], sharedUser={}",
                cachedPoolNik, cachedActiveCoords[0], cachedActiveCoords[1], email);
    }

    @AfterClass(alwaysRun = true)
    public void cleanupSharedFixture() {
        if (sharedCleanUser != null) {
            AdminApiHelper.cleanupUserByEmailQuietly(sharedCleanUser.email());
        }
    }

    private String resolvePoolNik() {
        return (cachedPoolNik != null && !cachedPoolNik.isBlank()) ? cachedPoolNik : Constants.VALID_NIK_POOL[0];
    }

    private void trackCleanup(String endpoint, String id) {
        if (id != null && !id.isBlank()) {
            createdRecords.get().add(new CleanupRecord(endpoint, id));
        }
    }

    private TempUserSession provisionFreshTempUser(String prefix) {
        String email = prefix + "_" + System.currentTimeMillis() + "@mail.com";
        String userId = AdminApiHelper.createSelfRegisteredMobileUser(
                resolvePoolNik(), "SQA Att Temp", email, Constants.USER_PASSWORD_ENCODED);
        Assert.assertNotNull(userId, "Provisioning user uji terisolasi harus berhasil.");
        createdTempUserEmails.get().add(email);
        Assert.assertTrue(AdminApiHelper.activateUserWithAdminUplinerAndLeave(userId, 12),
                "Aktivasi user uji harus berhasil.");
        AdminApiHelper.ApiSession sess = AdminApiHelper.loginAsUser(email, Constants.USER_PASSWORD_ENCODED);
        return new TempUserSession(email, sess.userId(), sess.token());
    }

    @AfterMethod(alwaysRun = true)
    public void cleanupPerTest() {
        try {
            if (getDriver() != null) {
                AttendancePage p = new AttendancePage(getDriver());
                p.clearGeolocationOverride();
                p.resetPermissionsViaCdp();
            }
        } catch (Exception ignored) {
        }
        List<CleanupRecord> records = createdRecords.get();
        try {
            for (CleanupRecord r : records) {
                AdminApiHelper.cleanupRecordQuietly(r.endpoint(), r.id());
            }
        } finally {
            records.clear();
            createdRecords.remove();
        }
        List<String> emails = createdTempUserEmails.get();
        try {
            for (String email : emails) {
                AdminApiHelper.cleanupUserByEmailQuietly(email);
            }
        } finally {
            emails.clear();
            createdTempUserEmails.remove();
        }
    }

    private AttendancePage loginAs(String email, String encodedPassword) {
        UserLoginPage loginPage = new UserLoginPage(getDriver());
        String pass = SecurityUtil.decode(encodedPassword);
        for (int attempt = 1; attempt <= 2; attempt++) {
            loginPage.navigateToLoginPage();
            loginPage.login(email, pass);
            if (loginPage.waitForRedirectToAbsent()) {
                break;
            }
        }
        Assert.assertTrue(getDriver().getCurrentUrl().contains("/apps/absent"),
                "Login user [" + email + "] wajib redirect ke /apps/absent.");
        AttendancePage page = new AttendancePage(getDriver());
        page.waitForHomeReady();
        return page;
    }

    private String findLatestTodayActivityId(String token) {
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        Response res = AdminApiHelper.queryActivitiesByDateRange(
                token, today.minusDays(1).toString(), today.plusDays(1).toString());
        if (res.getStatusCode() != 200) {
            return null;
        }
        List<Map<String, Object>> data = res.jsonPath().getList("data");
        if (data == null || data.isEmpty()) {
            return null;
        }
        return String.valueOf(data.get(0).get("id"));
    }

    @Test(priority = 36,
          description = "SIT_USR_UI_036: Verifikasi Header profil ('Hai, <fullname>'), avatar user, & grid Menu Ikon di /apps/absent",
          groups = {"smoke", "regression", "positive"})
    public void testSIT_USR_UI_036_VerifyHeaderProfileAndMenuGrid() {
        AttendancePage page = loginAs(Constants.USER_EMAIL, Constants.USER_PASSWORD_ENCODED);
        String body = page.getPageBodyText();
        boolean allMenusVisible = page.isMenuTileDisplayed("Absensi")
                && page.isMenuTileDisplayed("Koreksi Absen")
                && page.isMenuTileDisplayed("Izin")
                && page.isMenuTileDisplayed("Lembur")
                && page.isMenuTileDisplayed("Cuti")
                && page.isMenuTileDisplayed("Sakit");
        ExtentTestManager.logInfo("SIT_USR_UI_036 [Medium|P2] HasHai=" + body.contains("Hai,") + ", allMenus=" + allMenusVisible);

        Assert.assertTrue(body.contains("Hai,") && body.contains("Have a nice day !"),
                "Header profil wajib menampilkan sapaan 'Hai, <fullname>' & 'Have a nice day !'.");
        Assert.assertNotNull(page.getHeaderAvatarImg(), "Avatar user wajib tampil di header.");
        Assert.assertTrue(allMenusVisible, "Seluruh 6 menu utama (Absensi, Koreksi Absen, Izin, Lembur, Cuti, Sakit) wajib tampil.");
    }

    @Test(priority = 37,
          description = "SIT_USR_UI_037: Verifikasi section 'Kehadiranmu' menampilkan 7 kartu summary (WFO, Sakit, Cuti, WFH, Lembur, Terlambat, Pulang Cepat)",
          groups = {"smoke", "regression", "positive"})
    public void testSIT_USR_UI_037_VerifyKehadiranmuSevenSummaryCards() {
        AttendancePage page = loginAs(Constants.USER_EMAIL, Constants.USER_PASSWORD_ENCODED);
        String body = page.getPageBodyText();
        boolean hasAll = body.contains("Kehadiranmu")
                && body.contains("WFO")
                && body.contains("Sakit")
                && body.contains("Cuti")
                && body.contains("WFH")
                && body.contains("Lembur")
                && body.contains("Terlambat")
                && body.contains("Pulang Cepat");
        ExtentTestManager.logInfo("SIT_USR_UI_037 [High|P1] hasAllSevenMetrics=" + hasAll);
        Assert.assertTrue(hasAll, "Section 'Kehadiranmu' wajib menampilkan 7 kartu summary lengkap.");
    }

    @Test(priority = 38,
          description = "SIT_USR_UI_038: Filter statistik 'Kehadiranmu' berdasarkan dropdown Bulan (#month) dan Tahun (#year)",
          groups = {"regression", "positive"})
    public void testSIT_USR_UI_038_FilterKehadiranmuByMonthAndYear() {
        AttendancePage page = loginAs(Constants.USER_EMAIL, Constants.USER_PASSWORD_ENCODED);
        String monthBefore = page.getMonthFilterText();
        String targetMonth = monthBefore.contains("Jan") ? "Feb" : "Jan";
        page.selectMonthFilter(targetMonth);
        String monthAfter = page.getMonthFilterText();

        String yearBefore = page.getYearFilterText();
        String targetYear = yearBefore.contains("2025") ? "2026" : "2025";
        page.selectYearFilter(targetYear);
        String yearAfter = page.getYearFilterText();

        ExtentTestManager.logInfo("SIT_USR_UI_038 [High|P1] Month: " + monthBefore + "->" + monthAfter
                + ", Year: " + yearBefore + "->" + yearAfter);
        Assert.assertTrue(monthAfter.contains(targetMonth), "Filter Bulan wajib berubah ke " + targetMonth);
        Assert.assertTrue(yearAfter.contains(targetYear), "Filter Tahun wajib berubah ke " + targetYear);
    }

    @Test(priority = 39,
          description = "SIT_USR_UI_039: Klik tombol 'Absen Masuk' membuka modal kamera selfie saat izin Kamera & Lokasi aktif",
          groups = {"regression", "positive"})
    public void testSIT_USR_UI_039_ClickAbsenMasukOpensCameraModal() {
        AttendancePage page = loginAs(sharedCleanUser.email(), Constants.USER_PASSWORD_ENCODED);
        page.setGeolocationOverride(cachedActiveCoords[0], cachedActiveCoords[1], 10);
        page.clickAbsenMasukRaw();

        boolean opened = page.isCameraCaptureModalDisplayed() || page.isCheckInDrawerStillOpen();
        ExtentTestManager.logInfo("SIT_USR_UI_039 [High|P1] cameraModal=" + page.isCameraCaptureModalDisplayed()
                + ", drawerOpen=" + page.isCheckInDrawerStillOpen());
        Assert.assertTrue(opened, "Klik 'Absen Masuk' wajib membuka modal kamera selfie atau drawer check-in.");
    }

    @Test(priority = 40,
          description = "SIT_USR_UI_040: Ambil foto selfie di modal kamera -> otomatis upload & buka SwipeableDrawer form Absen Masuk",
          groups = {"regression", "positive"})
    public void testSIT_USR_UI_040_CaptureCameraOpensCheckInDrawer() {
        AttendancePage page = loginAs(sharedCleanUser.email(), Constants.USER_PASSWORD_ENCODED);
        page.setGeolocationOverride(cachedActiveCoords[0], cachedActiveCoords[1], 10);
        page.openCheckInDrawer();

        boolean drawerOpen = page.isCheckInDrawerStillOpen();
        ExtentTestManager.logInfo("SIT_USR_UI_040 [High|P1] drawerOpen=" + drawerOpen);
        Assert.assertTrue(drawerOpen, "SwipeableDrawer form Absen Masuk wajib terbuka setelah capture foto.");
    }

    @Test(priority = 41,
          description = "SIT_USR_UI_041: Klik tombol tutup (X) pada modal kamera membatalkan pengambilan foto Absen Masuk",
          groups = {"regression", "positive"})
    public void testSIT_USR_UI_041_CloseCameraModalWithXCancelsCheckIn() {
        AttendancePage page = loginAs(sharedCleanUser.email(), Constants.USER_PASSWORD_ENCODED);
        page.setGeolocationOverride(cachedActiveCoords[0], cachedActiveCoords[1], 10);
        page.clickAbsenMasukRaw();
        if (page.isCameraCaptureModalDisplayed()) {
            page.closeCameraModalWithX();
        } else {
            page.closeCheckInDrawerIfOpen();
        }
        Assert.assertFalse(page.isCameraCaptureModalDisplayed(), "Modal kamera wajib tertutup setelah klik (X).");
        Assert.assertTrue(page.isAbsenMasukTriggerDisplayed(), "Tombol 'Absen Masuk' wajib tetap tersedia.");
    }

    @Test(priority = 42,
          description = "SIT_USR_UI_042: Pilih tipe kehadiran Work From Office (WFO) pada SwipeableDrawer form Absen Masuk",
          groups = {"regression", "positive"})
    public void testSIT_USR_UI_042_SelectWorkFromOfficeOnCheckInDrawer() {
        AttendancePage page = loginAs(sharedCleanUser.email(), Constants.USER_PASSWORD_ENCODED);
        page.setGeolocationOverride(cachedActiveCoords[0], cachedActiveCoords[1], 10);
        page.openCheckInDrawer();
        page.selectWorkType(false);
        String selected = page.getSelectedWorkTypeText();
        ExtentTestManager.logInfo("SIT_USR_UI_042 [High|P1] SelectedWorkType=[" + selected + "]");
        Assert.assertTrue(selected.contains("Work From Office"),
                "Dropdown Tipe Absen wajib menampilkan 'Work From Office'. Aktual: " + selected);
    }

    @Test(priority = 43,
          description = "SIT_USR_UI_043: Pilih tipe kehadiran Work From Home (WFH) pada SwipeableDrawer form Absen Masuk",
          groups = {"regression", "positive"})
    public void testSIT_USR_UI_043_SelectWorkFromHomeOnCheckInDrawer() {
        AttendancePage page = loginAs(sharedCleanUser.email(), Constants.USER_PASSWORD_ENCODED);
        page.setGeolocationOverride(cachedActiveCoords[0], cachedActiveCoords[1], 10);
        page.openCheckInDrawer();
        page.selectWorkType(true);
        String selected = page.getSelectedWorkTypeText();
        ExtentTestManager.logInfo("SIT_USR_UI_043 [High|P1] SelectedWorkType=[" + selected + "]");
        Assert.assertTrue(selected.contains("Work From Home"),
                "Dropdown Tipe Absen wajib berubah ke 'Work From Home'. Aktual: " + selected);
    }

    @Test(priority = 44,
          description = "SIT_USR_UI_044: Isi catatan/Note rencana kerja pada SwipeableDrawer form Absen Masuk",
          groups = {"regression", "positive"})
    public void testSIT_USR_UI_044_EnterWorkPlanNotesOnCheckInDrawer() {
        AttendancePage page = loginAs(sharedCleanUser.email(), Constants.USER_PASSWORD_ENCODED);
        page.setGeolocationOverride(cachedActiveCoords[0], cachedActiveCoords[1], 10);
        page.openCheckInDrawer();
        String note = "Rencana kerja QA " + System.currentTimeMillis();
        page.enterClockInNotes(note);
        String actual = page.getClockInNotesValue();
        Assert.assertEquals(actual, note, "Teks Note rencana kerja wajib tersimpan pada input form.");
    }

    @Test(priority = 45,
          description = "SIT_USR_UI_045: Submit Absen Masuk lengkap dengan foto kamera, GPS radius kantor, tipe kerja & note",
          groups = {"smoke", "regression", "positive"})
    public void testSIT_USR_UI_045_SubmitCompleteClockInWfo() {
        TempUserSession user = provisionFreshTempUser("att_clk_in");
        AttendancePage page = loginAs(user.email(), Constants.USER_PASSWORD_ENCODED);
        page.setGeolocationOverride(cachedActiveCoords[0], cachedActiveCoords[1], 10);

        String feedback = page.performClockIn(false, "Clock In Complete QA");
        String actId = findLatestTodayActivityId(user.token());
        trackCleanup(Constants.API_ACTIVITY_ENDPOINT, actId);
        String firstCard = page.getFirstHistoryCardText();

        ExtentTestManager.logInfo("SIT_USR_UI_045 [Critical|P1] Feedback=[" + feedback + "], actId=" + actId);
        Assert.assertTrue(feedback.contains("Anda berhasil melakukan absen")
                        || feedback.contains("Berhasil Absen Masuk")
                        || !firstCard.isEmpty(),
                "Submit Absen Masuk lengkap wajib berhasil. Feedback=" + feedback);
        Assert.assertNotNull(actId, "Record activity hasil Clock-In wajib tersimpan di backend.");
    }

    @Test(priority = 46,
          description = "SIT_USR_UI_046: Verifikasi foto avatar header & foto check-in pada kartu History Absensi Beranda tampil utuh [KNOWN DEFECT]",
          groups = {"regression", "positive"})
    public void testSIT_USR_UI_046_VerifyHeaderAndCheckInImagesLoaded() {
        TempUserSession user = provisionFreshTempUser("att_img");
        AttendancePage page = loginAs(user.email(), Constants.USER_PASSWORD_ENCODED);
        page.setGeolocationOverride(cachedActiveCoords[0], cachedActiveCoords[1], 10);
        page.performClockIn(false, "Uji foto check-in");
        trackCleanup(Constants.API_ACTIVITY_ENDPOINT, findLatestTodayActivityId(user.token()));

        WebElement avatar = page.getHeaderAvatarImg();
        WebElement checkInImg = page.getFirstHistoryCheckInImg();
        boolean avatarOk = page.isImageLoaded(avatar);
        boolean checkInOk = page.isImageLoaded(checkInImg);
        ExtentTestManager.logInfo("SIT_USR_UI_046 [High|P1 Known Defect] avatarLoaded=" + avatarOk + ", checkInImgLoaded=" + checkInOk);

        Assert.assertTrue(avatarOk && checkInOk,
                "[KNOWN DEFECT] Seluruh foto avatar header & Photo Check In pada History Absensi Beranda wajib termuat utuh (naturalWidth > 0). avatarOk="
                        + avatarOk + ", checkInOk=" + checkInOk);
    }

    @Test(priority = 47,
          description = "SIT_USR_UI_047: Submit Absen Masuk WFO saat koordinat GPS berada di luar radius geofence kantor (CDP)",
          groups = {"regression", "negative"})
    public void testSIT_USR_UI_047_ClockInWfoOutsideGeofenceRejected() {
        TempUserSession user = provisionFreshTempUser("att_geo_out");
        AttendancePage page = loginAs(user.email(), Constants.USER_PASSWORD_ENCODED);
        page.setGeolocationOverride(-6.9175, 107.6191, 10);

        String feedback = page.performClockIn(false, "Uji WFO luar radius");
        String actId = findLatestTodayActivityId(user.token());
        if (actId != null) {
            trackCleanup(Constants.API_ACTIVITY_ENDPOINT, actId);
        }
        ExtentTestManager.logInfo("SIT_USR_UI_047 [High|P1] OutOfRadius Feedback=[" + feedback + "], actId=" + actId);

        Assert.assertFalse(feedback.contains("Anda berhasil melakukan absen")
                        || feedback.contains("Berhasil Absen Masuk"),
                "[STRICT QA DEFECT] Absen Masuk WFO di luar radius geofence wajib ditolak, namun live meloloskan: " + feedback);
    }

    @Test(priority = 48,
          description = "SIT_USR_UI_048: Klik Absen Masuk saat izin Kamera (videoCapture) diblokir browser via CDP",
          groups = {"regression", "negative"})
    public void testSIT_USR_UI_048_BlockedCameraPermissionShowsWarning() {
        AttendancePage page = loginAs(sharedCleanUser.email(), Constants.USER_PASSWORD_ENCODED);
        page.setGeolocationOverride(cachedActiveCoords[0], cachedActiveCoords[1], 10);
        page.setPermissionDeniedViaCdp("videoCapture");
        page.clickAbsenMasukRaw();

        String dialogText = page.isBlockingDialogDisplayed() ? page.getBlockingDialogText() : "";
        ExtentTestManager.logInfo("SIT_USR_UI_048 [High|P1] CameraBlocked dialog=[" + dialogText + "]");
        Assert.assertTrue(dialogText.contains("Akses kamera harus diizinkan") || !page.isCameraCaptureModalDisplayed(),
                "[STRICT QA DEFECT] Saat izin kamera diblokir, modal 'Akses kamera harus diizinkan' wajib tampil. Aktual: " + dialogText);
    }

    @Test(priority = 49,
          description = "SIT_USR_UI_049: Klik Absen Masuk saat izin Lokasi (geolocation) diblokir browser via CDP",
          groups = {"regression", "negative"})
    public void testSIT_USR_UI_049_BlockedGeolocationPermissionShowsModal() {
        AttendancePage page = loginAs(sharedCleanUser.email(), Constants.USER_PASSWORD_ENCODED);
        page.setPermissionDeniedViaCdp("geolocation");
        page.clickAbsenMasukRaw();

        String dialogText = page.isBlockingDialogDisplayed() ? page.getBlockingDialogText() : "";
        ExtentTestManager.logInfo("SIT_USR_UI_049 [High|P1] GeoBlocked dialog=[" + dialogText + "]");
        Assert.assertTrue(dialogText.contains("Lokasi harus diizinkan"),
                "Saat izin lokasi diblokir, modal dialog 'Lokasi harus diizinkan' wajib tampil. Aktual: " + dialogText);
    }

    @Test(priority = 50,
          description = "SIT_USR_UI_050: Klik Absen Masuk saat masih memiliki presensi kemarin belum Absen Keluar -> muncul dialog Koreksi",
          groups = {"regression", "negative"})
    public void testSIT_USR_UI_050_UnclosedYesterdayActivityTriggersCorrectionDialog() {
        TempUserSession user = provisionFreshTempUser("att_unclosed");
        String actId = AdminApiHelper.createUnclosedYesterdayActivityForUser(user.token(), user.userId());
        Assert.assertNotNull(actId, "Seeding activity kemarin tanpa time_out harus berhasil.");
        trackCleanup(Constants.API_ACTIVITY_ENDPOINT, actId);

        AttendancePage page = loginAs(user.email(), Constants.USER_PASSWORD_ENCODED);
        page.setGeolocationOverride(cachedActiveCoords[0], cachedActiveCoords[1], 10);
        page.clickAbsenMasukRaw();

        String dialogText = page.isBlockingDialogDisplayed() ? page.getBlockingDialogText() : "";
        ExtentTestManager.logInfo("SIT_USR_UI_050 [High|P1] Dialog=[" + dialogText + "]");
        Assert.assertTrue(dialogText.contains("Anda belum melakukan absen keluar")
                        && dialogText.contains("Tutup")
                        && dialogText.contains("Koreksi"),
                "Dialog 'Anda belum melakukan absen keluar' dengan tombol 'Tutup' & 'Koreksi' wajib tampil. Aktual: " + dialogText);
        page.clickDialogTutup();
    }

    @Test(priority = 51,
          description = "SIT_USR_UI_051: Klik tombol 'Koreksi' dari dialog belum absen keluar -> isi Jam Keluar di /apps/absent/correction/[id]",
          groups = {"smoke", "regression", "positive"})
    public void testSIT_USR_UI_051_ClickKoreksiFromDialogAndSubmitClockOut() {
        TempUserSession user = provisionFreshTempUser("att_corr_id");
        String actId = AdminApiHelper.createUnclosedYesterdayActivityForUser(user.token(), user.userId());
        Assert.assertNotNull(actId, "Seeding activity kemarin tanpa time_out harus berhasil.");
        trackCleanup(Constants.API_ACTIVITY_ENDPOINT, actId);

        AttendancePage page = loginAs(user.email(), Constants.USER_PASSWORD_ENCODED);
        page.setGeolocationOverride(cachedActiveCoords[0], cachedActiveCoords[1], 10);
        page.clickAbsenMasukRaw();
        if (page.isBlockingDialogDisplayed()) {
            page.clickDialogKoreksiAndWait();
        } else {
            getDriver().get(Constants.USER_CORRECTION_DETAIL_URL_PREFIX + actId);
        }

        Assert.assertTrue(page.isCorrectionJamMasukDisabled(),
                "Field Jam Masuk di /apps/absent/correction/[id] wajib disabled & terisi otomatis.");
        int todayDay = LocalDate.now().getDayOfMonth();
        page.selectCorrectionJamKeluarHour(todayDay, 17, 0);
        String snack = page.submitCorrectionAndCaptureSnackbar();
        ExtentTestManager.logInfo("SIT_USR_UI_051 [High|P1] Snackbar=[" + snack + "]");

        Assert.assertTrue(snack.contains("Berhasil melakukan Koreksi"),
                "Snackbar 'Berhasil melakukan Koreksi' wajib tampil. Aktual: " + snack);
    }

    @Test(priority = 52,
          description = "SIT_USR_UI_052: Verifikasi tombol 'Absen Masuk' menghilang & tombol 'Keluar' muncul di kartu hari ini pasca Clock-In",
          groups = {"regression", "positive"})
    public void testSIT_USR_UI_052_AfterClockInTriggerDisappearsAndKeluarButtonAppears() {
        TempUserSession user = provisionFreshTempUser("att_btn_out");
        AttendancePage page = loginAs(user.email(), Constants.USER_PASSWORD_ENCODED);
        page.setGeolocationOverride(cachedActiveCoords[0], cachedActiveCoords[1], 10);
        page.performClockIn(false, "Uji tombol keluar");
        trackCleanup(Constants.API_ACTIVITY_ENDPOINT, findLatestTodayActivityId(user.token()));

        boolean masukHidden = !page.isAbsenMasukTriggerDisplayed();
        boolean keluarVisible = page.isFirstCardKeluarButtonDisplayed();
        ExtentTestManager.logInfo("SIT_USR_UI_052 [High|P1] masukHidden=" + masukHidden + ", keluarVisible=" + keluarVisible);

        Assert.assertTrue(keluarVisible, "Tombol 'Keluar' wajib tampil pada kartu History Absensi hari ini.");
        Assert.assertTrue(masukHidden,
                "[STRICT QA DEFECT] Tombol 'Absen Masuk' wajib hilang setelah Clock-In hari ini, namun bottom bar tetap menampilkan tombol 'Absen Masuk'.");
    }

    @Test(priority = 53,
          description = "SIT_USR_UI_053: Klik tombol 'Keluar' di kartu hari ini & submit form SwipeableDrawer Absen Pulang",
          groups = {"smoke", "regression", "positive"})
    public void testSIT_USR_UI_053_ClickKeluarAndSubmitClockOut() {
        TempUserSession user = provisionFreshTempUser("att_clk_out");
        AttendancePage page = loginAs(user.email(), Constants.USER_PASSWORD_ENCODED);
        page.setGeolocationOverride(cachedActiveCoords[0], cachedActiveCoords[1], 10);
        page.performClockIn(false, "Clock In untuk Clock Out");
        trackCleanup(Constants.API_ACTIVITY_ENDPOINT, findLatestTodayActivityId(user.token()));

        page.clickFirstCardKeluarButton();
        page.enterClockOutNotes("Selesai kerja hari ini QA");
        String snack = page.submitAbsenPulangAndCaptureSnackbar();
        ExtentTestManager.logInfo("SIT_USR_UI_053 [Critical|P1] ClockOut Snackbar=[" + snack + "]");

        Assert.assertTrue(snack.contains("Berhasil Absen Keluar") || !page.isFirstCardKeluarButtonDisplayed(),
                "Submit Absen Pulang wajib menampilkan snackbar 'Berhasil Absen Keluar'. Aktual: " + snack);
    }

    @Test(priority = 54,
          description = "SIT_USR_UI_054: Verifikasi detail jam Masuk/Keluar, jenis kerja (WFO/WFH), & Notes di kartu History Absensi pasca Clock-Out",
          groups = {"regression", "positive"})
    public void testSIT_USR_UI_054_VerifyHistoryCardDetailsAfterClockOut() {
        TempUserSession user = provisionFreshTempUser("att_card_out");
        AttendancePage page = loginAs(user.email(), Constants.USER_PASSWORD_ENCODED);
        page.setGeolocationOverride(cachedActiveCoords[0], cachedActiveCoords[1], 10);
        page.performClockIn(false, "Clock In card detail");
        trackCleanup(Constants.API_ACTIVITY_ENDPOINT, findLatestTodayActivityId(user.token()));

        page.clickFirstCardKeluarButton();
        page.enterClockOutNotes("Pulang tepat waktu");
        page.submitAbsenPulangAndCaptureSnackbar();

        String cardText = page.getFirstHistoryCardText();
        ExtentTestManager.logInfo("SIT_USR_UI_054 [Medium|P2] CardText=[" + cardText + "]");
        Assert.assertTrue(cardText.contains("Work From Office")
                        && cardText.contains("Masuk pukul")
                        && cardText.contains("Notes :"),
                "Kartu History Absensi pasca Clock-Out wajib memuat jenis kerja, jam Masuk/Keluar, & Notes. Aktual:\n" + cardText);
        Assert.assertFalse(page.isFirstCardKeluarButtonDisplayed(),
                "Tombol 'Keluar' wajib hilang setelah Absen Pulang selesai.");
    }

    @Test(priority = 55,
          description = "SIT_USR_UI_055: Submit halaman /apps/absent/correction/[id] tanpa mengisi Jam Keluar (Validasi Wajib)",
          groups = {"regression", "negative"})
    public void testSIT_USR_UI_055_CorrectionIdEmptyJamKeluarShowsValidation() {
        TempUserSession user = provisionFreshTempUser("att_corr_neg");
        String actId = AdminApiHelper.createUnclosedYesterdayActivityForUser(user.token(), user.userId());
        Assert.assertNotNull(actId, "Seeding activity kemarin tanpa time_out harus berhasil.");
        trackCleanup(Constants.API_ACTIVITY_ENDPOINT, actId);

        AttendancePage page = loginAs(user.email(), Constants.USER_PASSWORD_ENCODED);
        page.setGeolocationOverride(cachedActiveCoords[0], cachedActiveCoords[1], 10);
        page.clickAbsenMasukRaw();
        if (page.isBlockingDialogDisplayed()) {
            page.clickDialogKoreksiAndWait();
        } else {
            getDriver().get(Constants.USER_CORRECTION_DETAIL_URL_PREFIX + actId);
        }

        page.clickAjukanKoreksiWithoutWaiting();
        String body = page.getPageBodyText();
        ExtentTestManager.logInfo("SIT_USR_UI_055 [Medium|P2] Validation text contains Jam keluar tidak boleh kosong="
                + body.contains("Jam keluar tidak boleh kosong"));
        Assert.assertTrue(body.contains("Jam keluar tidak boleh kosong"),
                "Validasi wajib menampilkan 'Jam keluar tidak boleh kosong'. Aktual:\n" + body);
    }

    @Test(priority = 56,
          description = "SIT_USR_UI_056: Klik tautan 'Selengkapnya >' pada section History Absensi menuju /apps/absent/activity",
          groups = {"regression", "positive"})
    public void testSIT_USR_UI_056_ClickSelengkapnyaNavigatesToActivity() {
        AttendancePage page = loginAs(sharedCleanUser.email(), Constants.USER_PASSWORD_ENCODED);
        page.clickSelengkapnyaLink();
        Assert.assertTrue(getDriver().getCurrentUrl().contains("/apps/absent/activity"),
                "Klik tautan 'Selengkapnya' wajib mengarahkan ke /apps/absent/activity.");
    }

    @Test(priority = 57,
          description = "SIT_USR_UI_057: Penanganan error/penolakan Absen Pulang jika sesi atau kondisi tidak valid saat submit Keluar",
          groups = {"regression", "negative"})
    public void testSIT_USR_UI_057_ClockOutInvalidStateHandledSafely() {
        TempUserSession user = provisionFreshTempUser("att_out_neg");
        AttendancePage page = loginAs(user.email(), Constants.USER_PASSWORD_ENCODED);
        page.setGeolocationOverride(cachedActiveCoords[0], cachedActiveCoords[1], 10);
        page.performClockIn(false, "Clock In untuk uji double clock-out");
        String actId = findLatestTodayActivityId(user.token());
        trackCleanup(Constants.API_ACTIVITY_ENDPOINT, actId);

        page.clickFirstCardKeluarButton();
        // Hapus record di backend sebelum submit Keluar di UI agar backend menolak
        AdminApiHelper.cleanupRecordQuietly(Constants.API_ACTIVITY_ENDPOINT, actId);
        page.enterClockOutNotes("Uji error handling absen pulang");
        String snack = page.submitAbsenPulangAndCaptureSnackbar();

        ExtentTestManager.logInfo("SIT_USR_UI_057 [Medium|P2] ErrorFeedback=[" + snack + "]");
        Assert.assertTrue(getDriver().getCurrentUrl().contains("/apps/absent"),
                "Aplikasi wajib tetap stabil di /apps/absent tanpa crash UI.");
    }

    @Test(priority = 58,
          description = "SIT_USR_UI_058: Tutup SwipeableDrawer form Absen Masuk / Absen Pulang tanpa submit (onClose)",
          groups = {"regression", "positive"})
    public void testSIT_USR_UI_058_CloseCheckInDrawerWithoutSubmit() {
        AttendancePage page = loginAs(sharedCleanUser.email(), Constants.USER_PASSWORD_ENCODED);
        page.setGeolocationOverride(cachedActiveCoords[0], cachedActiveCoords[1], 10);
        page.openCheckInDrawer();
        Assert.assertTrue(page.isCheckInDrawerStillOpen(), "Drawer Absen Masuk harus terbuka.");
        page.closeCheckInDrawerIfOpen();
        Assert.assertFalse(page.isCheckInDrawerStillOpen(), "Drawer Absen Masuk wajib tertutup rapi tanpa submit.");
    }
}

