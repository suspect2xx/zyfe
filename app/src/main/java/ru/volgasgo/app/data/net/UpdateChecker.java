package ru.volgasgo.app.data.net;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.FileProvider;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;
import ru.volgasgo.app.BuildConfig;

public class UpdateChecker {

    private static final Pattern SHA256_PATTERN = Pattern.compile("(?i)sha[-_ ]?256[^0-9a-f]{0,16}([0-9a-f]{64})");

    public static class ReleaseInfo {
        public final String tagName;
        public final String versionName;
        public final String body;
        public final String htmlUrl;
        @Nullable
        public final String apkDownloadUrl;
        public final long apkSize;
        @Nullable
        public final String expectedSha256;

        public ReleaseInfo(
                String tagName,
                String versionName,
                String body,
                String htmlUrl,
                @Nullable String apkDownloadUrl,
                long apkSize,
                @Nullable String expectedSha256
        ) {
            this.tagName = tagName;
            this.versionName = versionName;
            this.body = body;
            this.htmlUrl = htmlUrl;
            this.apkDownloadUrl = apkDownloadUrl;
            this.apkSize = apkSize;
            this.expectedSha256 = expectedSha256;
        }
    }

    public interface ProgressListener {
        void onProgress(float fraction);
    }

    private final OkHttpClient client;

    public UpdateChecker() {
        this.client = new OkHttpClient.Builder()
                .connectTimeout(12, TimeUnit.SECONDS)
                .readTimeout(60, TimeUnit.SECONDS)
                .followRedirects(true)
                .build();
    }

    @Nullable
    public ReleaseInfo checkForUpdate() {
        String repo = BuildConfig.GITHUB_REPO;
        try {
            JSONObject release = fetchJsonObject("https://api.github.com/repos/" + repo + "/releases/latest");
            if (release == null) {
                JSONArray list = fetchJsonArray("https://api.github.com/repos/" + repo + "/releases?per_page=1");
                if (list != null && list.length() > 0) {
                    release = list.optJSONObject(0);
                }
            }
            if (release == null) return null;

            String tag = release.optString("tag_name", "").trim();
            if (tag.isEmpty()) return null;
            String remoteVersion = normalizeVersion(tag);
            String currentVersion = normalizeVersion(BuildConfig.VERSION_NAME);
            if (!isNewer(remoteVersion, currentVersion)) {
                return null;
            }

            String apkUrl = null;
            long apkSize = 0L;
            String assetDigestSha256 = null;
            String shaFileUrl = null;
            JSONArray assets = release.optJSONArray("assets");
            if (assets != null) {
                for (int i = 0; i < assets.length(); i++) {
                    JSONObject asset = assets.optJSONObject(i);
                    if (asset == null) continue;
                    String name = asset.optString("name", "").toLowerCase();
                    if (name.endsWith(".apk") && apkUrl == null) {
                        apkUrl = asset.optString("browser_download_url", null);
                        apkSize = asset.optLong("size", 0L);
                        String digest = asset.optString("digest", "");
                        if (digest.toLowerCase().startsWith("sha256:") && digest.length() == 71) {
                            assetDigestSha256 = digest.substring(7).toLowerCase();
                        }
                    } else if (name.endsWith(".sha256") && shaFileUrl == null) {
                        shaFileUrl = asset.optString("browser_download_url", null);
                    }
                }
            }

            String bodyText = release.optString("body", "");
            String expectedSha = assetDigestSha256;
            if (expectedSha == null) {
                expectedSha = extractSha256(bodyText);
            }
            if (expectedSha == null && shaFileUrl != null) {
                expectedSha = fetchSha256File(shaFileUrl);
            }

            return new ReleaseInfo(
                    tag,
                    remoteVersion,
                    bodyText,
                    release.optString("html_url", "https://github.com/" + repo + "/releases"),
                    apkUrl,
                    apkSize,
                    expectedSha
            );
        } catch (Exception e) {
            return null;
        }
    }

