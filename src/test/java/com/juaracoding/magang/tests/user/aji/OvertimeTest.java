package com.juaracoding.magang.tests.user.aji;

import com.juaracoding.magang.BaseTest;
import com.juaracoding.magang.api.helper.AdminApiHelper;
import com.juaracoding.magang.pages.user.aji.OvertimePage;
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
 * Pengujian Web UI Selenium untuk fitur Pengajuan & Riwayat Lembur Karyawan
 * (https://magang.dikahadir.com/apps/absent/overtime-client).
 * Cakupan skenario: SIT_USR_UI_092 s/d SIT_USR_UI_102 (11 Test Cases).
 * Penanggung jawab: Tester Aji | Branch: feature/aji-user-overtime.
 */
public class OvertimeTest extends BaseTest {

    private record CleanupRecord(String endpoint, String id) {}
    private record TempUserSession(String email, String userId, String token) {}

    private static String cachedPoolNik;
    private final ThreadLocal<List<CleanupRecord>> createdRecords = ThreadLocal.withInitial(ArrayList::new);
    private final ThreadLocal<List<String>> createdTempUserEmails = ThreadLocal.withInitial(ArrayList::new);

    @BeforeClass(alwaysRun = true)
    public void resolvePoolNikOnce() {
        cachedPoolNik = AdminApiHelper.findAvailableNikFromPool();
        logger.info("Resolved cached NIK for OvertimeTest isolated user seeding: {}", cachedPoolNik);
    }

    private void trackCleanup(String endpoint, String id) {
        if (id != null && !id.isBlank()) {
            createdRecords.get().add(new CleanupRecord(endpoint, id));
        }
    }

    private TempUserSession provisionTempUserWithAdminUpliner(String prefix) {
        String email = prefix + "_" + System.currentTimeMillis() + "@mail.com";
        String nik = (cachedPoolNik != null && !cachedPoolNik.isBlank()) ? cachedPoolNik : Constants.VALID_NIK_POOL[0];
        String userId = AdminApiHelper.createSelfRegisteredMobileUser(
                nik, "SQA Overtime Temp", email, Constants.USER_PASSWORD_ENCODED);
        Assert.assertNotNull(userId, "Provisioning user sementara untuk Lembur gagal.");
        createdTempUserEmails.get().add(email);
        boolean activated = AdminApiHelper.activateUserWithAdminUpliner(userId);
        Assert.assertTrue(activated, "Aktivasi user sementara & upliner Admin gagal.");
        AdminApiHelper.ApiSession session = AdminApiHelper.loginAsUser(email, Constants.USER_PASSWORD_ENCODED);
        return new TempUserSession(email, session.userId(), session.token());
    }

    @AfterMethod(alwaysRun = true)
    public void cleanupSeededAndSubmittedOvertimes() {
        List<CleanupRecord> records = createdRecords.get();
        try {
            for (CleanupRecord r : records) {
                AdminApiHelper.cleanupRecordQuietly(r.endpoint(), r.id());
            }
        } finally {
            records.clear();
            createdRecords.remove();
        }
        List<String> tempEmails = createdTempUserEmails.get();
        try {
            for (String email : tempEmails) {
                AdminApiHelper.cleanupUserByEmailQuietly(email);
            }
        } finally {
            tempEmails.clear();
            createdTempUserEmails.remove();
        }
    }

    private OvertimePage loginAndNavigateViaMenu(String email) {
        UserLoginPage loginPage = new UserLoginPage(getDriver());
        loginPage.navigateToLoginPage();
        loginPage.login(email, SecurityUtil.decode(Constants.USER_PASSWORD_ENCODED));
        Assert.assertTrue(loginPage.waitForRedirectToAbsent(),
                "Prasyarat login User gagal menuju /apps/absent. URL aktual: " + loginPage.getCurrentUrl());
        OvertimePage page = new OvertimePage(getDriver());
        page.navigateFromAbsentHome();
        return page;
    }

    private String seedOvertimeForUser(String userToken, String userId, String inIso, String outIso, String notes) {
        return AdminApiHelper.createPendingOvertimeForUser(userToken, userId, inIso, outIso, notes);
    }

    @Test(priority = 92,
          description = "SIT_USR_UI_092: Navigasi dari Menu 'Lembur' ke /apps/absent/overtime-client & verifikasi header + 'Total : N'",
          groups = {"smoke", "regression", "positive"})
    public void testSIT_USR_UI_092_NavigateToOvertimePageAndVerifyHeader() {
        OvertimePage page = loginAndNavigateViaMenu(Constants.USER_EMAIL);
        String currentUrl = page.getCurrentUrl();
        String totalText = page.getTotalText();
        ExtentTestManager.logInfo("SIT_USR_UI_092 [Medium|P2] URL=[" + currentUrl + "], Total=[" + totalText + "]");

        Assert.assertTrue(currentUrl.contains("/apps/absent/overtime-client"),
                "URL harus mengarah ke /apps/absent/overtime-client. Aktual: " + currentUrl);
        Assert.assertTrue(page.isHeaderDisplayed(), "Header 'Halaman Lembur' harus tampil.");
        Assert.assertTrue(page.isBackButtonDisplayed(), "Tombol kembali pada header harus tampil.");
        Assert.assertTrue(page.isListOvertimeHeadingDisplayed(), "Heading 'List Overtime' harus tampil.");
        Assert.assertTrue(totalText.startsWith("Total :"), "Counter 'Total : N' harus tampil. Aktual: " + totalText);
    }

    @Test(priority = 93,
          description = "SIT_USR_UI_093: Klik tombol 'Ajukan Lembur' membuka SwipeableDrawer dengan field Jam masuk, Jam keluar, Catatan, Reset & Ajukan",
          groups = {"regression", "positive"})
    public void testSIT_USR_UI_093_ClickAjukanLemburOpensDrawer() {
        OvertimePage page = loginAndNavigateViaMenu(Constants.USER_EMAIL);
        page.openOvertimeDrawer();
        ExtentTestManager.logInfo("SIT_USR_UI_093 [Medium|P2] SwipeableDrawer open=" + page.isDrawerOpen());

        Assert.assertTrue(page.isDrawerOpen(), "SwipeableDrawer 'Ajukan Lembur' harus terbuka.");
        Assert.assertTrue(page.isDrawerFormFieldsVisible(),
                "Drawer 'Ajukan Lembur' wajib menampilkan Jam masuk, Jam keluar, Catatan, tombol Reset, dan Ajukan.");
    }

    @Test(priority = 94,
          description = "SIT_USR_UI_094: Submit Pengajuan Lembur valid (Jam masuk < Jam keluar & Catatan >= 5 karakter)",
          groups = {"smoke", "regression", "positive"})
    public void testSIT_USR_UI_094_SubmitValidOvertimeRequest() {
        TempUserSession tempUser = provisionTempUserWithAdminUpliner("ot_valid");
        OvertimePage page = loginAndNavigateViaMenu(tempUser.email());
        page.openOvertimeDrawer();

        int todayDay = LocalDate.now().getDayOfMonth();
        String expectedNotes = "Lembur penyelesaian rilis QA " + System.currentTimeMillis();
        page.selectOvertimeInDateTime(todayDay, 18, 0);
        page.selectOvertimeOutDateTime(todayDay, 20, 30);
        page.enterNotes(expectedNotes);

        String snackbar = page.submitDrawerAndCaptureSnackbar();
        String submittedId = AdminApiHelper.findLatestUserOvertimeId(tempUser.token(), tempUser.userId());
        trackCleanup(Constants.API_OVERTIME_ENDPOINT, submittedId);
        ExtentTestManager.logInfo("SIT_USR_UI_094 [High|P1] Snackbar=[" + snackbar + "], submittedId=" + submittedId);

        Assert.assertTrue(snackbar.contains("Berhasil"),
                "Snackbar sukses pengajuan lembur wajib muncul. Aktual: " + snackbar);

        page.navigateDirectToOvertimePage();
        Assert.assertFalse(page.isDrawerOpen(), "Drawer harus tertutup setelah submit berhasil.");
        List<String> cards = page.getAllCardTexts();
        Assert.assertFalse(cards.isEmpty(), "Kartu lembur baru wajib tampil di 'List Overtime'.");
        Assert.assertTrue(cards.get(0).contains(expectedNotes) && cards.get(0).contains("Menunggu Approval"),
                "Kartu baru wajib memuat Catatan & Status 'Menunggu Approval'. Aktual:\n" + cards.get(0));
    }

    @Test(priority = 95,
          description = "SIT_USR_UI_095: Submit form Lembur dengan Jam Keluar lebih kecil dari Jam Masuk (overtime_in > overtime_out)",
          groups = {"regression", "negative"})
    public void testSIT_USR_UI_095_SubmitOvertimeWithInGreaterThanOutRejected() {
        TempUserSession tempUser = provisionTempUserWithAdminUpliner("ot_range");
        OvertimePage page = loginAndNavigateViaMenu(tempUser.email());
        page.openOvertimeDrawer();

        int todayDay = LocalDate.now().getDayOfMonth();
        page.selectOvertimeInDateTime(todayDay, 20, 0);
        page.selectOvertimeOutDateTime(todayDay, 18, 0);
        page.enterNotes("Catatan valid minimal 5 huruf");
        page.clickDrawerSubmitButton();

        String snackbar = page.getSnackbarMessage();
        String leakedId = AdminApiHelper.findLatestUserOvertimeId(tempUser.token(), tempUser.userId());
        trackCleanup(Constants.API_OVERTIME_ENDPOINT, leakedId);
        ExtentTestManager.logInfo("SIT_USR_UI_095 [Medium|P2] Snackbar=[" + snackbar + "], leakedId=" + leakedId);

        Assert.assertTrue(snackbar.contains("Tanggal Waktu Masuk tidak boleh lebih dari Tanggal Waktu keluar"),
                "Snackbar error 'Tanggal Waktu Masuk tidak boleh lebih dari Tanggal Waktu keluar' wajib tampil. Aktual: " + snackbar);
        Assert.assertNull(leakedId, "Data lembur dengan overtime_in > overtime_out tidak boleh tersimpan ke backend.");
    }

    @Test(priority = 96,
          description = "SIT_USR_UI_096: Submit form Lembur dengan Catatan kurang dari 5 karakter ('Tes')",
          groups = {"regression", "negative"})
    public void testSIT_USR_UI_096_SubmitOvertimeWithShortNotesShowsValidationError() {
        OvertimePage page = loginAndNavigateViaMenu(Constants.USER_EMAIL);
        page.openOvertimeDrawer();

        int todayDay = LocalDate.now().getDayOfMonth();
        page.selectOvertimeInDateTime(todayDay, 18, 0);
        page.selectOvertimeOutDateTime(todayDay, 19, 30);
        page.enterNotes("Tes");
        page.clickDrawerSubmitButton();

        String drawerText = page.getDrawerText();
        ExtentTestManager.logInfo("SIT_USR_UI_096 [Medium|P2] Drawer validation text=[" + drawerText + "]");
        Assert.assertTrue(drawerText.contains("Masukan minimal 5 karakter"),
                "Validasi Yup 'Masukan minimal 5 karakter' wajib tampil saat Catatan < 5 karakter. Aktual:\n" + drawerText);
    }

    @Test(priority = 97,
          description = "SIT_USR_UI_097: Submit form Lembur dengan seluruh field dikosongkan",
          groups = {"regression", "negative"})
    public void testSIT_USR_UI_097_SubmitEmptyOvertimeShowsAllRequiredErrors() {
        OvertimePage page = loginAndNavigateViaMenu(Constants.USER_EMAIL);
        page.openOvertimeDrawer();
        page.clickDrawerSubmitButton();

        String drawerText = page.getDrawerText();
        ExtentTestManager.logInfo("SIT_USR_UI_097 [Medium|P2] Empty drawer text=[" + drawerText + "]");
        Assert.assertTrue(drawerText.contains("Jam masuk harus di isi!"),
                "Validasi 'Jam masuk harus di isi!' wajib tampil. Aktual:\n" + drawerText);
        Assert.assertTrue(drawerText.contains("Jam Keluar harus di isi!"),
                "Validasi 'Jam Keluar harus di isi!' wajib tampil. Aktual:\n" + drawerText);
        Assert.assertTrue(drawerText.contains("Masukan minimal 5 karakter"),
                "Validasi 'Masukan minimal 5 karakter' wajib tampil. Aktual:\n" + drawerText);
    }

    @Test(priority = 98,
          description = "SIT_USR_UI_098: Klik tombol 'Reset' pada SwipeableDrawer form Pengajuan Lembur",
          groups = {"regression", "positive"})
    public void testSIT_USR_UI_098_ResetOvertimeDrawerClearsFields() {
        OvertimePage page = loginAndNavigateViaMenu(Constants.USER_EMAIL);
        page.openOvertimeDrawer();

        int todayDay = LocalDate.now().getDayOfMonth();
        page.selectOvertimeInDateTime(todayDay, 18, 0);
        page.selectOvertimeOutDateTime(todayDay, 20, 0);
        page.enterNotes("Catatan lembur sementara untuk reset");
        page.clickDrawerResetButton();

        String afterIn = page.getOvertimeInValue();
        String afterOut = page.getOvertimeOutValue();
        String afterNotes = page.getNotesValue();
        ExtentTestManager.logInfo("SIT_USR_UI_098 [Low|P3] afterReset in=[" + afterIn + "], out=[" + afterOut + "], notes=[" + afterNotes + "]");

        Assert.assertTrue(afterNotes.isEmpty(),
                "Field Catatan wajib kosong setelah klik Reset. Aktual: " + afterNotes);
        Assert.assertTrue(afterIn.isEmpty(),
                "[STRICT QA DEFECT] Field Jam masuk (overtime_in) wajib kosong setelah klik Reset, namun DateTimePicker MUI tetap menyimpan nilai lama karena defaultValue '' alih-alih null. Aktual: " + afterIn);
        Assert.assertTrue(afterOut.isEmpty(),
                "[STRICT QA DEFECT] Field Jam keluar (overtime_out) wajib kosong setelah klik Reset. Aktual: " + afterOut);
    }

    @Test(priority = 99,
          description = "SIT_USR_UI_099: Verifikasi seluruh kolom kartu Lembur (Nama, Jam Masuk/Keluar, Status, Notes, Reject Notes, Tanggal Pengajuan)",
          groups = {"regression", "positive"})
    public void testSIT_USR_UI_099_VerifyOvertimeCardApprovedAndRejectedDetails() {
        TempUserSession tempUser = provisionTempUserWithAdminUpliner("ot_cards");
        String approvedNotes = "Lembur Approved QA " + System.currentTimeMillis();
        String approvedId = seedOvertimeForUser(
                tempUser.token(), tempUser.userId(),
                AdminApiHelper.isoUtcTimestamp(2, 11),
                AdminApiHelper.isoUtcTimestamp(2, 14),
                approvedNotes);
        trackCleanup(Constants.API_OVERTIME_ENDPOINT, approvedId);
        Assert.assertTrue(AdminApiHelper.reviewOvertimeAsAdmin(approvedId, true, null),
                "Hybrid Admin Approve lembur wajib berhasil.");

        String rejectedNotes = "Lembur Rejected QA " + System.currentTimeMillis();
        String rejectReason = "Tidak ada surat perintah lembur " + System.currentTimeMillis();
        String rejectedId = seedOvertimeForUser(
                tempUser.token(), tempUser.userId(),
                AdminApiHelper.isoUtcTimestamp(3, 11),
                AdminApiHelper.isoUtcTimestamp(3, 14),
                rejectedNotes);
        trackCleanup(Constants.API_OVERTIME_ENDPOINT, rejectedId);
        Assert.assertTrue(AdminApiHelper.reviewOvertimeAsAdmin(rejectedId, false, rejectReason),
                "Hybrid Admin Reject lembur beserta reject_notes wajib berhasil.");

        OvertimePage page = loginAndNavigateViaMenu(tempUser.email());
        List<String> cards = page.getAllCardTexts();
        ExtentTestManager.logInfo("SIT_USR_UI_099 [High|P1] Ditemukan " + cards.size() + " kartu lembur terisolasi.");

        String approvedCard = page.findCardTextByStatus("Approved");
        String rejectedCard = page.findCardTextByStatus("Rejected");

        Assert.assertFalse(approvedCard.isEmpty(), "Kartu lembur berstatus 'Approved' wajib tampil. Cards:\n" + cards);
        Assert.assertTrue(approvedCard.contains("SQA Overtime Temp")
                        && approvedCard.contains("Jam Masuk :")
                        && approvedCard.contains("Jam Keluar :")
                        && approvedCard.contains("Notes : " + approvedNotes)
                        && approvedCard.contains("Tanggal Pengajuan :"),
                "Kartu Approved wajib memuat Nama, Jam Masuk/Keluar, Status Approved, Notes, dan Tanggal Pengajuan. Aktual:\n" + approvedCard);

        Assert.assertFalse(rejectedCard.isEmpty(), "Kartu lembur berstatus 'Rejected' wajib tampil. Cards:\n" + cards);
        Assert.assertTrue(rejectedCard.contains("Jam Masuk :")
                        && rejectedCard.contains("Jam Keluar :")
                        && rejectedCard.contains("Notes : " + rejectedNotes)
                        && rejectedCard.contains("Reject Notes : " + rejectReason)
                        && rejectedCard.contains("Tanggal Pengajuan :"),
                "Kartu Rejected wajib memuat seluruh kolom termasuk Reject Notes dari Admin. Aktual:\n" + rejectedCard);
    }

    @Test(priority = 100,
          description = "SIT_USR_UI_100: Tutup SwipeableDrawer form Pengajuan Lembur tanpa submit (onClose)",
          groups = {"regression", "positive"})
    public void testSIT_USR_UI_100_CloseDrawerWithoutSubmitResetsState() {
        OvertimePage page = loginAndNavigateViaMenu(Constants.USER_EMAIL);
        page.openOvertimeDrawer();
        page.enterNotes("Draft lembur sebelum ditutup");
        page.clickDrawerSubmitButton();
        Assert.assertTrue(page.getDrawerText().contains("Jam masuk harus di isi!"),
                "Prasyarat pesan error di drawer wajib tampil.");

        page.closeDrawerWithoutSubmit();
        page.openOvertimeDrawer();
        String reopenedDrawerText = page.getDrawerText();
        String reopenedNotes = page.getNotesValue();
        ExtentTestManager.logInfo("SIT_USR_UI_100 [Low|P3] reopenedNotes=[" + reopenedNotes + "]");

        Assert.assertTrue(reopenedNotes.isEmpty(),
                "Input Catatan wajib bersih saat drawer dibuka ulang. Aktual: " + reopenedNotes);
        Assert.assertFalse(reopenedDrawerText.contains("Jam masuk harus di isi!"),
                "Pesan validasi sebelumnya wajib hilang saat drawer dibuka ulang.");
    }

    @Test(priority = 101,
          description = "SIT_USR_UI_101: Scroll daftar 'List Overtime' untuk memuat lebih banyak data (InfiniteScroll $skip=10*page)",
          groups = {"regression", "positive"})
    public void testSIT_USR_UI_101_InfiniteScrollLoadsMoreOvertimeCards() {
        TempUserSession tempUser = provisionTempUserWithAdminUpliner("ot_scroll");
        for (int i = 0; i < 12; i++) {
            String otId = seedOvertimeForUser(
                    tempUser.token(),
                    tempUser.userId(),
                    AdminApiHelper.isoUtcTimestamp(i + 5, 11),
                    AdminApiHelper.isoUtcTimestamp(i + 5, 14),
                    "Overtime scroll item " + i);
            trackCleanup(Constants.API_OVERTIME_ENDPOINT, otId);
        }

        OvertimePage page = loginAndNavigateViaMenu(tempUser.email());
        int beforeCards = page.getOvertimeCardCount();
        ExtentTestManager.logInfo("SIT_USR_UI_101 [Medium|P2] Kartu Overtime awal=" + beforeCards
                + ", Total=" + page.getTotalText());

        page.scrollUntilCardCountIncreases(beforeCards);
        int afterCards = page.getOvertimeCardCount();
        ExtentTestManager.logInfo("SIT_USR_UI_101 Kartu Overtime pasca InfiniteScroll=" + afterCards);

        Assert.assertTrue(afterCards > beforeCards,
                "InfiniteScroll Lembur ($skip=10*page) wajib memuat batch kartu berikutnya. Before="
                        + beforeCards + ", After=" + afterCards);
    }

    @Test(priority = 102,
          description = "SIT_USR_UI_102: Klik tombol '< Kembali' pada header 'Halaman Lembur' kembali ke /apps/absent",
          groups = {"regression", "positive"})
    public void testSIT_USR_UI_102_BackButtonReturnsToAbsentHome() {
        OvertimePage page = loginAndNavigateViaMenu(Constants.USER_EMAIL);
        page.clickBackToHome();
        boolean returnedHome = page.waitForReturnToHome();
        ExtentTestManager.logInfo("SIT_USR_UI_102 [Low|P3] URL setelah klik Kembali=[" + page.getCurrentUrl() + "]");

        Assert.assertTrue(returnedHome,
                "Tombol kembali pada 'Halaman Lembur' harus mengembalikan pengguna ke /apps/absent. URL aktual: "
                        + page.getCurrentUrl());
    }
}

