package com.juaracoding.magang.tests.user.aji;

import com.juaracoding.magang.BaseTest;
import com.juaracoding.magang.api.helper.AdminApiHelper;
import com.juaracoding.magang.pages.user.aji.ActivityHistoryPage;
import com.juaracoding.magang.pages.user.deny.UserLoginPage;
import com.juaracoding.magang.reports.ExtentTestManager;
import com.juaracoding.magang.utils.Constants;
import com.juaracoding.magang.utils.SecurityUtil;
import org.openqa.selenium.WebElement;
import org.testng.Assert;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Pengujian Web UI Selenium untuk fitur Presensi-Log Absen / History Absensi Karyawan
 * (https://magang.dikahadir.com/apps/absent/activity).
 * Cakupan skenario: SIT_USR_UI_059 s/d SIT_USR_UI_065 (7 Test Cases).
 * Penanggung jawab: Tester Aji | Branch: feature/aji-user-activity.
 */
public class ActivityHistoryTest extends BaseTest {

    private static final Pattern INDONESIAN_DAY_DATE_PATTERN =
            Pattern.compile("(Minggu|Senin|Selasa|Rabu|Kamis|Jumat|Sabtu),\\s+\\d{2}\\s+\\S+\\s+\\d{4}");
    private static final Pattern STATUS_LABEL_PATTERN =
            Pattern.compile("(Work From Office|Work From Home|Lembur|Cuti|Sakit|Perjalanan Dinas)");

    private record CleanupRecord(String endpoint, String id) {}
    private record TempUserSession(String email, String userId, String token) {}

    private static String cachedPoolNik;
    private static String cachedSickDocId;
    private final ThreadLocal<List<CleanupRecord>> createdRecords = ThreadLocal.withInitial(ArrayList::new);
    private final ThreadLocal<List<String>> createdTempUserEmails = ThreadLocal.withInitial(ArrayList::new);

    @BeforeClass(alwaysRun = true)
    public void resolvePoolNikOnce() {
        cachedPoolNik = AdminApiHelper.findAvailableNikFromPool();
        AdminApiHelper.ApiSession defaultSession = AdminApiHelper.loginAsDefaultUser();
        cachedSickDocId = AdminApiHelper.uploadTestPhoto(defaultSession.token(), "valid_photo.jpg");
        logger.info("Resolved fixture for ActivityHistoryTest: poolNik={}, sickDocId={}",
                cachedPoolNik, cachedSickDocId);
    }

    private void trackCleanup(String endpoint, String id) {
        if (id != null && !id.isBlank()) {
            createdRecords.get().add(new CleanupRecord(endpoint, id));
        }
    }

    @AfterMethod(alwaysRun = true)
    public void cleanupDisposableUsers() {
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

    private TempUserSession provisionTempUser(String prefix, int leaveAmount) {
        String email = prefix + "_" + System.currentTimeMillis() + "@mail.com";
        String nik = (cachedPoolNik != null && !cachedPoolNik.isBlank()) ? cachedPoolNik : Constants.VALID_NIK_POOL[0];
        String userId = AdminApiHelper.createSelfRegisteredMobileUser(
                nik, "SQA Activity Temp", email, Constants.USER_PASSWORD_ENCODED);
        Assert.assertNotNull(userId, "Provisioning user sementara gagal.");
        createdTempUserEmails.get().add(email);
        boolean activated = AdminApiHelper.activateUserWithAdminUplinerAndLeave(userId, leaveAmount);
        Assert.assertTrue(activated, "Aktivasi user sementara gagal.");
        AdminApiHelper.ApiSession session = AdminApiHelper.loginAsUser(email, Constants.USER_PASSWORD_ENCODED);
        return new TempUserSession(email, session.userId(), session.token());
    }

    private ActivityHistoryPage loginAndNavigateViaMenu(String email) {
        UserLoginPage loginPage = new UserLoginPage(getDriver());
        loginPage.navigateToLoginPage();
        loginPage.login(email, SecurityUtil.decode(Constants.USER_PASSWORD_ENCODED));
        Assert.assertTrue(loginPage.waitForRedirectToAbsent(),
                "Prasyarat login User gagal menuju /apps/absent. URL aktual: " + loginPage.getCurrentUrl());

        ActivityHistoryPage page = new ActivityHistoryPage(getDriver());
        page.navigateFromAbsentHome();
        return page;
    }

    @Test(priority = 59,
          description = "SIT_USR_UI_059: Navigasi dari ikon Menu 'Absensi' ke halaman Log Absen (/apps/absent/activity)",
          groups = {"smoke", "regression", "positive"})
    public void testSIT_USR_UI_059_NavigateFromAbsensiMenuToActivityPage() {
        ActivityHistoryPage page = loginAndNavigateViaMenu(Constants.USER_EMAIL);
        String currentUrl = page.getCurrentUrl();
        int loadedCount = page.getLoadedCardCount();
        ExtentTestManager.logInfo("SIT_USR_UI_059 [Medium|P2] URL=[" + currentUrl + "], cardCount=" + loadedCount);

        Assert.assertTrue(currentUrl.contains("/apps/absent/activity"),
                "URL harus mengarah ke /apps/absent/activity. Aktual: " + currentUrl);
        Assert.assertTrue(page.isHeaderDisplayed(), "Header sticky 'History Absensi' harus tampil.");
        Assert.assertTrue(loadedCount > 0, "Daftar kartu riwayat presensi harus tampil. Aktual count=" + loadedCount);
    }

    @Test(priority = 60,
          description = "SIT_USR_UI_060: Verifikasi kelengkapan informasi kartu riwayat presensi (Nama, Hari/Tanggal, WFO/WFH, Jam, Notes)",
          groups = {"regression", "positive"})
    public void testSIT_USR_UI_060_VerifyActivityCardCompleteness() {
        ActivityHistoryPage page = loginAndNavigateViaMenu(Constants.USER_EMAIL);
        List<String> cards = page.getAllCardTexts();
        Assert.assertFalse(cards.isEmpty(), "Minimal harus ada 1 kartu riwayat untuk divalidasi.");

        // Cari kartu tipe presensi (IN) jika tersedia, atau gunakan kartu pertama
        String targetCard = cards.stream()
                .filter(t -> t.contains("Work From Office") || t.contains("Work From Home"))
                .findFirst()
                .orElse(cards.get(0));

        ExtentTestManager.logInfo("SIT_USR_UI_060 [High|P1] Kartu sampel:\n" + targetCard);

        Assert.assertTrue(targetCard.contains(Constants.USER_NAME),
                "Kartu harus menampilkan nama lengkap user '" + Constants.USER_NAME + "'.");
        Assert.assertTrue(INDONESIAN_DAY_DATE_PATTERN.matcher(targetCard).find(),
                "Kartu harus menampilkan hari & tanggal berbahasa Indonesia. Aktual:\n" + targetCard);
        Assert.assertTrue(STATUS_LABEL_PATTERN.matcher(targetCard).find(),
                "Kartu harus menampilkan label status aktivitas (Work From Office/Home/Lembur/Cuti/Sakit/Perjalanan Dinas).");
        Assert.assertTrue(targetCard.contains("pukul") || targetCard.contains(" - "),
                "Kartu harus menampilkan rincian jam/rentang waktu aktivitas.");
        Assert.assertTrue(targetCard.contains("Notes :"),
                "Kartu harus menampilkan baris 'Notes :'.");
    }

    @Test(priority = 61,
          description = "SIT_USR_UI_061: Verifikasi foto selfie kehadiran ('Photo Check In') pada kartu Log Absen tampil utuh",
          groups = {"regression", "positive"})
    public void testSIT_USR_UI_061_VerifyCheckInPhotoIntegrity_KnownDefect() {
        ActivityHistoryPage page = loginAndNavigateViaMenu(Constants.USER_EMAIL);
        List<WebElement> uploadedPhotos = page.getUploadedCheckInImages();
        for (int i = 0; i < 4 && uploadedPhotos.isEmpty(); i++) {
            page.scrollListContainerToBottomForNextBatch();
            uploadedPhotos = page.getUploadedCheckInImages();
        }
        Assert.assertFalse(uploadedPhotos.isEmpty(),
                "Harus ditemukan minimal 1 kartu dengan foto upload 'Photo Check In' pada histori.");

        WebElement photo = uploadedPhotos.get(0);
        boolean broken = page.isCheckInImageBroken(photo);
        String src = photo.getAttribute("src");
        String srcset = photo.getAttribute("srcset");
        ExtentTestManager.logInfo("SIT_USR_UI_061 [High|P1] Photo Check In src=[" + src + "], srcset=[" + srcset
                + "], broken=" + broken);

        Assert.assertFalse(broken,
                "[KNOWN DEFECT] Foto 'Photo Check In' pada kartu Log Absen broken image (naturalWidth == 0 / HTTP 404). src=" + src);
    }

    @Test(priority = 62,
          description = "SIT_USR_UI_062: Verifikasi rendering jenis aktivitas (Masuk WFO/WFH, Lembur, Cuti, Sakit) di daftar History Absensi",
          groups = {"regression", "positive"})
    public void testSIT_USR_UI_062_VerifyActivityStatusLabelsAndTimestamps() {
        ActivityHistoryPage page = loginAndNavigateViaMenu(Constants.USER_EMAIL);
        for (int i = 0; i < 3; i++) {
            page.scrollListContainerToBottomForNextBatch();
        }
        List<String> cards = page.getAllCardTexts();
        Assert.assertTrue(cards.size() >= 10, "Harap tersedia riwayat aktivitas yang cukup untuk pemeriksaan status.");

        int wfoOrWfhCount = 0;
        int nonClockInStatusCount = 0;
        int offCardCount = 0;
        for (String cardText : cards) {
            if (!STATUS_LABEL_PATTERN.matcher(cardText).find()) {
                offCardCount++;
                continue;
            }
            Assert.assertTrue(INDONESIAN_DAY_DATE_PATTERN.matcher(cardText).find(),
                    "Format tanggal Indonesia wajib ter-render rapi pada kartu aktivitas:\n" + cardText);
            Assert.assertTrue(cardText.contains("pukul") || cardText.contains(" - "),
                    "Format timestamp wajib ter-render rapi pada kartu aktivitas:\n" + cardText);
            if (cardText.contains("Work From Office") || cardText.contains("Work From Home")) {
                wfoOrWfhCount++;
            }
            if (cardText.contains("Sakit") || cardText.contains("Cuti")
                    || cardText.contains("Lembur") || cardText.contains("Perjalanan Dinas")) {
                nonClockInStatusCount++;
            }
        }
        ExtentTestManager.logInfo("SIT_USR_UI_062 [Medium|P2] Total kartu dicek=" + cards.size()
                + ", WFO/WFH=" + wfoOrWfhCount + ", Sakit/Cuti/Lembur/Dinas=" + nonClockInStatusCount
                + ", OFF (tanpa label/timestamp di frontend)=" + offCardCount);

        Assert.assertTrue(wfoOrWfhCount > 0, "Minimal harus ada label 'Work From Office' atau 'Work From Home'.");
        Assert.assertTrue(nonClockInStatusCount > 0,
                "Minimal harus ada label aktivitas non-IN ('Sakit', 'Cuti', 'Lembur', atau 'Perjalanan Dinas').");
    }

    @Test(priority = 63,
          description = "SIT_USR_UI_063: Scroll ke bawah pada container Log Absen untuk memuat batch berikutnya (InfiniteScroll $skip+=10)",
          groups = {"regression", "positive"})
    public void testSIT_USR_UI_063_InfiniteScrollLoadsNextBatchesUntilEnd() {
        TempUserSession tempUser = provisionTempUser("act_scroll", 12);
        String docId = (cachedSickDocId != null && !cachedSickDocId.isBlank())
                ? cachedSickDocId
                : AdminApiHelper.uploadTestPhoto(tempUser.token(), "valid_photo.jpg");
        for (int i = 0; i < 12; i++) {
            String day = AdminApiHelper.futureDateYmd(i);
            String actId = AdminApiHelper.createPendingSick(
                    tempUser.email(), Constants.USER_PASSWORD_ENCODED, tempUser.token(), tempUser.userId(),
                    day, day, docId);
            trackCleanup(Constants.API_ACTIVITY_ENDPOINT, actId);
        }

        ActivityHistoryPage page = loginAndNavigateViaMenu(tempUser.email());
        int initialCount = page.getLoadedCardCount();
        Assert.assertEquals(initialCount, 10,
                "Batch awal pada user dengan 12 record wajib memuat tepat 10 kartu. Aktual=" + initialCount);
        Assert.assertFalse(page.isNoMoreDataDisplayed(),
                "Sebelum scroll ke batch akhir, teks 'Tidak ada lagi data' belum boleh tampil.");

        page.scrollUntilAllDataLoaded(5);
        int finalCount = page.getLoadedCardCount();
        boolean endReached = page.isNoMoreDataDisplayed();
        ExtentTestManager.logInfo("SIT_USR_UI_063 [Medium|P2] Initial=" + initialCount
                + " -> final=" + finalCount + ", noMoreData=" + endReached);

        Assert.assertEquals(finalCount, 12,
                "InfiniteScroll ($skip=10) wajib memuat seluruh 12 kartu riwayat. Aktual=" + finalCount);
        Assert.assertTrue(endReached,
                "Indikator akhir daftar 'Tidak ada lagi data' wajib tampil saat seluruh batch habis.");
    }

    @Test(priority = 64,
          description = "SIT_USR_UI_064: Verifikasi tampilan Log Absen tetap stabil pada akun baru dengan riwayat kosong (Empty State)",
          groups = {"regression", "negative"})
    public void testSIT_USR_UI_064_EmptyStateOnNewUserWithoutActivity() {
        String tempEmail = provisionTempUser("act_empty", -1).email();
        ActivityHistoryPage page = loginAndNavigateViaMenu(tempEmail);

        int count = page.getLoadedCardCount();
        boolean noMoreData = page.isNoMoreDataDisplayed();
        ExtentTestManager.logInfo("SIT_USR_UI_064 [Low|P3] Empty-state user=[" + tempEmail
                + "], cardCount=" + count + ", noMoreData=" + noMoreData);

        Assert.assertTrue(page.isHeaderDisplayed(), "Header 'History Absensi' harus tetap tampil tanpa crash.");
        Assert.assertEquals(count, 0, "Akun baru tanpa activity tidak boleh menampilkan kartu riwayat.");
        Assert.assertTrue(noMoreData, "Empty state wajib menampilkan teks 'Tidak ada lagi data'.");
    }

    @Test(priority = 65,
          description = "SIT_USR_UI_065: Klik tombol Back (<) pada header History Absensi kembali ke beranda /apps/absent",
          groups = {"regression", "positive"})
    public void testSIT_USR_UI_065_HeaderBackButtonReturnsToAbsentHome() {
        ActivityHistoryPage page = loginAndNavigateViaMenu(Constants.USER_EMAIL);
        page.clickHeaderBackButton();
        boolean returned = page.waitForBackToAbsentHome();
        String finalUrl = page.getCurrentUrl();
        ExtentTestManager.logInfo("SIT_USR_UI_065 [Low|P3] Returned after back button -> URL=[" + finalUrl + "]");

        Assert.assertTrue(returned, "Klik tombol '<' header wajib kembali ke /apps/absent. URL aktual: " + finalUrl);
    }
}

