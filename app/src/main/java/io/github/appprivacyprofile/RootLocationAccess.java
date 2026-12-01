package io.github.appprivacyprofile;

import android.app.AppOpsManager;
import android.content.Context;
import android.os.Build;
import android.os.Process;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

final class RootLocationAccess {
    private static final String MOCK_LOCATION = "android:mock_location";

    static void requireRoot() throws IOException {
        if (!"0".equals(run("id -u"))) throw new IOException("未获得 Root 权限。");
    }

    static int mode(Context context) {
        AppOpsManager ops = context.getSystemService(AppOpsManager.class);
        if (Build.VERSION.SDK_INT >= 29) {
            return ops.unsafeCheckOpRawNoThrow(MOCK_LOCATION, Process.myUid(), context.getPackageName());
        }
        return ops.checkOpNoThrow(MOCK_LOCATION, Process.myUid(), context.getPackageName());
    }

    static void setMode(Context context, int mode) throws IOException {
        String value;
        switch (mode) {
            case AppOpsManager.MODE_ALLOWED: value = "allow"; break;
            case AppOpsManager.MODE_IGNORED: value = "ignore"; break;
            case AppOpsManager.MODE_ERRORED: value = "deny"; break;
            case AppOpsManager.MODE_DEFAULT: value = "default"; break;
            case AppOpsManager.MODE_FOREGROUND: value = "foreground"; break;
            default: throw new IOException("无法识别原有的模拟定位授权状态。");
        }
        // Only use the fixed app ID and the numeric Android user in the shell command.
        int user = Process.myUid() / 100000;
        run("cmd appops set --user " + user + " " + BuildConfig.APPLICATION_ID + " " + MOCK_LOCATION + " " + value);
        if (mode(context) != mode) throw new IOException("系统未应用模拟定位授权。");
    }

    private static String run(String command) throws IOException {
        java.lang.Process process;
        try {
            process = new ProcessBuilder("su", "-c", command).redirectErrorStream(true).start();
        } catch (IOException e) {
            throw new IOException("找不到可用的 su，请使用已 Root 的设备。", e);
        }
        try {
            if (!process.waitFor(30, TimeUnit.SECONDS)) throw new IOException("等待 Root 授权超时。");
            if (process.exitValue() != 0) throw new IOException("Root 命令失败，请检查授权和系统限制。");
            try (BufferedReader output = new BufferedReader(
                    new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                String line = output.readLine();
                return line == null ? "" : line.trim();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Root 操作被打断。", e);
        } finally {
            process.destroyForcibly();
        }
    }
}
