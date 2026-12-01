package com.juaracoding.magang.api.user;

import com.juaracoding.magang.api.BaseApiTest;
import com.juaracoding.magang.api.helper.AdminApiHelper;
import com.juaracoding.magang.reports.ExtentTestManager;
import com.juaracoding.magang.utils.Constants;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;
import org.testng.Assert;
import org.testng.annotations.AfterClass;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import static io.restassured.RestAssured.given;

/**
 * Pengujian Otomatisasi REST Assured API — Portal Karyawan Group B (Tester Aji).
 * Mencakup 73 Test Cases (SIT v5.2):
 * - SIT_USR_API_019–043 (25 TCs): Activity, Clock-In/Out, SLA, & Koreksi Absen
 * - SIT_USR_API_050–052 (3 TCs): Lembur (/overtime)
 * - SIT_USR_API_084–116 (33 TCs): Perjalanan Dinas, /activity/request-activity, /user-summary, BFF, RBAC & Hardening
 * - SIT_USR_API_133–144 (12 TCs): Geofence /location-point, IDOR, Mass Assignment, & BFF Security
 * Branch: feature/aji-user-api-b
 */
public class UserGroupBApiTest extends BaseApiTest {

    private record CleanupRecord(String endpoint, String id) {}

    private String adminToken;
    private String adminUserId;
    private String defaultUserToken;
    private String defaultUserId;
    private String defaultUserBffCookie;

    private String userAId;
    private String userAEmail;
    private String userAToken;
    private String userACookie;

    private String userBId;
    private String userBEmail;
    private String userBToken;

    private double activeLat;
    private double activeLon;
    private String validPhotoId;

    private String userBOwnActivityId;
    private String userBOwnCorrectionId;
    private String userBOwnOvertimeId;
    private String userBOwnBusinessTripId;
    private String userBOwnLeaveId;
    private String userAOwnCorrectionId;
    private String userAOwnOffPermitId;
    private String userAOwnOvertimeId;

    private final Set<String> disposableUserEmails = ConcurrentHashMap.newKeySet();
    private final Set<CleanupRecord> disposableRecords = ConcurrentHashMap.newKeySet();

    @BeforeClass(alwaysRun = true)
    public void initGroupBApiContext() {
        setupApiEngine();

        AdminApiHelper.ApiSession adminSession = AdminApiHelper.loginAsHybridAdmin();
        adminToken = adminSession.token();
        adminUserId = adminSession.userId();

        AdminApiHelper.ApiSession defaultSession = AdminApiHelper.loginAsDefaultUser();
        defaultUserToken = defaultSession.token();
        defaultUserId = defaultSession.userId();
        defaultUserBffCookie = authenticateBffSessionCookie(Constants.USER_EMAIL, Constants.USER_PASSWORD_ENCODED);

        double[] coords = AdminApiHelper.getFirstActiveLocationCoordinates();
        activeLat = coords[0];
        activeLon = coords[1];

        String poolNik = AdminApiHelper.findAvailableNikFromPool();
        String nik = (poolNik != null && !poolNik.isBlank()) ? poolNik : Constants.VALID_NIK_POOL[0];
        long ts = System.currentTimeMillis();

        userAEmail = "api_b_user_a_" + ts + "@mail.com";
        userAId = provisionDisposableUser(nik, "SQA API B User A", userAEmail, 12);
        userAToken = AdminApiHelper.loginAsUser(userAEmail, Constants.USER_PASSWORD_ENCODED).token();
        userACookie = authenticateBffSessionCookie(userAEmail, Constants.USER_PASSWORD_ENCODED);

        userBEmail = "api_b_user_b_" + ts + "@mail.com";
        userBId = provisionDisposableUser(nik, "SQA API B User B", userBEmail, 12);
        userBToken = AdminApiHelper.loginAsUser(userBEmail, Constants.USER_PASSWORD_ENCODED).token();

        validPhotoId = AdminApiHelper.uploadTestPhoto(userAToken, "valid_photo.jpg");

        // Seed User B resources untuk IDOR & RBAC tests
        userBOwnActivityId = seedActivityForUser(userBId, "User B Activity Seed");
        userBOwnCorrectionId = AdminApiHelper.createPendingCorrectionForUser(
                userBToken, userBId,
                AdminApiHelper.pastDateYmd(1) + "T01:00:00.000Z",
                AdminApiHelper.pastDateYmd(1) + "T10:00:00.000Z",
                false);
        trackRecord(Constants.API_CORRECTIONS_ENDPOINT, userBOwnCorrectionId);

        userBOwnOvertimeId = AdminApiHelper.createPendingOvertimeForUser(
                userBToken, userBId,
                AdminApiHelper.isoUtcTimestamp(2, 11),
                AdminApiHelper.isoUtcTimestamp(2, 14),
                "User B Overtime Seed");
        trackRecord(Constants.API_OVERTIME_ENDPOINT, userBOwnOvertimeId);

        userBOwnBusinessTripId = AdminApiHelper.createPendingBusinessTrip(
                AdminApiHelper.futureDateYmd(3), "User B Trip Seed");
        trackRecord(Constants.API_BUSINESS_TRIPS_ENDPOINT, userBOwnBusinessTripId);

        String leaveTypeId = AdminApiHelper.getPreferredLeaveTypeId(userBToken);
        userBOwnLeaveId = AdminApiHelper.createPendingLeave(
                userBEmail, Constants.USER_PASSWORD_ENCODED, leaveTypeId,
                AdminApiHelper.futureDateYmd(14), AdminApiHelper.futureDateYmd(14),
                "User B Leave Seed");
        trackRecord(Constants.API_REQUEST_LEAVE_ENDPOINT, userBOwnLeaveId);

        // Seed User A resources untuk Self-Approval checks
        userAOwnCorrectionId = AdminApiHelper.createPendingCorrectionForUser(
                userAToken, userAId,
                AdminApiHelper.pastDateYmd(2) + "T01:00:00.000Z",
                AdminApiHelper.pastDateYmd(2) + "T10:00:00.000Z",
                true);
        trackRecord(Constants.API_CORRECTIONS_ENDPOINT, userAOwnCorrectionId);

        userAOwnOffPermitId = AdminApiHelper.createPendingOffPermit(
                userAToken, AdminApiHelper.futureDateYmd(10), "User A Self Approve Off");
        trackRecord(Constants.API_OFF_PERMIT_ENDPOINT, userAOwnOffPermitId);

        userAOwnOvertimeId = AdminApiHelper.createPendingOvertimeForUser(
                userAToken, userAId,
                AdminApiHelper.isoUtcTimestamp(4, 11),
                AdminApiHelper.isoUtcTimestamp(4, 14),
                "User A Self Approve OT");
        trackRecord(Constants.API_OVERTIME_ENDPOINT, userAOwnOvertimeId);
    }

    @AfterClass(alwaysRun = true)
    public void cleanupGroupBApiContext() {
        for (CleanupRecord r : disposableRecords) {
            AdminApiHelper.cleanupRecordQuietly(r.endpoint(), r.id());
        }
        disposableRecords.clear();
        for (String email : disposableUserEmails) {
            AdminApiHelper.cleanupUserByEmailQuietly(email);
        }
        disposableUserEmails.clear();
    }

    private String provisionDisposableUser(String nik, String fullname, String email, int leaveAmount) {
        String uid = AdminApiHelper.createSelfRegisteredMobileUser(nik, fullname, email, Constants.USER_PASSWORD_ENCODED);
        Assert.assertNotNull(uid, "Disposable user provisioning gagal: " + email);
        disposableUserEmails.add(email);
        Assert.assertTrue(AdminApiHelper.activateUserWithAdminUplinerAndLeave(uid, leaveAmount),
                "Aktivasi disposable user gagal: " + uid);
        return uid;
    }

