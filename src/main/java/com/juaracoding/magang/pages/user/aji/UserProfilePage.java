package com.juaracoding.magang.pages.user.aji;

import com.juaracoding.magang.pages.BasePage;
import org.openqa.selenium.By;
import org.openqa.selenium.StaleElementReferenceException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;

import java.util.ArrayList;
import java.util.List;

/**
 * Page Object Model untuk fitur Profil Karyawan:
 * 1. Burger Menu Drawer di /apps/absent (Change Password, Logout, Close X)
 * 2. Halaman Ubah Password (/apps/absent/change-password)
 * Cakupan skenario: SIT_USR_UI_127 s/d SIT_USR_UI_135 (Tester Aji).
 */
public class UserProfilePage extends BasePage {

    // Burger Menu Drawer (/apps/absent)
    private static final By BURGER_MENU_BTN_LOCATOR = By.xpath("//button[.//img[@alt='menu']]");
    private static final By MUI_DRAWER_PAPER = By.cssSelector("div.MuiDrawer-paper");
    private static final By MENU_DRAWER_HEADING_LOCATOR = By.xpath(
            "//div[contains(@class,'MuiDrawer-paper')]//*[normalize-space()='Menu']");
    private static final By MENU_CLOSE_X_BTN_LOCATOR = By.xpath(
            "//div[contains(@class,'MuiDrawer-paper')]//button[not(normalize-space()='Logout')][1]");
    private static final By MENU_CHANGE_PASSWORD_LINK_LOCATOR = By.xpath(
            "//div[contains(@class,'MuiDrawer-paper')]//a[normalize-space()='Change Password' or contains(@class,'user__menu__item')]");
    private static final By MENU_LOGOUT_BTN_LOCATOR = By.xpath(
            "//div[contains(@class,'MuiDrawer-paper')]//button[normalize-space()='Logout']");

    // Change Password Page (/apps/absent/change-password)
    private static final By BACK_BTN_LOCATOR = By.xpath("//button[contains(normalize-space(),'Kembali')]");
    private static final By CHANGE_PASSWORD_HEADING_LOCATOR = By.xpath(
            "//*[normalize-space()='Change Password' and not(self::a)]");
    private static final By GUIDE_TEXT_LOCATOR = By.xpath(
            "//*[contains(normalize-space(),'Pastikan password baru kamu tidak sama seperti password sebelumnya!')]");
    private static final By PASSWORD_INPUT_LOCATOR = By.id("password");
    private static final By CONFIRM_PASSWORD_INPUT_LOCATOR = By.id("passwordConfirmation");
    private static final By PASSWORD_EYE_BTN_LOCATOR = By.xpath(
            "//input[@id='password']/ancestor::div[contains(@class,'MuiInputBase-root')][1]//button[@aria-label='toggle password visibility']");
    private static final By CONFIRM_PASSWORD_EYE_BTN_LOCATOR = By.xpath(
            "//input[@id='passwordConfirmation']/ancestor::div[contains(@class,'MuiInputBase-root')][1]//button[@aria-label='toggle password visibility']");
    private static final By SUBMIT_BTN_LOCATOR = By.xpath(
            "//button[@type='submit' and normalize-space()='Confirm New Password']");
    private static final By FORM_ERROR_TEXT_LOCATOR = By.cssSelector(".MuiFormHelperText-root.Mui-error, form .Mui-error");
    private static final By SUCCESS_DIALOG_LOCATOR = By.cssSelector("div[role='dialog']");
    private static final By SUCCESS_DIALOG_MSG_LOCATOR = By.xpath(
            "//div[@role='dialog']//*[contains(normalize-space(),'Sukses mengganti password')]");
    private static final By SUCCESS_DIALOG_OKE_BTN_LOCATOR = By.xpath(
            "//div[@role='dialog']//button[normalize-space()='Oke']");

    public UserProfilePage(WebDriver driver) {
        super(driver);
    }

    /**
     * Membuka Burger Menu Drawer di /apps/absent dengan retry terhadap StaleElementReferenceException.
     */
    public void openBurgerMenuDrawer() {
        waitForUrlContains("/apps/absent");
        sleepQuietly(400);
        for (int attempt = 1; attempt <= 3; attempt++) {
            try {
                WebElement btn = waitForClickability(BURGER_MENU_BTN_LOCATOR);
                clickWithJS(btn);
                waitForVisibility(MENU_DRAWER_HEADING_LOCATOR);
                sleepQuietly(300);
                logger.info("Opened Burger Menu Drawer on /apps/absent.");
                return;
            } catch (StaleElementReferenceException e) {
                logger.warn("Burger menu button went stale on attempt {}, retrying...", attempt);
                sleepQuietly(400);
            }
        }
        waitForVisibility(MENU_DRAWER_HEADING_LOCATOR);
    }

