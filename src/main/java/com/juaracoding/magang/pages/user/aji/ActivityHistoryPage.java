package com.juaracoding.magang.pages.user.aji;

import com.juaracoding.magang.pages.BasePage;
import com.juaracoding.magang.utils.Constants;
import org.openqa.selenium.By;
import org.openqa.selenium.Dimension;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.StaleElementReferenceException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.FindBy;

import java.util.ArrayList;
import java.util.List;

/**
 * Page Object Model untuk halaman Presensi-Log Absen / History Absensi Karyawan
 * (https://magang.dikahadir.com/apps/absent/activity).
 * Cakupan skenario: SIT_USR_UI_059 s/d SIT_USR_UI_065 (Tester Aji).
 */
public class ActivityHistoryPage extends BasePage {

    private static final By ABSENSI_MENU_TILE_LOCATOR = By.xpath(
            "//a[contains(@class,'user__menu__item')][contains(@href,'/apps/absent/activity') or .//p[normalize-space()='Absensi']]");
    private static final By SKELETON_LOCATOR = By.cssSelector("span.MuiSkeleton-root");
    private static final By CARD_LOCATOR = By.xpath("//div[contains(@class,'image-wrapper')]/parent::div");
    private static final By NO_MORE_DATA_LOCATOR = By.xpath("//*[normalize-space()='Tidak ada lagi data']");
    private static final By LOADING_TEXT_LOCATOR = By.xpath("//*[normalize-space()='Loading...']");
    private static final By CHECK_IN_PHOTO_LOCATOR = By.xpath("//img[@alt='Photo Check In']");
    private static final By LIST_CONTAINER_LOCATOR = By.xpath(
            "//*[normalize-space()='Loading...' or normalize-space()='Tidak ada lagi data']/parent::div");
    private static final By HEADER_BACK_BUTTON_LOCATOR = By.xpath(
            "//button[following-sibling::*[normalize-space()='History Absensi']]");

    @FindBy(xpath = "//*[normalize-space()='History Absensi']")
    private WebElement headerTitle;

    public ActivityHistoryPage(WebDriver driver) {
        super(driver);
    }

    /**
     * Navigasi ke /apps/absent/activity dengan mengklik kartu menu 'Absensi' di beranda /apps/absent.
     * Menggunakan retry terhadap StaleElementReference saat Next.js selesai hidrasi ringkasan beranda.
     */
    public void navigateFromAbsentHome() {
        waitForUrlContains("/apps/absent");
        sleepQuietly(500);
        for (int attempt = 1; attempt <= 3; attempt++) {
            try {
                WebElement tile = waitForVisibility(ABSENSI_MENU_TILE_LOCATOR);
                scrollToElement(tile);
                clickWithJS(tile);
                if (waitForUrlContains("/apps/absent/activity")) {
                    break;
                }
            } catch (StaleElementReferenceException e) {
                logger.warn("Absensi menu tile went stale on attempt {}, retrying...", attempt);
                sleepQuietly(500);
            }
        }
        waitForUrlContains("/apps/absent/activity");
        waitForActivityPageReady();
        logger.info("Navigated to Activity History page from /apps/absent 'Absensi' menu tile.");
    }

    /**
     * Navigasi langsung ke URL /apps/absent/activity.
     */
    public void navigateDirectToActivityPage() {
        safeNavigate(Constants.USER_ACTIVITY_URL);
        waitForUrlContains("/apps/absent/activity");
        waitForActivityPageReady();
    }

    /**
     * Menunggu header tampil, skeleton loader hilang, dan konten awal selesai dimuat.
     */
    public void waitForActivityPageReady() {
        waitForVisibility(headerTitle);
        try {
            wait.until(d -> d.findElements(SKELETON_LOCATOR).isEmpty());
        } catch (Exception ignored) {
            // Skeleton may already have disappeared
        }
        wait.until(d -> !d.findElements(CARD_LOCATOR).isEmpty()
                || !d.findElements(NO_MORE_DATA_LOCATOR).isEmpty());
        sleepQuietly(350);
    }

    public boolean isHeaderDisplayed() {
        return isDisplayed(headerTitle);
    }

    public boolean isNoMoreDataDisplayed() {
        List<WebElement> items = driver.findElements(NO_MORE_DATA_LOCATOR);
        return !items.isEmpty() && items.get(0).isDisplayed();
    }

    public boolean isLoadingIndicatorDisplayed() {
        List<WebElement> items = driver.findElements(LOADING_TEXT_LOCATOR);
        return !items.isEmpty() && items.get(0).isDisplayed();
    }

    public int getLoadedCardCount() {
        return driver.findElements(CARD_LOCATOR).size();
    }

    public List<String> getAllCardTexts() {
        List<WebElement> cards = driver.findElements(CARD_LOCATOR);
        List<String> texts = new ArrayList<>(cards.size());
        for (WebElement card : cards) {
            texts.add(card.getText().trim());
        }
        return texts;
    }