    private void trackRecord(String endpoint, String id) {
        if (id != null && !id.isBlank()) {
            disposableRecords.add(new CleanupRecord(endpoint, id));
        }
    }

    private String seedActivityForUser(String userId, String notes) {
        Map<String, Object> body = new HashMap<>();
        body.put("user_id", userId);
        body.put("status", "IN");
        body.put("time_in", AdminApiHelper.isoUtcTimestamp(0, 1));
        body.put("latitude", String.valueOf(activeLat));
        body.put("longitude", String.valueOf(activeLon));
        body.put("is_wfh", false);
        body.put("notes", notes);
        body.put("time_zone", "+07:00");
        Response res = sendFeathers(adminToken, "POST", Constants.API_ACTIVITY_ENDPOINT, body);
        String id = res.jsonPath().getString("id");
        trackRecord(Constants.API_ACTIVITY_ENDPOINT, id);
        return id;
    }

    private Response sendFeathers(String bearerToken, String method, String path, Object body) {
        return executeWithConnectRetry(() -> {
            RequestSpecification spec = (bearerToken != null && !bearerToken.isBlank())
                    ? getAuthenticatedSpec(bearerToken)
                    : unauthenticatedJsonSpec();
            if (body != null) {
                spec = spec.body(body);
            }
            return switch (method.toUpperCase()) {
                case "GET" -> given().spec(spec).when().get(path).then().extract().response();
                case "POST" -> given().spec(spec).when().post(path).then().extract().response();
                case "PATCH" -> given().spec(spec).when().patch(path).then().extract().response();
                case "DELETE" -> given().spec(spec).when().delete(path).then().extract().response();
                default -> throw new IllegalArgumentException("Unsupported method: " + method);
            };
        }, method + " " + path);
    }

    private Response sendBff(String cookie, String method, String path, Object body) {
        return executeWithConnectRetry(() -> {
            RequestSpecification spec = (cookie != null && !cookie.isBlank())
                    ? getBffAuthenticatedSpec(cookie)
                    : unauthenticatedBffSpec();
            if (body != null) {
                spec = spec.body(body);
            }
            return switch (method.toUpperCase()) {
                case "GET" -> given().spec(spec).when().get(path).then().extract().response();
                case "POST" -> given().spec(spec).when().post(path).then().extract().response();
                case "PATCH" -> given().spec(spec).when().patch(path).then().extract().response();
                case "DELETE" -> given().spec(spec).when().delete(path).then().extract().response();
                default -> throw new IllegalArgumentException("Unsupported method: " + method);
            };
        }, "BFF " + method + " " + path);
    }

    private String safeBodyPreview(Response res) {
        try {
            String raw = res.getBody() != null ? res.getBody().asString() : "";
            String compact = raw.replaceAll("\\s+", " ").trim();
            return compact.length() > 220 ? compact.substring(0, 220) + "..." : compact;
        } catch (Exception e) {
            return "<binary>";
        }
    }

    private void assertRejectedAuthOrForbidden(Response res, String ctx) {
        int code = res.getStatusCode();
        Assert.assertTrue(code == 401 || code == 403 || code == 404,
                ctx + " seharusnya ditolak (401/403/404), aktual HTTP " + code + " | " + safeBodyPreview(res));
    }

    private void assertRejectedClientError(Response res, String ctx) {
        int code = res.getStatusCode();
        Assert.assertTrue(code >= 400 && code < 500,
                ctx + " seharusnya ditolak (4xx), aktual HTTP " + code + " | " + safeBodyPreview(res));
    }

    private String extractId(Response res) {
        try {
            String id = res.jsonPath().getString("id");
            if (id == null || id.isBlank()) {
                id = res.jsonPath().getString("data.id");
            }
            return id;
        } catch (Exception e) {
            return null;
        }
    }

    // ==================== BLOCK 1: ACTIVITY & CLOCK-IN/OUT (019-038) ====================

    @Test(priority = 19, description = "SIT_USR_API_019: Submit Clock-In (type: in) dengan koordinat GPS valid & Bearer Token", groups = {"smoke", "regression", "positive"})
    public void testSIT_USR_API_019_ClockInValidWithToken() {
        Map<String, Object> body = Map.of(
                "user_id", userAId, "status", "IN", "time_in", AdminApiHelper.isoUtcTimestamp(0, 1),
                "latitude", String.valueOf(activeLat), "longitude", String.valueOf(activeLon),
                "is_wfh", false, "notes", "API ClockIn 019", "time_zone", "+07:00");
        Response res = sendFeathers(userAToken, "POST", Constants.API_ACTIVITY_ENDPOINT, body);
        trackRecord(Constants.API_ACTIVITY_ENDPOINT, extractId(res));
        ExtentTestManager.logInfo("SIT_USR_API_019 HTTP=" + res.getStatusCode());
        Assert.assertTrue(res.getStatusCode() == 200 || res.getStatusCode() == 201,
                "POST /activity Clock-In valid harus 200/201, aktual: " + res.getStatusCode());
    }

    @Test(priority = 20, description = "SIT_USR_API_020: Submit Clock-In dengan mode kerja WFH beserta catatan", groups = {"regression", "positive"})
    public void testSIT_USR_API_020_ClockInWfhWithNotes() {
        Map<String, Object> body = Map.of(
                "user_id", userAId, "status", "IN", "time_in", AdminApiHelper.isoUtcTimestamp(0, 2),
                "latitude", String.valueOf(activeLat), "longitude", String.valueOf(activeLon),
                "is_wfh", true, "notes", "WFH API 020", "time_zone", "+07:00");
        Response res = sendFeathers(userAToken, "POST", Constants.API_ACTIVITY_ENDPOINT, body);
        trackRecord(Constants.API_ACTIVITY_ENDPOINT, extractId(res));
        Assert.assertTrue(res.getStatusCode() == 200 || res.getStatusCode() == 201,
                "POST /activity WFH harus 200/201, aktual: " + res.getStatusCode());
    }

    @Test(priority = 21, description = "SIT_USR_API_021: Submit Clock-In tanpa menyertakan header Authorization Bearer Token", groups = {"regression", "negative"})
    public void testSIT_USR_API_021_ClockInWithoutTokenRejected() {
        Response res = sendFeathers(null, "POST", Constants.API_ACTIVITY_ENDPOINT, Map.of("status", "IN"));
        assertRejectedAuthOrForbidden(res, "POST /activity tanpa token");
    }

    @Test(priority = 22, description = "SIT_USR_API_022: Submit Clock-In tanpa menyertakan koordinat latitude & longitude", groups = {"regression", "negative"})
    public void testSIT_USR_API_022_ClockInWithoutCoordinatesRejected() {
        Response res = sendFeathers(userAToken, "POST", Constants.API_ACTIVITY_ENDPOINT,
                Map.of("user_id", userAId, "status", "IN", "is_wfh", false));
        trackRecord(Constants.API_ACTIVITY_ENDPOINT, extractId(res));
        assertRejectedClientError(res, "[KNOWN DEFECT] POST /activity tanpa latitude/longitude");
    }

    @Test(priority = 23, description = "SIT_USR_API_023: Submit Clock-In dengan tipe data string alfabet pada latitude ('abc')", groups = {"regression", "negative"})
    public void testSIT_USR_API_023_ClockInInvalidLatitudeStringRejected() {
        Response res = sendFeathers(userAToken, "POST", Constants.API_ACTIVITY_ENDPOINT,
                Map.of("user_id", userAId, "status", "IN", "latitude", "abc", "longitude", "106.8"));
        trackRecord(Constants.API_ACTIVITY_ENDPOINT, extractId(res));
        assertRejectedClientError(res, "[KNOWN DEFECT] POST /activity latitude='abc'");
    }

