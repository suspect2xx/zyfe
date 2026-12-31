package ru.volgasgo.app.data.net;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import okhttp3.FormBody;
import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;
import ru.volgasgo.app.data.security.SgoCookieVault;

public class SgoApiClient {

    public static class SchoolItem {
        public final int id;
        public final String name;
        public final int cityId;
        public final int provinceId;
        public final int regionId;
        public final int countryId;

        public SchoolItem(int id, String name, int cityId, int provinceId, int regionId, int countryId) {
            this.id = id;
            this.name = name;
            this.cityId = cityId;
            this.provinceId = provinceId;
            this.regionId = regionId;
            this.countryId = countryId;
        }
    }

    public static class ApiException extends IOException {
        public final int code;
        public final boolean authExpired;

        public ApiException(int code, String message) {
            super(message);
            this.code = code;
            this.authExpired = (code == 401 || code == 403);
        }
    }

    private final SgoCookieVault vault;
    private final OkHttpClient client;

    public SgoApiClient(@NonNull SgoCookieVault vault) {
        this.vault = vault;
        this.client = new OkHttpClient.Builder()
                .cookieJar(vault)
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .writeTimeout(15, TimeUnit.SECONDS)
                .followRedirects(true)
                .build();
    }

    @NonNull
    private Request.Builder baseRequest(@NonNull String url) {
        String base = vault.getBaseUrl();
        Request.Builder builder = new Request.Builder()
                .url(url)
                .header("Accept", "application/json, text/plain, */*")
                .header("X-Requested-With", "XMLHttpRequest")
                .header("Referer", base + "/angular/school/studentdiary/")
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36");
        String atToken = vault.getAtToken();
        if (atToken != null && !atToken.isEmpty()) {
            builder.header("at", atToken);
        }
        return builder;
    }

    @NonNull
    private String executeGet(@NonNull String url) throws IOException {
        Request request = baseRequest(url).get().build();
        try (Response response = client.newCall(request).execute()) {
            int code = response.code();
            if (code == 401 || code == 403) {
                throw new ApiException(code, "Сессия истекла (HTTP " + code + ")");
            }
            if (!response.isSuccessful()) {
                throw new ApiException(code, "Ошибка сервера HTTP " + code);
            }
            String newAt = response.header("at");
            if (newAt != null && !newAt.isEmpty()) {
                vault.saveAtToken(newAt);
            }
            ResponseBody body = response.body();
            if (body == null) {
                throw new ApiException(code, "Пустой ответ от сервера");
            }
            String text = body.string();
            if (text.trim().startsWith("<!DOCTYPE") || text.trim().startsWith("<html")) {
                throw new ApiException(401, "Требуется повторный вход через Госуслуги");
            }
            return text;
        }
    }

