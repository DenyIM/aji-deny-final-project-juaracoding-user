package com.juaracoding.magang.pages.user.aji;

import com.juaracoding.magang.pages.BasePage;
import com.juaracoding.magang.utils.Constants;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chromium.HasCdp;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Page Object Model untuk fitur Absensi / Clock-In Karyawan pada /apps/absent
 * beserta kontrol CDP Geolocation & Media Stream untuk pengujian geofence & Activity sync
 * (digunakan oleh UserCrossModuleAjiE2ETest SIT_USR_UI_155 & SIT_USR_UI_156).
 */
public class AttendancePage extends BasePage {

    private static final By ABSEN_MASUK_TRIGGER_BTN = By.xpath(
            "//button[contains(normalize-space(),'Absen Masuk') and not(ancestor::div[contains(@class,'MuiDrawer-paper')])]");
    private static final By CAMERA_VIDEO_LOCATOR = By.cssSelector("video.camera__capture");
    private static final By CAMERA_CAPTURE_BTN = By.xpath(
            "//button[.//*[contains(@class,'feather-camera')]]");

    private static final By MUI_DRAWER_PAPER = By.cssSelector("div.MuiDrawer-paper");
    private static final By CHECK_IN_WORK_TYPE_SELECT = By.xpath(
            "//div[contains(@class,'MuiDrawer-paper')]//div[@role='combobox' or @aria-labelledby='is_wfh']");
    private static final By CHECK_IN_NOTES_INPUT = By.cssSelector(
            "div.MuiDrawer-paper textarea[name='notes'], div.MuiDrawer-paper input[name='notes']");
    private static final By CHECK_IN_SUBMIT_BTN = By.xpath(
            "//div[contains(@class,'MuiDrawer-paper')]//button[@type='submit' and contains(normalize-space(),'Absen Masuk')]");
    private static final By LOCATION_MODAL_LOCATOR = By.cssSelector("div[role='dialog']");

    public AttendancePage(WebDriver driver) {
        super(driver);
    }

    public void navigateToAbsentHome() {
        safeNavigate(Constants.USER_HOME_URL);
        waitForUrlContains("/apps/absent");
        sleepQuietly(500);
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

    public void clearGeolocationOverride() {
        if (driver instanceof HasCdp cdp) {
            try {
                cdp.executeCdpCommand("Emulation.clearGeolocationOverride", Map.of());
            } catch (Exception e) {
                logger.debug("clearGeolocationOverride ignored: {}", e.getMessage());
            }
        }
    }

    /**
     * Memulai alur Clock-In dari tombol 'Absen Masuk':
     * menangani dialog kamera (jika requiredSelfie aktif) hingga drawer check-in terbuka.
     */
    public void openCheckInDrawer() {
        WebElement trigger = waitForClickability(ABSEN_MASUK_TRIGGER_BTN);
        clickWithJS(trigger);

        wait.until(d -> isDrawerOpen()
                || !d.findElements(CAMERA_VIDEO_LOCATOR).isEmpty()
                || !d.findElements(LOCATION_MODAL_LOCATOR).isEmpty());

        if (!driver.findElements(CAMERA_VIDEO_LOCATOR).isEmpty() && !isDrawerOpen()) {
            sleepQuietly(800);
            WebElement captureBtn = waitForClickability(CAMERA_CAPTURE_BTN);
            clickWithJS(captureBtn);
            wait.until(d -> isDrawerOpen());
        }

        if (!isDrawerOpen() && !driver.findElements(LOCATION_MODAL_LOCATOR).isEmpty()) {
            String modalMsg = driver.findElement(LOCATION_MODAL_LOCATOR).getText().trim();
            throw new IllegalStateException("Modal blocking sebelum check-in drawer: " + modalMsg);
        }
        sleepQuietly(350);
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
        clickWithJS(select);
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

    public String submitClockInAndCaptureFeedback() {
        String msg = submitAndCaptureSnackbarAcrossReload(CHECK_IN_SUBMIT_BTN);
        sleepQuietly(500);
        return msg;
    }

    /**
     * Melakukan satu siklus penuh Clock-In (buka drawer -> pilih WFO/WFH -> isi notes -> submit).
     */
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
            }
            sleepQuietly(400);
        } catch (Exception e) {
            logger.debug("closeCheckInDrawerIfOpen ignored: {}", e.getMessage());
        }
    }
}