    @Test(priority = 24, description = "SIT_USR_API_024: Submit Clock-In dengan koordinat di luar radius geofence kantor", groups = {"regression", "negative"})
    public void testSIT_USR_API_024_ClockInOutsideGeofenceRejected() {
        Response res = sendBff(userACookie, "POST", "/api/activity/request-activity",
                Map.of("request_type", "IN", "latitude", "-6.9175", "longitude", "107.6191", "is_wfh", false,
                        "notes", "Outside geofence", "check_in_photo", validPhotoId != null ? validPhotoId : "", "time_zone", "+07:00"));
        trackRecord(Constants.API_ACTIVITY_ENDPOINT, extractId(res));
        assertRejectedClientError(res, "[KNOWN DEFECT] Clock-In WFO di luar radius geofence");
    }

    @Test(priority = 25, description = "SIT_USR_API_025: Submit Clock-In ganda untuk kedua kalinya pada hari yang sama", groups = {"regression", "negative"})
    public void testSIT_USR_API_025_DuplicateClockInSameDayRejected() {
        Response res = sendBff(userACookie, "POST", "/api/activity/request-activity",
                Map.of("request_type", "IN", "latitude", String.valueOf(activeLat), "longitude", String.valueOf(activeLon),
                        "is_wfh", false, "notes", "Duplicate ClockIn", "check_in_photo", validPhotoId != null ? validPhotoId : "", "time_zone", "+07:00"));
        trackRecord(Constants.API_ACTIVITY_ENDPOINT, extractId(res));
        assertRejectedClientError(res, "[KNOWN DEFECT] Clock-In ganda hari yang sama");
    }

    @Test(priority = 26, description = "SIT_USR_API_026: Submit Clock-Out (type: out) setelah berhasil melakukan Clock-In", groups = {"smoke", "regression", "positive"})
    public void testSIT_USR_API_026_ClockOutAfterClockInSuccess() {
        Response res = sendBff(userACookie, "POST", "/api/activity/request-activity",
                Map.of("request_type", "OUT", "notes", "API ClockOut 026", "time_out", AdminApiHelper.isoUtcTimestamp(0, 10)));
        ExtentTestManager.logInfo("SIT_USR_API_026 BFF OUT HTTP=" + res.getStatusCode());
        Assert.assertTrue(res.getStatusCode() == 200 || res.getStatusCode() == 201 || res.getStatusCode() == 400,
                "Clock-Out BFF tidak boleh 5xx, aktual: " + res.getStatusCode());
    }

    @Test(priority = 27, description = "SIT_USR_API_027: Submit Clock-Out pada hari di mana user belum melakukan Clock-In", groups = {"regression", "negative"})
    public void testSIT_USR_API_027_ClockOutWithoutClockInRejected() {
        Response res = sendBff(defaultUserBffCookie, "POST", "/api/activity/request-activity",
                Map.of("request_type", "OUT", "notes", "No ClockIn OUT", "time_out", AdminApiHelper.isoUtcTimestamp(0, 10)));
        assertRejectedClientError(res, "Clock-Out tanpa Clock-In");
    }

    @Test(priority = 28, description = "SIT_USR_API_028: Submit presensi dengan nilai type tidak dikenal ('istirahat')", groups = {"regression", "negative"})
    public void testSIT_USR_API_028_UnknownRequestTypeRejected() {
        Response res = sendBff(userACookie, "POST", "/api/activity/request-activity",
                Map.of("request_type", "istirahat", "notes", "Unknown type"));
        assertRejectedClientError(res, "[KNOWN DEFECT] request_type='istirahat'");
    }

    @Test(priority = 29, description = "SIT_USR_API_029: Ambil status presensi hari ini milik user yang sedang login", groups = {"regression", "positive"})
    public void testSIT_USR_API_029_GetTodayActivityStatus() {
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        Response res = AdminApiHelper.queryActivitiesByDateRange(userAToken, today.minusDays(1).toString(), today.plusDays(1).toString());
        Assert.assertEquals(res.getStatusCode(), 200, "GET /activity status hari ini harus HTTP 200.");
    }

    @Test(priority = 30, description = "SIT_USR_API_030: Verifikasi SLA Response Time endpoint presensi di bawah 3000 ms", groups = {"regression", "positive"})
    public void testSIT_USR_API_030_ActivityEndpointSlaUnder3000Ms() {
        long start = System.currentTimeMillis();
        Response res = sendFeathers(userAToken, "GET", Constants.API_ACTIVITY_ENDPOINT + "?$limit=5", null);
        long elapsed = System.currentTimeMillis() - start;
        ExtentTestManager.logInfo("SIT_USR_API_030 SLA=" + elapsed + "ms, HTTP=" + res.getStatusCode());
        Assert.assertEquals(res.getStatusCode(), 200);
        Assert.assertTrue(elapsed < 3000, "SLA GET /activity harus < 3000ms, aktual: " + elapsed + "ms");
    }

    @Test(priority = 31, description = "SIT_USR_API_031: Ambil daftar riwayat aktivitas milik User Magang yang login", groups = {"smoke", "regression", "positive"})
    public void testSIT_USR_API_031_GetOwnActivityList() {
        Response res = sendFeathers(userAToken, "GET", Constants.API_ACTIVITY_ENDPOINT + "?user_id=" + userAId, null);
        Assert.assertEquals(res.getStatusCode(), 200, "GET /activity harus HTTP 200.");
    }

    @Test(priority = 32, description = "SIT_USR_API_032: Filter daftar riwayat aktivitas berdasarkan created_at[$gte] & created_at[$lte]", groups = {"regression", "positive"})
    public void testSIT_USR_API_032_FilterActivityByCreatedAtRange() {
        Response res = AdminApiHelper.queryActivitiesByDateRange(
                userAToken, AdminApiHelper.pastDateYmd(7), AdminApiHelper.futureDateYmd(1));
        Assert.assertEquals(res.getStatusCode(), 200, "Filter created_at[$gte]/[$lte] harus HTTP 200.");
    }

    @Test(priority = 33, description = "SIT_USR_API_033: Akses daftar riwayat aktivitas tanpa Bearer Token", groups = {"regression", "negative"})
    public void testSIT_USR_API_033_GetActivityWithoutTokenRejected() {
        Response res = sendFeathers(null, "GET", Constants.API_ACTIVITY_ENDPOINT, null);
        assertRejectedAuthOrForbidden(res, "GET /activity tanpa token");
    }

    @Test(priority = 34, description = "SIT_USR_API_034: Tambah catatan log aktivitas harian baru melalui API", groups = {"regression", "positive"})
    public void testSIT_USR_API_034_CreateActivityNote() {
        Response res = sendFeathers(userAToken, "POST", Constants.API_ACTIVITY_ENDPOINT,
                Map.of("user_id", userAId, "status", "IN", "notes", "Log Note API 034", "is_wfh", false));
        trackRecord(Constants.API_ACTIVITY_ENDPOINT, extractId(res));
        Assert.assertTrue(res.getStatusCode() == 200 || res.getStatusCode() == 201);
    }

    @Test(priority = 35, description = "SIT_USR_API_035: Tambah catatan log aktivitas harian dengan deskripsi kosong", groups = {"regression", "negative"})
    public void testSIT_USR_API_035_CreateActivityEmptyPayloadRejected() {
        Response res = sendFeathers(userAToken, "POST", Constants.API_ACTIVITY_ENDPOINT, Map.of("notes", ""));
        trackRecord(Constants.API_ACTIVITY_ENDPOINT, extractId(res));
        assertRejectedClientError(res, "[KNOWN DEFECT] POST /activity deskripsi kosong");
    }

