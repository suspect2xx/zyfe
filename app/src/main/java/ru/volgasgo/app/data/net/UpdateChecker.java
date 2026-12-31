package ru.volgasgo.app.data.net;

import android.content.Context;
import android.content.Intent;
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
import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;
import ru.volgasgo.app.BuildConfig;

public class UpdateChecker {

    public static class ReleaseInfo {
        public final String tagName;
        public final String versionName;
        public final String body;
        public final String htmlUrl;
        @Nullable
        public final String apkDownloadUrl;
        public final long apkSize;

        public ReleaseInfo(
                String tagName,
                String versionName,
                String body,
                String htmlUrl,
                @Nullable String apkDownloadUrl,
                long apkSize
        ) {
            this.tagName = tagName;
            this.versionName = versionName;
            this.body = body;
            this.htmlUrl = htmlUrl;
            this.apkDownloadUrl = apkDownloadUrl;
            this.apkSize = apkSize;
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
            JSONArray assets = release.optJSONArray("assets");
            if (assets != null) {
                for (int i = 0; i < assets.length(); i++) {
                    JSONObject asset = assets.optJSONObject(i);
                    if (asset == null) continue;
                    String name = asset.optString("name", "").toLowerCase();
                    if (name.endsWith(".apk")) {
                        apkUrl = asset.optString("browser_download_url", null);
                        apkSize = asset.optLong("size", 0L);
                        break;
                    }
                }
            }

            return new ReleaseInfo(
                    tag,
                    remoteVersion,
                    release.optString("body", ""),
                    release.optString("html_url", "https://github.com/" + repo + "/releases"),
                    apkUrl,
                    apkSize
            );
        } catch (Exception e) {
            return null;
        }
    }

    @NonNull
    public File downloadApk(
            @NonNull Context context,
            @NonNull String downloadUrl,
            @NonNull String versionTag,
            @Nullable ProgressListener listener
    ) throws Exception {
        File dir = new File(context.getExternalFilesDir(null), "updates");
        if (!dir.exists() && !dir.mkdirs()) {
            dir = new File(context.getCacheDir(), "updates");
            dir.mkdirs();
        }
        String safeName = "zyfe-" + versionTag.replaceAll("[^a-zA-Z0-9._-]", "_") + ".apk";
        File outFile = new File(dir, safeName);

        Request request = new Request.Builder()
                .url(downloadUrl)
                .header("Accept", "application/octet-stream")
                .header("User-Agent", "zyfe-android/" + BuildConfig.VERSION_NAME)
                .build();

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
                    out.write(buffer, 0, len);
                    readTotal += len;
                    if (listener != null && total > 0) {
                        listener.onProgress((float) readTotal / (float) total);
                    }
                }
                out.flush();
            }
        }
        return outFile;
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
