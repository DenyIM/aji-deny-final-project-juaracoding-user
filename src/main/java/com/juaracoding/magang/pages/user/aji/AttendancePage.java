package com.juaracoding.magang.pages.user.aji;

import com.juaracoding.magang.pages.BasePage;
import com.juaracoding.magang.utils.Constants;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.Keys;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chromium.HasCdp;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Page Object Model untuk fitur Absensi, Header, Kehadiranmu, Kamera Selfie,
 * Absen Masuk/Pulang, CDP Geolocation/Permission, & Koreksi Jam Keluar
 * (SIT_USR_UI_036 s/d SIT_USR_UI_058 & UserCrossModuleAjiE2ETest).
 */
public class AttendancePage extends BasePage {

    private static final By HEADER_AVATAR_IMG = By.cssSelector(
            "img[src*='/uploads/'], img[src*='no_images'], img[alt*='Photo'], div.MuiAvatar-root img, img.MuiAvatar-img, img:not([src*='/static/images/icons/'])");
    private static final By MONTH_FILTER_LOCATOR = By.id("month");
    private static final By YEAR_FILTER_LOCATOR = By.id("year");

    private static final By ABSEN_MASUK_TRIGGER_BTN = By.xpath(
            "//button[contains(normalize-space(),'Absen Masuk') and not(ancestor::div[contains(@class,'MuiDrawer-paper')])]");
    private static final By CAMERA_VIDEO_LOCATOR = By.cssSelector("video.camera__capture");
    private static final By CAMERA_CAPTURE_BTN = By.xpath(
            "//button[.//*[contains(@class,'feather-camera')]]");
    private static final By CAMERA_CLOSE_X_BTN = By.xpath(
            "//div[contains(@class,'MuiDialog') or .//video[contains(@class,'camera__capture')]]//button[.//*[contains(@class,'feather-x')]]");

    private static final By CHECK_IN_WORK_TYPE_SELECT = By.xpath(
            "//div[contains(@class,'MuiDrawer-paper')]//div[@role='combobox' or @aria-labelledby='is_wfh']");
    private static final By CHECK_IN_NOTES_INPUT = By.cssSelector(
            "div.MuiDrawer-paper textarea[name='notes'], div.MuiDrawer-paper input[name='notes']");
    private static final By CHECK_IN_SUBMIT_BTN = By.xpath(
            "//div[contains(@class,'MuiDrawer-paper')]//button[@type='submit' and contains(normalize-space(),'Absen Masuk')]");
    private static final By ABSEN_PULANG_SUBMIT_BTN = By.xpath(
            "//div[contains(@class,'MuiDrawer-paper')]//button[@type='submit' and contains(normalize-space(),'Absen Pulang')]");
    private static final By LOCATION_MODAL_LOCATOR = By.cssSelector("div[role='dialog']");

    private static final By FIRST_HISTORY_CARD = By.xpath(
            "(//p[contains(normalize-space(),'History Absensi')]/following::div[contains(@class,'MuiCard-root') or .//img[@alt='Photo Check In']])[1]");
    private static final By FIRST_CARD_KELUAR_BTN = By.xpath(
            "(//button[.//*[normalize-space()='Keluar'] or normalize-space()='Keluar'])[1]");
    private static final By SELENGKAPNYA_LINK = By.xpath(
            "//*[normalize-space()='Selengkapnya']");

    // /apps/absent/correction/[id]
    private static final By CORRECTION_JAM_MASUK_INPUT = By.xpath(
            "//label[contains(normalize-space(),'Jam Masuk')]/following::input[1]");
    private static final By CORRECTION_JAM_KELUAR_INPUT = By.xpath(
            "//label[contains(normalize-space(),'Jam Keluar')]/following::input[1]");
    private static final By CORRECTION_AJUKAN_BTN = By.xpath(
            "//button[contains(normalize-space(),'Ajukan Koreksi')]");

    public AttendancePage(WebDriver driver) {
        super(driver);
    }

    public void navigateToAbsentHome() {
        safeNavigate(Constants.USER_HOME_URL);
        waitForUrlContains("/apps/absent");
        waitForHomeReady();
    }