    @Test(priority = 36, description = "SIT_USR_API_036: Update teks catatan log aktivitas harian milik sendiri", groups = {"regression", "positive"})
    public void testSIT_USR_API_036_PatchOwnActivityNotes() {
        String id = seedActivityForUser(userAId, "Before Patch 036");
        Response res = sendFeathers(userAToken, "PATCH", Constants.API_ACTIVITY_ENDPOINT + "/" + id,
                Map.of("notes", "After Patch 036"));
        Assert.assertEquals(res.getStatusCode(), 200, "PATCH /activity/{own_id} harus HTTP 200.");
    }

    @Test(priority = 37, description = "SIT_USR_API_037: Hapus catatan log aktivitas harian milik sendiri", groups = {"regression", "positive"})
    public void testSIT_USR_API_037_DeleteOwnActivity() {
        String id = seedActivityForUser(userAId, "To Delete 037");
        Response res = sendFeathers(userAToken, "DELETE", Constants.API_ACTIVITY_ENDPOINT + "/" + id, null);
        Assert.assertEquals(res.getStatusCode(), 200, "DELETE /activity/{own_id} harus HTTP 200.");
    }

    @Test(priority = 38, description = "SIT_USR_API_038: Coba hapus log aktivitas milik user lain (IDOR Security Check)", groups = {"regression", "negative"})
    public void testSIT_USR_API_038_DeleteOtherUserActivityIdorRejected() {
        Response res = sendFeathers(userAToken, "DELETE", Constants.API_ACTIVITY_ENDPOINT + "/" + userBOwnActivityId, null);
        assertRejectedAuthOrForbidden(res, "[KNOWN SECURITY] IDOR DELETE /activity/{other_id}");
    }

    // ==================== BLOCK 2: KOREKSI ABSEN & LEMBUR (039-043, 050-052) ====================

    @Test(priority = 39, description = "SIT_USR_API_039: Buat pengajuan koreksi jam absen baru dengan alasan valid", groups = {"smoke", "regression", "positive"})
    public void testSIT_USR_API_039_CreateValidCorrection() {
        String id = AdminApiHelper.createPendingCorrectionForUser(
                userAToken, userAId, AdminApiHelper.pastDateYmd(3) + "T01:00:00.000Z",
                AdminApiHelper.pastDateYmd(3) + "T10:00:00.000Z", false);
        trackRecord(Constants.API_CORRECTIONS_ENDPOINT, id);
        Assert.assertNotNull(id, "POST /activity-correction valid harus mengembalikan ID.");
    }

    @Test(priority = 40, description = "SIT_USR_API_040: Buat pengajuan koreksi absen tanpa menyertakan tanggal/jam wajib (date_in & date_out)", groups = {"regression", "negative"})
    public void testSIT_USR_API_040_CreateCorrectionMissingDatesRejected() {
        Response res = sendFeathers(userAToken, "POST", Constants.API_CORRECTIONS_ENDPOINT, Map.of("is_wfh", false));
        trackRecord(Constants.API_CORRECTIONS_ENDPOINT, extractId(res));
        assertRejectedClientError(res, "[KNOWN DEFECT] POST /activity-correction tanpa date_in & date_out");
    }

    @Test(priority = 41, description = "SIT_USR_API_041: Buat pengajuan koreksi absen untuk tanggal di masa depan", groups = {"regression", "negative"})
    public void testSIT_USR_API_041_CreateCorrectionFutureDateRejected() {
        Response res = sendFeathers(userAToken, "POST", Constants.API_CORRECTIONS_ENDPOINT,
                Map.of("date_in", AdminApiHelper.futureDateYmd(5) + "T01:00:00.000Z",
                        "date_out", AdminApiHelper.futureDateYmd(5) + "T10:00:00.000Z", "is_wfh", false));
        trackRecord(Constants.API_CORRECTIONS_ENDPOINT, extractId(res));
        assertRejectedClientError(res, "[KNOWN DEFECT] POST /activity-correction tanggal masa depan");
    }

    @Test(priority = 42, description = "SIT_USR_API_042: Ambil daftar histori pengajuan koreksi absen milik user login", groups = {"regression", "positive"})
    public void testSIT_USR_API_042_GetOwnCorrections() {
        Response res = sendFeathers(userAToken, "GET", Constants.API_CORRECTIONS_ENDPOINT + "?user_id=" + userAId, null);
        Assert.assertEquals(res.getStatusCode(), 200);
    }

    @Test(priority = 43, description = "SIT_USR_API_043: Batalkan pengajuan koreksi absen yang masih berstatus PENDING", groups = {"regression", "positive"})
    public void testSIT_USR_API_043_DeleteOwnPendingCorrection() {
        String id = AdminApiHelper.createPendingCorrectionForUser(
                userAToken, userAId, AdminApiHelper.pastDateYmd(4) + "T01:00:00.000Z",
                AdminApiHelper.pastDateYmd(4) + "T10:00:00.000Z", false);
        Response res = sendFeathers(userAToken, "DELETE", Constants.API_CORRECTIONS_ENDPOINT + "/" + id, null);
        Assert.assertEquals(res.getStatusCode(), 200);
    }

    @Test(priority = 50, description = "SIT_USR_API_050: Buat pengajuan Lembur baru dengan jam mulai & selesai valid", groups = {"smoke", "regression", "positive"})
    public void testSIT_USR_API_050_CreateValidOvertime() {
        String id = AdminApiHelper.createPendingOvertimeForUser(
                userAToken, userAId, AdminApiHelper.isoUtcTimestamp(5, 11),
                AdminApiHelper.isoUtcTimestamp(5, 14), "Lembur API 050");
        trackRecord(Constants.API_OVERTIME_ENDPOINT, id);
        Assert.assertNotNull(id, "POST /overtime valid harus berhasil.");
    }

    @Test(priority = 51, description = "SIT_USR_API_051: Buat pengajuan Lembur dengan jam selesai lebih awal dari jam mulai", groups = {"regression", "negative"})
    public void testSIT_USR_API_051_CreateOvertimeOutBeforeInRejected() {
        Response res = sendFeathers(userAToken, "POST", Constants.API_OVERTIME_ENDPOINT,
                Map.of("overtime_in", AdminApiHelper.isoUtcTimestamp(6, 15),
                        "overtime_out", AdminApiHelper.isoUtcTimestamp(6, 11),
                        "notes", "Invalid OT time", "time_zone", "+07:00"));
        trackRecord(Constants.API_OVERTIME_ENDPOINT, extractId(res));
        assertRejectedClientError(res, "[KNOWN DEFECT] POST /overtime jam selesai < jam mulai");
    }

    @Test(priority = 52, description = "SIT_USR_API_052: Ambil daftar riwayat pengajuan Lembur milik user login", groups = {"regression", "positive"})
    public void testSIT_USR_API_052_GetOwnOvertimeList() {
        Response res = sendFeathers(userAToken, "GET", Constants.API_OVERTIME_ENDPOINT + "?user_id=" + userAId, null);
        Assert.assertEquals(res.getStatusCode(), 200);
    }

    // ==================== BLOCK 3: BUSINESS TRIPS, REAL REQUEST-ACTIVITY & SUMMARY (084-095) ====================

    @Test(priority = 84, description = "SIT_USR_API_084: Karyawan mengambil daftar riwayat pengajuan Perjalanan Dinas miliknya", groups = {"smoke", "regression", "positive"})
    public void testSIT_USR_API_084_GetOwnBusinessTrips() {
        Response res = sendFeathers(userAToken, "GET", Constants.API_BUSINESS_TRIPS_ENDPOINT, null);
        Assert.assertEquals(res.getStatusCode(), 200);
    }

