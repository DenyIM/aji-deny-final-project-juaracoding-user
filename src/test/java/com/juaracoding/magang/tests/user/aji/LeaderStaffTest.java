package com.juaracoding.magang.tests.user.aji;

import com.juaracoding.magang.BaseTest;
import com.juaracoding.magang.api.helper.AdminApiHelper;
import com.juaracoding.magang.pages.user.aji.LeaderStaffPage;
import com.juaracoding.magang.pages.user.deny.UserLoginPage;
import com.juaracoding.magang.reports.ExtentTestManager;
import com.juaracoding.magang.utils.Constants;
import com.juaracoding.magang.utils.SecurityUtil;
import org.testng.Assert;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Pengujian Web UI Selenium untuk fitur Leader-Staff & Approval Bawahan
 * (/apps/absent/staff, /apps/absent/leave/[id], /apps/absent/overtime/[id]).
 * Cakupan skenario: SIT_USR_UI_142 s/d SIT_USR_UI_149 (8 Test Cases).
 * Penanggung jawab: Tester Aji | Branch: feature/aji-user-leader-staff.
 */
public class LeaderStaffTest extends BaseTest {

    private record CleanupRecord(String endpoint, String id) {}
    private record SubordinateSession(String email, String userId, String token) {}

    private static String cachedPoolNik;
    private static String leaderUserId;
    private final ThreadLocal<List<CleanupRecord>> createdRecords = ThreadLocal.withInitial(ArrayList::new);
    private final ThreadLocal<List<String>> createdSubordinateEmails = ThreadLocal.withInitial(ArrayList::new);

    @BeforeClass(alwaysRun = true)
    public void resolveLeaderAndPoolNikOnce() {
        cachedPoolNik = AdminApiHelper.findAvailableNikFromPool();
        AdminApiHelper.ApiSession leaderSession = AdminApiHelper.loginAsDefaultUser();
        leaderUserId = leaderSession.userId();
        logger.info("Resolved Leader userId=[{}], cachedPoolNik=[{}]", leaderUserId, cachedPoolNik);
    }

    private void trackCleanup(String endpoint, String id) {
        if (id != null && !id.isBlank()) {
            createdRecords.get().add(new CleanupRecord(endpoint, id));
        }
    }

    private SubordinateSession provisionSubordinateWithLeave(String prefix, int leaveAmount) {
        String email = prefix + "_" + System.currentTimeMillis() + "@mail.com";
        String nik = (cachedPoolNik != null && !cachedPoolNik.isBlank()) ? cachedPoolNik : Constants.VALID_NIK_POOL[0];
        String userId = AdminApiHelper.createSelfRegisteredMobileUser(
                nik, "SQA Staff Temp", email, Constants.USER_PASSWORD_ENCODED);
        Assert.assertNotNull(userId, "Provisioning user bawahan sementara gagal.");
        createdSubordinateEmails.get().add(email);
        boolean activated = AdminApiHelper.activateUserWithCustomUplinerAndLeave(userId, leaderUserId, leaveAmount);
        Assert.assertTrue(activated, "Aktivasi bawahan sementara dengan upliner Leader gagal.");
        AdminApiHelper.ApiSession session = AdminApiHelper.loginAsUser(email, Constants.USER_PASSWORD_ENCODED);
        return new SubordinateSession(email, session.userId(), session.token());
    }

    @AfterMethod(alwaysRun = true)
    public void cleanupSubordinateAndTransactions() {
        List<CleanupRecord> records = createdRecords.get();
        try {
            for (CleanupRecord r : records) {
                AdminApiHelper.cleanupRecordQuietly(r.endpoint(), r.id());
                if (Constants.API_REQUEST_LEAVE_ENDPOINT.equals(r.endpoint())) {
                    AdminApiHelper.cancelPendingLeaveAsAdmin(r.id());
                }
            }
        } finally {
            records.clear();
            createdRecords.remove();
        }
        List<String> emails = createdSubordinateEmails.get();
        try {
            for (String email : emails) {
                AdminApiHelper.cleanupUserByEmailQuietly(email);
            }
        } finally {
            emails.clear();
            createdSubordinateEmails.remove();
        }
    }