    public void waitForHomeReady() {
        wait.until(d -> {
            String txt = d.findElement(By.tagName("body")).getText();
            return txt.contains("Kehadiranmu") && txt.contains("Have a nice day");
        });
        sleepQuietly(350);
    }

    public String getPageBodyText() {
        return waitForVisibility(By.tagName("body")).getText().trim();
    }

    public boolean isMenuTileDisplayed(String title) {
        List<WebElement> els = driver.findElements(By.xpath(
                "//a[contains(@class,'user__menu__item')][.//p[normalize-space()='" + title + "']] | //p[normalize-space()='" + title + "']"));
        return !els.isEmpty() && els.get(0).isDisplayed();
    }

    public WebElement getHeaderAvatarImg() {
        List<WebElement> imgs = driver.findElements(HEADER_AVATAR_IMG);
        return imgs.isEmpty() ? null : imgs.get(0);
    }

    public WebElement getFirstHistoryCheckInImg() {
        List<WebElement> imgs = driver.findElements(By.cssSelector("img[alt='Photo Check In']"));
        return imgs.isEmpty() ? null : imgs.get(0);
    }

    public boolean isImageLoaded(WebElement img) {
        if (img == null) {
            return false;
        }
        Object loaded = ((JavascriptExecutor) driver).executeScript(
                "return arguments[0].complete && typeof arguments[0].naturalWidth === 'number' && arguments[0].naturalWidth > 0;",
                img);
        return Boolean.TRUE.equals(loaded);
    }

    public String getMonthFilterText() {
        List<WebElement> els = driver.findElements(MONTH_FILTER_LOCATOR);
        return els.isEmpty() ? "" : els.get(0).getText().trim();
    }

    public String getYearFilterText() {
        List<WebElement> els = driver.findElements(YEAR_FILTER_LOCATOR);
        return els.isEmpty() ? "" : els.get(0).getText().trim();
    }

    public void selectMonthFilter(String monthText) {
        WebElement el = waitForClickability(MONTH_FILTER_LOCATOR);
        clickWithJS(el);
        WebElement opt = waitForVisibility(By.xpath(
                "//div[contains(@class,'MuiPickersPopper-root') or @role='dialog']//button[contains(normalize-space(),'" + monthText + "')]"
                        + " | //ul[@role='listbox' or @role='menu']//li[contains(normalize-space(),'" + monthText + "')]"));
        clickWithJS(opt);
        sleepQuietly(400);
    }

    public void selectYearFilter(String yearText) {
        WebElement el = waitForClickability(YEAR_FILTER_LOCATOR);
        clickWithJS(el);
        WebElement opt = waitForVisibility(By.xpath(
                "//div[contains(@class,'MuiPickersPopper-root') or @role='dialog']//button[contains(normalize-space(),'" + yearText + "')]"
                        + " | //ul[@role='listbox' or @role='menu']//li[contains(normalize-space(),'" + yearText + "')]"));
        clickWithJS(opt);
        sleepQuietly(400);
    }

    /**
     * Mengatur override koordinat GPS via Chrome DevTools Protocol (CDP)
     * sekaligus memberikan izin geolocation & kamera untuk origin aplikasi.
     */
    public void setGeolocationOverride(double latitude, double longitude, double accuracyMeters) {
        if (driver instanceof HasCdp cdp) {
            try {
                Map<String, Object> permParams = new HashMap<>();
                permParams.put("origin", Constants.BASE_URL);
                permParams.put("permissions", List.of("geolocation", "videoCapture"));
                cdp.executeCdpCommand("Browser.grantPermissions", permParams);
            } catch (Exception e) {
                logger.warn("CDP Browser.grantPermissions skipped: {}", e.getMessage());
            }
            Map<String, Object> geoParams = new HashMap<>();
            geoParams.put("latitude", latitude);
            geoParams.put("longitude", longitude);
            geoParams.put("accuracy", accuracyMeters);
            cdp.executeCdpCommand("Emulation.setGeolocationOverride", geoParams);
            logger.info("CDP Geolocation overridden to lat={}, lon={}, accuracy={}m", latitude, longitude, accuracyMeters);
        } else {
            throw new UnsupportedOperationException("Driver saat ini tidak mendukung HasCdp untuk Emulation.setGeolocationOverride.");
        }
    }