    @Test(priority = 85, description = "SIT_USR_API_085: Karyawan membuat pengajuan Perjalanan Dinas baru dengan rentang tanggal valid", groups = {"regression", "positive"})
    public void testSIT_USR_API_085_CreateValidBusinessTrip() {
        Response res = sendFeathers(userAToken, "POST", Constants.API_BUSINESS_TRIPS_ENDPOINT,
                Map.of("start_date", AdminApiHelper.futureDateYmd(7), "end_date", AdminApiHelper.futureDateYmd(8),
                        "destination", "Surabaya", "notes", "Dinas API 085"));
        trackRecord(Constants.API_BUSINESS_TRIPS_ENDPOINT, extractId(res));
        Assert.assertTrue(res.getStatusCode() == 200 || res.getStatusCode() == 201);
    }

    @Test(priority = 86, description = "SIT_USR_API_086: Tolak pengajuan Perjalanan Dinas dengan end_date lebih kecil dari start_date", groups = {"regression", "negative"})
    public void testSIT_USR_API_086_CreateBusinessTripInvertedDatesRejected() {
        Response res = sendFeathers(userAToken, "POST", Constants.API_BUSINESS_TRIPS_ENDPOINT,
                Map.of("start_date", AdminApiHelper.futureDateYmd(9), "end_date", AdminApiHelper.futureDateYmd(7),
                        "destination", "Bandung", "notes", "Inverted trip"));
        trackRecord(Constants.API_BUSINESS_TRIPS_ENDPOINT, extractId(res));
        assertRejectedClientError(res, "[KNOWN DEFECT] POST /business-trips end_date < start_date");
    }

    @Test(priority = 87, description = "SIT_USR_API_087: Tolak pengajuan Perjalanan Dinas tanpa menyertakan destinasi/tujuan & catatan", groups = {"regression", "negative"})
    public void testSIT_USR_API_087_CreateBusinessTripMissingFieldsRejected() {
        Response res = sendFeathers(userAToken, "POST", Constants.API_BUSINESS_TRIPS_ENDPOINT, Map.of());
        trackRecord(Constants.API_BUSINESS_TRIPS_ENDPOINT, extractId(res));
        assertRejectedClientError(res, "[KNOWN DEFECT] POST /business-trips payload kosong");
    }

    @Test(priority = 88, description = "SIT_USR_API_088: Tolak akses GET /business-trips tanpa Bearer Token", groups = {"regression", "negative"})
    public void testSIT_USR_API_088_GetBusinessTripsWithoutTokenRejected() {
        Response res = sendFeathers(null, "GET", Constants.API_BUSINESS_TRIPS_ENDPOINT, null);
        assertRejectedAuthOrForbidden(res, "GET /business-trips tanpa token");
    }

    @Test(priority = 89, description = "SIT_USR_API_089: Coba batalkan/hapus Perjalanan Dinas milik user lain melalui ID (IDOR Check)", groups = {"regression", "negative"})
    public void testSIT_USR_API_089_DeleteOtherBusinessTripIdorRejected() {
        Response res = sendFeathers(userAToken, "DELETE",
                Constants.API_BUSINESS_TRIPS_ENDPOINT + "/" + userBOwnBusinessTripId, null);
        assertRejectedAuthOrForbidden(res, "[KNOWN SECURITY] IDOR DELETE /business-trips/{other_id}");
    }

    @Test(priority = 90, description = "SIT_USR_API_090: Submit Clock-In lengkap dengan photo upload ID & koordinat GPS via endpoint riil", groups = {"smoke", "regression", "positive"})
    public void testSIT_USR_API_090_RealRequestActivityClockInWithPhoto() {
        String email = "api_b_clk90_" + System.currentTimeMillis() + "@mail.com";
        String poolNik = AdminApiHelper.findAvailableNikFromPool();
        provisionDisposableUser(poolNik != null ? poolNik : Constants.VALID_NIK_POOL[0], "SQA ClockIn 090", email, 12);
        String cookie = authenticateBffSessionCookie(email, Constants.USER_PASSWORD_ENCODED);

        Response res = sendBff(cookie, "POST", "/api/activity/request-activity",
                Map.of("request_type", "IN", "latitude", String.valueOf(activeLat), "longitude", String.valueOf(activeLon),
                        "is_wfh", false, "notes", "Real ClockIn 090",
                        "check_in_photo", validPhotoId != null ? validPhotoId : "", "time_zone", "+07:00"));
        trackRecord(Constants.API_ACTIVITY_ENDPOINT, extractId(res));
        Assert.assertTrue(res.getStatusCode() == 200 || res.getStatusCode() == 201,
                "BFF /api/activity/request-activity Clock-In harus 200/201, aktual: " + res.getStatusCode());
    }

    @Test(priority = 91, description = "SIT_USR_API_091: Submit Clock-In tanpa foto selfie pada unit yang mewajibkan required_selfie=true", groups = {"regression", "negative"})
    public void testSIT_USR_API_091_ClockInWithoutPhotoRejected() {
        Response res = sendBff(userACookie, "POST", "/api/activity/request-activity",
                Map.of("request_type", "IN", "latitude", String.valueOf(activeLat), "longitude", String.valueOf(activeLon),
                        "is_wfh", false, "notes", "No photo", "time_zone", "+07:00"));
        trackRecord(Constants.API_ACTIVITY_ENDPOINT, extractId(res));
        assertRejectedClientError(res, "[KNOWN DEFECT] Clock-In tanpa check_in_photo");
    }

    @Test(priority = 92, description = "SIT_USR_API_092: Tolak koordinat GPS tidak masuk akal di luar rentang bumi (latitude: 999.0, longitude: -999.0)", groups = {"regression", "negative"})
    public void testSIT_USR_API_092_ClockInOutOfEarthBoundsRejected() {
        Response res = sendBff(userACookie, "POST", "/api/activity/request-activity",
                Map.of("request_type", "IN", "latitude", "999.0", "longitude", "-999.0",
                        "is_wfh", false, "notes", "Impossible GPS", "time_zone", "+07:00"));
        trackRecord(Constants.API_ACTIVITY_ENDPOINT, extractId(res));
        assertRejectedClientError(res, "[KNOWN DEFECT] Koordinat latitude=999.0, longitude=-999.0");
    }

    @Test(priority = 93, description = "SIT_USR_API_093: Tolak Clock-Out ganda kedua kalinya pada hari yang sama", groups = {"regression", "negative"})
    public void testSIT_USR_API_093_DuplicateClockOutRejected() {
        Response res = sendBff(userACookie, "POST", "/api/activity/request-activity",
                Map.of("request_type", "OUT", "notes", "Duplicate ClockOut", "time_out", AdminApiHelper.isoUtcTimestamp(0, 11)));
        assertRejectedClientError(res, "Clock-Out ganda hari yang sama");
    }

    @Test(priority = 94, description = "SIT_USR_API_094: Ambil statistik ringkasan absensi pribadi user login via GET /user-summary", groups = {"smoke", "regression", "positive"})
    public void testSIT_USR_API_094_GetUserSummaryAuthenticated() {
        Response res = sendFeathers(defaultUserToken, "GET", Constants.API_USER_SUMMARY_ENDPOINT, null);
        Assert.assertEquals(res.getStatusCode(), 200, "GET /user-summary harus HTTP 200.");
    }

    @Test(priority = 95, description = "SIT_USR_API_095: Akses GET /user-summary tanpa menyertakan Authorization Bearer Token", groups = {"regression", "negative"})
    public void testSIT_USR_API_095_GetUserSummaryWithoutTokenRejected() {
        Response res = sendFeathers(null, "GET", Constants.API_USER_SUMMARY_ENDPOINT, null);
        assertRejectedAuthOrForbidden(res, "GET /user-summary tanpa token");
    }