    private LeaderStaffPage loginAsLeader() {
        UserLoginPage loginPage = new UserLoginPage(getDriver());
        loginPage.navigateToLoginPage();
        loginPage.loginWithDefaultUser();
        Assert.assertTrue(loginPage.waitForRedirectToAbsent(),
                "Prasyarat login Leader gagal menuju /apps/absent. URL aktual: " + loginPage.getCurrentUrl());
        return new LeaderStaffPage(getDriver());
    }

    private String seedPendingLeaveForSubordinate(SubordinateSession sub, int dayOffset, String notes) {
        String leaveTypeId = AdminApiHelper.getPreferredLeaveTypeId(sub.token());
        Assert.assertNotNull(leaveTypeId, "Leave type ID untuk seeding cuti bawahan wajib tersedia.");
        String dateYmd = LocalDate.now().plusDays(dayOffset).toString();
        String leaveId = AdminApiHelper.createPendingLeave(
                sub.email(), Constants.USER_PASSWORD_ENCODED, leaveTypeId, dateYmd, dateYmd, notes);
        Assert.assertNotNull(leaveId, "Seeding pengajuan cuti bawahan via BFF gagal.");
        trackCleanup(Constants.API_REQUEST_LEAVE_ENDPOINT, leaveId);
        return leaveId;
    }

    @Test(priority = 142,
          description = "SIT_USR_UI_142: Buka menu 'Staff' (/apps/absent/staff) sebagai akun isLeader -> daftar staff, tombol aksi titik tiga, & InfiniteScroll",
          groups = {"smoke", "regression", "positive"})
    public void testSIT_USR_UI_142_OpenStaffListAndVerifyCards() {
        provisionSubordinateWithLeave("staff_list", 12);
        LeaderStaffPage page = loginAsLeader();
        page.navigateToStaffPage();

        int count = page.getStaffCardCount();
        List<String> cards = page.getStaffCardTexts();
        ExtentTestManager.logInfo("SIT_USR_UI_142 [High|P1] Staff count=" + count + ", firstCard=" + (cards.isEmpty() ? "-" : cards.get(0)));

        Assert.assertTrue(page.isViewStaffHeaderDisplayed(), "Header 'View Staff' harus tampil.");
        Assert.assertTrue(page.isBackButtonDisplayed(), "Tombol '<' kembali pada View Staff harus tampil.");
        Assert.assertTrue(count >= 1, "Daftar staff wajib memuat minimal 1 bawahan aktif. Aktual=" + count);
        Assert.assertTrue(page.hasStaffPhotoElements(), "Foto profil staff wajib dirender pada kartu.");
        Assert.assertTrue(cards.stream().anyMatch(c -> c.contains("SQA Staff Temp")),
                "Kartu bawahan 'SQA Staff Temp' wajib tampil pada daftar staff. Cards=" + cards);

        page.scrollStaffListContainer();
        Assert.assertTrue(page.getStaffCardCount() >= count, "Scroll daftar staff tidak boleh error.");
    }

    @Test(priority = 143,
          description = "SIT_USR_UI_143: Klik aksi 'Lihat Absen' pada menu titik tiga staff membuka /apps/absent/staff/absen/[id]",
          groups = {"regression", "positive"})
    public void testSIT_USR_UI_143_ThreeDotsLihatAbsenOpensStaffAttendance() {
        provisionSubordinateWithLeave("staff_absen", 12);
        LeaderStaffPage page = loginAsLeader();
        page.navigateToStaffPage();
        page.openThreeDotsMenuForStaff("SQA Staff Temp");
        page.clickMenuItem("Lihat Absen");
        page.waitForStaffAbsenUrl();

        String url = page.getCurrentUrl();
        ExtentTestManager.logInfo("SIT_USR_UI_143 [High|P1] Navigated URL=[" + url + "]");
        Assert.assertTrue(url.contains("/apps/absent/staff/absen/"),
                "Aksi 'Lihat Absen' wajib membuka /apps/absent/staff/absen/[id]. Aktual: " + url);

        page.clickBackButton();
        Assert.assertTrue(page.getCurrentUrl().contains("/apps/absent/staff"),
                "Tombol '<' dari halaman absensi staff wajib kembali ke /apps/absent/staff.");
    }

