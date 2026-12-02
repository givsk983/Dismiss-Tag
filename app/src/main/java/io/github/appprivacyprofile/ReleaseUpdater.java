package io.github.appprivacyprofile;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.HashSet;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

final class ReleaseUpdater {
    private static final String API = "https://api.github.com/repos/givsk983/Dismiss-Tag/releases";
    static final String REPOSITORY = "https://github.com/givsk983/Dismiss-Tag";
    private static final Pattern VERSION = Pattern.compile("v?([0-9]{1,9})\\.([0-9]{1,9})\\.([0-9]{1,9})");
    private static final int MAX_METADATA = 1024 * 1024;
    private static final int MAX_NOTES = 5000;
    private static final long MAX_APK = 64L * 1024 * 1024;
    private static final String LOG_TAG = "DismissTagUpdate";
    private static final String STOP_LOCATION = "请先停止系统虚拟定位或恢复系统定位设置，再安装更新。";

    interface Observer {
        void changed(boolean busy, String message, Update update);
    }

    static final class Update {
        final String tag;
        final long size;
        final String notes;
        private final String name;
        private final String digest;

        private Update(String tag, long size, String notes, String name, String digest) {
            this.tag = tag;
            this.size = size;
            this.notes = notes;
            this.name = name;
            this.digest = digest;
        }
    }

    private final Context context;
    private final Handler main = new Handler(Looper.getMainLooper());
    private boolean busy;
    private boolean installing;
    private String message = "";
    private Update available;
    private Observer observer;

    ReleaseUpdater(Context context) {
        this.context = context;
    }

    void setObserver(Observer observer) {
        this.observer = observer;
        if (observer != null) observer.changed(busy, message, available);
    }

    void check() {
        if (busy) return;
        available = null;
        setStatus(true, "正在检查 GitHub 正式版本…");
        new Thread(this::checkRelease, "release-check").start();
    }

    void install(Update update) {
        if (busy || update == null || update != available) return;
        if (locationNeedsStop()) {
            setStatus(false, STOP_LOCATION);
            return;
        }
        installing = true;
        setStatus(true, "正在下载 " + update.tag + "…");
        new Thread(() -> installRelease(update), "release-install").start();
    }

    boolean installing() {
        return installing;
    }

    private void setStatus(boolean busy, String message) {
        this.busy = busy;
        if (!busy) installing = false;
        this.message = message;
        if (observer != null) observer.changed(busy, message, available);
    }

    private void report(boolean busy, String message) {
        main.post(() -> setStatus(busy, message));
    }

    private void checkRelease() {
        try {
            JSONObject release = latestRelease();
            if (release == null) {
                report(false, "GitHub 暂无可用的正式版本。");
                return;
            }
            String tag = release.getString("tag_name");
            if (compareVersions(tag, BuildConfig.VERSION_NAME) <= 0) {
                report(false, "当前版本 " + BuildConfig.VERSION_NAME + " 已是最新版本。");
                return;
            }
            JSONObject asset = releaseApk(release.getJSONArray("assets"), tag);
            if (asset == null) {
                report(false, "版本 " + tag + " 没有可自动安装的 APK。");
                return;
            }
            long size = asset.getLong("size");
            if (size <= 0 || size > MAX_APK) throw new IOException("Invalid release APK size");
            String notes = release.isNull("body") ? "" : release.optString("body").trim();
            if (notes.length() > MAX_NOTES) notes = notes.substring(0, MAX_NOTES) + "\n…";
            Update update = new Update(tag, size, notes, asset.getString("name"), asset.optString("digest", ""));
            main.post(() -> {
                available = update;
                setStatus(false, "发现新版本 " + tag + "。");
            });
        } catch (Exception e) {
            Log.w(LOG_TAG, "Unable to check for updates", e);
            report(false, "检查更新失败，请检查网络后重试。");
        }
    }

    private boolean locationNeedsStop() {
        return SystemLocationService.hasSession(SystemLocationService.state(context));
    }