    public void setPermissionDeniedViaCdp(String permissionName) {
        if (driver instanceof HasCdp cdp) {
            String cdpName = "videoCapture".equalsIgnoreCase(permissionName) ? "camera" : permissionName;
            Map<String, Object> perm = new HashMap<>();
            perm.put("name", cdpName);
            Map<String, Object> params = new HashMap<>();
            params.put("permission", perm);
            params.put("setting", "denied");
            params.put("origin", Constants.BASE_URL);
            cdp.executeCdpCommand("Browser.setPermission", params);
            logger.info("CDP Browser.setPermission {} -> denied", cdpName);
        }
    }

    public void resetPermissionsViaCdp() {
        if (driver instanceof HasCdp cdp) {
            try {
                cdp.executeCdpCommand("Browser.resetPermissions", Map.of());
            } catch (Exception e) {
                logger.debug("Browser.resetPermissions ignored: {}", e.getMessage());
            }
        }
    }

    public void clearGeolocationOverride() {
        if (driver instanceof HasCdp cdp) {
            try {
                cdp.executeCdpCommand("Emulation.clearGeolocationOverride", Map.of());
            } catch (Exception e) {
                logger.debug("clearGeolocationOverride ignored: {}", e.getMessage());
            }
        }
    }

    public boolean isAbsenMasukTriggerDisplayed() {
        List<WebElement> btns = driver.findElements(ABSEN_MASUK_TRIGGER_BTN);
        return !btns.isEmpty() && btns.get(0).isDisplayed();
    }

    public void clickAbsenMasukRaw() {
        WebElement trigger = waitForClickability(ABSEN_MASUK_TRIGGER_BTN);
        clickWithJS(trigger);
        try {
            wait.until(d -> isDrawerOpen()
                    || !d.findElements(CAMERA_VIDEO_LOCATOR).isEmpty()
                    || !d.findElements(LOCATION_MODAL_LOCATOR).isEmpty());
        } catch (org.openqa.selenium.UnhandledAlertException e) {
            return;
        }
        sleepQuietly(350);
    }

    public boolean isCameraCaptureModalDisplayed() {
        List<WebElement> videos = driver.findElements(CAMERA_VIDEO_LOCATOR);
        return !videos.isEmpty() && videos.get(0).isDisplayed();
    }

    public void captureCameraPhoto() {
        sleepQuietly(700);
        WebElement captureBtn = waitForClickability(CAMERA_CAPTURE_BTN);
        clickWithJS(captureBtn);
        wait.until(d -> isDrawerOpen());
        sleepQuietly(300);
    }

    public void closeCameraModalWithX() {
        WebElement closeBtn = waitForClickability(CAMERA_CLOSE_X_BTN);
        clickWithJS(closeBtn);
        waitForInvisibility(CAMERA_VIDEO_LOCATOR);
        sleepQuietly(300);
    }

    /**
     * Memulai alur Clock-In dari tombol 'Absen Masuk':
     * menangani dialog kamera (jika requiredSelfie aktif) hingga drawer check-in terbuka.
     */
    public void openCheckInDrawer() {
        clickAbsenMasukRaw();
        if (isCameraCaptureModalDisplayed() && !isDrawerOpen()) {
            captureCameraPhoto();
        }
        if (!isDrawerOpen() && !driver.findElements(LOCATION_MODAL_LOCATOR).isEmpty()) {
            String modalMsg = driver.findElement(LOCATION_MODAL_LOCATOR).getText().trim();
            throw new IllegalStateException("Modal blocking sebelum check-in drawer: " + modalMsg);
        }
        sleepQuietly(300);
    }

    public String getSelectedWorkTypeText() {
        List<WebElement> combos = driver.findElements(CHECK_IN_WORK_TYPE_SELECT);
        return combos.isEmpty() ? "" : combos.get(0).getText().trim();
    }

