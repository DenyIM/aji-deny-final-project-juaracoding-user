package com.juaracoding.magang.pages.user.aji;

import com.juaracoding.magang.pages.BasePage;
import com.juaracoding.magang.utils.Constants;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.Keys;
import org.openqa.selenium.StaleElementReferenceException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;

import java.util.ArrayList;
import java.util.List;

/**
 * Page Object Model untuk fitur Leader-Staff & Approval Bawahan:
 * 1. Halaman View Staff (/apps/absent/staff) + submenu 3-dots (Lihat Absen, Sisa Cuti, Lihat Absen Staff, Lihat Staff)
 * 2. Detail & Approval/Reject Cuti Bawahan (/apps/absent/leave/[id])
 * 3. Detail & Approval/Reject Lembur Bawahan (/apps/absent/overtime/[id])
 * Cakupan skenario: SIT_USR_UI_142 s/d SIT_USR_UI_149 (Tester Aji).
 */
public class LeaderStaffPage extends BasePage {

    private static final By STAFF_MENU_TILE_LOCATOR = By.xpath(
            "//a[contains(@class,'user__menu__item')][contains(@href,'/apps/absent/staff') or .//p[normalize-space()='Staff']]");
    private static final By VIEW_STAFF_HEADER_LOCATOR = By.xpath("//*[normalize-space()='View Staff']");
    private static final By STAFF_BACK_BTN_LOCATOR = By.xpath(
            "//button[.//*[contains(@class,'feather-chevron-left') or local-name()='svg']]");
    private static final By STAFF_CARDS_LOCATOR = By.xpath(
            "//button[@aria-label='action']/ancestor::div[contains(@class,'MuiBox-root')][.//img[@alt='Photo User']][1]");
    private static final By STAFF_ACTION_BTN_LOCATOR = By.cssSelector("button[aria-label='action']");
    private static final By VISIBLE_MENU_ITEMS_LOCATOR = By.cssSelector("ul[role='menu'] li[role='menuitem']");

    // Bottom Drawer Sisa Cuti Staff
    private static final By SISA_CUTI_DRAWER_TITLE_LOCATOR = By.xpath(
            "//div[contains(@class,'MuiDrawer-paper')]//*[normalize-space()='Informasi Cuti Staff']");
    private static final By MUI_DRAWER_PAPER = By.cssSelector("div.MuiDrawer-paper");

    // Detail Approval/Reject (/apps/absent/leave/[id] & /apps/absent/overtime/[id])
    private static final By APPROVAL_BTN_LOCATOR = By.xpath("//button[normalize-space()='Approval']");
    private static final By REJECT_BTN_LOCATOR = By.xpath("//button[normalize-space()='Reject']");
    private static final By DIALOG_ROOT_LOCATOR = By.cssSelector("div[role='dialog']");
    private static final By DIALOG_YA_BTN_LOCATOR = By.xpath(
            "//div[@role='dialog']//button[@type='submit' or normalize-space()='Ya']");
    private static final By DIALOG_TIDAK_BTN_LOCATOR = By.xpath(
            "//div[@role='dialog']//button[normalize-space()='Tidak']");
    private static final By REJECT_NOTES_INPUT_LOCATOR = By.id("reject_notes");

    public LeaderStaffPage(WebDriver driver) {
        super(driver);
    }

    /**
     * Navigasi ke /apps/absent/staff melalui menu 'Staff' di /apps/absent,
     * atau navigasi langsung bila tile menu belum ter-render pada sesi saat ini.
     */
    public void navigateToStaffPage() {
        waitForUrlContains("/apps/absent");
        sleepQuietly(500);
        List<WebElement> tiles = driver.findElements(STAFF_MENU_TILE_LOCATOR);
        if (!tiles.isEmpty()) {
            for (int attempt = 1; attempt <= 3; attempt++) {
                try {
                    WebElement tile = waitForVisibility(STAFF_MENU_TILE_LOCATOR);
                    scrollToElement(tile);
                    clickWithJS(tile);
                    if (waitForUrlContains("/apps/absent/staff")) {
                        break;
                    }
                } catch (StaleElementReferenceException e) {
                    logger.warn("Staff tile went stale on attempt {}, retrying...", attempt);
                    sleepQuietly(400);
                }
            }
        }
        if (!driver.getCurrentUrl().contains("/apps/absent/staff")) {
            safeNavigate(Constants.USER_STAFF_URL);
        }
        waitForUrlContains("/apps/absent/staff");
        waitForStaffPageReady();
        logger.info("Navigated to View Staff page: {}", driver.getCurrentUrl());
    }

