package com.juaracoding.magang.tests.user.aji;

import com.juaracoding.magang.BaseTest;
import com.juaracoding.magang.api.helper.AdminApiHelper;
import com.juaracoding.magang.pages.user.aji.UserProfilePage;
import com.juaracoding.magang.pages.user.deny.UserLoginPage;
import com.juaracoding.magang.reports.ExtentTestManager;
import com.juaracoding.magang.utils.Constants;
import com.juaracoding.magang.utils.SecurityUtil;
import org.testng.Assert;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

import java.util.ArrayList;
import java.util.List;

/**
 * Pengujian Web UI Selenium untuk fitur Profil - Burger Menu Drawer & Ubah Password Karyawan
 * (/apps/absent & /apps/absent/change-password).
 * Cakupan skenario: SIT_USR_UI_127 s/d SIT_USR_UI_135 (9 Test Cases).
 * Penanggung jawab: Tester Aji | Branch: feature/aji-user-profile.
 */
public class UserProfileTest extends BaseTest {

    private static String cachedPoolNik;
    private final ThreadLocal<List<String>> createdTempUserEmails = ThreadLocal.withInitial(ArrayList::new);

    @BeforeClass(alwaysRun = true)
    public void resolvePoolNikOnce() {
        cachedPoolNik = AdminApiHelper.findAvailableNikFromPool();
        logger.info("Resolved cached NIK for UserProfileTest isolated password change: {}", cachedPoolNik);
    }

    private String provisionTempActiveUser(String prefix) {
        String email = prefix + "_" + System.currentTimeMillis() + "@mail.com";
        String nik = (cachedPoolNik != null && !cachedPoolNik.isBlank()) ? cachedPoolNik : Constants.VALID_NIK_POOL[0];
        String userId = AdminApiHelper.createSelfRegisteredMobileUser(
                nik, "SQA Profile Temp", email, Constants.USER_PASSWORD_ENCODED);
        Assert.assertNotNull(userId, "Provisioning user sementara untuk Ubah Password gagal.");
        createdTempUserEmails.get().add(email);
        boolean activated = AdminApiHelper.activateUserWithAdminUpliner(userId);
        Assert.assertTrue(activated, "Aktivasi user sementara untuk Ubah Password gagal.");
        return email;
    }

