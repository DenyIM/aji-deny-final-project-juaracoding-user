package com.juaracoding.magang.tests.user.aji;

import com.juaracoding.magang.BaseTest;
import com.juaracoding.magang.api.helper.AdminApiHelper;
import com.juaracoding.magang.pages.user.aji.ActivityHistoryPage;
import com.juaracoding.magang.pages.user.aji.AttendancePage;
import com.juaracoding.magang.pages.user.aji.CorrectionPage;
import com.juaracoding.magang.pages.user.aji.OvertimePage;
import com.juaracoding.magang.pages.user.deny.LeaveAndSickPage;
import com.juaracoding.magang.pages.user.deny.UserLoginPage;
import com.juaracoding.magang.reports.ExtentTestManager;
import com.juaracoding.magang.utils.Constants;
import com.juaracoding.magang.utils.SecurityUtil;
import io.restassured.response.Response;
import org.openqa.selenium.WebElement;
import org.testng.Assert;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Pengujian Integrasi Lintas Modul E2E (Hybrid API + UI) untuk Tester Aji.
 * Cakupan SIT v5 (docs/SIT_Scenario_Magang_Hadir.xlsx):
 * SIT_USR_UI_155, SIT_USR_UI_156, SIT_USR_UI_157, SIT_USR_UI_158, SIT_USR_UI_159, dan SIT_USR_UI_160 (6 Test Cases).
 * Penanggung jawab: Tester Aji | Branch: feature/aji-user-e2e.
 */
public class UserCrossModuleAjiE2ETest extends BaseTest {

    private record CleanupRecord(String endpoint, String id) {}
    private record TempUserSession(String email, String userId, String token) {}

    private static String cachedPoolNik;

    private final ThreadLocal<List<CleanupRecord>> createdRecords = ThreadLocal.withInitial(ArrayList::new);
    private final ThreadLocal<List<String>> createdTempUserEmails = ThreadLocal.withInitial(ArrayList::new);

    @BeforeClass(alwaysRun = true)
    public void resolveSharedFixtureOnce() {
        cachedPoolNik = AdminApiHelper.findAvailableNikFromPool();
        logger.info("Initialized UserCrossModuleAjiE2ETest fixture: poolNik={}", cachedPoolNik);
    }

    private String resolvePoolNik() {
        return (cachedPoolNik != null && !cachedPoolNik.isBlank()) ? cachedPoolNik : Constants.VALID_NIK_POOL[0];
    }

    private void trackCleanup(String endpoint, String id) {
        if (id != null && !id.isBlank()) {
            createdRecords.get().add(new CleanupRecord(endpoint, id));
        }
    }

    private void trackTempUser(String email) {
        if (email != null && !email.isBlank()) {
            createdTempUserEmails.get().add(email);
        }
    }

    private TempUserSession provisionTempUserWithAdminUpliner(String prefix, int leaveAmount) {
        String email = prefix + "_" + System.currentTimeMillis() + "@mail.com";
        String userId = AdminApiHelper.createSelfRegisteredMobileUser(
                resolvePoolNik(), "SQA E2E Aji Temp", email, Constants.USER_PASSWORD_ENCODED);
        Assert.assertNotNull(userId, "Provisioning user uji terisolasi harus mengembalikan userId.");
        trackTempUser(email);

        boolean activated = AdminApiHelper.activateUserWithAdminUplinerAndLeave(userId, leaveAmount);
        Assert.assertTrue(activated, "Aktivasi user uji & penyetelan upliner Admin harus berhasil.");

        AdminApiHelper.ApiSession session = AdminApiHelper.loginAsUser(email, Constants.USER_PASSWORD_ENCODED);
        return new TempUserSession(email, session.userId(), session.token());
    }