    private void installRelease(Update update) {
        String tag = update.tag;
        File apk = null;
        String failure = "APK 下载或完整性校验失败，请重试。";
        try {
            apk = File.createTempFile("release-update-", ".apk", context.getCacheDir());
            URL url = new URL(REPOSITORY + "/releases/download/" + tag + "/" + Uri.encode(update.name));
            download(url, update.size, update.digest, apk);

            report(true, "正在校验 APK 版本与签名…");
            failure = "更新 APK 的包名、版本或签名与当前应用不匹配。";
            verifyApk(apk, tag);
            if (locationNeedsStop()) {
                report(false, STOP_LOCATION);
                return;
            }

            report(true, "正在检查 Root 授权…");
            failure = "更新需要 Root 权限，请授权后重试。";
            RootLocationAccess.requireRoot();
            if (locationNeedsStop()) {
                report(false, STOP_LOCATION);
                return;
            }

            report(true, "正在安装 " + tag + "，完成后请重新打开应用。");
            failure = "Android 安装更新失败，请检查 Root 授权和设备存储空间。";
            install(apk, update.size);
            main.post(() -> {
                available = null;
                setStatus(false, "已安装 " + tag + "，请重新打开应用。");
            });
        } catch (Exception e) {
            Log.w(LOG_TAG, failure, e);
            report(false, failure);
        } finally {
            if (apk != null) apk.delete();
        }
    }

    private static JSONObject latestRelease() throws Exception {
        HttpURLConnection connection = connect(new URL(API + "/latest"), "application/vnd.github+json");
        try {
            int status = connection.getResponseCode();
            if (status == HttpURLConnection.HTTP_NOT_FOUND) return null;
            if (status != HttpURLConnection.HTTP_OK) throw new IOException("GitHub HTTP " + status);
            try (InputStream input = connection.getInputStream()) {
                ByteArrayOutputStream body = new ByteArrayOutputStream();
                byte[] buffer = new byte[8192];
                int read;
                while ((read = input.read(buffer)) != -1) {
                    if (body.size() + read > MAX_METADATA) throw new IOException("Release metadata is too large");
                    body.write(buffer, 0, read);
                }
                return new JSONObject(body.toString(StandardCharsets.UTF_8.name()));
            }
        } finally {
            connection.disconnect();
        }
    }

    static JSONObject releaseApk(JSONArray assets, String tag) throws Exception {
        String version = tag.startsWith("v") ? tag.substring(1) : tag;
        String expected = "DismissTag-v" + version + ".apk";
        JSONObject only = null;
        int apkCount = 0;
        for (int i = 0; i < assets.length(); i++) {
            JSONObject asset = assets.getJSONObject(i);
            String name = asset.getString("name");
            if (!"uploaded".equals(asset.optString("state")) || !name.endsWith(".apk")) continue;
            if (expected.equals(name)) return asset;
            only = asset;
            apkCount++;
        }
        return apkCount == 1 ? only : null;
    }

    private static void download(URL url, long size, String digest, File apk) throws Exception {
        for (int redirects = 0; redirects <= 4; redirects++) {
            HttpURLConnection connection = connect(url, "application/octet-stream");
            try {
                int status = connection.getResponseCode();
                if (status == HttpURLConnection.HTTP_OK) {
                    writeApk(connection, size, digest, apk);
                    return;
                }
                String target = connection.getHeaderField("Location");
                if (target == null || (status != 301 && status != 302 && status != 303
                        && status != 307 && status != 308)) throw new IOException("Asset HTTP " + status);
                url = new URL(url, target);
                String host = url.getHost();
                if (!"https".equals(url.getProtocol()) || url.getUserInfo() != null
                        || (url.getPort() != -1 && url.getPort() != 443)
                        || !("release-assets.githubusercontent.com".equals(host)
                        || "objects.githubusercontent.com".equals(host)
                        || "github-releases.githubusercontent.com".equals(host))) {
                    throw new IOException("Unexpected release asset host");
                }
            } finally {
                connection.disconnect();
            }
        }
        throw new IOException("Too many release asset redirects");
    }

