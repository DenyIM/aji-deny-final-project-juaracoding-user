package com.juaracoding.magang.pages.user.aji;

import com.juaracoding.magang.pages.BasePage;
import com.juaracoding.magang.utils.Constants;
import org.openqa.selenium.By;
import org.openqa.selenium.Dimension;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.Keys;
import org.openqa.selenium.StaleElementReferenceException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;

import java.util.ArrayList;
import java.util.List;

/**
 * Page Object Model untuk halaman Pengajuan & Riwayat Lembur Karyawan
 * (https://magang.dikahadir.com/apps/absent/overtime-client).
 * Cakupan skenario: SIT_USR_UI_092 s/d SIT_USR_UI_102 (Tester Aji).
 */
public class OvertimePage extends BasePage {

    private static final By LEMBUR_MENU_TILE_LOCATOR = By.xpath(
            "//a[contains(@class,'user__menu__item')][contains(@href,'/apps/absent/overtime-client') or .//p[normalize-space()='Lembur']]");
    private static final By HEADER_TITLE_LOCATOR = By.xpath(
            "//*[contains(normalize-space(),'Halaman Lembur') or normalize-space()='Lembur']");
    private static final By BACK_TO_HOME_LOCATOR = By.xpath(
            "//a[.//p[normalize-space()='Kembali']]/button | //a[.//p[normalize-space()='Kembali']] | //button[following-sibling::*[contains(normalize-space(),'Lembur')]]");
    private static final By LIST_OVERTIME_HEADING_LOCATOR = By.xpath("//*[normalize-space()='List Overtime']");
    private static final By TOTAL_TEXT_LOCATOR = By.xpath("//*[starts-with(normalize-space(),'Total :')]");
    private static final By AJUKAN_LEMBUR_BTN_LOCATOR = By.xpath("//button[normalize-space()='Ajukan Lembur']");

    private static final By MUI_DRAWER_PAPER = By.cssSelector("div.MuiDrawer-paper");
    private static final By DRAWER_TITLE_LOCATOR = By.xpath(
            "//div[contains(@class,'MuiDrawer-paper')]//*[normalize-space()='Ajukan Lembur']");
    private static final By DRAWER_NOTES_TEXTAREA_LOCATOR = By.xpath(
            "//div[contains(@class,'MuiDrawer-paper')]//label[normalize-space()='Catatan']/following::textarea[1]");
    private static final By DRAWER_RESET_BTN_LOCATOR = By.xpath(
            "//div[contains(@class,'MuiDrawer-paper')]//button[normalize-space()='Reset']");
    private static final By DRAWER_SUBMIT_BTN_LOCATOR = By.xpath(
            "//div[contains(@class,'MuiDrawer-paper')]//button[@type='submit']");

    private static final By OVERTIME_CARDS_LOCATOR = By.cssSelector(
            "div.infinite-scroll-component > div.MuiPaper-root");

    public OvertimePage(WebDriver driver) {
        super(driver);
    }

    /**
     * Navigasi ke /apps/absent/overtime-client dengan mengklik menu 'Lembur' di /apps/absent.
     * Dilengkapi retry terhadap StaleElementReferenceException saat React menyelesaikan hidrasi beranda.
     */
    public void navigateFromAbsentHome() {
        waitForUrlContains("/apps/absent");
        sleepQuietly(500);
        for (int attempt = 1; attempt <= 3; attempt++) {
            try {
                WebElement tile = waitForVisibility(LEMBUR_MENU_TILE_LOCATOR);
                scrollToElement(tile);
                clickWithJS(tile);
                if (waitForUrlContains("/apps/absent/overtime-client")) {
                    break;
                }
            } catch (StaleElementReferenceException e) {
                logger.warn("Lembur tile went stale on attempt {}, retrying...", attempt);
                sleepQuietly(500);
            }
        }
        waitForUrlContains("/apps/absent/overtime-client");
        waitForOvertimePageReady();
        logger.info("Navigated to Overtime page from /apps/absent 'Lembur' menu tile.");
    }