    @NonNull
    public File downloadAndVerifyApk(
            @NonNull Context context,
            @NonNull ReleaseInfo release,
            @Nullable ProgressListener listener
    ) throws Exception {
        if (release.apkDownloadUrl == null || release.apkDownloadUrl.isEmpty()) {
            throw new IllegalStateException("APK не прикреплён к релизу " + release.tagName);
        }
        if (release.expectedSha256 == null || !release.expectedSha256.matches("(?i)[0-9a-f]{64}")) {
            throw new SecurityException("В релизе отсутствует SHA-256 хеш — установка заблокирована.");
        }

        File dir = new File(context.getExternalFilesDir(null), "updates");
        if (!dir.exists() && !dir.mkdirs()) {
            dir = new File(context.getCacheDir(), "updates");
            dir.mkdirs();
        }
        String safeName = "zyfe-" + release.tagName.replaceAll("[^a-zA-Z0-9._-]", "_") + ".apk";
        File outFile = new File(dir, safeName);

        Request request = new Request.Builder()
                .url(release.apkDownloadUrl)
                .header("Accept", "application/octet-stream")
                .header("User-Agent", "zyfe-android/" + BuildConfig.VERSION_NAME)
                .build();

        MessageDigest sha256 = MessageDigest.getInstance("SHA-256");

        try (Response response = client.newCall(request).execute()) {
            if (!response.isSuccessful() || response.body() == null) {
                throw new IllegalStateException("Ошибка загрузки HTTP " + response.code());
            }
            ResponseBody body = response.body();
            long total = body.contentLength();
            long readTotal = 0L;
            byte[] buffer = new byte[16 * 1024];

            try (InputStream in = body.byteStream(); FileOutputStream out = new FileOutputStream(outFile)) {
                int len;
                while ((len = in.read(buffer)) != -1) {
                    sha256.update(buffer, 0, len);
                    out.write(buffer, 0, len);
                    readTotal += len;
                    if (listener != null && total > 0) {
                        listener.onProgress((float) readTotal / (float) total);
                    }
                }
                out.flush();
            }
        } catch (Exception e) {
            safeDelete(outFile);
            throw e;
        }

        byte[] actualBytes = sha256.digest();
        byte[] expectedBytes = hexToBytes(release.expectedSha256);
        if (!MessageDigest.isEqual(actualBytes, expectedBytes)) {
            safeDelete(outFile);
            throw new SecurityException("SHA-256 скачанного файла не совпал! Обновление удалено.");
        }

        if (!verifySigningCertMatch(context, outFile)) {
            safeDelete(outFile);
            throw new SecurityException("Подпись APK не совпадает с установленным zyfe! Установка заблокирована.");
        }

        return outFile;
    }

    public static boolean verifySigningCertMatch(@NonNull Context context, @NonNull File apkFile) {
        try {
            PackageManager pm = context.getPackageManager();
            int flags = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P
                    ? PackageManager.GET_SIGNING_CERTIFICATES
                    : PackageManager.GET_SIGNATURES;

            PackageInfo installed = pm.getPackageInfo(context.getPackageName(), flags);
            PackageInfo downloaded = pm.getPackageArchiveInfo(apkFile.getAbsolutePath(), flags);
            if (downloaded == null) return false;

            String installedDigest = getPrimarySignerSha256(installed);
            String downloadedDigest = getPrimarySignerSha256(downloaded);
            if (installedDigest == null || downloadedDigest == null) return false;

            return MessageDigest.isEqual(
                    installedDigest.getBytes(StandardCharsets.UTF_8),
                    downloadedDigest.getBytes(StandardCharsets.UTF_8)
            );
        } catch (Exception e) {
            return false;
        }
    }