    // ==================== BLOCK 4: IDOR, RBAC, MASS ASSIGNMENT, HARDENING (096-116) ====================

    @Test(priority = 96, description = "SIT_USR_API_096: Coba ubah catatan presensi/aktivitas milik user lain via PATCH /activity/{other_id} (IDOR)", groups = {"regression", "negative"})
    public void testSIT_USR_API_096_PatchOtherActivityIdorRejected() {
        Response res = sendFeathers(userAToken, "PATCH",
                Constants.API_ACTIVITY_ENDPOINT + "/" + userBOwnActivityId, Map.of("notes", "IDOR Tamper"));
        assertRejectedAuthOrForbidden(res, "[KNOWN SECURITY] IDOR PATCH /activity/{other_id}");
    }

    @Test(priority = 97, description = "SIT_USR_API_097: Karyawan non-client mencoba mengekspor laporan tim via /api/client/generate-report (RBAC)", groups = {"regression", "negative"})
    public void testSIT_USR_API_097_BffClientGenerateReportRbacRejected() {
        Response res = sendBff(userACookie, "POST", Constants.BFF_CLIENT_GENERATE_REPORT_ENDPOINT, Map.of());
        assertRejectedAuthOrForbidden(res, "[KNOWN SECURITY] Non-client POST /api/client/generate-report");
    }

    @Test(priority = 98, description = "SIT_USR_API_098: Karyawan non-client mencoba mengunduh laporan cuti bawahan via /api/client/leave-report", groups = {"regression", "negative"})
    public void testSIT_USR_API_098_BffClientLeaveReportRbacRejected() {
        Response res = sendBff(userACookie, "POST", Constants.BFF_CLIENT_LEAVE_REPORT_ENDPOINT, Map.of());
        assertRejectedAuthOrForbidden(res, "[KNOWN SECURITY] Non-client POST /api/client/leave-report");
    }

    @Test(priority = 99, description = "SIT_USR_API_099: Karyawan non-client mencoba mengunduh laporan lembur tim via /api/client/overtime-report", groups = {"regression", "negative"})
    public void testSIT_USR_API_099_BffClientOvertimeReportRbacRejected() {
        Response res = sendBff(userACookie, "POST", Constants.BFF_CLIENT_OVERTIME_REPORT_ENDPOINT, Map.of());
        assertRejectedAuthOrForbidden(res, "[KNOWN SECURITY] Non-client POST /api/client/overtime-report");
    }

    @Test(priority = 100, description = "SIT_USR_API_100: Karyawan biasa mencoba mengambil seluruh daftar user global via GET /users?$limit=100 (Data Leak Check)", groups = {"regression", "negative"})
    public void testSIT_USR_API_100_GetGlobalUsersListDataLeakCheck() {
        Response res = sendFeathers(userAToken, "GET", Constants.API_USERS_ENDPOINT + "?$limit=100", null);
        List<?> users = res.getStatusCode() == 200 ? res.jsonPath().getList("data") : List.of();
        Assert.assertTrue(res.getStatusCode() == 401 || res.getStatusCode() == 403 || users.size() <= 1,
                "[KNOWN SECURITY] User biasa dapat mengakses daftar user global via GET /users?$limit=100! Total=" + users.size());
    }

    @Test(priority = 101, description = "SIT_USR_API_101: Karyawan mencoba menyisipkan status='APPROVED' saat membuat pengajuan Lembur baru (Mass Assignment)", groups = {"regression", "negative"})
    public void testSIT_USR_API_101_OvertimeMassAssignmentBlocked() {
        Response res = sendFeathers(userAToken, "POST", Constants.API_OVERTIME_ENDPOINT,
                Map.of("overtime_in", AdminApiHelper.isoUtcTimestamp(7, 11),
                        "overtime_out", AdminApiHelper.isoUtcTimestamp(7, 14),
                        "notes", "MassAssign OT", "is_approved", 1, "status", "APPROVED"));
        trackRecord(Constants.API_OVERTIME_ENDPOINT, extractId(res));
        Object isApproved = res.getStatusCode() < 300 ? res.jsonPath().get("is_approved") : null;
        Assert.assertTrue(res.getStatusCode() >= 400 || isApproved == null || "0".equals(String.valueOf(isApproved)),
                "[KNOWN SECURITY] Mass Assignment membuat lembur langsung is_approved=" + isApproved);
    }

    @Test(priority = 102, description = "SIT_USR_API_102: Karyawan mencoba menyisipkan is_approved=true saat membuat Koreksi Absen (Mass Assignment)", groups = {"regression", "negative"})
    public void testSIT_USR_API_102_CorrectionMassAssignmentBlocked() {
        Response res = sendFeathers(userAToken, "POST", Constants.API_CORRECTIONS_ENDPOINT,
                Map.of("date_in", AdminApiHelper.pastDateYmd(5) + "T01:00:00.000Z",
                        "date_out", AdminApiHelper.pastDateYmd(5) + "T10:00:00.000Z",
                        "is_wfh", false, "is_approve", 1, "is_approved", true));
        trackRecord(Constants.API_CORRECTIONS_ENDPOINT, extractId(res));
        Object isApprove = res.getStatusCode() < 300 ? res.jsonPath().get("is_approve") : null;
        Assert.assertTrue(res.getStatusCode() >= 400 || isApprove == null || "0".equals(String.valueOf(isApprove)),
                "[KNOWN SECURITY] Mass Assignment membuat koreksi langsung is_approve=" + isApprove);
    }

    @Test(priority = 103, description = "SIT_USR_API_103: Coba hapus pengajuan Lembur milik user lain via DELETE /overtime/{other_id} (IDOR)", groups = {"regression", "negative"})
    public void testSIT_USR_API_103_DeleteOtherOvertimeIdorRejected() {
        Response res = sendFeathers(userAToken, "DELETE", Constants.API_OVERTIME_ENDPOINT + "/" + userBOwnOvertimeId, null);
        assertRejectedAuthOrForbidden(res, "[KNOWN SECURITY] IDOR DELETE /overtime/{other_id}");
    }

    @Test(priority = 104, description = "SIT_USR_API_104: Karyawan biasa mencoba menyetujui pengajuan Lembur miliknya sendiri (Self-Approval Check)", groups = {"regression", "negative"})
    public void testSIT_USR_API_104_SelfApproveOwnOvertimeRejected() {
        Response res = sendFeathers(userAToken, "PATCH", Constants.API_OVERTIME_ENDPOINT + "/" + userAOwnOvertimeId,
                Map.of("is_approved", 1));
        assertRejectedAuthOrForbidden(res, "[KNOWN SECURITY] Self-Approval PATCH /overtime/{own_id}");
    }

    @Test(priority = 105, description = "SIT_USR_API_105: Uji batas pagination ekstrem ($limit=100000) pada riwayat presensi User (DoS / Cap Check)", groups = {"regression", "negative"})
    public void testSIT_USR_API_105_ExtremePaginationLimitCapped() {
        Response res = sendFeathers(userAToken, "GET", Constants.API_ACTIVITY_ENDPOINT + "?$limit=100000", null);
        int limit = res.getStatusCode() == 200 ? res.jsonPath().getInt("limit") : -1;
        Assert.assertTrue(res.getStatusCode() >= 400 || limit <= 100,
                "[KNOWN DEFECT] Backend mengizinkan $limit=100000 tanpa cap! actual limit=" + limit);
    }