    public void waitForStaffPageReady() {
        waitForVisibility(VIEW_STAFF_HEADER_LOCATOR);
        wait.until(d -> !d.findElements(STAFF_ACTION_BTN_LOCATOR).isEmpty()
                || d.getPageSource().contains("Tidak ada"));
        sleepQuietly(350);
    }

    public boolean isViewStaffHeaderDisplayed() {
        return isDisplayed(VIEW_STAFF_HEADER_LOCATOR);
    }

    public boolean isBackButtonDisplayed() {
        return isDisplayed(STAFF_BACK_BTN_LOCATOR);
    }

    public int getStaffCardCount() {
        return driver.findElements(STAFF_ACTION_BTN_LOCATOR).size();
    }

    public List<String> getStaffCardTexts() {
        List<WebElement> cards = driver.findElements(STAFF_CARDS_LOCATOR);
        List<String> texts = new ArrayList<>(cards.size());
        for (WebElement c : cards) {
            texts.add(c.getText().trim());
        }
        return texts;
    }

    public boolean hasStaffPhotoElements() {
        return !driver.findElements(By.cssSelector("img[alt='Photo User']")).isEmpty();
    }

    public void scrollStaffListContainer() {
        ((JavascriptExecutor) driver).executeScript(
                "document.querySelectorAll('div').forEach(el => {"
                        + "  if (el.scrollHeight > el.clientHeight) {"
                        + "    el.scrollTop = el.scrollHeight;"
                        + "    el.dispatchEvent(new Event('scroll'));"
                        + "  }"
                        + "});"
                        + "window.scrollTo(0, document.body.scrollHeight);"
        );
        sleepQuietly(600);
    }

    public void clickBackButton() {
        WebElement backBtn = waitForVisibility(STAFF_BACK_BTN_LOCATOR);
        clickWithJS(backBtn);
        sleepQuietly(400);
        logger.info("Clicked '<' back button.");
    }

    /**
     * Membuka menu titik tiga (aria-label='action') pada kartu staff dengan nama tertentu,
     * atau kartu pertama jika nama tidak ditemukan.
     */
    public void openThreeDotsMenuForStaff(String preferredName) {
        List<WebElement> cards = driver.findElements(STAFF_CARDS_LOCATOR);
        WebElement targetBtn = null;
        if (preferredName != null && !preferredName.isBlank()) {
            for (WebElement card : cards) {
                if (card.getText().contains(preferredName)) {
                    List<WebElement> btns = card.findElements(STAFF_ACTION_BTN_LOCATOR);
                    if (!btns.isEmpty()) {
                        targetBtn = btns.get(0);
                        break;
                    }
                }
            }
        }
        if (targetBtn == null) {
            targetBtn = waitForVisibility(STAFF_ACTION_BTN_LOCATOR);
        }
        scrollToElement(targetBtn);
        clickWithJS(targetBtn);
        wait.until(d -> !getVisibleMenuItems().isEmpty());
        sleepQuietly(250);
        logger.info("Opened 3-dots action menu for staff [{}].", preferredName);
    }

    private List<WebElement> getVisibleMenuItems() {
        List<WebElement> all = driver.findElements(VISIBLE_MENU_ITEMS_LOCATOR);
        List<WebElement> visible = new ArrayList<>();
        for (WebElement item : all) {
            if (item.isDisplayed()) {
                visible.add(item);
            }
        }
        return visible;
    }