    @Test(priority = 144,
          description = "SIT_USR_UI_144: Klik aksi 'Sisa Cuti' pada menu titik tiga staff membuka drawer 'Informasi Cuti Staff' (6 metrik)",
          groups = {"regression", "positive"})
    public void testSIT_USR_UI_144_ThreeDotsSisaCutiOpensSixLeaveMetricsDrawer() {
        provisionSubordinateWithLeave("staff_cuti", 12);
        LeaderStaffPage page = loginAsLeader();
        page.navigateToStaffPage();
        page.openThreeDotsMenuForStaff("SQA Staff Temp");
        page.clickMenuItem("Sisa Cuti");

        String drawerText = page.waitForSisaCutiDrawerText();
        ExtentTestManager.logInfo("SIT_USR_UI_144 [High|P1] Drawer Sisa Cuti=[" + drawerText + "]");

        Assert.assertTrue(drawerText.contains("Informasi Cuti Staff"), "Judul drawer 'Informasi Cuti Staff' wajib tampil.");
        Assert.assertTrue(drawerText.contains("Total Cuti")
                        && drawerText.contains("Total cuti tersedia")
                        && drawerText.contains("Total cuti bersama")
                        && drawerText.contains("Total cuti disetujui")
                        && drawerText.contains("Total cuti yang sedang diajukan")
                        && drawerText.contains("Total sisa cuti"),
                "Drawer Sisa Cuti Staff wajib memuat ke-6 metrik kuota cuti. Aktual:\n" + drawerText);
        page.closeSisaCutiDrawer();
    }

    @Test(priority = 145,
          description = "SIT_USR_UI_145: Uji opsi menu titik tiga 'Lihat Staff' (/staff/[id]) & 'Lihat Absen Staff' (/staff/absen-staff/[id]) + status disabled level 1",
          groups = {"regression", "positive"})
    public void testSIT_USR_UI_145_VerifyStaffSubMenuOptionsAndLevelDisabledState() {
        provisionSubordinateWithLeave("staff_lvl", 12);
        LeaderStaffPage page = loginAsLeader();
        page.navigateToStaffPage();
        page.openThreeDotsMenuForStaff("SQA Staff Temp");

        boolean lihatAbsenStaffVisible = page.isMenuItemDisplayed("Lihat Absen Staff");
        boolean lihatStaffVisible = page.isMenuItemDisplayed("Lihat Staff");
        boolean lihatAbsenStaffDisabled = page.isMenuItemDisabled("Lihat Absen Staff");
        boolean lihatStaffDisabled = page.isMenuItemDisabled("Lihat Staff");
        ExtentTestManager.logInfo("SIT_USR_UI_145 [Medium|P2] LihatAbsenStaff(visible=" + lihatAbsenStaffVisible
                + ", disabled=" + lihatAbsenStaffDisabled + "), LihatStaff(visible=" + lihatStaffVisible
                + ", disabled=" + lihatStaffDisabled + ")");

        Assert.assertTrue(lihatAbsenStaffVisible && lihatStaffVisible,
                "Item menu 'Lihat Absen Staff' dan 'Lihat Staff' wajib tampil pada menu titik tiga.");

        if (!lihatAbsenStaffDisabled) {
            page.clickMenuItem("Lihat Absen Staff");
            Assert.assertTrue(page.getCurrentUrl().contains("/apps/absent/staff/absen-staff/"),
                    "Jika enabled, klik 'Lihat Absen Staff' wajib membuka /apps/absent/staff/absen-staff/[id].");
        } else {
            Assert.assertTrue(lihatStaffDisabled,
                    "Pada job_level 1, 'Lihat Absen Staff' dan 'Lihat Staff' keduanya berstatus disabled.");
        }
    }