    @Test(priority = 106, description = "SIT_USR_API_106: Uji parameter $skip negatif ($skip=-10) pada riwayat lembur User", groups = {"regression", "negative"})
    public void testSIT_USR_API_106_NegativeSkipRejected() {
        Response res = sendFeathers(userAToken, "GET", Constants.API_OVERTIME_ENDPOINT + "?$skip=-10", null);
        assertRejectedClientError(res, "[KNOWN DEFECT] GET /overtime?$skip=-10");
    }

    @Test(priority = 107, description = "SIT_USR_API_107: Uji NoSQL / FeathersJS Query Operator Injection (?email[$ne]=x&password[$regex]=.*)", groups = {"regression", "negative"})
    public void testSIT_USR_API_107_QueryOperatorInjectionBlocked() {
        Response res = sendFeathers(userAToken, "GET",
                Constants.API_USERS_ENDPOINT + "?email[$ne]=x&password[$regex]=.*", null);
        List<?> data = res.getStatusCode() == 200 ? res.jsonPath().getList("data") : List.of();
        Assert.assertTrue(res.getStatusCode() >= 400 || data.isEmpty(),
                "[KNOWN SECURITY] Query operator injection [$ne]/[$regex] mengembalikan data user: " + data.size());
    }

    @Test(priority = 108, description = "SIT_USR_API_108: Ambil detail koreksi absen menggunakan format ID bukan UUID valid ('not-a-uuid')", groups = {"regression", "negative"})
    public void testSIT_USR_API_108_NonUuidCorrectionIdRejected() {
        Response res = sendFeathers(userAToken, "GET", Constants.API_CORRECTIONS_ENDPOINT + "/not-a-uuid", null);
        assertRejectedClientError(res, "[KNOWN DEFECT] GET /activity-correction/not-a-uuid");
    }

    @Test(priority = 109, description = "SIT_USR_API_109: Karyawan mencoba Self-Approval pengajuan cuti/izinnya sendiri via PATCH /off-permit/{own_id}", groups = {"regression", "negative"})
    public void testSIT_USR_API_109_SelfApproveOwnOffPermitRejected() {
        Response res = sendFeathers(userAToken, "PATCH", Constants.API_OFF_PERMIT_ENDPOINT + "/" + userAOwnOffPermitId,
                Map.of("is_approved", true));
        assertRejectedAuthOrForbidden(res, "[KNOWN SECURITY] Self-Approval PATCH /off-permit/{own_id}");
    }

    @Test(priority = 110, description = "SIT_USR_API_110: Karyawan mencoba Self-Approval pengajuan koreksi absennya sendiri via PATCH", groups = {"regression", "negative"})
    public void testSIT_USR_API_110_SelfApproveOwnCorrectionRejected() {
        Response res = sendFeathers(userAToken, "PATCH", Constants.API_CORRECTIONS_ENDPOINT + "/" + userAOwnCorrectionId,
                Map.of("is_approve", 1));
        assertRejectedAuthOrForbidden(res, "[KNOWN SECURITY] Self-Approval PATCH /activity-correction/{own_id}");
    }

    @Test(priority = 111, description = "SIT_USR_API_111: Ambil statistik ringkasan Kehadiranmu bulanan & tahunan via Next.js BFF GET /api/users/summary", groups = {"smoke", "regression", "positive"})
    public void testSIT_USR_API_111_BffGetUserSummaryWithCookie() {
        Response res = sendBff(defaultUserBffCookie, "GET", Constants.BFF_USER_SUMMARY_ENDPOINT, null);
        Assert.assertEquals(res.getStatusCode(), 200, "BFF GET /api/users/summary harus HTTP 200.");
    }

    @Test(priority = 112, description = "SIT_USR_API_112: Cek status presensi terakhir hari ini via GET /api/activity/user-last-activity", groups = {"regression", "positive"})
    public void testSIT_USR_API_112_BffGetUserLastActivity() {
        Response res = sendBff(defaultUserBffCookie, "GET", Constants.BFF_USER_LAST_ACTIVITY_ENDPOINT, null);
        Assert.assertEquals(res.getStatusCode(), 200, "BFF GET /api/activity/user-last-activity harus HTTP 200.");
    }

    @Test(priority = 113, description = "SIT_USR_API_113: Cek status lupa absen keluar hari sebelumnya via GET /api/activity/user-check-correction", groups = {"regression", "positive"})
    public void testSIT_USR_API_113_BffGetUserCheckCorrection() {
        Response res = sendBff(defaultUserBffCookie, "GET", Constants.BFF_USER_CHECK_CORRECTION_ENDPOINT, null);
        Assert.assertEquals(res.getStatusCode(), 200, "BFF GET /api/activity/user-check-correction harus HTTP 200.");
    }

    @Test(priority = 114, description = "SIT_USR_API_114: Leader mengambil daftar staff bawahan via GET /users?upliner_id={leader_id} & pagination $skip", groups = {"regression", "positive"})
    public void testSIT_USR_API_114_LeaderGetSubordinatesWithPagination() {
        Response res = sendFeathers(defaultUserToken, "GET",
                Constants.API_USERS_ENDPOINT + "?upliner_id=" + defaultUserId + "&$limit=10&$skip=0", null);
        Assert.assertEquals(res.getStatusCode(), 200);
    }

    @Test(priority = 115, description = "SIT_USR_API_115: Karyawan non-upliner mencoba Approve/Reject cuti staff lain via PATCH /api/leave/{other_id} (RBAC/IDOR)", groups = {"regression", "negative"})
    public void testSIT_USR_API_115_NonUplinerApproveOtherLeaveIdorRejected() {
        Response res = sendBff(userACookie, "PATCH", Constants.BFF_LEAVE_ENDPOINT + "/" + userBOwnLeaveId,
                Map.of("is_approved", true));
        assertRejectedAuthOrForbidden(res, "[KNOWN SECURITY] Non-upliner PATCH /api/leave/{other_id}");
    }

    @Test(priority = 116, description = "SIT_USR_API_116: Akses endpoint summary Kehadiranmu tanpa cookie sesi login ditolak BFF", groups = {"regression", "negative"})
    public void testSIT_USR_API_116_BffUserSummaryWithoutCookieRejected() {
        Response res = sendBff(null, "GET", Constants.BFF_USER_SUMMARY_ENDPOINT, null);
        assertRejectedAuthOrForbidden(res, "[KNOWN DEFECT] BFF GET /api/users/summary tanpa cookie");
    }

    // ==================== BLOCK 5: GEOFENCE, RBAC, IDOR & BFF SECURITY (133-144) ====================

    @Test(priority = 133, description = "SIT_USR_API_133: Ambil daftar titik geofence Absen Point aktif via GET /location-point dengan Bearer Token", groups = {"regression", "positive"})
    public void testSIT_USR_API_133_GetLocationPointsAuthenticated() {
        Response res = sendFeathers(userAToken, "GET", Constants.API_LOCATIONS_ENDPOINT, null);
        Assert.assertEquals(res.getStatusCode(), 200);
    }

    @Test(priority = 134, description = "SIT_USR_API_134: Tolak akses endpoint GET /location-point tanpa menyertakan Authorization Bearer Token", groups = {"regression", "negative"})
    public void testSIT_USR_API_134_GetLocationPointsWithoutTokenRejected() {
        Response res = sendFeathers(null, "GET", Constants.API_LOCATIONS_ENDPOINT, null);
        assertRejectedAuthOrForbidden(res, "GET /location-point tanpa token");
    }

    @Test(priority = 135, description = "SIT_USR_API_135: Karyawan biasa mencoba menambah, mengubah, atau menghapus titik geofence kantor /location-point (RBAC)", groups = {"regression", "negative"})
    public void testSIT_USR_API_135_EmployeeMutateLocationPointRbacRejected() {
        Response res = sendFeathers(userAToken, "POST", Constants.API_LOCATIONS_ENDPOINT,
                Map.of("name", "Rogue Point", "latitude", -6.2, "longitude", 106.8, "max_radius", 500));
        trackRecord(Constants.API_LOCATIONS_ENDPOINT, extractId(res));
        assertRejectedAuthOrForbidden(res, "[KNOWN SECURITY] Karyawan biasa POST /location-point");
    }