    public boolean isBurgerDrawerDisplayed() {
        return isDrawerOpen() && isDisplayed(MENU_DRAWER_HEADING_LOCATOR);
    }

    public boolean isChangePasswordMenuItemDisplayed() {
        return isDisplayed(MENU_CHANGE_PASSWORD_LINK_LOCATOR);
    }

    public boolean isLogoutMenuButtonDisplayed() {
        return isDisplayed(MENU_LOGOUT_BTN_LOCATOR);
    }

    public boolean isDrawerCloseButtonDisplayed() {
        return isDisplayed(MENU_CLOSE_X_BTN_LOCATOR);
    }

    public void closeBurgerDrawerWithXButton() {
        WebElement closeBtn = waitForVisibility(MENU_CLOSE_X_BTN_LOCATOR);
        clickWithJS(closeBtn);
        waitForInvisibility(MUI_DRAWER_PAPER);
        sleepQuietly(250);
        logger.info("Closed Burger Menu Drawer via (X) button.");
    }

    public void clickChangePasswordFromMenu() {
        WebElement link = waitForVisibility(MENU_CHANGE_PASSWORD_LINK_LOCATOR);
        clickWithJS(link);
        if (!waitForUrlContains("/apps/absent/change-password")) {
            WebElement retryLink = waitForVisibility(MENU_CHANGE_PASSWORD_LINK_LOCATOR);
            retryLink.click();
            waitForUrlContains("/apps/absent/change-password");
        }
        waitForVisibility(PASSWORD_INPUT_LOCATOR);
        waitForVisibility(CHANGE_PASSWORD_HEADING_LOCATOR);
        sleepQuietly(300);
        logger.info("Navigated to /apps/absent/change-password from Burger Menu.");
    }

    public boolean isChangePasswordHeaderAndGuideDisplayed() {
        return isDisplayed(CHANGE_PASSWORD_HEADING_LOCATOR) && isDisplayed(GUIDE_TEXT_LOCATOR);
    }

    public boolean isPasswordFieldDisplayed() {
        return isDisplayed(PASSWORD_INPUT_LOCATOR);
    }

    public boolean isConfirmPasswordFieldDisplayed() {
        return isDisplayed(CONFIRM_PASSWORD_INPUT_LOCATOR);
    }

    public int countFormInputs() {
        return driver.findElements(By.cssSelector("form input")).size();
    }

    public boolean hasOldPasswordField() {
        List<WebElement> oldFields = driver.findElements(By.xpath(
                "//form//input[contains(translate(@id,'OLD','old'),'old') or contains(translate(@name,'OLD','old'),'old')]"));
        return !oldFields.isEmpty() || countFormInputs() != 2;
    }

    public boolean isBackButtonDisplayed() {
        return isDisplayed(BACK_BTN_LOCATOR);
    }

    public boolean isSubmitButtonDisplayed() {
        return isDisplayed(SUBMIT_BTN_LOCATOR);
    }

    public void enterPassword(String password) {
        typeControlledInputWithVerify(PASSWORD_INPUT_LOCATOR, password);
    }

    public void enterConfirmPassword(String confirmPassword) {
        typeControlledInputWithVerify(CONFIRM_PASSWORD_INPUT_LOCATOR, confirmPassword);
    }

    private void typeControlledInputWithVerify(By locator, String value) {
        for (int attempt = 1; attempt <= 3; attempt++) {
            WebElement el = waitForClickability(locator);
            el.click();
            String existing = el.getAttribute("value");
            if (existing != null && !existing.isEmpty()) {
                el.sendKeys(org.openqa.selenium.Keys.chord(org.openqa.selenium.Keys.CONTROL, "a"),
                        org.openqa.selenium.Keys.BACK_SPACE);
            }
            if (value != null && !value.isEmpty()) {
                el.sendKeys(value);
            }
            sleepQuietly(150);
            String actual = el.getAttribute("value");
            if ((value == null || value.isEmpty()) ? (actual == null || actual.isEmpty()) : value.equals(actual)) {
                return;
            }
            // Fallback untuk controlled input React jika sendKeys tidak memperbarui state internal
            ((org.openqa.selenium.JavascriptExecutor) driver).executeScript(
                    "const input = arguments[0];"
                            + "const setter = Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, 'value').set;"
                            + "setter.call(input, arguments[1]);"
                            + "input.dispatchEvent(new Event('input', { bubbles: true }));"
                            + "input.dispatchEvent(new Event('change', { bubbles: true }));",
                    el, value == null ? "" : value);
            sleepQuietly(150);
            actual = el.getAttribute("value");
            if ((value == null || value.isEmpty()) ? (actual == null || actual.isEmpty()) : value.equals(actual)) {
                return;
            }
            logger.warn("Controlled input [{}] value mismatch on attempt {} (expected len={}, actual len={}), retrying...",
                    locator, attempt, value == null ? 0 : value.length(), actual == null ? 0 : actual.length());
            sleepQuietly(350);
        }
    }