    public boolean pingSession() {
        try {
            String url = vault.getBaseUrl() + "/webapi/context";
            String raw = executeGet(url);
            JSONObject obj = new JSONObject(raw);
            int yearId = obj.optInt("schoolYearId", vault.getYearId());
            JSONObject school = obj.optJSONObject("school");
            String schoolName = school != null ? school.optString("name", vault.getSchoolName()) : vault.getSchoolName();
            String studentName = vault.getStudentName();
            int studentId = vault.getStudentId();

            JSONArray users = obj.optJSONArray("students");
            if (users != null && users.length() > 0) {
                JSONObject first = users.getJSONObject(0);
                studentId = first.optInt("studentId", studentId);
                studentName = first.optString("nickName", studentName);
            }
            vault.saveProfileInfo(studentName, studentId, schoolName, yearId);
            vault.setLastSyncMillis(System.currentTimeMillis());
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    @NonNull
    public JSONObject fetchDiaryInit() throws Exception {
        String url = vault.getBaseUrl() + "/webapi/student/diary/init";
        JSONObject obj = new JSONObject(executeGet(url));
        JSONArray students = obj.optJSONArray("students");
        if (students != null && students.length() > 0) {
            int currentId = obj.optInt("currentStudentId", 0);
            JSONObject chosen = students.getJSONObject(0);
            for (int i = 0; i < students.length(); i++) {
                JSONObject s = students.getJSONObject(i);
                if (s.optInt("studentId", -1) == currentId) {
                    chosen = s;
                    break;
                }
            }
            vault.saveProfileInfo(
                    chosen.optString("nickName", vault.getStudentName()),
                    chosen.optInt("studentId", vault.getStudentId()),
                    vault.getSchoolName(),
                    vault.getYearId()
            );
        }
        return obj;
    }

    @NonNull
    public String fetchDiary(
            int studentId,
            int yearId,
            @NonNull String weekStart,
            @NonNull String weekEnd
    ) throws Exception {
        return fetchDiary(studentId, yearId, weekStart, weekEnd, true);
    }

    @NonNull
    public String fetchDiary(
            int studentId,
            int yearId,
            @NonNull String weekStart,
            @NonNull String weekEnd,
            boolean saveToCache
    ) throws Exception {
        HttpUrl parsed = HttpUrl.parse(vault.getBaseUrl() + "/webapi/student/diary");
        if (parsed == null) {
            throw new IOException("Некорректный URL СГО");
        }
        HttpUrl.Builder urlBuilder = parsed.newBuilder()
                .addQueryParameter("studentId", String.valueOf(studentId))
                .addQueryParameter("vers", "0")
                .addQueryParameter("weekStart", weekStart)
                .addQueryParameter("weekEnd", weekEnd);
        if (yearId > 0) {
            urlBuilder.addQueryParameter("yearId", String.valueOf(yearId));
        }
        String raw = executeGet(urlBuilder.build().toString());
        if (saveToCache) {
            vault.saveDiaryCache(raw);
            vault.setLastSyncMillis(System.currentTimeMillis());
        }
        return raw;
    }

    @NonNull
    public String fetchAnnouncements(@Nullable Integer take) throws Exception {
        int limit = (take == null || take <= 0) ? 20 : take;
        HttpUrl parsed = HttpUrl.parse(vault.getBaseUrl() + "/webapi/announcements");
        if (parsed == null) {
            throw new IOException("Некорректный URL СГО");
        }
        HttpUrl url = parsed.newBuilder()
                .addQueryParameter("take", String.valueOf(limit))
                .build();
        String raw = executeGet(url.toString());
        vault.saveAnnouncementsCache(raw);
        return raw;
    }

    @NonNull
    public List<SchoolItem> searchSchools(@NonNull String query) throws Exception {
        HttpUrl parsed = HttpUrl.parse(vault.getBaseUrl() + "/webapi/schools/search");
        if (parsed == null) {
            throw new IOException("Некорректный URL СГО");
        }
        HttpUrl url = parsed.newBuilder()
                .addQueryParameter("name", query.trim())
                .build();
        Request request = new Request.Builder()
                .url(url)
                .header("Accept", "application/json, text/plain, */*")
                .header("X-Requested-With", "XMLHttpRequest")
                .header("Referer", vault.getBaseUrl() + "/")
                .get()
                .build();
        try (Response response = client.newCall(request).execute()) {
            if (!response.isSuccessful() || response.body() == null) {
                throw new ApiException(response.code(), "Не удалось найти школу (HTTP " + response.code() + ")");
            }
            JSONArray arr = new JSONArray(response.body().string());
            List<SchoolItem> result = new ArrayList<>();
            for (int i = 0; i < Math.min(arr.length(), 15); i++) {
                JSONObject o = arr.getJSONObject(i);
                result.add(new SchoolItem(
                        o.optInt("id", 0),
                        o.optString("name", o.optString("shortName", "Школа #" + o.optInt("id", 0))),
                        o.optInt("cityId", 0),
                        o.optInt("provinceId", 0),
                        o.optInt("regionId", 0),
                        o.optInt("countryId", 2)
                ));
            }
            return result;
        }
    }

    public void loginWithCredentials(
            @NonNull SchoolItem school,
            @NonNull String login,
            @NonNull String password
    ) throws Exception {
        String base = vault.getBaseUrl();
        RequestBody emptyBody = RequestBody.create(new byte[0], null);
        Request getDataReq = new Request.Builder()
                .url(base + "/webapi/auth/getdata")
                .header("Accept", "application/json, text/plain, */*")
                .header("X-Requested-With", "XMLHttpRequest")
                .header("Referer", base + "/")
                .post(emptyBody)
                .build();

        String lt;
        String ver;
        String salt;
        try (Response res = client.newCall(getDataReq).execute()) {
            if (!res.isSuccessful() || res.body() == null) {
                throw new ApiException(res.code(), "Ошибка подготовки входа (HTTP " + res.code() + ")");
            }
            JSONObject obj = new JSONObject(res.body().string());
            lt = obj.optString("lt", "");
            ver = obj.optString("ver", "");
            salt = obj.optString("salt", "");
        }

        if (lt.isEmpty() || salt.isEmpty()) {
            throw new IOException("Сервер СГО не вернул salt/lt");
        }

        String pwHash = md5Hex(password);
        String pw2 = md5Hex(salt + pwHash);
        int pwLen = Math.min(password.length(), pw2.length());
        String pw = pw2.substring(0, pwLen);

        FormBody form = new FormBody.Builder()
                .add("loginType", "1")
                .add("cid", String.valueOf(school.countryId))
                .add("sid", String.valueOf(school.regionId))
                .add("pid", String.valueOf(school.provinceId))
                .add("cn", String.valueOf(school.cityId))
                .add("sft", "2")
                .add("scid", String.valueOf(school.id))
                .add("UN", login.trim())
                .add("PW", pw)
                .add("lt", lt)
                .add("pw2", pw2)
                .add("ver", ver)
                .build();

        Request loginReq = new Request.Builder()
                .url(base + "/webapi/login")
                .header("Accept", "application/json, text/plain, */*")
                .header("X-Requested-With", "XMLHttpRequest")
                .header("Origin", base)
                .header("Referer", base + "/")
                .post(form)
                .build();

        try (Response res = client.newCall(loginReq).execute()) {
            String body = res.body() != null ? res.body().string() : "";
            if (!res.isSuccessful()) {
                String msg = "Неверный логин, пароль или школа";
                try {
                    JSONObject err = new JSONObject(body);
                    String srv = err.optString("message", "");
                    if (!srv.isEmpty()) msg = srv;
                } catch (Exception ignored) {}
                throw new ApiException(res.code(), msg);
            }
            JSONObject obj = new JSONObject(body);
            String at = obj.optString("at", "");
            if (at.isEmpty()) {
                String msg = obj.optString("message", "Не удалось получить токен входа");
                throw new ApiException(401, msg);
            }
            vault.saveAtToken(at);
            vault.syncFromWebView();
            vault.restoreIntoWebView();
            vault.saveProfileInfo(
                    obj.optJSONObject("accountInfo") != null
                            ? obj.optJSONObject("accountInfo").optJSONObject("user") != null
                            ? obj.optJSONObject("accountInfo").optJSONObject("user").optString("name", login)
                            : login
                            : login,
                    vault.getStudentId(),
                    school.name,
                    vault.getYearId()
            );
            vault.setLastSyncMillis(System.currentTimeMillis());
        }
    }

    @NonNull
    private static String md5Hex(@NonNull String input) throws Exception {
        MessageDigest md = MessageDigest.getInstance("MD5");
        byte[] digest = md.digest(input.getBytes(StandardCharsets.UTF_8));
        StringBuilder sb = new StringBuilder(digest.length * 2);
        for (byte b : digest) {
            sb.append(String.format("%02x", b & 0xff));
        }
        return sb.toString();
    }
}
