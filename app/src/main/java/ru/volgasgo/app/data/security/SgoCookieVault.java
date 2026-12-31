package ru.volgasgo.app.data.security;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import android.webkit.CookieManager;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

import okhttp3.Cookie;
import okhttp3.CookieJar;
import okhttp3.HttpUrl;

public class SgoCookieVault implements CookieJar {

    private static final String PREFS_NAME = "volgasgo_vault";
    private static final String KEY_ALIAS = "volgasgo_aes_key";
    private static final String KEYSTORE_PROVIDER = "AndroidKeyStore";
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int GCM_TAG_BITS = 128;

    private static final String PREF_COOKIES_PREFIX = "ck_";
    private static final String PREF_AT_TOKEN = "sgo_at_token";
    private static final String PREF_LAST_SYNC = "sgo_last_sync";
    private static final String PREF_STUDENT_NAME = "sgo_student_name";
    private static final String PREF_STUDENT_ID = "sgo_student_id";
    private static final String PREF_SCHOOL_NAME = "sgo_school_name";
    private static final String PREF_CLASS_YEAR_ID = "sgo_year_id";
    private static final String PREF_DIARY_CACHE = "sgo_diary_cache";
    private static final String PREF_ANNOUNCEMENTS_CACHE = "sgo_announcements_cache";
    private static final String PREF_BASE_URL = "sgo_base_url";
    private static final String PREF_KEEP_ALIVE_ENABLED = "sgo_keep_alive_enabled";
    private static final String PREF_KEEP_ALIVE_MINUTES = "sgo_keep_alive_minutes";
    private static final String PREF_DARK_THEME = "sgo_dark_theme_mode";

    public static final String DEFAULT_BASE_URL = "https://sgo.volganet.ru";

    private static final String[] TRACKED_DOMAINS = new String[]{
            "https://sgo.volganet.ru",
            "https://esia.gosuslugi.ru",
            "https://login.gosuslugi.ru"
    };

    private final SharedPreferences prefs;