    public String getFirstCardText() {
        List<WebElement> cards = driver.findElements(CARD_LOCATOR);
        if (cards.isEmpty()) {
            return "";
        }
        return cards.get(0).getText().trim();
    }

    /**
     * Mengambil daftar elemen img 'Photo Check In' yang merujuk file upload (/uploads/),
     * bukan fallback '/static/images/no_images.jpeg' maupun placeholder 1x1 GIF Next.js sebelum terhidrasi.
     */
    public List<WebElement> getUploadedCheckInImages() {
        List<WebElement> allPhotos = driver.findElements(CHECK_IN_PHOTO_LOCATOR);
        List<WebElement> uploaded = new ArrayList<>();
        for (WebElement img : allPhotos) {
            String src = img.getAttribute("src");
            String srcset = img.getAttribute("srcset");
            String combined = (src != null ? src : "") + " " + (srcset != null ? srcset : "");
            if (combined.contains("uploads") && !combined.contains("no_images.jpeg")) {
                uploaded.add(img);
            }
        }
        return uploaded;
    }

    /**
     * Memicu lazy-load Next.js Image pada elemen foto upload lalu memeriksa apakah gambar broken.
     *
     * @param imgElement elemen img Photo Check In
     * @return true jika src masih placeholder 1x1 GIF atau gambar broken (naturalWidth == 0)
     */
    public boolean isCheckInImageBroken(WebElement imgElement) {
        scrollToElement(imgElement);
        long deadline = System.currentTimeMillis() + 3000L;
        while (System.currentTimeMillis() < deadline) {
            String currentSrc = imgElement.getAttribute("src");
            if (currentSrc != null && !currentSrc.startsWith("data:image/gif")) {
                break;
            }
            sleepQuietly(250);
        }
        sleepQuietly(500);
        String resolvedSrc = imgElement.getAttribute("src");
        if (resolvedSrc == null || resolvedSrc.startsWith("data:image/gif")) {
            return true;
        }
        return isImageBroken(imgElement);
    }

    /**
     * Menggulir container scrollable daftar History Absensi sampai mentok bawah untuk memicu
     * fetch batch berikutnya ($skip += 10, debounce 1000ms pada komponen React).
     *
     * @return true jika jumlah kartu bertambah atau indikator akhir 'Tidak ada lagi data' muncul
     */
    public boolean scrollListContainerToBottomForNextBatch() {
        int beforeCount = getLoadedCardCount();
        if (isNoMoreDataDisplayed()) {
            return false;
        }
        Dimension originalSize = driver.manage().window().getSize();
        try {
            if (originalSize.getHeight() > 760) {
                driver.manage().window().setSize(new Dimension(430, 760));
                sleepQuietly(300);
            }
            List<WebElement> containers = driver.findElements(LIST_CONTAINER_LOCATOR);
            if (containers.isEmpty()) {
                return false;
            }
            WebElement container = containers.get(0);
            ((JavascriptExecutor) driver).executeScript(
                    "arguments[0].scrollTop = 0;", container);
            sleepQuietly(150);
            ((JavascriptExecutor) driver).executeScript(
                    "const el = arguments[0];"
                            + "const maxScroll = Math.max(0, el.scrollHeight - el.clientHeight);"
                            + "el.scrollTop = Math.floor(maxScroll * 0.6);",
                    container);
            sleepQuietly(200);
            ((JavascriptExecutor) driver).executeScript(
                    "const el = arguments[0];"
                            + "el.scrollTop = el.scrollHeight;",
                    container);

            long deadline = System.currentTimeMillis() + 5000L;
            while (System.currentTimeMillis() < deadline) {
                if (getLoadedCardCount() > beforeCount || isNoMoreDataDisplayed()) {
                    return true;
                }
                sleepQuietly(300);
            }
            return getLoadedCardCount() > beforeCount || isNoMoreDataDisplayed();
        } finally {
            try {
                if (originalSize.getHeight() > 760) {
                    driver.manage().window().setSize(originalSize);
                }
            } catch (Exception ignored) {
                // Best effort restore window size
            }
        }
    }

    /**
     * Memuat seluruh batch riwayat hingga indikator 'Tidak ada lagi data' tampil
     * atau batas maksimum iterasi tercapai.
     *
     * @param maxScrollAttempts batas aman iterasi scroll
     */
    public void scrollUntilAllDataLoaded(int maxScrollAttempts) {
        for (int i = 0; i < maxScrollAttempts; i++) {
            if (isNoMoreDataDisplayed()) {
                return;
            }
            scrollListContainerToBottomForNextBatch();
        }
    }

    public void clickHeaderBackButton() {
        WebElement backBtn = waitForClickability(HEADER_BACK_BUTTON_LOCATOR);
        clickWithJS(backBtn);
    }

    public boolean waitForBackToAbsentHome() {
        return wait.until(d -> {
            String url = d.getCurrentUrl();
            return url.contains("/apps/absent") && !url.contains("/apps/absent/activity");
        });
    }
}