    @Test(priority = 146,
          description = "SIT_USR_UI_146: Leader membuka detail cuti bawahan (/apps/absent/leave/[id]) & melakukan 'Approval' -> 'Ya'",
          groups = {"smoke", "regression", "positive"})
    public void testSIT_USR_UI_146_LeaderApproveSubordinateLeave() {
        SubordinateSession sub = provisionSubordinateWithLeave("staff_lv_app", 12);
        String leaveId = seedPendingLeaveForSubordinate(sub, 15, "Cuti tahunan untuk approval leader");

        LeaderStaffPage page = loginAsLeader();
        page.navigateToLeaveDetail(leaveId);
        Assert.assertTrue(page.isApprovalButtonDisplayed(), "Tombol 'Approval' wajib tampil pada cuti Pending.");

        page.clickApprovalButton();
        String dialogText = page.getDialogText();
        Assert.assertTrue(dialogText.contains("Apakah anda ingin approval user"),
                "Dialog konfirmasi 'Apakah anda ingin approval user ... ?' wajib tampil. Aktual: " + dialogText);

        String snackbar = page.confirmDialogYaAndCaptureSnackbar();
        ExtentTestManager.logInfo("SIT_USR_UI_146 [High|P1] Snackbar=[" + snackbar + "]");
        Assert.assertTrue(snackbar.contains("Berhasil Approved"),
                "Snackbar 'Berhasil Approved' wajib muncul. Aktual: " + snackbar);

        boolean becameApproved = page.waitForStatusText("Approved");
        ExtentTestManager.logInfo("SIT_USR_UI_146 [High|P1] becameApproved=" + becameApproved);
        Assert.assertTrue(becameApproved, "Status detail cuti wajib berubah menjadi 'Approved'.");
        Assert.assertFalse(page.isApprovalButtonDisplayed(), "Tombol Approval wajib hilang setelah di-approve.");
    }

    @Test(priority = 147,
          description = "SIT_USR_UI_147: Leader melakukan 'Reject' cuti bawahan di /apps/absent/leave/[id] dengan mengisi Catatan Reject -> 'Ya'",
          groups = {"regression", "positive"})
    public void testSIT_USR_UI_147_LeaderRejectSubordinateLeaveWithNotes() {
        SubordinateSession sub = provisionSubordinateWithLeave("staff_lv_rej", 12);
        String leaveId = seedPendingLeaveForSubordinate(sub, 18, "Cuti tahunan untuk reject leader");

        LeaderStaffPage page = loginAsLeader();
        page.navigateToLeaveDetail(leaveId);
        page.clickRejectButton();
        String rejectReason = "Ditolak oleh leader QA " + System.currentTimeMillis();
        page.enterRejectNotes(rejectReason);

        String snackbar = page.confirmDialogYaAndCaptureSnackbar();
        ExtentTestManager.logInfo("SIT_USR_UI_147 [High|P1] Snackbar=[" + snackbar + "]");
        Assert.assertTrue(snackbar.contains("Berhasil Reject"),
                "Snackbar 'Berhasil Reject' wajib muncul. Aktual: " + snackbar);

        boolean becameRejected = page.waitForStatusText("Rejected");
        String bodyText = page.getPageBodyText();
        ExtentTestManager.logInfo("SIT_USR_UI_147 [High|P1] becameRejected=" + becameRejected);

        Assert.assertTrue(becameRejected, "Status detail cuti wajib berubah menjadi 'Rejected'.");
        Assert.assertTrue(bodyText.contains(rejectReason),
                "Catatan Reject dari leader wajib tampil di halaman detail cuti. Aktual:\n" + bodyText);
    }

