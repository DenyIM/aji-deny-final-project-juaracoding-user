package com.juaracoding.magang.tests.user.aji;

import com.juaracoding.magang.BaseTest;
import com.juaracoding.magang.api.helper.AdminApiHelper;
import com.juaracoding.magang.pages.user.aji.CorrectionPage;
import com.juaracoding.magang.pages.user.deny.UserLoginPage;
import com.juaracoding.magang.reports.ExtentTestManager;
import com.juaracoding.magang.utils.Constants;
import com.juaracoding.magang.utils.SecurityUtil;
import org.openqa.selenium.WebElement;
import org.testng.Assert;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Pengujian Web UI Selenium untuk fitur Pengajuan-Koreksi Absen Karyawan
 * (https://magang.dikahadir.com/apps/absent/correction).
 * Cakupan skenario: SIT_USR_UI_066 s/d SIT_USR_UI_077 (12 Test Cases).
 * Penanggung jawab: Tester Aji | Branch: feature/aji-user-correction.
 */
public class CorrectionTest extends BaseTest {

    private record CleanupRecord(String endpoint, String id) {}
    private record TempUserSession(String email, String userId, String token) {}

    private static String cachedPoolNik;
    private final ThreadLocal<List<CleanupRecord>> createdRecords = ThreadLocal.withInitial(ArrayList::new);
    private final ThreadLocal<List<String>> createdTempUserEmails = ThreadLocal.withInitial(ArrayList::new);

    @BeforeClass(alwaysRun = true)
    public void resolvePoolNikOnce() {
        cachedPoolNik = AdminApiHelper.findAvailableNikFromPool();
        logger.info("Resolved cached NIK for CorrectionTest isolated user seeding: {}", cachedPoolNik);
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
                nik, "SQA Correction Temp", email, Constants.USER_PASSWORD_ENCODED);
        Assert.assertNotNull(userId, "Provisioning user sementara untuk Koreksi gagal.");
        createdTempUserEmails.get().add(email);
        boolean activated = AdminApiHelper.activateUserWithAdminUpliner(userId);
        Assert.assertTrue(activated, "Aktivasi user sementara & upliner Admin gagal.");
        AdminApiHelper.ApiSession session = AdminApiHelper.loginAsUser(email, Constants.USER_PASSWORD_ENCODED);
        return new TempUserSession(email, session.userId(), session.token());
    }

    @AfterMethod(alwaysRun = true)
    public void cleanupSeededAndSubmittedCorrections() {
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

    private CorrectionPage loginAndNavigateViaMenu(String email) {
        UserLoginPage loginPage = new UserLoginPage(getDriver());
        loginPage.navigateToLoginPage();
        loginPage.login(email, SecurityUtil.decode(Constants.USER_PASSWORD_ENCODED));
        Assert.assertTrue(loginPage.waitForRedirectToAbsent(),
                "Prasyarat login User gagal menuju /apps/absent. URL aktual: " + loginPage.getCurrentUrl());
        CorrectionPage page = new CorrectionPage(getDriver());
        page.navigateFromAbsentHome();
        return page;
    }

    private String seedCorrectionForUser(String userToken, String userId, String dateInIso, String dateOutIso, boolean isWfh) {
        return AdminApiHelper.createPendingCorrectionForUser(userToken, userId, dateInIso, dateOutIso, isWfh);
    }

    @Test(priority = 66,
          description = "SIT_USR_UI_066: Navigasi ke halaman Koreksi Absen (/apps/absent/correction) & verifikasi header + 'Total : N'",
          groups = {"smoke", "regression", "positive"})
    public void testSIT_USR_UI_066_NavigateToCorrectionPageAndVerifyHeader() {
        CorrectionPage page = loginAndNavigateViaMenu(Constants.USER_EMAIL);
        String currentUrl = page.getCurrentUrl();
        String totalText = page.getTotalText();
        ExtentTestManager.logInfo("SIT_USR_UI_066 [Medium|P2] URL=[" + currentUrl + "], Total=[" + totalText + "]");

        Assert.assertTrue(currentUrl.contains("/apps/absent/correction"),
                "URL harus mengarah ke /apps/absent/correction. Aktual: " + currentUrl);
        Assert.assertTrue(page.isHeaderDisplayed(), "Header halaman Koreksi harus tampil.");
        Assert.assertTrue(page.isBackButtonDisplayed(), "Tombol kembali pada header harus tampil.");
        Assert.assertTrue(page.isListKoreksiHeadingDisplayed(), "Heading 'List Koreksi' harus tampil.");
        Assert.assertTrue(totalText.startsWith("Total :"), "Counter 'Total : N' harus tampil. Aktual: " + totalText);
    }

    @Test(priority = 67,
          description = "SIT_USR_UI_067: Klik tombol 'Ajukan Koreksi' membuka SwipeableDrawer form 'Ajukan Koreksi Absen'",
          groups = {"regression", "positive"})
    public void testSIT_USR_UI_067_ClickAjukanKoreksiOpensDrawer() {
        CorrectionPage page = loginAndNavigateViaMenu(Constants.USER_EMAIL);
        page.openCorrectionDrawer();
        ExtentTestManager.logInfo("SIT_USR_UI_067 [Medium|P2] SwipeableDrawer open=" + page.isDrawerOpen());

        Assert.assertTrue(page.isDrawerOpen(), "SwipeableDrawer 'Ajukan Koreksi Absen' harus terbuka.");
        Assert.assertTrue(page.isDrawerFormFieldsVisible(),
                "Form di dalam drawer wajib menampilkan Jam masuk, Jam keluar, tombol Reset, dan Ajukan.");
    }

    @Test(priority = 68,
          description = "SIT_USR_UI_068: Submit pengajuan koreksi Jam masuk, Jam keluar, & Tipe Absen (WFO/WFH) valid",
          groups = {"smoke", "regression", "positive"})
    public void testSIT_USR_UI_068_SubmitValidCorrectionWithInOutAndWorkType() {
        TempUserSession tempUser = provisionTempUserWithAdminUpliner("corr_valid");
        CorrectionPage page = loginAndNavigateViaMenu(tempUser.email());
        page.openCorrectionDrawer();

        int todayDay = LocalDate.now().getDayOfMonth();
        page.selectDateAndTimeOnPicker("date_in", todayDay, 8, 0);
        Assert.assertTrue(page.isWorkTypeDropdownDisplayed(),
                "Dropdown 'Pilih Tipe Absen' wajib muncul setelah date_in terisi.");
        page.selectDateAndTimeOnPicker("date_out", todayDay, 17, 0);
        page.selectWorkType("wfo");
        String snackbar = page.submitDrawerAndCaptureSnackbar();
        String submittedId = AdminApiHelper.findLatestUserCorrectionId(tempUser.token(), tempUser.userId());
        trackCleanup(Constants.API_CORRECTIONS_ENDPOINT, submittedId);
        ExtentTestManager.logInfo("SIT_USR_UI_068 [High|P1] Snackbar=[" + snackbar + "], submittedId=" + submittedId);

        Assert.assertTrue(snackbar.contains("Berhasil melakukan Koreksi"),
                "Snackbar sukses 'Berhasil melakukan Koreksi' harus muncul. Aktual: " + snackbar);

        page.navigateDirectToCorrectionPage();
        List<String> cards = page.getAllCardTexts();
        Assert.assertFalse(cards.isEmpty(), "Kartu koreksi baru harus tampil di 'List Koreksi'.");
        Assert.assertTrue(cards.get(0).contains("Work From Office"),
                "Kartu baru wajib menampilkan 'Work From Office'. Aktual:\n" + cards.get(0));
        Assert.assertTrue(cards.get(0).contains("Pending"),
                "[STRICT QA DEFECT] Kartu koreksi baru (is_approve=null pada user dengan upliner_id) wajib berstatus 'Pending', namun app merender 'status:-' karena bug getStatus(e) mengembalikan undefined (fallback ke field e.is_approved yang tidak ada) dan check `null === undefined` gagal. Aktual:\n"
                        + cards.get(0));
    }

    @Test(priority = 69,
          description = "SIT_USR_UI_069: Submit pengajuan koreksi hanya untuk Jam masuk saja",
          groups = {"regression", "positive"})
    public void testSIT_USR_UI_069_SubmitCorrectionWithDateInOnly() {
        TempUserSession tempUser = provisionTempUserWithAdminUpliner("corr_in_only");
        CorrectionPage page = loginAndNavigateViaMenu(tempUser.email());
        page.openCorrectionDrawer();

        int todayDay = LocalDate.now().getDayOfMonth();
        page.selectDateAndTimeOnPicker("date_in", todayDay, 8, 30);
        page.selectWorkType("wfh");
        String snackbar = page.submitDrawerAndCaptureSnackbar();

        String emptyError = page.getDrawerEmptyValidationError();
        String submittedId = AdminApiHelper.findLatestUserCorrectionId(tempUser.token(), tempUser.userId());
        trackCleanup(Constants.API_CORRECTIONS_ENDPOINT, submittedId);
        ExtentTestManager.logInfo("SIT_USR_UI_069 [High|P1] emptyError=[" + emptyError + "], snackbar=[" + snackbar + "]");

        Assert.assertTrue(emptyError.isEmpty(),
                "Mengisi Jam masuk saja wajib lolos validasi 'Salah satu harus diisi!'. Error: " + emptyError);
        Assert.assertTrue(snackbar.contains("Berhasil melakukan Koreksi"),
                "Submit koreksi dengan Jam masuk saja wajib sukses. Aktual snackbar: " + snackbar);
    }

    @Test(priority = 70,
          description = "SIT_USR_UI_070: Validasi batas tanggal Jam keluar (minDate = date_in, maxDate = +1 hari) pada picker Koreksi",
          groups = {"regression", "negative"})
    public void testSIT_USR_UI_070_ValidateDateOutMinMaxRangeDisabledDays() {
        CorrectionPage page = loginAndNavigateViaMenu(Constants.USER_EMAIL);
        page.openCorrectionDrawer();

        int safeDay = CorrectionPage.resolveSafeValidMonthDay();
        page.selectDateAndTimeOnPicker("date_in", safeDay, 8, 0);
        page.openDateTimePicker("date_out");

        int outOfMaxDay = Math.min(safeDay + 3, 28);
        boolean futureOutOfRangeDisabled = page.isPickerDayDisabled(outOfMaxDay);
        int disabledCount = page.countDisabledPickerDays();
        ExtentTestManager.logInfo("SIT_USR_UI_070 [Medium|P2] dateInDay=" + safeDay
                + ", outOfMaxDay=" + outOfMaxDay + " disabled=" + futureOutOfRangeDisabled
                + ", totalDisabledDays=" + disabledCount);

        page.closePickerIfOpen();
        Assert.assertTrue(futureOutOfRangeDisabled && disabledCount >= 20,
                "Tanggal di luar rentang minDate (date_in) .. maxDate (+1 hari) pada picker Jam keluar wajib disabled.");
    }

    @Test(priority = 71,
          description = "SIT_USR_UI_071: Submit form Pengajuan Koreksi dengan Jam masuk & Jam keluar dikosongkan",
          groups = {"regression", "negative"})
    public void testSIT_USR_UI_071_SubmitEmptyCorrectionShowsError() {
        CorrectionPage page = loginAndNavigateViaMenu(Constants.USER_EMAIL);
        page.openCorrectionDrawer();
        page.clickDrawerSubmitButton();

        String err = page.getDrawerEmptyValidationError();
        ExtentTestManager.logInfo("SIT_USR_UI_071 [Medium|P2] Empty submit error=[" + err + "]");
        Assert.assertTrue(err.contains("Salah satu harus diisi!"),
                "Pesan error merah 'Salah satu harus diisi!' wajib tampil saat Jam masuk & Jam keluar kosong. Aktual: " + err);
    }

    @Test(priority = 72,
          description = "SIT_USR_UI_072: Klik tombol 'Reset' pada SwipeableDrawer form Pengajuan Koreksi Absen",
          groups = {"regression", "positive"})
    public void testSIT_USR_UI_072_ResetCorrectionDrawerClearsFields() {
        CorrectionPage page = loginAndNavigateViaMenu(Constants.USER_EMAIL);
        page.openCorrectionDrawer();

        int todayDay = LocalDate.now().getDayOfMonth();
        page.selectDateAndTimeOnPicker("date_in", todayDay, 9, 0);
        page.selectWorkType("wfh");
        page.clickDrawerResetButton();

        String afterResetIn = page.getFieldValue("date_in");
        String afterResetOut = page.getFieldValue("date_out");
        boolean workTypeStillVisible = page.isWorkTypeDropdownDisplayed();
        ExtentTestManager.logInfo("SIT_USR_UI_072 [Low|P3] afterReset date_in=[" + afterResetIn
                + "], date_out=[" + afterResetOut + "], is_wfhVisible=" + workTypeStillVisible);

        Assert.assertFalse(workTypeStillVisible,
                "[STRICT QA DEFECT] Dropdown #is_wfh & field date_in (" + afterResetIn
                        + ") tidak ter-reset setelah klik tombol 'Reset' (react-hook-form reset() dengan defaultValues '' tidak me-reset input DateTimePicker MUI).");
        Assert.assertTrue(afterResetIn.isEmpty(),
                "[STRICT QA DEFECT] Field date_in wajib kosong setelah klik Reset, namun DateTimePicker MUI tetap menampilkan nilai lama karena defaultValues react-hook-form menggunakan '' alih-alih null. Aktual: "
                        + afterResetIn);
        Assert.assertTrue(afterResetOut.isEmpty(), "Field date_out wajib kosong setelah Reset. Aktual: " + afterResetOut);
    }

    @Test(priority = 73,
          description = "SIT_USR_UI_073: Verifikasi field kartu Koreksi ('Tipe kerja', 'status' Pending/Approved/Rejected, 'Approved by', 'Notes', 'Dibuat')",
          groups = {"regression", "positive"})
    public void testSIT_USR_UI_073_VerifyCorrectionCardApprovedAndRejectedDetails() {
        TempUserSession tempUser = provisionTempUserWithAdminUpliner("corr_cards");
        String dateIn1 = AdminApiHelper.isoUtcTimestamp(3, 1);
        String dateOut1 = AdminApiHelper.isoUtcTimestamp(3, 9);
        String approvedId = seedCorrectionForUser(tempUser.token(), tempUser.userId(), dateIn1, dateOut1, true);
        trackCleanup(Constants.API_CORRECTIONS_ENDPOINT, approvedId);
        Assert.assertTrue(AdminApiHelper.reviewCorrectionAsAdmin(approvedId, true, null),
                "Hybrid Admin Approve koreksi harus berhasil.");

        String dateIn2 = AdminApiHelper.isoUtcTimestamp(4, 1);
        String dateOut2 = AdminApiHelper.isoUtcTimestamp(4, 9);
        String rejectedId = seedCorrectionForUser(tempUser.token(), tempUser.userId(), dateIn2, dateOut2, false);
        trackCleanup(Constants.API_CORRECTIONS_ENDPOINT, rejectedId);
        String rejectReason = "Catatan Penolakan Koreksi QA " + System.currentTimeMillis();
        Assert.assertTrue(AdminApiHelper.reviewCorrectionAsAdmin(rejectedId, false, rejectReason),
                "Hybrid Admin Reject koreksi harus berhasil.");

        CorrectionPage page = loginAndNavigateViaMenu(tempUser.email());
        List<String> cards = page.getAllCardTexts();
        ExtentTestManager.logInfo("SIT_USR_UI_073 [High|P1] Ditemukan " + cards.size() + " kartu pada user terisolasi.");

        String approvedCard = page.findCardTextByStatus("Approved");
        String rejectedCard = page.findCardTextByStatus("Rejected");
        Assert.assertFalse(approvedCard.isEmpty(), "Kartu berstatus 'Approved' wajib tampil. Cards:\n" + cards);
        Assert.assertTrue(approvedCard.contains("Work From Home")
                        && approvedCard.contains("Approved by :")
                        && approvedCard.contains("Dibuat:"),
                "Kartu Approved wajib memuat Tipe kerja, Approved by, dan Dibuat. Aktual:\n" + approvedCard);

        Assert.assertFalse(rejectedCard.isEmpty(), "Kartu berstatus 'Rejected' wajib tampil. Cards:\n" + cards);
        Assert.assertTrue(rejectedCard.contains("Work From Office")
                        && rejectedCard.contains("Approved by :")
                        && rejectedCard.contains("Notes :")
                        && rejectedCard.contains("Dibuat:"),
                "Kartu Rejected wajib memuat Tipe kerja, Approved by, Notes, dan Dibuat. Aktual:\n" + rejectedCard);
    }

    @Test(priority = 74,
          description = "SIT_USR_UI_074: Fungsi tombol 'Lihat Selengkapnya' / 'Lihat Lebih Sedikit' pada Notes penolakan Koreksi panjang",
          groups = {"regression", "positive"})
    public void testSIT_USR_UI_074_ToggleSeeMoreRejectNotes() {
        TempUserSession tempUser = provisionTempUserWithAdminUpliner("corr_seemore");
        String rejectedId = seedCorrectionForUser(
                tempUser.token(), tempUser.userId(), AdminApiHelper.isoUtcTimestamp(5, 1), AdminApiHelper.isoUtcTimestamp(5, 9), false);
        trackCleanup(Constants.API_CORRECTIONS_ENDPOINT, rejectedId);
        String longNote = "Alasan penolakan koreksi presensi sangat panjang untuk verifikasi toggle Lihat Selengkapnya QA "
                + System.currentTimeMillis();
        Assert.assertTrue(AdminApiHelper.reviewCorrectionAsAdmin(rejectedId, false, longNote));

        CorrectionPage page = loginAndNavigateViaMenu(tempUser.email());
        WebElement rejectedCard = page.findCardElementByStatus("Rejected");
        Assert.assertNotNull(rejectedCard, "Kartu koreksi berstatus Rejected wajib tampil.");
        boolean toggleVisible = page.isLihatSelengkapnyaDisplayedOnCard(rejectedCard);
        ExtentTestManager.logInfo("SIT_USR_UI_074 [Medium|P2] Rejected card text=[" + rejectedCard.getText()
                + "], toggleLihatSelengkapnyaVisible=" + toggleVisible);

        Assert.assertTrue(toggleVisible,
                "[STRICT QA DEFECT] Tombol 'Lihat Selengkapnya' tidak dirender pada kartu Koreksi dengan Notes panjang (modul collapse di bundle frontend tidak dipanggil di JSX kartu).");

        page.clickLihatSelengkapnyaOnCard(rejectedCard);
        Assert.assertTrue(rejectedCard.getText().contains(longNote)
                && rejectedCard.getText().contains("Lihat Lebih Sedikit"),
                "Setelah klik 'Lihat Selengkapnya', catatan penolakan penuh dan tombol 'Lihat Lebih Sedikit' wajib tampil.");

        page.clickLihatLebihSedikitOnCard(rejectedCard);
        Assert.assertTrue(page.isLihatSelengkapnyaDisplayedOnCard(rejectedCard),
                "Setelah klik 'Lihat Lebih Sedikit', tombol 'Lihat Selengkapnya' wajib tampil kembali.");
    }

    @Test(priority = 75,
          description = "SIT_USR_UI_075: Tutup SwipeableDrawer Koreksi tanpa submit mereset input & pesan error",
          groups = {"regression", "positive"})
    public void testSIT_USR_UI_075_CloseDrawerResetsInputAndErrors() {
        CorrectionPage page = loginAndNavigateViaMenu(Constants.USER_EMAIL);
        page.openCorrectionDrawer();
        page.clickDrawerSubmitButton();
        Assert.assertTrue(page.getDrawerEmptyValidationError().contains("Salah satu harus diisi!"),
                "Prasyarat error validasi di drawer harus muncul dulu.");

        page.closeDrawerWithoutSubmit();
        page.openCorrectionDrawer();
        String reopenedError = page.getDrawerEmptyValidationError();
        String reopenedDateIn = page.getFieldValue("date_in");
        ExtentTestManager.logInfo("SIT_USR_UI_075 [Low|P3] Reopened error=[" + reopenedError + "], date_in=[" + reopenedDateIn + "]");

        Assert.assertTrue(reopenedError.isEmpty(),
                "Pesan error sebelumnya wajib bersih saat drawer dibuka kembali. Aktual: " + reopenedError);
        Assert.assertTrue(reopenedDateIn.isEmpty(),
                "Field input wajib bersih saat drawer dibuka kembali. Aktual: " + reopenedDateIn);
    }

    @Test(priority = 76,
          description = "SIT_USR_UI_076: Scroll daftar 'List Koreksi' untuk memuat lebih banyak data (InfiniteScroll $skip=10*page)",
          groups = {"regression", "positive"})
    public void testSIT_USR_UI_076_InfiniteScrollLoadsMoreCorrectionCards() {
        TempUserSession tempUser = provisionTempUserWithAdminUpliner("corr_scroll");
        for (int i = 0; i < 12; i++) {
            String corrId = seedCorrectionForUser(
                    tempUser.token(),
                    tempUser.userId(),
                    AdminApiHelper.isoUtcTimestamp(i + 10, 1),
                    AdminApiHelper.isoUtcTimestamp(i + 10, 9),
                    i % 2 == 0);
            trackCleanup(Constants.API_CORRECTIONS_ENDPOINT, corrId);
        }

        CorrectionPage page = loginAndNavigateViaMenu(tempUser.email());
        int beforeCards = page.getCorrectionCardCount();
        ExtentTestManager.logInfo("SIT_USR_UI_076 [Medium|P2] Kartu Koreksi awal=" + beforeCards
                + ", Total=" + page.getTotalText());

        page.scrollUntilCardCountIncreases(beforeCards);
        int afterCards = page.getCorrectionCardCount();
        ExtentTestManager.logInfo("SIT_USR_UI_076 Kartu pasca InfiniteScroll=" + afterCards);

        Assert.assertTrue(afterCards > beforeCards,
                "InfiniteScroll Koreksi ($skip=10*page) wajib memuat batch kartu berikutnya. Before="
                        + beforeCards + ", After=" + afterCards);
    }

    @Test(priority = 77,
          description = "SIT_USR_UI_077: Klik tombol '< Kembali' pada header 'Halaman Koreksi' kembali ke /apps/absent",
          groups = {"regression", "positive"})
    public void testSIT_USR_UI_077_BackButtonReturnsToAbsentHome() {
        CorrectionPage page = loginAndNavigateViaMenu(Constants.USER_EMAIL);
        page.clickBackToHome();
        boolean returned = page.waitForReturnToHome();
        String finalUrl = page.getCurrentUrl();
        ExtentTestManager.logInfo("SIT_USR_UI_077 [Low|P3] URL setelah '< Kembali': " + finalUrl);

        Assert.assertTrue(returned, "Klik '< Kembali' wajib kembali ke /apps/absent. URL aktual: " + finalUrl);
    }
}