    @AfterMethod(alwaysRun = true)
    public void cleanupCrossModuleE2EData() {
        try {
            if (getDriver() != null) {
                new AttendancePage(getDriver()).clearGeolocationOverride();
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

    private void loginInBrowser(String email) {
        UserLoginPage loginPage = new UserLoginPage(getDriver());
        String pass = SecurityUtil.decode(Constants.USER_PASSWORD_ENCODED);
        for (int attempt = 1; attempt <= 2; attempt++) {
            loginPage.navigateToLoginPage();
            loginPage.login(email, pass);
            if (loginPage.waitForRedirectToAbsent()) {
                return;
            }
        }
        Assert.fail("Login user uji [" + email + "] harus redirect ke /apps/absent.");
    }

    private String findTodayActivityIdByNotes(String token, String notesSnippet) {
        LocalDate todayUtc = LocalDate.now(ZoneOffset.UTC);
        String startIso = todayUtc.minusDays(1).toString();
        String endIso = todayUtc.plusDays(1).toString();
        Response res = AdminApiHelper.queryActivitiesByDateRange(token, startIso, endIso);
        if (res.getStatusCode() != 200) {
            return null;
        }
        List<Map<String, Object>> items = res.jsonPath().getList("data");
        if (items == null) {
            return null;
        }
        for (Map<String, Object> item : items) {
            Object notes = item.get("notes");
            if (notesSnippet == null || (notes != null && String.valueOf(notes).contains(notesSnippet))) {
                return String.valueOf(item.get("id"));
            }
        }
        return null;
    }

    @Test(priority = 155,
          description = "SIT_USR_UI_155: [E2E] Admin mengatur titik Absen Point geofence -> validasi radius Clock-In di /apps/absent mengikuti koordinat Admin",
          groups = {"regression", "positive"})
    public void testSIT_USR_UI_155_AdminGeofenceCoordinatesEnforcedOnClockIn() {
        double[] activeCoords = AdminApiHelper.getFirstActiveLocationCoordinates();
        double activeLat = activeCoords[0];
        double activeLon = activeCoords[1];

        TempUserSession activeUser = provisionTempUserWithAdminUpliner("e2e_geo_ok", 12);
        loginInBrowser(activeUser.email());

        AttendancePage attendance = new AttendancePage(getDriver());
        attendance.navigateToAbsentHome();

        // 1. Koordinat aktif dari GET /location-point -> WFO Clock-In berhasil
        attendance.setGeolocationOverride(activeLat, activeLon, 10);
        String validNotes = "Geofence Valid " + System.currentTimeMillis();
        String validFeedback = attendance.performClockIn(false, validNotes);
        String validActivityId = findTodayActivityIdByNotes(activeUser.token(), validNotes);
        trackCleanup(Constants.API_ACTIVITY_ENDPOINT, validActivityId);

        Assert.assertTrue(validFeedback.contains("Anda berhasil melakukan absen")
                        || validFeedback.contains("Berhasil Absen Masuk")
                        || validActivityId != null,
                "Clock-In WFO pada koordinat Absen Point aktif wajib berhasil. Feedback=["
                        + validFeedback + "], activityId=" + validActivityId);

        // 2. Uji koordinat jauh (Bandung) pada user terisolasi kedua -> WFO Clock-In wajib ditolak geofence
        TempUserSession farUser = provisionTempUserWithAdminUpliner("e2e_geo_far", 12);
        loginInBrowser(farUser.email());
        attendance.navigateToAbsentHome();
        attendance.setGeolocationOverride(-6.9175, 107.6191, 10);
        String farNotes = "Geofence Far " + System.currentTimeMillis();
        String farFeedback = attendance.performClockIn(false, farNotes);
        String farActivityId = findTodayActivityIdByNotes(farUser.token(), farNotes);
        if (farActivityId != null) {
            trackCleanup(Constants.API_ACTIVITY_ENDPOINT, farActivityId);
        }

        ExtentTestManager.logInfo("SIT_USR_UI_155 [Critical|P1] ActiveCoords=[" + activeLat + "," + activeLon
                + "], ValidFeedback=[" + validFeedback + "], validActivityId=" + validActivityId
                + ", FarFeedback=[" + farFeedback + "], farActivityId=" + farActivityId);

        Assert.assertFalse(farFeedback.contains("Anda berhasil melakukan absen")
                        || farFeedback.contains("Berhasil Absen Masuk"),
                "[STRICT QA DEFECT] Clock-In WFO pada koordinat jauh (-6.9175, 107.6191) di luar radius Absen Point wajib ditolak geofence, namun live meloloskan: "
                        + farFeedback);
        Assert.assertNull(farActivityId,
                "[STRICT QA DEFECT] Record absensi WFO di luar radius tidak boleh tercatat di backend.");
    }

    @Test(priority = 156,
          description = "SIT_USR_UI_156: [E2E] Karyawan melakukan Clock-In di /apps/absent -> data presensi langsung tercatat di /apps/absent/activity & GET /activity",
          groups = {"regression", "positive"})
    public void testSIT_USR_UI_156_ClockInSyncsToActivityLogAndApi() {
        double[] activeCoords = AdminApiHelper.getFirstActiveLocationCoordinates();
        TempUserSession user = provisionTempUserWithAdminUpliner("e2e_clk_act", 12);
        loginInBrowser(user.email());

        AttendancePage attendance = new AttendancePage(getDriver());
        attendance.navigateToAbsentHome();
        attendance.setGeolocationOverride(activeCoords[0], activeCoords[1], 10);

        String uniqueNotes = "ClockIn Sync E2E " + System.currentTimeMillis();
        String feedback = attendance.performClockIn(false, uniqueNotes);

        ActivityHistoryPage activityPage = new ActivityHistoryPage(getDriver());
        activityPage.navigateDirectToActivityPage();
        List<String> cardTexts = activityPage.getAllCardTexts();
        boolean foundInUi = cardTexts.stream()
                .anyMatch(t -> t.contains("Work From Office") && t.contains("Masuk pukul"));

        String apiActivityId = findTodayActivityIdByNotes(user.token(), null);
        trackCleanup(Constants.API_ACTIVITY_ENDPOINT, apiActivityId);

        ExtentTestManager.logInfo("SIT_USR_UI_156 [Critical|P1] Feedback=[" + feedback
                + "], foundInActivityUI=" + foundInUi + ", apiActivityId=" + apiActivityId);

        Assert.assertTrue(feedback.contains("Anda berhasil melakukan absen")
                        || feedback.contains("Berhasil Absen Masuk")
                        || foundInUi,
                "Clock-In di /apps/absent wajib berhasil. Feedback=" + feedback);
        Assert.assertTrue(foundInUi,
                "Presensi Clock-In baru wajib tampil di /apps/absent/activity. Cards=" + cardTexts);
        Assert.assertNotNull(apiActivityId,
                "Presensi Clock-In baru wajib langsung sinkron pada API GET /activity.");
    }

    @Test(priority = 157,
          description = "SIT_USR_UI_157: [E2E] Admin menyetujui Koreksi Absen -> badge status di /apps/absent/correction berubah menjadi Approved",
          groups = {"regression", "positive"})
    public void testSIT_USR_UI_157_AdminApproveCorrectionSyncsToUserUi() {
        TempUserSession user = provisionTempUserWithAdminUpliner("e2e_corr_app", 12);
        String dateIn = AdminApiHelper.pastDateYmd(1) + "T01:00:00.000Z";
        String dateOut = AdminApiHelper.pastDateYmd(1) + "T10:00:00.000Z";
        String correctionId = AdminApiHelper.createPendingCorrectionForUser(
                user.token(), user.userId(), dateIn, dateOut, false);
        Assert.assertNotNull(correctionId, "Seeding koreksi absen harus berhasil.");
        trackCleanup(Constants.API_CORRECTIONS_ENDPOINT, correctionId);

        Assert.assertTrue(AdminApiHelper.reviewCorrectionAsAdmin(correctionId, true, null),
                "Hybrid Admin Approve koreksi absen harus berhasil.");

        loginInBrowser(user.email());
        CorrectionPage page = new CorrectionPage(getDriver());
        page.navigateDirectToCorrectionPage();

        String approvedCard = page.findCardTextByStatus("Approved");
        ExtentTestManager.logInfo("SIT_USR_UI_157 [Critical|P1] Approved card=[" + approvedCard + "]");

        Assert.assertFalse(approvedCard.isEmpty(),
                "Badge status 'Approved' pada kartu /apps/absent/correction wajib tampil setelah disetujui Admin. Cards="
                        + page.getAllCardTexts());
    }

    @Test(priority = 158,
          description = "SIT_USR_UI_158: [E2E] Admin menolak Koreksi Absen dengan catatan -> status Rejected & Notes tampil di /apps/absent/correction",
          groups = {"regression", "positive"})
    public void testSIT_USR_UI_158_AdminRejectCorrectionWithNotesSyncsToUserUi() {
        TempUserSession user = provisionTempUserWithAdminUpliner("e2e_corr_rej", 12);
        String dateIn = AdminApiHelper.pastDateYmd(2) + "T01:00:00.000Z";
        String dateOut = AdminApiHelper.pastDateYmd(2) + "T10:00:00.000Z";
        String correctionId = AdminApiHelper.createPendingCorrectionForUser(
                user.token(), user.userId(), dateIn, dateOut, true);
        Assert.assertNotNull(correctionId, "Seeding koreksi absen harus berhasil.");
        trackCleanup(Constants.API_CORRECTIONS_ENDPOINT, correctionId);

        String rejectReason = "Tolak koreksi QA " + (System.currentTimeMillis() % 100000);
        Assert.assertTrue(AdminApiHelper.reviewCorrectionAsAdmin(correctionId, false, rejectReason),
                "Hybrid Admin Reject koreksi absen harus berhasil.");

        loginInBrowser(user.email());
        CorrectionPage page = new CorrectionPage(getDriver());
        page.navigateDirectToCorrectionPage();

        WebElement rejectedCardEl = page.findCardElementByStatus("Rejected");
        Assert.assertNotNull(rejectedCardEl,
                "Kartu koreksi berstatus 'Rejected' wajib tampil di /apps/absent/correction. Cards="
                        + page.getAllCardTexts());
        if (page.isLihatSelengkapnyaDisplayedOnCard(rejectedCardEl)) {
            page.clickLihatSelengkapnyaOnCard(rejectedCardEl);
        }
        String rejectedCardText = page.findCardTextByStatus("Rejected");
        ExtentTestManager.logInfo("SIT_USR_UI_158 [Critical|P1] Rejected card=[" + rejectedCardText + "]");

        Assert.assertTrue(rejectedCardText.contains("Rejected") && rejectedCardText.contains(rejectReason),
                "[STRICT QA DEFECT] Status 'Rejected' beserta catatan penolakan Admin (reject_reason) wajib tampil di /apps/absent/correction, namun kartu live merender 'Notes : -'. Aktual:\n"
                        + rejectedCardText);
    }

    @Test(priority = 159,
          description = "SIT_USR_UI_159: [E2E] Admin menyetujui/menolak Lembur -> status di /apps/absent/overtime-client berubah sesuai keputusan Admin",
          groups = {"regression", "positive"})
    public void testSIT_USR_UI_159_AdminApproveAndRejectOvertimeSyncsToUserUi() {
        TempUserSession user = provisionTempUserWithAdminUpliner("e2e_ot_e2e", 12);

        String approvedNotes = "Lembur Approve E2E " + (System.currentTimeMillis() % 100000);
        String approvedId = AdminApiHelper.createPendingOvertimeForUser(
                user.token(), user.userId(),
                AdminApiHelper.isoUtcTimestamp(2, 11),
                AdminApiHelper.isoUtcTimestamp(2, 14),
                approvedNotes);
        Assert.assertNotNull(approvedId, "Seeding lembur untuk approve harus berhasil.");
        trackCleanup(Constants.API_OVERTIME_ENDPOINT, approvedId);
        Assert.assertTrue(AdminApiHelper.reviewOvertimeAsAdmin(approvedId, true, null),
                "Hybrid Admin Approve lembur harus berhasil.");

        String rejectedNotes = "Lembur Reject E2E " + (System.currentTimeMillis() % 100000);
        String rejectReason = "Lembur belum disetujui proyek " + (System.currentTimeMillis() % 100000);
        String rejectedId = AdminApiHelper.createPendingOvertimeForUser(
                user.token(), user.userId(),
                AdminApiHelper.isoUtcTimestamp(3, 11),
                AdminApiHelper.isoUtcTimestamp(3, 14),
                rejectedNotes);
        Assert.assertNotNull(rejectedId, "Seeding lembur untuk reject harus berhasil.");
        trackCleanup(Constants.API_OVERTIME_ENDPOINT, rejectedId);
        Assert.assertTrue(AdminApiHelper.reviewOvertimeAsAdmin(rejectedId, false, rejectReason),
                "Hybrid Admin Reject lembur harus berhasil.");

        loginInBrowser(user.email());
        OvertimePage page = new OvertimePage(getDriver());
        page.navigateDirectToOvertimePage();

        String approvedCard = page.findCardTextByStatus("Approved");
        String rejectedCard = page.findCardTextByStatus("Rejected");
        ExtentTestManager.logInfo("SIT_USR_UI_159 [Critical|P1] ApprovedCard=[" + approvedCard
                + "], RejectedCard=[" + rejectedCard + "]");

        Assert.assertTrue(approvedCard.contains("Approved") && approvedCard.contains(approvedNotes),
                "Kartu lembur Approved wajib tersinkron di /apps/absent/overtime-client. Aktual:\n" + approvedCard);
        Assert.assertTrue(rejectedCard.contains("Rejected")
                        && rejectedCard.contains(rejectedNotes)
                        && rejectedCard.contains(rejectReason),
                "Kartu lembur Rejected beserta Reject Notes wajib tersinkron di /apps/absent/overtime-client. Aktual:\n"
                        + rejectedCard);
    }

    @Test(priority = 160,
          description = "SIT_USR_UI_160: [E2E] Karyawan hasil Pendaftaran User Admin dengan Jumlah Cuti=12 -> cek Tab Info Cuti & ajukan Cuti di /apps/absent/leave-client [KNOWN DEFECT]",
          groups = {"regression", "positive"})
    public void testSIT_USR_UI_160_AdminCreatedLeaveQuotaSyncToLeaveClient() {
        TempUserSession user = provisionTempUserWithAdminUpliner("e2e_cuti12", 12);
        String userId = user.userId();

        Response projRes = AdminApiHelper.queryProjectLeaveByUserAsAdmin(userId);
        int apiTotalCuti = -1;
        try {
            apiTotalCuti = projRes.jsonPath().getInt("total_cuti");
        } catch (Exception ignored) {
        }

        loginInBrowser(user.email());
        LeaveAndSickPage leavePage = new LeaveAndSickPage(getDriver());
        leavePage.navigateDirectToLeave();
        leavePage.openLeaveDrawer();
        leavePage.clickInfoCutiTab();
        Map<String, Integer> metrics = leavePage.getInfoCutiMetricsMap();
        int uiTotalCuti = metrics.getOrDefault("Total Cuti", 0);

        ExtentTestManager.logInfo("SIT_USR_UI_160 [Critical|P1 Known Defect] userId=" + userId
                + ", GET /project-leave HTTP=" + projRes.getStatusCode() + " total_cuti=" + apiTotalCuti
                + ", UI Info Cuti metrics=" + metrics);

        Assert.assertEquals(uiTotalCuti, 12,
                "[STRICT QA DEFECT] Kuota cuti (leave_amount=12) dari Pendaftaran User Admin wajib masuk ke Tab 'Info Cuti' (/apps/absent/leave-client) dan GET /project-leave/{userId}, namun live mengembalikan Total Cuti="
                        + uiTotalCuti + " (API total_cuti=" + apiTotalCuti + ").");
    }
}