    @Test(priority = 148,
          description = "SIT_USR_UI_148: Submit modal 'Reject User' tanpa Catatan Reject (#reject_notes kosong) & uji tombol 'Tidak' batalkan modal",
          groups = {"regression", "negative"})
    public void testSIT_USR_UI_148_RejectEmptyNotesBlockedAndTidakCancelsModal() {
        SubordinateSession sub = provisionSubordinateWithLeave("staff_lv_neg", 12);
        String leaveId = seedPendingLeaveForSubordinate(sub, 20, "Cuti uji validasi reject kosong");

        LeaderStaffPage page = loginAsLeader();
        page.navigateToLeaveDetail(leaveId);
        page.clickRejectButton();
        page.clickDialogYaWithoutWaitingSuccess();

        String validationMsg = page.getRejectNotesValidationMessage();
        ExtentTestManager.logInfo("SIT_USR_UI_148 [Medium|P2] validationMessage=[" + validationMsg + "], dialogOpen=" + page.isDialogDisplayed());
        Assert.assertTrue(!validationMsg.isEmpty() && page.isDialogDisplayed(),
                "HTML5 required pada #reject_notes wajib menahan submit reject kosong dan modal tetap terbuka.");

        page.clickDialogTidakButton();
        Assert.assertFalse(page.isDialogDisplayed(), "Tombol 'Tidak' wajib menutup modal Reject User.");
        Assert.assertTrue(page.getPageBodyText().contains("Menunggu approval"),
                "Status cuti wajib tetap 'Menunggu approval' setelah modal dibatalkan.");
    }

    @Test(priority = 149,
          description = "SIT_USR_UI_149: Leader membuka detail lembur bawahan (/apps/absent/overtime/[id]) & menguji modal 'Approval'/'Reject'",
          groups = {"regression", "positive"})
    public void testSIT_USR_UI_149_LeaderVerifyAndApproveSubordinateOvertimeDetail() {
        SubordinateSession sub = provisionSubordinateWithLeave("staff_ot", 12);
        String otNotes = "Lembur bawahan untuk verifikasi leader " + System.currentTimeMillis();
        String overtimeId = AdminApiHelper.createPendingOvertimeForUser(
                sub.token(), sub.userId(),
                AdminApiHelper.isoUtcTimestamp(2, 11),
                AdminApiHelper.isoUtcTimestamp(2, 14),
                otNotes);
        Assert.assertNotNull(overtimeId, "Seeding lembur bawahan gagal.");
        trackCleanup(Constants.API_OVERTIME_ENDPOINT, overtimeId);

        LeaderStaffPage page = loginAsLeader();
        page.navigateToOvertimeDetail(overtimeId);
        String bodyBefore = page.getPageBodyText();
        Assert.assertTrue(bodyBefore.contains(otNotes) && bodyBefore.contains("Menunggu approval"),
                "Detail lembur bawahan wajib menampilkan catatan & status 'Menunggu approval'. Aktual:\n" + bodyBefore);
        Assert.assertTrue(page.isApprovalButtonDisplayed() && page.isRejectButtonDisplayed(),
                "Tombol 'Approval' dan 'Reject' wajib tampil pada detail lembur bawahan Pending.");

        page.clickRejectButton();
        Assert.assertTrue(page.isDialogDisplayed(), "Modal 'Reject' pada detail lembur wajib terbuka.");
        page.clickDialogTidakButton();
        Assert.assertFalse(page.isDialogDisplayed(), "Tombol 'Tidak' wajib menutup modal Reject lembur.");

        page.clickApprovalButton();
        String snackbar = page.confirmDialogYaAndCaptureSnackbar();
        boolean becameApproved = page.waitForStatusText("Approved");
        ExtentTestManager.logInfo("SIT_USR_UI_149 [High|P1] Snackbar=[" + snackbar + "], becameApproved=" + becameApproved);

        Assert.assertTrue(snackbar.contains("Berhasil Approved"),
                "Snackbar 'Berhasil Approved' pada detail lembur wajib tampil. Aktual: " + snackbar);
        Assert.assertTrue(becameApproved, "Status detail lembur bawahan wajib berubah menjadi 'Approved'.");
    }
}