    @AfterMethod(alwaysRun = true)
    public void cleanupTempUsers() {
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

    private UserProfilePage loginToAbsentHome(String email) {
        UserLoginPage loginPage = new UserLoginPage(getDriver());
        loginPage.navigateToLoginPage();
        loginPage.login(email, SecurityUtil.decode(Constants.USER_PASSWORD_ENCODED));
        Assert.assertTrue(loginPage.waitForRedirectToAbsent(),
                "Prasyarat login User gagal menuju /apps/absent. URL aktual: " + loginPage.getCurrentUrl());
        return new UserProfilePage(getDriver());
    }

    private UserProfilePage openChangePasswordViaMenu(String email) {
        UserProfilePage page = loginToAbsentHome(email);
        page.openBurgerMenuDrawer();
        page.clickChangePasswordFromMenu();
        return page;
    }

    @Test(priority = 127,
          description = "SIT_USR_UI_127: Buka Burger Menu kanan atas di /apps/absent -> drawer Menu (Change Password, Logout, Close X)",
          groups = {"smoke", "regression", "positive"})
    public void testSIT_USR_UI_127_OpenAndCloseBurgerMenuDrawer() {
        UserProfilePage page = loginToAbsentHome(Constants.USER_EMAIL);
        page.openBurgerMenuDrawer();

        boolean drawerVisible = page.isBurgerDrawerDisplayed();
        boolean changePassVisible = page.isChangePasswordMenuItemDisplayed();
        boolean logoutVisible = page.isLogoutMenuButtonDisplayed();
        boolean closeXVisible = page.isDrawerCloseButtonDisplayed();
        ExtentTestManager.logInfo("SIT_USR_UI_127 [Medium|P2] drawer=" + drawerVisible
                + ", changePass=" + changePassVisible + ", logout=" + logoutVisible + ", closeX=" + closeXVisible);

        Assert.assertTrue(drawerVisible, "Drawer 'Menu' harus terbuka setelah klik ikon burger menu.");
        Assert.assertTrue(changePassVisible, "Tautan 'Change Password' wajib tampil di dalam drawer Menu.");
        Assert.assertTrue(logoutVisible, "Tombol 'Logout' wajib tampil di dalam drawer Menu.");
        Assert.assertTrue(closeXVisible, "Tombol tutup (X) wajib tampil di dalam drawer Menu.");

        page.closeBurgerDrawerWithXButton();
        Assert.assertFalse(page.isDrawerOpen(), "Drawer Menu wajib tertutup kembali setelah klik tombol (X).");
    }

    @Test(priority = 128,
          description = "SIT_USR_UI_128: Navigasi dari Burger Menu -> 'Change Password' ke /apps/absent/change-password",
          groups = {"smoke", "regression", "positive"})
    public void testSIT_USR_UI_128_NavigateToChangePasswordFromBurgerMenu() {
        UserProfilePage page = openChangePasswordViaMenu(Constants.USER_EMAIL);
        String currentUrl = page.getCurrentUrl();
        ExtentTestManager.logInfo("SIT_USR_UI_128 [Medium|P2] Navigated URL=[" + currentUrl + "]");

        Assert.assertTrue(currentUrl.contains("/apps/absent/change-password"),
                "Klik item 'Change Password' harus mengarahkan ke /apps/absent/change-password. Aktual: " + currentUrl);
    }

    @Test(priority = 129,
          description = "SIT_USR_UI_129: Verifikasi field UI Change Password (2 field: Password & Confrim Password tanpa Password Lama, teks panduan, & tombol Confirm New Password)",
          groups = {"smoke", "regression", "positive"})
    public void testSIT_USR_UI_129_VerifyChangePasswordFormStructure() {
        UserProfilePage page = openChangePasswordViaMenu(Constants.USER_EMAIL);

        boolean headerGuideVisible = page.isChangePasswordHeaderAndGuideDisplayed();
        boolean passVisible = page.isPasswordFieldDisplayed();
        boolean confirmVisible = page.isConfirmPasswordFieldDisplayed();
        int inputCount = page.countFormInputs();
        boolean hasOldPassword = page.hasOldPasswordField();
        boolean backVisible = page.isBackButtonDisplayed();
        boolean submitVisible = page.isSubmitButtonDisplayed();
        ExtentTestManager.logInfo("SIT_USR_UI_129 [High|P1] headerGuide=" + headerGuideVisible
                + ", inputCount=" + inputCount + ", hasOldPassword=" + hasOldPassword);

        Assert.assertTrue(headerGuideVisible, "Heading 'Change Password' dan teks panduan wajib tampil.");
        Assert.assertTrue(passVisible && confirmVisible, "Field #password dan #passwordConfirmation wajib tampil.");
        Assert.assertEquals(inputCount, 2, "Form Change Password wajib memiliki tepat 2 input tanpa Password Lama.");
        Assert.assertFalse(hasOldPassword, "Tidak boleh ada field Password Lama di halaman Change Password.");
        Assert.assertTrue(backVisible && submitVisible, "Tombol '< Kembali' dan 'Confirm New Password' wajib tampil.");
    }

    @Test(priority = 130,
          description = "SIT_USR_UI_130: Fungsi kedua tombol ikon mata (toggle password visibility) pada field Password & Confrim Password",
          groups = {"regression", "positive"})
    public void testSIT_USR_UI_130_ToggleEyeIconsOnPasswordAndConfirmFields() {
        UserProfilePage page = openChangePasswordViaMenu(Constants.USER_EMAIL);
        page.enterPassword("TestEye123!");
        page.enterConfirmPassword("TestEye123!");

        Assert.assertEquals(page.getPasswordFieldType(), "password", "Tipe awal #password harus 'password'.");
        Assert.assertEquals(page.getConfirmPasswordFieldType(), "password", "Tipe awal #passwordConfirmation harus 'password'.");

        page.clickPasswordEyeIcon();
        page.clickConfirmPasswordEyeIcon();
        Assert.assertEquals(page.getPasswordFieldType(), "text", "Klik 1 ikon mata #password harus mengubah type ke 'text'.");
        Assert.assertEquals(page.getConfirmPasswordFieldType(), "text", "Klik 1 ikon mata #passwordConfirmation harus mengubah type ke 'text'.");

        page.clickPasswordEyeIcon();
        page.clickConfirmPasswordEyeIcon();
        Assert.assertEquals(page.getPasswordFieldType(), "password", "Klik 2 ikon mata #password harus kembali ke 'password'.");
        Assert.assertEquals(page.getConfirmPasswordFieldType(), "password", "Klik 2 ikon mata #passwordConfirmation harus kembali ke 'password'.");
    }

    @Test(priority = 131,
          description = "SIT_USR_UI_131: Submit Ubah Password valid (>= 8 karakter & cocok) -> tampil modal dialog 'Sukses mengganti password' & klik 'Oke'",
          groups = {"regression", "positive"})
    public void testSIT_USR_UI_131_SubmitValidPasswordChangeShowsSuccessModal() {
        String tempEmail = provisionTempActiveUser("prof_pwd");
        UserProfilePage page = openChangePasswordViaMenu(tempEmail);

        String newPlainPassword = "SqaNewPass#2026";
        page.enterPassword(newPlainPassword);
        page.enterConfirmPassword(newPlainPassword);
        page.clickConfirmNewPasswordButton();

        Assert.assertTrue(page.isSuccessModalDisplayed(),
                "Modal konfirmasi 'Sukses mengganti password' wajib tampil setelah submit valid.");
        String modalMsg = page.getSuccessModalMessage();
        ExtentTestManager.logInfo("SIT_USR_UI_131 [High|P1] Modal message=[" + modalMsg + "]");
        Assert.assertTrue(modalMsg.contains("Sukses mengganti password"),
                "Pesan modal harus memuat 'Sukses mengganti password'. Aktual: " + modalMsg);

        page.clickSuccessModalOkeButton();
        Assert.assertFalse(page.isSuccessModalDisplayed(), "Modal konfirmasi wajib menutup bersih saat klik 'Oke'.");

        AdminApiHelper.ApiSession relogin = AdminApiHelper.loginAsUser(tempEmail, SecurityUtil.encode(newPlainPassword));
        Assert.assertNotNull(relogin.token(), "Login API menggunakan password baru harus berhasil.");
    }

    @Test(priority = 132,
          description = "SIT_USR_UI_132: Submit Ubah Password dengan panjang karakter < 8 ('12345')",
          groups = {"regression", "negative"})
    public void testSIT_USR_UI_132_SubmitShortPasswordRejected() {
        UserProfilePage page = openChangePasswordViaMenu(Constants.USER_EMAIL);
        page.enterPassword("12345");
        page.enterConfirmPassword("12345");
        page.clickConfirmNewPasswordButton();

        List<String> errors = page.getFormErrorTexts();
        String formText = page.getFormText();
        ExtentTestManager.logInfo("SIT_USR_UI_132 [Medium|P2] Form errors=" + errors + ", formText=[" + formText + "]");
        Assert.assertFalse(page.isSuccessModalDisplayed(), "Modal sukses tidak boleh tampil untuk password < 8 karakter.");
        Assert.assertTrue(errors.stream().anyMatch(e -> e.contains("at least 8 characters") || e.contains("minimal 8"))
                        || formText.contains("at least 8 characters") || formText.contains("minimal 8"),
                "Validasi Yup minimal 8 karakter wajib tampil. Aktual errors=" + errors + ", formText=" + formText);
    }

    @Test(priority = 133,
          description = "SIT_USR_UI_133: Submit Ubah Password dengan Confrim Password tidak cocok",
          groups = {"regression", "negative"})
    public void testSIT_USR_UI_133_SubmitMismatchedConfirmPasswordRejected() {
        UserProfilePage page = openChangePasswordViaMenu(Constants.USER_EMAIL);
        page.enterPassword("ValidPass123!");
        page.enterConfirmPassword("BedaPass123!");
        page.clickConfirmNewPasswordButton();

        List<String> errors = page.getFormErrorTexts();
        String formText = page.getFormText();
        ExtentTestManager.logInfo("SIT_USR_UI_133 [Medium|P2] Form errors=" + errors + ", formText=[" + formText + "]");
        Assert.assertFalse(page.isSuccessModalDisplayed(), "Modal sukses tidak boleh tampil jika konfirmasi password beda.");
        Assert.assertTrue(errors.stream().anyMatch(e -> e.contains("Passwords must match."))
                        || formText.contains("Passwords must match."),
                "Validasi Yup 'Passwords must match.' wajib tampil. Aktual errors=" + errors + ", formText=" + formText);
    }

    @Test(priority = 134,
          description = "SIT_USR_UI_134: Submit Ubah Password dengan field dikosongkan",
          groups = {"regression", "negative"})
    public void testSIT_USR_UI_134_SubmitEmptyFieldsRejected() {
        UserProfilePage page = openChangePasswordViaMenu(Constants.USER_EMAIL);
        page.clickConfirmNewPasswordButton();

        String html5Validation = page.getPasswordValidationMessage();
        List<String> yupErrors = page.getFormErrorTexts();
        ExtentTestManager.logInfo("SIT_USR_UI_134 [Medium|P2] html5Msg=[" + html5Validation + "], yupErrors=" + yupErrors);

        Assert.assertFalse(page.isSuccessModalDisplayed(), "Modal sukses tidak boleh tampil saat field kosong.");
        boolean blocked = !html5Validation.isEmpty()
                || yupErrors.stream().anyMatch(e -> e.contains("Password is required!."));
        Assert.assertTrue(blocked,
                "Validasi HTML5 required atau Yup 'Password is required!.' wajib menahan submit form kosong.");
    }

    @Test(priority = 135,
          description = "SIT_USR_UI_135: Klik tombol '< Kembali' di halaman Ubah Password kembali ke beranda /apps/absent",
          groups = {"regression", "positive"})
    public void testSIT_USR_UI_135_BackButtonReturnsToAbsentHome() {
        UserProfilePage page = openChangePasswordViaMenu(Constants.USER_EMAIL);
        page.clickBackButton();
        boolean returnedHome = page.waitForReturnToAbsentHome();
        ExtentTestManager.logInfo("SIT_USR_UI_135 [Low|P3] URL pasca klik Kembali=[" + page.getCurrentUrl() + "]");

        Assert.assertTrue(returnedHome,
                "Tombol 'Kembali' di /apps/absent/change-password wajib mengembalikan ke /apps/absent. Aktual: "
                        + page.getCurrentUrl());
    }
}

