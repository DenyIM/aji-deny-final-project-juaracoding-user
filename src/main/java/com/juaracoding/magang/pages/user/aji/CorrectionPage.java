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

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Page Object Model untuk halaman Pengajuan-Koreksi Absen Karyawan
 * (https://magang.dikahadir.com/apps/absent/correction).
 * Cakupan skenario: SIT_USR_UI_066 s/d SIT_USR_UI_077 (Tester Aji).
 */
public class CorrectionPage extends BasePage {

    private static final By KOREKSI_MENU_TILE_LOCATOR = By.xpath(
            "//a[contains(@class,'user__menu__item')][contains(@href,'/apps/absent/correction') or .//p[normalize-space()='Koreksi Absen']]");
    private static final By HEADER_TITLE_LOCATOR = By.xpath(
            "//*[contains(normalize-space(),'Halaman Koreksi') or normalize-space()='Koreksi']");
    private static final By BACK_TO_HOME_LOCATOR = By.xpath(
            "//a[.//p[normalize-space()='Kembali']]/button | //a[.//p[normalize-space()='Kembali']] | //button[following-sibling::*[contains(normalize-space(),'Koreksi')]]");
    private static final By LIST_KOREKSI_HEADING_LOCATOR = By.xpath("//*[normalize-space()='List Koreksi']");
    private static final By TOTAL_TEXT_LOCATOR = By.xpath("//*[starts-with(normalize-space(),'Total :')]");
    private static final By AJUKAN_KOREKSI_BTN_LOCATOR = By.xpath("//button[normalize-space()='Ajukan Koreksi']");

    private static final By MUI_DRAWER_PAPER = By.cssSelector("div.MuiDrawer-paper");
    private static final By DRAWER_TITLE_LOCATOR = By.xpath(
            "//div[contains(@class,'MuiDrawer-paper')]//*[normalize-space()='Ajukan Koreksi Absen']");
    private static final By DRAWER_RESET_BTN_LOCATOR = By.xpath(
            "//div[contains(@class,'MuiDrawer-paper')]//button[normalize-space()='Reset']");
    private static final By DRAWER_SUBMIT_BTN_LOCATOR = By.xpath(
            "//div[contains(@class,'MuiDrawer-paper')]//button[@type='submit']");
    private static final By DRAWER_EMPTY_ERROR_LOCATOR = By.xpath(
            "//div[contains(@class,'MuiDrawer-paper')]//*[contains(normalize-space(),'Salah satu harus diisi!')]");

    private static final By DATE_IN_INPUT_LOCATOR = dateTimeInputLocator("date_in");
    private static final By DATE_OUT_INPUT_LOCATOR = dateTimeInputLocator("date_out");
    private static final By WORK_TYPE_SELECT_LOCATOR = By.id("is_wfh");
    private static final By PICKER_DIALOG_LOCATOR = By.cssSelector("div.MuiPickersPopper-root, div[role='dialog']");

    private static String dateTimeLabelText(String fieldId) {
        return "date_in".equals(fieldId) ? "Jam masuk" : "Jam keluar";
    }

    private static By dateTimeInputLocator(String fieldId) {
        return By.xpath(
                "//div[contains(@class,'MuiDrawer-paper')]//label[normalize-space()='"
                        + dateTimeLabelText(fieldId) + "']/following::input[1]");
    }

    private static final By CORRECTION_CARDS_LOCATOR = By.cssSelector("div.infinite-scroll-component > div");

    public CorrectionPage(WebDriver driver) {
        super(driver);
    }

    /**
     * Navigasi ke /apps/absent/correction dengan mengklik menu 'Koreksi Absen' di /apps/absent.
     * Menggunakan retry terhadap StaleElementReference saat React selesai hidrasi beranda.
     */
    public void navigateFromAbsentHome() {
        waitForUrlContains("/apps/absent");
        sleepQuietly(500);
        for (int attempt = 1; attempt <= 3; attempt++) {
            try {
                WebElement tile = waitForVisibility(KOREKSI_MENU_TILE_LOCATOR);
                scrollToElement(tile);
                clickWithJS(tile);
                if (waitForUrlContains("/apps/absent/correction")) {
                    break;
                }
            } catch (StaleElementReferenceException e) {
                logger.warn("Koreksi Absen tile went stale on attempt {}, retrying...", attempt);
                sleepQuietly(500);
            }
        }
        waitForUrlContains("/apps/absent/correction");
        waitForCorrectionPageReady();
        logger.info("Navigated to Correction page from /apps/absent 'Koreksi Absen' menu tile.");
    }

    public void navigateDirectToCorrectionPage() {
        safeNavigate(Constants.USER_CORRECTION_URL);
        waitForUrlContains("/apps/absent/correction");
        waitForCorrectionPageReady();
    }

    public void waitForCorrectionPageReady() {
        waitForVisibility(LIST_KOREKSI_HEADING_LOCATOR);
        waitForVisibility(AJUKAN_KOREKSI_BTN_LOCATOR);
        sleepQuietly(400);
    }

    public boolean isHeaderDisplayed() {
        return isDisplayed(HEADER_TITLE_LOCATOR);
    }

    public boolean isBackButtonDisplayed() {
        return isDisplayed(BACK_TO_HOME_LOCATOR);
    }

    public boolean isListKoreksiHeadingDisplayed() {
        return isDisplayed(LIST_KOREKSI_HEADING_LOCATOR);
    }

    public String getTotalText() {
        return getText(TOTAL_TEXT_LOCATOR);
    }

    public int getTotalCount() {
        String digits = getTotalText().replaceAll("[^0-9]", "");
        return digits.isEmpty() ? 0 : Integer.parseInt(digits);
    }

    public void openCorrectionDrawer() {
        openSwipeableDrawerWithRetry(AJUKAN_KOREKSI_BTN_LOCATOR);
        waitForVisibility(DRAWER_TITLE_LOCATOR);
        sleepQuietly(400);
        logger.info("Opened SwipeableDrawer 'Ajukan Koreksi Absen'.");
    }

    public boolean isDrawerOpen() {
        List<WebElement> drawers = driver.findElements(MUI_DRAWER_PAPER);
        for (WebElement drawer : drawers) {
            if (drawer.isDisplayed()) {
                return true;
            }
        }
        return false;
    }

    public boolean isDrawerFormFieldsVisible() {
        return isDisplayed(DRAWER_TITLE_LOCATOR)
                && isDisplayed(DATE_IN_INPUT_LOCATOR)
                && isDisplayed(DATE_OUT_INPUT_LOCATOR)
                && isDisplayed(DRAWER_RESET_BTN_LOCATOR)
                && isDisplayed(DRAWER_SUBMIT_BTN_LOCATOR);
    }

    public void closeDrawerWithoutSubmit() {
        List<WebElement> backdrops = driver.findElements(By.cssSelector("div.MuiBackdrop-root"));
        boolean closed = false;
        for (WebElement backdrop : backdrops) {
            if (backdrop.isDisplayed()) {
                clickWithJS(backdrop);
                closed = waitForInvisibility(MUI_DRAWER_PAPER);
                if (closed) {
                    break;
                }
            }
        }
        if (!closed && isDrawerOpen()) {
            driver.switchTo().activeElement().sendKeys(Keys.ESCAPE);
            waitForInvisibility(MUI_DRAWER_PAPER);
        }
        sleepQuietly(300);
        logger.info("Closed Correction SwipeableDrawer without submit.");
    }

    /**
     * Membuka MUI DateTimePicker dialog untuk field 'date_in' atau 'date_out'.
     */
    public void openDateTimePicker(String fieldId) {
        By calendarBtnLoc = By.xpath(
                "//div[contains(@class,'MuiDrawer-paper')]//label[normalize-space()='" + dateTimeLabelText(fieldId)
                        + "']/following::div[contains(@class,'MuiFormControl-root')][1]//button");
        List<WebElement> btns = driver.findElements(calendarBtnLoc);
        if (!btns.isEmpty()) {
            clickWithJS(btns.get(0));
        } else {
            WebElement input = waitForVisibility(dateTimeInputLocator(fieldId));
            clickWithJS(input);
        }
        waitForVisibility(PICKER_DIALOG_LOCATOR);
        sleepQuietly(350);
    }

    public void closePickerIfOpen() {
        if (isDisplayed(PICKER_DIALOG_LOCATOR)) {
            driver.switchTo().activeElement().sendKeys(Keys.ESCAPE);
            waitForInvisibility(PICKER_DIALOG_LOCATOR);
            sleepQuietly(200);
        }
    }

    /**
     * Memilih tanggal (hari ini + dayOffset dalam bulan aktif) serta jam & menit pada MUI DateTimePicker.
     *
     * @param fieldId   "date_in" atau "date_out"
     * @param dayOfMonth tanggal dalam bulan kalender yang tampil (1..31)
     * @param hour24     jam format 24 jam (0..23)
     * @param minute     menit (kelipatan 5 lebih stabil di clock dial, misal 0, 15, 30)
     */
    public void selectDateAndTimeOnPicker(String fieldId, int dayOfMonth, int hour24, int minute) {
        openDateTimePicker(fieldId);

        By dayBtnLoc = By.xpath(
                "//div[contains(@class,'MuiPickersPopper-root') or @role='dialog']"
                        + "//button[contains(@class,'MuiPickersDay-root') and not(contains(@class,'Mui-disabled')) and not(@disabled) and normalize-space()='"
                        + dayOfMonth + "']");
        WebElement dayBtn = waitForVisibility(dayBtnLoc);
        clickWithJS(dayBtn);
        sleepQuietly(400);

        selectClockNumber(String.valueOf(hour24));
        sleepQuietly(400);
        selectClockNumber(String.format("%02d", minute));
        sleepQuietly(350);

        List<WebElement> okBtns = driver.findElements(By.xpath(
                "//div[contains(@class,'MuiPickersPopper-root') or @role='dialog']//button[normalize-space()='OK']"));
        if (!okBtns.isEmpty()) {
            clickWithJS(okBtns.get(0));
        }
        waitForInvisibility(PICKER_DIALOG_LOCATOR);
        sleepQuietly(300);
        logger.info("Selected DateTime on #{} -> value=[{}]", fieldId, getFieldValue(fieldId));
    }

    private void selectClockNumber(String label) {
        String ariaHours = label + " hours";
        String ariaMinutes = label + " minutes";
        By numLoc = By.xpath(
                "//div[contains(@class,'MuiPickersPopper-root') or @role='dialog']//span[contains(@class,'MuiClockNumber-root') and (@aria-label='"
                        + ariaHours + "' or @aria-label='" + ariaMinutes + "' or normalize-space()='" + label + "')]");
        List<WebElement> candidates = driver.findElements(numLoc);
        if (candidates.isEmpty()) {
            candidates = driver.findElements(By.xpath(
                    "//div[contains(@class,'MuiPickersPopper-root') or @role='dialog']//span[contains(@class,'MuiClockNumber-root')]"));
        }
        if (!candidates.isEmpty()) {
            WebElement numEl = candidates.get(0);
            ((JavascriptExecutor) driver).executeScript(
                    "const r = arguments[0].getBoundingClientRect();"
                            + "const x = r.left + r.width/2, y = r.top + r.height/2;"
                            + "const mask = document.querySelector('.MuiClock-squareMask') || arguments[0];"
                            + "['mousedown','mouseup','click'].forEach(t => "
                            + "mask.dispatchEvent(new MouseEvent(t, {bubbles:true, cancelable:true, clientX:x, clientY:y})));",
                    numEl);
        }
    }

    /**
     * Memeriksa apakah suatu nomor tanggal pada picker yang sedang terbuka berstatus disabled.
     */
    public boolean isPickerDayDisabled(int dayOfMonth) {
        List<WebElement> days = driver.findElements(By.xpath(
                "//div[contains(@class,'MuiPickersPopper-root') or @role='dialog']"
                        + "//button[contains(@class,'MuiPickersDay-root') and normalize-space()='" + dayOfMonth + "']"));
        if (days.isEmpty()) {
            return false;
        }
        WebElement btn = days.get(0);
        String cls = btn.getAttribute("class");
        String dis = btn.getAttribute("disabled");
        return (dis != null) || (cls != null && cls.contains("Mui-disabled"));
    }

    public int countDisabledPickerDays() {
        return driver.findElements(By.cssSelector(
                "div.MuiPickersPopper-root button.MuiPickersDay-root.Mui-disabled, div[role='dialog'] button.MuiPickersDay-root[disabled]")).size();
    }

    public String getFieldValue(String fieldId) {
        WebElement el = waitForVisibility(dateTimeInputLocator(fieldId));
        String val = el.getAttribute("value");
        return val != null ? val.trim() : "";
    }

    public boolean isWorkTypeDropdownDisplayed() {
        List<WebElement> els = driver.findElements(WORK_TYPE_SELECT_LOCATOR);
        return !els.isEmpty() && els.get(0).isDisplayed();
    }

    /**
     * Memilih Tipe Absen ('WFH' / 'WFO') pada dropdown #is_wfh (muncul setelah date_in diisi).
     *
     * @param valueKey "wfh" atau "wfo"
     */
    public void selectWorkType(String valueKey) {
        WebElement selectTrigger = waitForVisibility(WORK_TYPE_SELECT_LOCATOR);
        openMuiSelectWithMouseDown(selectTrigger);
        By optionLoc = By.cssSelector("ul[role='listbox'] li[data-value='" + valueKey + "']");
        WebElement option = waitForVisibility(optionLoc);
        clickWithJS(option);
        waitForInvisibility(By.cssSelector("ul[role='listbox']"));
        sleepQuietly(250);
    }

    public void clickDrawerResetButton() {
        WebElement resetBtn = waitForClickability(DRAWER_RESET_BTN_LOCATOR);
        try {
            resetBtn.click();
        } catch (Exception e) {
            clickWithJS(resetBtn);
        }
        sleepQuietly(400);
        logger.info("Clicked 'Reset' button inside Correction drawer.");
    }

    public void clickDrawerSubmitButton() {
        WebElement submitBtn = waitForVisibility(DRAWER_SUBMIT_BTN_LOCATOR);
        clickWithJS(submitBtn);
        sleepQuietly(350);
        logger.info("Clicked 'Ajukan' button inside Correction drawer.");
    }

    /**
     * Memasang MutationObserver read-only sebelum klik tombol 'Ajukan' agar pesan Snackbar MUI
     * tertangkap ke sessionStorage sebelum Router.reload() menyegarkan ulang halaman Koreksi.
     */
    public String submitDrawerAndCaptureSnackbar() {
        ((JavascriptExecutor) driver).executeScript(
                "sessionStorage.removeItem('__sqaCapturedSnackbar');"
                        + "window.__sqaCapturedSnackbar = '';"
                        + "const capture = () => {"
                        + "  const els = document.querySelectorAll('.MuiSnackbar-root .MuiSnackbarContent-message, .MuiSnackbarContent-message, div.MuiAlert-message');"
                        + "  for (const el of els) {"
                        + "    if (el.closest('#__next-route-announcer__')) continue;"
                        + "    const t = (el.innerText || el.textContent || '').trim();"
                        + "    if (t && t !== 'HADIR') { window.__sqaCapturedSnackbar = t; sessionStorage.setItem('__sqaCapturedSnackbar', t); }"
                        + "  }"
                        + "};"
                        + "if (window.__sqaObs) { try { window.__sqaObs.disconnect(); } catch (e) {} }"
                        + "window.__sqaObs = new MutationObserver(capture);"
                        + "window.__sqaObs.observe(document.body, { childList: true, subtree: true, characterData: true });"
                        + "capture();"
        );
        WebElement submitBtn = waitForVisibility(DRAWER_SUBMIT_BTN_LOCATOR);
        clickWithJS(submitBtn);
        logger.info("Clicked 'Ajukan' button inside Correction drawer (MutationObserver snackbar capture).");

        long deadline = System.currentTimeMillis() + 10_000L;
        while (System.currentTimeMillis() < deadline) {
            try {
                Object captured = ((JavascriptExecutor) driver).executeScript(
                        "return sessionStorage.getItem('__sqaCapturedSnackbar') || window.__sqaCapturedSnackbar || '';"
                );
                if (captured != null && !captured.toString().isBlank()) {
                    return captured.toString().trim();
                }
                List<WebElement> msgs = driver.findElements(
                        By.cssSelector("div.MuiSnackbar-root div.MuiSnackbarContent-message, div.MuiSnackbarContent-message, div.MuiAlert-message"));
                for (WebElement msg : msgs) {
                    if (msg.isDisplayed() && !msg.getText().isBlank()) {
                        return msg.getText().trim();
                    }
                }
                if (!isDrawerOpen()) {
                    sleepQuietly(350);
                    Object afterReload = ((JavascriptExecutor) driver).executeScript(
                            "return sessionStorage.getItem('__sqaCapturedSnackbar') || '';"
                    );
                    return afterReload != null ? afterReload.toString().trim() : "";
                }
            } catch (Exception ignored) {
                // Retry during Router.reload() DOM transition
            }
            sleepQuietly(50);
        }
        return "";
    }

    public String getDrawerEmptyValidationError() {
        List<WebElement> errs = driver.findElements(DRAWER_EMPTY_ERROR_LOCATOR);
        if (errs.isEmpty() || !errs.get(0).isDisplayed()) {
            return "";
        }
        return errs.get(0).getText().trim();
    }

    public String getSnackbarMessage() {
        return waitForSnackbarText(10);
    }

    public int getCorrectionCardCount() {
        return driver.findElements(CORRECTION_CARDS_LOCATOR).size();
    }

    public List<String> getAllCardTexts() {
        List<WebElement> cards = driver.findElements(CORRECTION_CARDS_LOCATOR);
        List<String> texts = new ArrayList<>(cards.size());
        for (WebElement c : cards) {
            texts.add(c.getText().trim());
        }
        return texts;
    }

    public String findCardTextContaining(String keyword) {
        for (WebElement card : driver.findElements(CORRECTION_CARDS_LOCATOR)) {
            String txt = card.getText();
            if (txt != null && txt.contains(keyword)) {
                return txt.trim();
            }
        }
        return "";
    }

    /**
     * Mencari teks kartu berdasarkan badge status exact ('Pending', 'Approved', atau 'Rejected')
     * agar tidak tertukar dengan label 'Approved by : -' di setiap kartu.
     */
    public String findCardTextByStatus(String statusLabel) {
        WebElement card = findCardElementByStatus(statusLabel);
        return card != null ? card.getText().trim() : "";
    }

    public WebElement findCardElementByStatus(String statusLabel) {
        for (WebElement card : driver.findElements(CORRECTION_CARDS_LOCATOR)) {
            List<WebElement> badges = card.findElements(
                    By.xpath(".//*[normalize-space()='" + statusLabel + "']"));
            if (!badges.isEmpty()) {
                return card;
            }
        }
        return null;
    }

    public WebElement findCardElementContaining(String keyword) {
        for (WebElement card : driver.findElements(CORRECTION_CARDS_LOCATOR)) {
            String txt = card.getText();
            if (txt != null && txt.contains(keyword)) {
                return card;
            }
        }
        return null;
    }

    public boolean isLihatSelengkapnyaDisplayedOnCard(WebElement card) {
        if (card == null) {
            return false;
        }
        List<WebElement> toggles = card.findElements(
                By.xpath(".//*[normalize-space()='Lihat Selengkapnya']"));
        return !toggles.isEmpty() && toggles.get(0).isDisplayed();
    }

    public void clickLihatSelengkapnyaOnCard(WebElement card) {
        WebElement toggle = card.findElement(By.xpath(".//*[normalize-space()='Lihat Selengkapnya']"));
        clickWithJS(toggle);
        sleepQuietly(250);
    }

    public void clickLihatLebihSedikitOnCard(WebElement card) {
        WebElement toggle = card.findElement(By.xpath(".//*[normalize-space()='Lihat Lebih Sedikit']"));
        clickWithJS(toggle);
        sleepQuietly(250);
    }

    /**
     * Menggulir window pada viewport mobile (430x760) agar InfiniteScroll (react-infinite-scroll-component)
     * memuat batch kartu koreksi berikutnya ($skip += 10).
     */
    public void scrollUntilCardCountIncreases(int beforeCount) {
        Dimension originalSize = driver.manage().window().getSize();
        try {
            driver.manage().window().setSize(new Dimension(430, 760));
            sleepQuietly(300);
            for (int attempt = 0; attempt < 5; attempt++) {
                ((JavascriptExecutor) driver).executeScript("window.scrollTo(0, 0);");
                sleepQuietly(150);
                ((JavascriptExecutor) driver).executeScript(
                        "const maxH = Math.max(document.body.scrollHeight, document.documentElement.scrollHeight);"
                                + "window.scrollTo(0, Math.floor(maxH * 0.6));");
                sleepQuietly(250);
                scrollToBottomForInfiniteScroll();
                ((JavascriptExecutor) driver).executeScript("window.dispatchEvent(new Event('scroll'));");
                sleepQuietly(1000);
                if (getCorrectionCardCount() > beforeCount) {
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
        logger.info("Clicked back button on Halaman Koreksi.");
    }

    public boolean waitForReturnToHome() {
        return wait.until(d -> {
            String url = d.getCurrentUrl();
            return url.contains("/apps/absent") && !url.contains("/correction");
        });
    }

    public static int resolveSafeValidMonthDay() {
        return Math.min(LocalDate.now().getDayOfMonth(), 25);
    }
}