    public void selectWorkType(boolean isWfh) {
        String targetText = isWfh ? "Work From Home" : "Work From Office";
        List<WebElement> combos = driver.findElements(CHECK_IN_WORK_TYPE_SELECT);
        if (combos.isEmpty()) {
            return;
        }
        WebElement select = combos.get(0);
        if (select.getText().contains(targetText)) {
            return;
        }
        ((JavascriptExecutor) driver).executeScript(
                "arguments[0].dispatchEvent(new MouseEvent('mousedown', { bubbles: true, cancelable: true }));", select);
        WebElement option = waitForVisibility(By.xpath(
                "//ul[@role='listbox']//li[contains(normalize-space(),'" + targetText + "')]"));
        clickWithJS(option);
        waitForInvisibility(By.cssSelector("ul[role='listbox']"));
        sleepQuietly(250);
    }

    public void enterClockInNotes(String notes) {
        WebElement input = waitForVisibility(CHECK_IN_NOTES_INPUT);
        type(input, notes);
    }

    public String getClockInNotesValue() {
        WebElement input = waitForVisibility(CHECK_IN_NOTES_INPUT);
        return input.getAttribute("value");
    }

    public String submitClockInAndCaptureFeedback() {
        String msg = submitAndCaptureSnackbarAcrossReload(CHECK_IN_SUBMIT_BTN);
        sleepQuietly(1800);
        wait.until(d -> "complete".equals(((JavascriptExecutor) d).executeScript("return document.readyState")));
        return msg;
    }

    public String performClockIn(boolean isWfh, String notes) {
        openCheckInDrawer();
        selectWorkType(isWfh);
        if (notes != null && !notes.isEmpty()) {
            enterClockInNotes(notes);
        }
        return submitClockInAndCaptureFeedback();
    }

    public boolean isCheckInDrawerStillOpen() {
        return isDrawerOpen();
    }

    public void closeCheckInDrawerIfOpen() {
        if (!isDrawerOpen()) {
            return;
        }
        try {
            List<WebElement> backdrops = driver.findElements(By.cssSelector("div.MuiBackdrop-root"));
            if (!backdrops.isEmpty()) {
                clickWithJS(backdrops.get(0));
            } else {
                driver.switchTo().activeElement().sendKeys(Keys.ESCAPE);
            }
            sleepQuietly(400);
        } catch (Exception e) {
            logger.debug("closeCheckInDrawerIfOpen ignored: {}", e.getMessage());
        }
    }

    public boolean isBlockingDialogDisplayed() {
        try {
            driver.switchTo().alert();
            return true;
        } catch (Exception ignored) {
        }
        return !isCameraCaptureModalDisplayed() && isDisplayed(LOCATION_MODAL_LOCATOR);
    }

    public String getBlockingDialogText() {
        try {
            org.openqa.selenium.Alert alert = driver.switchTo().alert();
            String txt = alert.getText().trim();
            alert.accept();
            return txt;
        } catch (Exception ignored) {
        }
        return waitForVisibility(LOCATION_MODAL_LOCATOR).getText().trim();
    }

    public void clickDialogTutup() {
        WebElement btn = waitForClickability(By.xpath(
                "//div[@role='dialog']//button[normalize-space()='Tutup']"));
        clickWithJS(btn);
        waitForInvisibility(LOCATION_MODAL_LOCATOR);
        sleepQuietly(250);
    }

    public void clickDialogKoreksiAndWait() {
        WebElement btn = waitForClickability(By.xpath(
                "//div[@role='dialog']//a[contains(.,'Koreksi')] | //div[@role='dialog']//button[contains(.,'Koreksi')]"));
        clickWithJS(btn);
        waitForUrlContains("/apps/absent/correction/");
        sleepQuietly(400);
    }

    public String getFirstHistoryCardText() {
        List<WebElement> cards = driver.findElements(FIRST_HISTORY_CARD);
        return cards.isEmpty() ? "" : cards.get(0).getText().trim();
    }