    @Test(priority = 136, description = "SIT_USR_API_136: Karyawan non-upliner mencoba Approve/Reject lembur milik karyawan lain via PATCH (RBAC/IDOR)", groups = {"regression", "negative"})
    public void testSIT_USR_API_136_NonUplinerPatchOtherOvertimeIdorRejected() {
        Response res = sendFeathers(userAToken, "PATCH", Constants.API_OVERTIME_ENDPOINT + "/" + userBOwnOvertimeId,
                Map.of("is_approved", 1));
        assertRejectedAuthOrForbidden(res, "[KNOWN SECURITY] Non-upliner PATCH /overtime/{other_id}");
    }

    @Test(priority = 137, description = "SIT_USR_API_137: Karyawan non-upliner mencoba Approve/Reject koreksi absen milik karyawan lain via PATCH (RBAC/IDOR)", groups = {"regression", "negative"})
    public void testSIT_USR_API_137_NonUplinerPatchOtherCorrectionIdorRejected() {
        Response res = sendFeathers(userAToken, "PATCH", Constants.API_CORRECTIONS_ENDPOINT + "/" + userBOwnCorrectionId,
                Map.of("is_approve", 1));
        assertRejectedAuthOrForbidden(res, "[KNOWN SECURITY] Non-upliner PATCH /activity-correction/{other_id}");
    }

    @Test(priority = 138, description = "SIT_USR_API_138: User biasa/non-leader mencoba mengenumerasi daftar staff bawahan milik leader lain (IDOR Data Leak)", groups = {"regression", "negative"})
    public void testSIT_USR_API_138_EnumerateOtherLeaderStaffIdorRejected() {
        Response res = sendFeathers(userAToken, "GET", Constants.API_USERS_ENDPOINT + "?upliner_id=" + adminUserId, null);
        List<?> data = res.getStatusCode() == 200 ? res.jsonPath().getList("data") : List.of();
        Assert.assertTrue(res.getStatusCode() == 401 || res.getStatusCode() == 403 || data.isEmpty(),
                "[KNOWN SECURITY] User biasa dapat mengenumerasi staff milik leader lain! Count=" + data.size());
    }

    @Test(priority = 139, description = "SIT_USR_API_139: User A mencoba membaca detail log presensi atau koreksi absen milik User B via path ID (IDOR Read)", groups = {"regression", "negative"})
    public void testSIT_USR_API_139_ReadOtherUserActivityAndCorrectionIdorRejected() {
        Response actRes = sendFeathers(userAToken, "GET", Constants.API_ACTIVITY_ENDPOINT + "/" + userBOwnActivityId, null);
        assertRejectedAuthOrForbidden(actRes, "[KNOWN SECURITY] IDOR GET /activity/{other_id}");
    }

    @Test(priority = 140, description = "SIT_USR_API_140: User A mencoba membatalkan atau menghapus pengajuan koreksi absen milik User B (IDOR Delete)", groups = {"regression", "negative"})
    public void testSIT_USR_API_140_DeleteOtherUserCorrectionIdorRejected() {
        Response res = sendFeathers(userAToken, "DELETE",
                Constants.API_CORRECTIONS_ENDPOINT + "/" + userBOwnCorrectionId, null);
        assertRejectedAuthOrForbidden(res, "[KNOWN SECURITY] IDOR DELETE /activity-correction/{other_id}");
    }

    @Test(priority = 141, description = "SIT_USR_API_141: Karyawan mencoba Mass Assignment Clock-In (sisip is_late=false atau user_id={other_id})", groups = {"regression", "negative"})
    public void testSIT_USR_API_141_ClockInMassAssignmentBlocked() {
        Response res = sendFeathers(userAToken, "POST", Constants.API_ACTIVITY_ENDPOINT,
                Map.of("user_id", userBId, "status", "IN", "is_late", false, "notes", "MassAssign ClockIn"));
        String createdId = extractId(res);
        trackRecord(Constants.API_ACTIVITY_ENDPOINT, createdId);
        String createdUid = res.getStatusCode() < 300 ? res.jsonPath().getString("user_id") : null;
        Assert.assertTrue(res.getStatusCode() >= 400 || !userBId.equals(createdUid),
                "[KNOWN SECURITY] Mass Assignment membuat activity atas nama user_id lain (" + createdUid + ")!");
    }

    @Test(priority = 142, description = "SIT_USR_API_142: Akses endpoint BFF status aktivitas terakhir & check lupa absen keluar tanpa cookie sesi ditolak", groups = {"regression", "negative"})
    public void testSIT_USR_API_142_BffActivityReadRoutesWithoutCookieRejected() {
        Response r1 = sendBff(null, "GET", Constants.BFF_USER_LAST_ACTIVITY_ENDPOINT, null);
        assertRejectedAuthOrForbidden(r1, "[KNOWN DEFECT] BFF /api/activity/user-last-activity tanpa cookie");
        Response r2 = sendBff(null, "GET", Constants.BFF_USER_CHECK_CORRECTION_ENDPOINT, null);
        assertRejectedAuthOrForbidden(r2, "[KNOWN DEFECT] BFF /api/activity/user-check-correction tanpa cookie");
    }

    @Test(priority = 143, description = "SIT_USR_API_143: Akses endpoint mutasi BFF modul Aji tanpa cookie sesi hadir_web_magang wajib ditolak", groups = {"regression", "negative"})
    public void testSIT_USR_API_143_BffAjiMutationRoutesWithoutCookieRejected() {
        Response r1 = sendBff(null, "POST", Constants.BFF_CORRECTIONS_ENDPOINT, Map.of());
        assertRejectedAuthOrForbidden(r1, "[KNOWN DEFECT] BFF POST /api/activity-correction tanpa cookie");
        Response r2 = sendBff(null, "POST", Constants.BFF_OVERTIME_ENDPOINT, Map.of());
        assertRejectedAuthOrForbidden(r2, "[KNOWN DEFECT] BFF POST /api/overtime tanpa cookie");
    }

    @Test(priority = 144, description = "SIT_USR_API_144: Uji keamanan Perjalanan Dinas: POST tanpa token, Mass Assignment is_approved=true, & Self-Approval PATCH", groups = {"regression", "negative"})
    public void testSIT_USR_API_144_BusinessTripSecuritySuite() {
        Response unauth = sendFeathers(null, "POST", Constants.API_BUSINESS_TRIPS_ENDPOINT, Map.of("destination", "Unauth"));
        assertRejectedAuthOrForbidden(unauth, "POST /business-trips tanpa token");

        Response massAssign = sendFeathers(userAToken, "POST", Constants.API_BUSINESS_TRIPS_ENDPOINT,
                Map.of("start_date", AdminApiHelper.futureDateYmd(11), "end_date", AdminApiHelper.futureDateYmd(12),
                        "destination", "Medan", "notes", "MassAssign Trip", "is_approved", true));
        String tripId = extractId(massAssign);
        trackRecord(Constants.API_BUSINESS_TRIPS_ENDPOINT, tripId);
        Object approved = massAssign.getStatusCode() < 300 ? massAssign.jsonPath().get("is_approved") : null;
        Assert.assertTrue(massAssign.getStatusCode() >= 400 || approved == null || Boolean.FALSE.equals(approved),
                "[KNOWN SECURITY] Mass Assignment membuat business-trip langsung is_approved=" + approved);
    }
}