    public SgoCookieVault(@NonNull Context context) {
        this.prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    private SecretKey getOrCreateKey() throws Exception {
        KeyStore keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER);
        keyStore.load(null);
        KeyStore.Entry entry = keyStore.getEntry(KEY_ALIAS, null);
        if (entry instanceof KeyStore.SecretKeyEntry) {
            return ((KeyStore.SecretKeyEntry) entry).getSecretKey();
        }
        KeyGenerator generator = KeyGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_AES,
                KEYSTORE_PROVIDER
        );
        KeyGenParameterSpec spec = new KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT
        )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build();
        generator.init(spec);
        return generator.generateKey();
    }

    @Nullable
    private String encrypt(@Nullable String plaintext) {
        if (plaintext == null || plaintext.isEmpty()) {
            return null;
        }
        try {
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey());
            byte[] iv = cipher.getIV();
            byte[] encrypted = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
            byte[] combined = new byte[1 + iv.length + encrypted.length];
            combined[0] = (byte) iv.length;
            System.arraycopy(iv, 0, combined, 1, iv.length);
            System.arraycopy(encrypted, 0, combined, 1 + iv.length, encrypted.length);
            return Base64.encodeToString(combined, Base64.NO_WRAP);
        } catch (Exception e) {
            return null;
        }
    }

    @Nullable
    private String decrypt(@Nullable String encoded) {
        if (encoded == null || encoded.isEmpty()) {
            return null;
        }
        try {
            byte[] combined = Base64.decode(encoded, Base64.NO_WRAP);
            int ivLen = combined[0] & 0xFF;
            if (ivLen <= 0 || combined.length <= 1 + ivLen) {
                return null;
            }
            byte[] iv = new byte[ivLen];
            byte[] encrypted = new byte[combined.length - 1 - ivLen];
            System.arraycopy(combined, 1, iv, 0, ivLen);
            System.arraycopy(combined, 1 + ivLen, encrypted, 0, encrypted.length);
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), new GCMParameterSpec(GCM_TAG_BITS, iv));
            return new String(cipher.doFinal(encrypted), StandardCharsets.UTF_8);
        } catch (Exception e) {
            return null;
        }
    }

    public void saveEncryptedString(@NonNull String key, @Nullable String value) {
        if (value == null || value.isEmpty()) {
            prefs.edit().remove(key).apply();
            return;
        }
        String enc = encrypt(value);
        if (enc != null) {
            prefs.edit().putString(key, enc).apply();
        }
    }

    @Nullable
    public String readEncryptedString(@NonNull String key) {
        return decrypt(prefs.getString(key, null));
    }

    public void syncFromWebView() {
        CookieManager manager = CookieManager.getInstance();
        manager.flush();
        for (String origin : TRACKED_DOMAINS) {
            String header = manager.getCookie(origin);
            if (header != null && !header.isEmpty()) {
                HttpUrl url = HttpUrl.parse(origin);
                if (url != null) {
                    saveEncryptedString(PREF_COOKIES_PREFIX + url.host(), header);
                }
            }
        }
    }

    public void restoreIntoWebView() {
        CookieManager manager = CookieManager.getInstance();
        manager.setAcceptCookie(true);
        for (String origin : TRACKED_DOMAINS) {
            HttpUrl url = HttpUrl.parse(origin);
            if (url == null) continue;
            String header = readEncryptedString(PREF_COOKIES_PREFIX + url.host());
            if (header == null || header.isEmpty()) continue;
            String[] parts = header.split(";");
            for (String part : parts) {
                String trimmed = part.trim();
                if (!trimmed.isEmpty()) {
                    manager.setCookie(origin, trimmed + "; Path=/; Secure");
                }
            }
        }
        manager.flush();
    }

    @Nullable
    public String getCookieHeader(@NonNull String host) {
        String stored = readEncryptedString(PREF_COOKIES_PREFIX + host);
        if (stored != null && !stored.isEmpty()) {
            return stored;
        }
        CookieManager manager = CookieManager.getInstance();
        return manager.getCookie("https://" + host);
    }

    @Override
    public void saveFromResponse(@NonNull HttpUrl url, @NonNull List<Cookie> cookies) {
        if (cookies.isEmpty()) return;
        Map<String, String> merged = new LinkedHashMap<>();
        String existing = readEncryptedString(PREF_COOKIES_PREFIX + url.host());
        if (existing != null && !existing.isEmpty()) {
            for (String pair : existing.split(";")) {
                int eq = pair.indexOf('=');
                if (eq > 0) {
                    merged.put(pair.substring(0, eq).trim(), pair.substring(eq + 1).trim());
                }
            }
        }
        CookieManager manager = CookieManager.getInstance();
        for (Cookie cookie : cookies) {
            merged.put(cookie.name(), cookie.value());
            manager.setCookie("https://" + url.host(), cookie.toString());
        }
        manager.flush();
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> entry : merged.entrySet()) {
            if (sb.length() > 0) sb.append("; ");
            sb.append(entry.getKey()).append('=').append(entry.getValue());
        }
        saveEncryptedString(PREF_COOKIES_PREFIX + url.host(), sb.toString());
    }

    @NonNull
    @Override
    public List<Cookie> loadForRequest(@NonNull HttpUrl url) {
        String header = getCookieHeader(url.host());
        if (header == null || header.isEmpty()) {
            return Collections.emptyList();
        }
        List<Cookie> result = new ArrayList<>();
        for (String pair : header.split(";")) {
            String trimmed = pair.trim();
            if (trimmed.isEmpty()) continue;
            Cookie parsed = Cookie.parse(url, trimmed);
            if (parsed != null) {
                result.add(parsed);
            }
        }
        return result;
    }

    public boolean hasSession() {
        String token = getAtToken();
        String cookies = getCookieHeader("sgo.volganet.ru");
        return (token != null && !token.isEmpty()) || (cookies != null && !cookies.isEmpty());
    }

    public void saveAtToken(@Nullable String token) {
        saveEncryptedString(PREF_AT_TOKEN, token);
    }

    @Nullable
    public String getAtToken() {
        return readEncryptedString(PREF_AT_TOKEN);
    }

    public void setLastSyncMillis(long millis) {
        prefs.edit().putLong(PREF_LAST_SYNC, millis).apply();
    }

    public long getLastSyncMillis() {
        return prefs.getLong(PREF_LAST_SYNC, 0L);
    }

    public void saveProfileInfo(
            @Nullable String studentName,
            int studentId,
            @Nullable String schoolName,
            int yearId
    ) {
        prefs.edit()
                .putString(PREF_STUDENT_NAME, studentName == null ? "" : studentName)
                .putInt(PREF_STUDENT_ID, studentId)
                .putString(PREF_SCHOOL_NAME, schoolName == null ? "" : schoolName)
                .putInt(PREF_CLASS_YEAR_ID, yearId)
                .apply();
    }

    @NonNull
    public String getStudentName() {
        return prefs.getString(PREF_STUDENT_NAME, "");
    }

    public int getStudentId() {
        return prefs.getInt(PREF_STUDENT_ID, 0);
    }

    @NonNull
    public String getSchoolName() {
        return prefs.getString(PREF_SCHOOL_NAME, "");
    }

    public int getYearId() {
        return prefs.getInt(PREF_CLASS_YEAR_ID, 0);
    }

    public void saveDiaryCache(@Nullable String json) {
        saveEncryptedString(PREF_DIARY_CACHE, json);
    }

    @Nullable
    public String readDiaryCache() {
        return readEncryptedString(PREF_DIARY_CACHE);
    }

    public void saveAnnouncementsCache(@Nullable String json) {
        saveEncryptedString(PREF_ANNOUNCEMENTS_CACHE, json);
    }

    @Nullable
    public String readAnnouncementsCache() {
        return readEncryptedString(PREF_ANNOUNCEMENTS_CACHE);
    }

    @NonNull
    public String getBaseUrl() {
        String value = prefs.getString(PREF_BASE_URL, DEFAULT_BASE_URL);
        if (value == null || value.isBlank()) return DEFAULT_BASE_URL;
        return value.endsWith("/") ? value.substring(0, value.length() - 1) : value;
    }

    public void setBaseUrl(@NonNull String url) {
        String trimmed = url.trim();
        if (trimmed.isEmpty()) trimmed = DEFAULT_BASE_URL;
        if (trimmed.endsWith("/")) trimmed = trimmed.substring(0, trimmed.length() - 1);
        prefs.edit().putString(PREF_BASE_URL, trimmed).apply();
    }

    public boolean isKeepAliveEnabled() {
        return prefs.getBoolean(PREF_KEEP_ALIVE_ENABLED, true);
    }

    public void setKeepAliveEnabled(boolean enabled) {
        prefs.edit().putBoolean(PREF_KEEP_ALIVE_ENABLED, enabled).apply();
    }

    public int getKeepAliveMinutes() {
        return Math.max(15, prefs.getInt(PREF_KEEP_ALIVE_MINUTES, 30));
    }

    public void setKeepAliveMinutes(int minutes) {
        prefs.edit().putInt(PREF_KEEP_ALIVE_MINUTES, Math.max(15, minutes)).apply();
    }

    @NonNull
    public String getThemeMode() {
        return prefs.getString(PREF_DARK_THEME, "system");
    }

    public void setThemeMode(@NonNull String mode) {
        prefs.edit().putString(PREF_DARK_THEME, mode).apply();
    }

    public void clearSession() {
        SharedPreferences.Editor editor = prefs.edit();
        for (String key : prefs.getAll().keySet()) {
            if (key.startsWith(PREF_COOKIES_PREFIX)) {
                editor.remove(key);
            }
        }
        editor.remove(PREF_AT_TOKEN)
                .remove(PREF_LAST_SYNC)
                .remove(PREF_STUDENT_NAME)
                .remove(PREF_STUDENT_ID)
                .remove(PREF_SCHOOL_NAME)
                .remove(PREF_CLASS_YEAR_ID)
                .remove(PREF_DIARY_CACHE)
                .remove(PREF_ANNOUNCEMENTS_CACHE)
                .apply();
        CookieManager.getInstance().removeAllCookies(null);
        CookieManager.getInstance().flush();
    }
}