    @Nullable
    private static String getPrimarySignerSha256(@NonNull PackageInfo info) {
        try {
            Signature sig = null;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                if (info.signingInfo != null) {
                    Signature[] signers = info.signingInfo.hasMultipleSigners()
                            ? info.signingInfo.getApkContentsSigners()
                            : info.signingInfo.getSigningCertificateHistory();
                    if (signers != null && signers.length > 0) sig = signers[0];
                }
            } else if (info.signatures != null && info.signatures.length > 0) {
                sig = info.signatures[0];
            }
            if (sig == null) return null;
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return bytesToHex(md.digest(sig.toByteArray()));
        } catch (Exception e) {
            return null;
        }
    }

    public static void installApk(@NonNull Context context, @NonNull File apkFile) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                !context.getPackageManager().canRequestPackageInstalls()) {
            Intent permIntent = new Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:" + context.getPackageName())
            );
            permIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(permIntent);
            return;
        }
        Uri uri = FileProvider.getUriForFile(
                context,
                context.getPackageName() + ".fileprovider",
                apkFile
        );
        Intent intent = new Intent(Intent.ACTION_VIEW);
        intent.setDataAndType(uri, "application/vnd.android.package-archive");
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
        context.startActivity(intent);
    }

    @Nullable
    private String fetchSha256File(@NonNull String url) {
        try {
            Request req = new Request.Builder()
                    .url(url)
                    .header("User-Agent", "zyfe-android/" + BuildConfig.VERSION_NAME)
                    .build();
            try (Response res = client.newCall(req).execute()) {
                if (!res.isSuccessful() || res.body() == null) return null;
                String text = res.body().string().trim();
                Matcher m = Pattern.compile("(?i)([0-9a-f]{64})").matcher(text);
                return m.find() ? m.group(1).toLowerCase() : null;
            }
        } catch (Exception e) {
            return null;
        }
    }

    @Nullable
    private static String extractSha256(@Nullable String text) {
        if (text == null || text.isEmpty()) return null;
        Matcher m = SHA256_PATTERN.matcher(text);
        return m.find() ? m.group(1).toLowerCase() : null;
    }

    @Nullable
    private JSONObject fetchJsonObject(@NonNull String url) {
        try {
            Request req = new Request.Builder()
                    .url(url)
                    .header("Accept", "application/vnd.github+json")
                    .header("User-Agent", "zyfe-android/" + BuildConfig.VERSION_NAME)
                    .build();
            try (Response res = client.newCall(req).execute()) {
                if (!res.isSuccessful() || res.body() == null) return null;
                return new JSONObject(res.body().string());
            }
        } catch (Exception e) {
            return null;
        }
    }

    @Nullable
    private JSONArray fetchJsonArray(@NonNull String url) {
        try {
            Request req = new Request.Builder()
                    .url(url)
                    .header("Accept", "application/vnd.github+json")
                    .header("User-Agent", "zyfe-android/" + BuildConfig.VERSION_NAME)
                    .build();
            try (Response res = client.newCall(req).execute()) {
                if (!res.isSuccessful() || res.body() == null) return null;
                return new JSONArray(res.body().string());
            }
        } catch (Exception e) {
            return null;
        }
    }

    private static void safeDelete(@NonNull File file) {
        if (file.exists()) {
            //noinspection ResultOfMethodCallIgnored
            file.delete();
        }
    }

    private static byte[] hexToBytes(@NonNull String hex) {
        int len = hex.length();
        byte[] data = new byte[len / 2];
        for (int i = 0; i < len; i += 2) {
            data[i / 2] = (byte) ((Character.digit(hex.charAt(i), 16) << 4)
                    + Character.digit(hex.charAt(i + 1), 16));
        }
        return data;
    }

    private static String bytesToHex(@NonNull byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(String.format("%02x", b & 0xff));
        }
        return sb.toString();
    }

    private static String normalizeVersion(@NonNull String raw) {
        String s = raw.trim();
        if (s.startsWith("v") || s.startsWith("V")) {
            s = s.substring(1);
        }
        return s;
    }

    private static boolean isNewer(@NonNull String remote, @NonNull String current) {
        if (remote.equalsIgnoreCase(current)) return false;
        String[] rParts = remote.split("[.\\-]");
        String[] cParts = current.split("[.\\-]");
        int max = Math.max(rParts.length, cParts.length);
        for (int i = 0; i < max; i++) {
            String rp = i < rParts.length ? rParts[i] : "0";
            String cp = i < cParts.length ? cParts[i] : "0";
            Integer rn = tryParseInt(rp);
            Integer cn = tryParseInt(cp);
            if (rn != null && cn != null) {
                if (rn > cn) return true;
                if (rn < cn) return false;
            } else {
                int cmp = rp.compareToIgnoreCase(cp);
                if (cmp > 0) return true;
                if (cmp < 0) return false;
            }
        }
        return false;
    }

    @Nullable
    private static Integer tryParseInt(@NonNull String s) {
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