    public void clickPasswordEyeIcon() {
        WebElement eyeBtn = waitForClickability(PASSWORD_EYE_BTN_LOCATOR);
        clickWithJS(eyeBtn);
        sleepQuietly(150);
    }

    public void clickConfirmPasswordEyeIcon() {
        WebElement eyeBtn = waitForClickability(CONFIRM_PASSWORD_EYE_BTN_LOCATOR);
        clickWithJS(eyeBtn);
        sleepQuietly(150);
    }

    public String getPasswordFieldType() {
        return getAttribute(waitForVisibility(PASSWORD_INPUT_LOCATOR), "type");
    }

    public String getConfirmPasswordFieldType() {
        return getAttribute(waitForVisibility(CONFIRM_PASSWORD_INPUT_LOCATOR), "type");
    }

    public String getPasswordValidationMessage() {
        return getAttribute(waitForVisibility(PASSWORD_INPUT_LOCATOR), "validationMessage");
    }

    public void clickConfirmNewPasswordButton() {
        WebElement submitBtn = waitForClickability(SUBMIT_BTN_LOCATOR);
        scrollToElement(submitBtn);
        try {
            submitBtn.click();
        } catch (Exception e) {
            clickWithJS(submitBtn);
        }
        sleepQuietly(300);
        // Jika focus masih tertinggal di input (klik headless tidak memicu submit form), panggil W3C requestSubmit(submitBtn)
        ((org.openqa.selenium.JavascriptExecutor) driver).executeScript(
                "const btn = arguments[0];"
                        + "const ae = document.activeElement;"
                        + "if (ae && ae.tagName === 'INPUT') {"
                        + "  const f = btn.form || document.querySelector('form');"
                        + "  if (f && f.requestSubmit) f.requestSubmit(btn);"
                        + "}",
                submitBtn);
        sleepQuietly(500);
        logger.info("Clicked 'Confirm New Password' button.");
    }

    public String getFormText() {
        try {
            return waitForVisibility(By.tagName("form")).getText().trim();
        } catch (Exception e) {
            return "";
        }
    }

    public List<String> getFormErrorTexts() {
        long deadline = System.currentTimeMillis() + 3_000L;
        while (System.currentTimeMillis() < deadline) {
            List<WebElement> errs = driver.findElements(FORM_ERROR_TEXT_LOCATOR);
            List<String> texts = new ArrayList<>();
            for (WebElement err : errs) {
                String t = err.getText().trim();
                if (!t.isEmpty()) {
                    texts.add(t);
                }
            }
            if (!texts.isEmpty()) {
                return texts;
            }
            sleepQuietly(150);
        }
        return new ArrayList<>();
    }

    public boolean isSuccessModalDisplayed() {
        return isDisplayed(SUCCESS_DIALOG_MSG_LOCATOR);
    }

    public String getSuccessModalMessage() {
        return waitForVisibility(SUCCESS_DIALOG_MSG_LOCATOR).getText().trim();
    }

    public void clickSuccessModalOkeButton() {
        WebElement okeBtn = waitForClickability(SUCCESS_DIALOG_OKE_BTN_LOCATOR);
        clickWithJS(okeBtn);
        waitForInvisibility(SUCCESS_DIALOG_LOCATOR);
        sleepQuietly(250);
        logger.info("Clicked 'Oke' on Change Password success dialog.");
    }

    public void clickBackButton() {
        WebElement backBtn = waitForClickability(BACK_BTN_LOCATOR);
        clickWithJS(backBtn);
        logger.info("Clicked 'Kembali' button on Change Password page.");
    }

    public boolean waitForReturnToAbsentHome() {
        return wait.until(d -> {
            String url = d.getCurrentUrl();
            return url.endsWith("/apps/absent")
                    || (url.contains("/apps/absent") && !url.contains("/apps/absent/change-password"));
        });
    }
}