    public void navigateDirectToOvertimePage() {
        safeNavigate(Constants.USER_OVERTIME_CLIENT_URL);
        waitForUrlContains("/apps/absent/overtime-client");
        waitForOvertimePageReady();
    }

    public void waitForOvertimePageReady() {
        waitForVisibility(LIST_OVERTIME_HEADING_LOCATOR);
        waitForVisibility(AJUKAN_LEMBUR_BTN_LOCATOR);
        sleepQuietly(400);
    }

    public boolean isHeaderDisplayed() {
        return isDisplayed(HEADER_TITLE_LOCATOR);
    }

    public boolean isBackButtonDisplayed() {
        return isDisplayed(BACK_TO_HOME_LOCATOR);
    }

    public boolean isListOvertimeHeadingDisplayed() {
        return isDisplayed(LIST_OVERTIME_HEADING_LOCATOR);
    }

    public String getTotalText() {
        return getText(TOTAL_TEXT_LOCATOR);
    }

    public int getTotalCount() {
        String digits = getTotalText().replaceAll("[^0-9]", "");
        return digits.isEmpty() ? 0 : Integer.parseInt(digits);
    }

    public void openOvertimeDrawer() {
        openSwipeableDrawerWithRetry(AJUKAN_LEMBUR_BTN_LOCATOR);
        waitForVisibility(DRAWER_TITLE_LOCATOR);
        sleepQuietly(400);
        logger.info("Opened SwipeableDrawer 'Ajukan Lembur'.");
    }

    public boolean isDrawerFormFieldsVisible() {
        return isDisplayed(DRAWER_TITLE_LOCATOR)
                && isDisplayed(drawerInputLocatorByLabel("Jam masuk"))
                && isDisplayed(drawerInputLocatorByLabel("Jam keluar"))
                && isDisplayed(DRAWER_NOTES_TEXTAREA_LOCATOR)
                && isDisplayed(DRAWER_RESET_BTN_LOCATOR)
                && isDisplayed(DRAWER_SUBMIT_BTN_LOCATOR);
    }

    /**
     * Menutup SwipeableDrawer tanpa submit melalui tombol Escape / klik Backdrop MUI.
     */
    public void closeDrawerWithoutSubmit() {
        if (!isDrawerOpen()) {
            return;
        }
        try {
            driver.switchTo().activeElement().sendKeys(Keys.ESCAPE);
            sleepQuietly(350);
        } catch (Exception ignored) {
            // Fallback ke klik backdrop
        }
        if (isDrawerOpen()) {
            List<WebElement> backdrops = driver.findElements(By.cssSelector("div.MuiDrawer-root div.MuiBackdrop-root"));
            if (!backdrops.isEmpty()) {
                clickWithJS(backdrops.get(0));
            }
        }
        waitForInvisibility(MUI_DRAWER_PAPER);
        sleepQuietly(300);
        logger.info("Closed Overtime drawer without submitting (onClose).");
    }

    public void selectOvertimeInDateTime(int dayOfMonth, int hour24, int minute) {
        selectDrawerDateTimeByLabel("Jam masuk", dayOfMonth, hour24, minute);
        logger.info("Selected Overtime Jam masuk -> [{}]", getOvertimeInValue());
    }

    public void selectOvertimeOutDateTime(int dayOfMonth, int hour24, int minute) {
        selectDrawerDateTimeByLabel("Jam keluar", dayOfMonth, hour24, minute);
        logger.info("Selected Overtime Jam keluar -> [{}]", getOvertimeOutValue());
    }

    public String getOvertimeInValue() {
        return getDrawerInputValueByLabel("Jam masuk");
    }

    public String getOvertimeOutValue() {
        return getDrawerInputValueByLabel("Jam keluar");
    }

    public void enterNotes(String notes) {
        WebElement textarea = waitForVisibility(DRAWER_NOTES_TEXTAREA_LOCATOR);
        textarea.click();
        textarea.sendKeys(Keys.chord(Keys.CONTROL, "a"), Keys.BACK_SPACE);
        if (notes != null && !notes.isEmpty()) {
            textarea.sendKeys(notes);
        }
        sleepQuietly(200);
    }