    private static void writeApk(HttpURLConnection connection, long size, String digest, File apk) throws Exception {
        MessageDigest checksum = MessageDigest.getInstance("SHA-256");
        long written = 0;
        try (InputStream input = connection.getInputStream(); FileOutputStream output = new FileOutputStream(apk)) {
            byte[] buffer = new byte[32768];
            int count;
            while ((count = input.read(buffer)) != -1) {
                written += count;
                if (written > size) throw new IOException("Release APK is larger than expected");
                checksum.update(buffer, 0, count);
                output.write(buffer, 0, count);
            }
        }
        if (written != size) throw new IOException("Incomplete release APK");
        if (!digest.isEmpty() && !"null".equals(digest)) {
            StringBuilder actual = new StringBuilder("sha256:");
            for (byte value : checksum.digest()) {
                actual.append(Character.forDigit((value & 0xff) >>> 4, 16));
                actual.append(Character.forDigit(value & 0xf, 16));
            }
            if (!digest.equalsIgnoreCase(actual.toString())) throw new IOException("APK digest mismatch");
        }
    }

    @SuppressWarnings("deprecation")
    private void verifyApk(File apk, String tag) throws Exception {
        PackageManager manager = context.getPackageManager();
        int flags = Build.VERSION.SDK_INT >= 28 ? PackageManager.GET_SIGNING_CERTIFICATES : PackageManager.GET_SIGNATURES;
        PackageInfo candidate = manager.getPackageArchiveInfo(apk.getAbsolutePath(), flags);
        PackageInfo installed = manager.getPackageInfo(BuildConfig.APPLICATION_ID, flags);
        if (candidate == null || !BuildConfig.APPLICATION_ID.equals(candidate.packageName)
                || compareVersions(candidate.versionName, tag) != 0 || versionCode(candidate) <= versionCode(installed)) {
            throw new IOException("Wrong application or non-upgrade version");
        }
        Signature[] current = signers(installed);
        Signature[] received = signers(candidate);
        if (current == null || received == null || current.length == 0
                || !new HashSet<>(Arrays.asList(current)).equals(new HashSet<>(Arrays.asList(received)))) {
            throw new IOException("Release signing certificates differ");
        }
    }

    @SuppressWarnings("deprecation")
    private static Signature[] signers(PackageInfo info) {
        if (Build.VERSION.SDK_INT < 28) return info.signatures;
        return info.signingInfo == null ? null : info.signingInfo.getApkContentsSigners();
    }

    @SuppressWarnings("deprecation")
    private static long versionCode(PackageInfo info) {
        return Build.VERSION.SDK_INT >= 28 ? info.getLongVersionCode() : info.versionCode;
    }

    private static void install(File apk, long size) throws Exception {
        int user = Process.myUid() / 100000;
        // Use a pipe so the package manager does not have to read an app-private file descriptor.
        java.lang.Process installer = new ProcessBuilder("su", "-c",
                "/system/bin/cat | /system/bin/pm install -r --user " + user + " -S " + size)
                .redirectInput(apk).redirectErrorStream(true).start();
        // The child already holds the input descriptor, including if Android kills this process on replacement.
        apk.delete();
        try {
            if (!installer.waitFor(120, TimeUnit.SECONDS)) throw new IOException("Android installation timed out");
            if (installer.exitValue() != 0) throw new IOException("Package manager exit " + installer.exitValue());
        } finally {
            installer.destroyForcibly();
            installer.getInputStream().close();
        }
    }

    private static HttpURLConnection connect(URL url, String accept) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) url.openConnection();
        connection.setInstanceFollowRedirects(false);
        connection.setConnectTimeout(10000);
        connection.setReadTimeout(15000);
        connection.setRequestProperty("Accept", accept);
        connection.setRequestProperty("User-Agent", "DismissTag/" + BuildConfig.VERSION_NAME);
        return connection;
    }

    static int compareVersions(String first, String second) {
        var left = VERSION.matcher(first);
        var right = VERSION.matcher(second);
        if (!left.matches() || !right.matches()) throw new IllegalArgumentException("Invalid release version");
        for (int part = 1; part <= 3; part++) {
            int order = Integer.compare(Integer.parseInt(left.group(part)), Integer.parseInt(right.group(part)));
            if (order != 0) return order;
        }
        return 0;
    }
}