    private WebElement findVisibleMenuItemByLabel(String label) {
        for (WebElement item : getVisibleMenuItems()) {
            if (item.getText().trim().equals(label)) {
                return item;
            }
        }
        return null;
    }

    public boolean isMenuItemDisplayed(String label) {
        return findVisibleMenuItemByLabel(label) != null;
    }

    public boolean isMenuItemDisabled(String label) {
        WebElement item = findVisibleMenuItemByLabel(label);
        if (item == null) {
            return false;
        }
        String cls = item.getAttribute("class");
        String ariaDisabled = item.getAttribute("aria-disabled");
        String disabledAttr = item.getAttribute("disabled");
        return "true".equalsIgnoreCase(ariaDisabled)
                || disabledAttr != null
                || !item.isEnabled()
                || (cls != null && cls.contains("Mui-disabled"));
    }

    public void clickMenuItem(String label) {
        WebElement item = findVisibleMenuItemByLabel(label);
        if (item == null) {
            throw new IllegalStateException("Menu item [" + label + "] tidak ditemukan pada menu titik tiga.");
        }
        clickWithJS(item);
        sleepQuietly(400);
        logger.info("Clicked 3-dots menu item [{}].", label);
    }

    public boolean waitForStaffAbsenUrl() {
        return waitForUrlContains("/apps/absent/staff/absen/");
    }

    public String waitForSisaCutiDrawerText() {
        waitForVisibility(SISA_CUTI_DRAWER_TITLE_LOCATOR);
        wait.until(d -> {
            String txt = getSisaCutiDrawerText();
            return txt.contains("Total Cuti") && txt.contains("Total sisa cuti");
        });
        return getSisaCutiDrawerText();
    }

    public String getSisaCutiDrawerText() {
        for (WebElement drawer : driver.findElements(MUI_DRAWER_PAPER)) {
            if (drawer.isDisplayed()) {
                return drawer.getText().trim();
            }
        }
        return "";
    }

    public void closeSisaCutiDrawer() {
        if (!isDrawerOpen()) {
            return;
        }
        try {
            driver.switchTo().activeElement().sendKeys(Keys.ESCAPE);
            sleepQuietly(250);
        } catch (Exception ignored) {
            // fallback backdrop
        }
        if (isDrawerOpen()) {
            List<WebElement> backdrops = driver.findElements(By.cssSelector("div.MuiDrawer-root div.MuiBackdrop-root"));
            if (!backdrops.isEmpty()) {
                clickWithJS(backdrops.get(0));
            }
        }
        waitForInvisibility(MUI_DRAWER_PAPER);
    }

    public void navigateToLeaveDetail(String leaveId) {
        safeNavigate(Constants.USER_LEAVE_DETAIL_URL_PREFIX + leaveId);
        waitForUrlContains("/apps/absent/leave/" + leaveId);
        wait.until(d -> {
            String t = d.findElement(By.tagName("body")).getText();
            return t.contains("Menunggu approval") || t.contains("Approved") || t.contains("Rejected");
        });
        sleepQuietly(350);
    }

    public void navigateToOvertimeDetail(String overtimeId) {
        safeNavigate(Constants.USER_OVERTIME_DETAIL_URL_PREFIX + overtimeId);
        waitForUrlContains("/apps/absent/overtime/" + overtimeId);
        wait.until(d -> {
            String t = d.findElement(By.tagName("body")).getText();
            return t.contains("Menunggu approval") || t.contains("Approved") || t.contains("Rejected");
        });
        sleepQuietly(350);
    }

    public String getPageBodyText() {
        return waitForVisibility(By.tagName("body")).getText().trim();
    }

    public boolean isApprovalButtonDisplayed() {
        List<WebElement> btns = driver.findElements(APPROVAL_BTN_LOCATOR);
        return !btns.isEmpty() && btns.get(0).isDisplayed();
    }

    public boolean isRejectButtonDisplayed() {
        List<WebElement> btns = driver.findElements(REJECT_BTN_LOCATOR);
        return !btns.isEmpty() && btns.get(0).isDisplayed();
    }