    public String getNotesValue() {
        WebElement textarea = waitForVisibility(DRAWER_NOTES_TEXTAREA_LOCATOR);
        String val = textarea.getAttribute("value");
        return val != null ? val.trim() : "";
    }

    public void clickDrawerResetButton() {
        WebElement resetBtn = waitForClickability(DRAWER_RESET_BTN_LOCATOR);
        try {
            resetBtn.click();
        } catch (Exception e) {
            clickWithJS(resetBtn);
        }
        sleepQuietly(400);
        logger.info("Clicked 'Reset' button inside Overtime drawer.");
    }

    public void clickDrawerSubmitButton() {
        WebElement submitBtn = waitForVisibility(DRAWER_SUBMIT_BTN_LOCATOR);
        clickWithJS(submitBtn);
        sleepQuietly(350);
        logger.info("Clicked 'Ajukan' button inside Overtime drawer.");
    }

    public String submitDrawerAndCaptureSnackbar() {
        logger.info("Submitting Overtime drawer with MutationObserver snackbar capture.");
        return submitAndCaptureSnackbarAcrossReload(DRAWER_SUBMIT_BTN_LOCATOR);
    }

    public String getDrawerText() {
        List<WebElement> drawers = driver.findElements(MUI_DRAWER_PAPER);
        for (WebElement drawer : drawers) {
            if (drawer.isDisplayed()) {
                return drawer.getText().trim();
            }
        }
        return "";
    }

    public String getSnackbarMessage() {
        return waitForSnackbarText(10);
    }

    public int getOvertimeCardCount() {
        return driver.findElements(OVERTIME_CARDS_LOCATOR).size();
    }

    public List<String> getAllCardTexts() {
        List<WebElement> cards = driver.findElements(OVERTIME_CARDS_LOCATOR);
        List<String> texts = new ArrayList<>(cards.size());
        for (WebElement card : cards) {
            texts.add(card.getText().trim());
        }
        return texts;
    }

    public String findCardTextByStatus(String statusLabel) {
        String expected = "Status : " + statusLabel;
        for (WebElement card : driver.findElements(OVERTIME_CARDS_LOCATOR)) {
            String txt = card.getText();
            if (txt != null && txt.contains(expected)) {
                return txt.trim();
            }
        }
        return "";
    }

    /**
     * Menggulir container InfiniteScroll (height="100vh") pada viewport mobile (430x760)
     * untuk memicu pemuatan batch lembur berikutnya ($skip = 10 * page).
     */
    public void scrollUntilCardCountIncreases(int beforeCount) {
        Dimension originalSize = driver.manage().window().getSize();
        try {
            driver.manage().window().setSize(new Dimension(430, 760));
            sleepQuietly(300);
            for (int attempt = 0; attempt < 5; attempt++) {
                ((JavascriptExecutor) driver).executeScript(
                        "const container = document.querySelector('div.infinite-scroll-component');"
                                + "if (container) {"
                                + "  container.scrollTop = container.scrollHeight;"
                                + "  container.dispatchEvent(new Event('scroll'));"
                                + "}"
                                + "const maxH = Math.max(document.body.scrollHeight, document.documentElement.scrollHeight);"
                                + "window.scrollTo(0, maxH);"
                                + "window.dispatchEvent(new Event('scroll'));"
                );
                sleepQuietly(1000);
                if (getOvertimeCardCount() > beforeCount) {
                    return;
                }
            }
        } finally {
            try {
                driver.manage().window().setSize(originalSize);
            } catch (Exception ignored) {
                // Best effort restore window size
            }
        }
    }

    public void clickBackToHome() {
        WebElement backBtn = waitForVisibility(BACK_TO_HOME_LOCATOR);
        clickWithJS(backBtn);
        logger.info("Clicked back button on Halaman Lembur.");
    }

    public boolean waitForReturnToHome() {
        return wait.until(d -> {
            String url = d.getCurrentUrl();
            return url.endsWith("/apps/absent")
                    || (url.contains("/apps/absent") && !url.contains("/apps/absent/overtime-client"));
        });
    }
}