    public boolean isFirstCardKeluarButtonDisplayed() {
        List<WebElement> btns = driver.findElements(FIRST_CARD_KELUAR_BTN);
        return !btns.isEmpty() && btns.get(0).isDisplayed();
    }

    public void clickFirstCardKeluarButton() {
        WebElement btn = waitForClickability(FIRST_CARD_KELUAR_BTN);
        scrollToElement(btn);
        clickWithJS(btn);
        wait.until(d -> isDrawerOpen());
        sleepQuietly(300);
    }

    public void enterClockOutNotes(String notes) {
        WebElement input = waitForVisibility(CHECK_IN_NOTES_INPUT);
        type(input, notes);
    }

    public String submitAbsenPulangAndCaptureSnackbar() {
        String msg = submitAndCaptureSnackbarAcrossReload(ABSEN_PULANG_SUBMIT_BTN);
        sleepQuietly(500);
        return msg;
    }

    public void clickSelengkapnyaLink() {
        WebElement link = waitForClickability(SELENGKAPNYA_LINK);
        scrollToElement(link);
        clickWithJS(link);
        waitForUrlContains("/apps/absent/activity");
        sleepQuietly(400);
    }

    // ==================== /apps/absent/correction/[id] ====================

    public boolean isCorrectionJamMasukDisabled() {
        WebElement input = waitForVisibility(CORRECTION_JAM_MASUK_INPUT);
        return !input.isEnabled() || input.getAttribute("disabled") != null;
    }

    public void clickAjukanKoreksiWithoutWaiting() {
        WebElement btn = waitForClickability(CORRECTION_AJUKAN_BTN);
        clickWithJS(btn);
        sleepQuietly(350);
    }

    public void selectCorrectionJamKeluarHour(int dayOfMonth, int hour24, int minute) {
        WebElement input = waitForClickability(CORRECTION_JAM_KELUAR_INPUT);
        try {
            input.click();
        } catch (Exception e) {
            clickWithJS(input);
        }
        sleepQuietly(250);
        if (driver.findElements(By.cssSelector("div.MuiPickersPopper-root, div[role='dialog']")).isEmpty()) {
            List<WebElement> iconBtns = driver.findElements(By.xpath(
                    "//label[contains(normalize-space(),'Jam Keluar')]/following::button[1]"));
            if (!iconBtns.isEmpty()) {
                clickWithJS(iconBtns.get(0));
            }
        }
        waitForVisibility(By.cssSelector("div.MuiPickersPopper-root, div[role='dialog']"));
        // Pilih tanggal di calendar jika tampil, lalu pilih jam/menit & OK
        List<WebElement> dayBtns = driver.findElements(By.xpath(
                "//div[contains(@class,'MuiPickersPopper-root') or @role='dialog']//button[normalize-space()='" + dayOfMonth + "' and not(@disabled)]"));
        if (!dayBtns.isEmpty()) {
            clickWithJS(dayBtns.get(0));
            sleepQuietly(300);
        }
        List<WebElement> okBtns = driver.findElements(By.xpath(
                "//div[contains(@class,'MuiPickersPopper-root') or @role='dialog']//button[normalize-space()='OK']"));
        if (!okBtns.isEmpty()) {
            clickWithJS(okBtns.get(0));
            sleepQuietly(250);
        }
        // Jika picker masih terbuka di view jam/menit, klik OK lagi
        List<WebElement> okBtns2 = driver.findElements(By.xpath(
                "//div[contains(@class,'MuiPickersPopper-root') or @role='dialog']//button[normalize-space()='OK']"));
        if (!okBtns2.isEmpty()) {
            clickWithJS(okBtns2.get(0));
            sleepQuietly(250);
        }
        logger.info("Correction Jam Keluar value=[{}]", input.getAttribute("value"));
    }

    public String submitCorrectionAndCaptureSnackbar() {
        WebElement btn = waitForClickability(CORRECTION_AJUKAN_BTN);
        clickWithJS(btn);
        String snack = waitForSnackbarText(10);
        sleepQuietly(500);
        return snack;
    }
}