    public void clickApprovalButton() {
        WebElement btn = waitForClickability(APPROVAL_BTN_LOCATOR);
        clickWithJS(btn);
        waitForVisibility(DIALOG_ROOT_LOCATOR);
        sleepQuietly(250);
    }

    public void clickRejectButton() {
        WebElement btn = waitForClickability(REJECT_BTN_LOCATOR);
        clickWithJS(btn);
        waitForVisibility(DIALOG_ROOT_LOCATOR);
        sleepQuietly(250);
    }

    public boolean isDialogDisplayed() {
        return isDisplayed(DIALOG_ROOT_LOCATOR);
    }

    public String getDialogText() {
        return waitForVisibility(DIALOG_ROOT_LOCATOR).getText().trim();
    }

    public void enterRejectNotes(String notes) {
        WebElement input = waitForClickability(REJECT_NOTES_INPUT_LOCATOR);
        type(input, notes);
        String actual = input.getAttribute("value");
        if (actual == null || !actual.equals(notes)) {
            ((JavascriptExecutor) driver).executeScript(
                    "const el = arguments[0], val = arguments[1];"
                            + "const setter = Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, 'value').set;"
                            + "setter.call(el, val);"
                            + "el.dispatchEvent(new Event('input', { bubbles: true }));"
                            + "el.dispatchEvent(new Event('change', { bubbles: true }));",
                    input, notes);
            actual = input.getAttribute("value");
        }
        logger.info("enterRejectNotes value length={}", actual != null ? actual.length() : -1);
    }

    public String getRejectNotesValidationMessage() {
        return getAttribute(waitForVisibility(REJECT_NOTES_INPUT_LOCATOR), "validationMessage");
    }

    public void clickDialogTidakButton() {
        WebElement btn = waitForClickability(DIALOG_TIDAK_BTN_LOCATOR);
        clickWithJS(btn);
        waitForInvisibility(DIALOG_ROOT_LOCATOR);
        sleepQuietly(250);
    }

    public void clickDialogYaWithoutWaitingSuccess() {
        WebElement btn = waitForClickability(DIALOG_YA_BTN_LOCATOR);
        try {
            btn.click();
        } catch (Exception e) {
            clickWithJS(btn);
        }
        sleepQuietly(300);
    }

    public String confirmDialogYaAndCaptureSnackbar() {
        WebElement btn = waitForClickability(DIALOG_YA_BTN_LOCATOR);
        try {
            btn.click();
        } catch (Exception e) {
            clickWithJS(btn);
        }
        sleepQuietly(150);
        // Jika klik tombol submit di dalam MUI Dialog tidak memicu form.onSubmit di headless, panggil W3C requestSubmit(btn)
        ((JavascriptExecutor) driver).executeScript(
                "const btn = arguments[0];"
                        + "if (document.body.contains(btn) && !btn.disabled) {"
                        + "  const f = btn.form || btn.closest('form');"
                        + "  if (f && f.requestSubmit) f.requestSubmit(btn);"
                        + "}",
                btn);
        String snackbar = waitForSnackbarText(15);
        if (snackbar.isEmpty()) {
            logger.warn("Snackbar kosong setelah submit dialog! URL={}, dialogVisible={}, bodySnippet={}",
                    driver.getCurrentUrl(), isDialogDisplayed(),
                    getPageBodyText().replaceAll("\\s+", " "));
        }
        waitForInvisibility(DIALOG_ROOT_LOCATOR);
        // Halaman detail cuti/lembur menjadwalkan router.reload() 2000ms setelah snackbar muncul
        sleepQuietly(2600);
        wait.until(d -> "complete".equals(((JavascriptExecutor) d).executeScript("return document.readyState")));
        return snackbar;
    }

    public boolean waitForStatusText(String expectedStatus) {
        return wait.until(d -> getPageBodyText().contains(expectedStatus) && !isApprovalButtonDisplayed());
    }
}

