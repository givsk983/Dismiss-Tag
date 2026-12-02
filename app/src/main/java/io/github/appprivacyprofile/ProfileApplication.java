package io.github.appprivacyprofile;

import android.app.Application;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.LauncherApps;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.AtomicFile;
import android.util.Log;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

import org.json.JSONObject;

import io.github.libxposed.service.XposedService;
import io.github.libxposed.service.XposedServiceHelper;

public final class ProfileApplication extends Application {
    final ReleaseUpdater updater = new ReleaseUpdater(this);
    private final ExecutorService catalogWorker = Executors.newSingleThreadExecutor();
    private final AppCatalog.Loader catalogLoader = new AppCatalog.Loader();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Map<String, Boolean> catalogChanges = new HashMap<>();
    private final BroadcastReceiver appChanges = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            installedGeneration++;
            notifyObserver();
        }
    };
    private Consumer<AppCatalog> catalogCallback;
    private boolean catalogLoading;
    private int installedGeneration;
    private int connectionGeneration;
    private volatile XposedService service;
    private ProfileTemplates.Store templates;
    private Runnable observer;
    private String connection = "等待 Modern LSPosed 连接（API 101+）";

    @Override
    public void onCreate() {
        super.onCreate();
        registerAppChanges();
        XposedServiceHelper.registerListener(new XposedServiceHelper.OnServiceListener() {
            @Override
            public void onServiceBind(XposedService bound) {
                main.post(() -> connect(bound));
            }

            @Override
            public void onServiceDied(XposedService dead) {
                main.post(() -> {
                    if (service == dead) {
                        service = null;
                        templates = null;
                        invalidateRemoteCatalog();
                        connection = "LSPosed 已断开，等待重新连接";
                        notifyObserver();
                    }
                });
            }
        });
    }

    private void registerAppChanges() {
        IntentFilter packages = new IntentFilter();
        packages.addAction(Intent.ACTION_PACKAGE_ADDED);
        packages.addAction(Intent.ACTION_PACKAGE_REMOVED);
        packages.addAction(Intent.ACTION_PACKAGE_CHANGED);
        packages.addAction(Intent.ACTION_PACKAGE_REPLACED);
        packages.addDataScheme("package");
        IntentFilter visibility = new IntentFilter(Intent.ACTION_LOCALE_CHANGED);
        visibility.addAction(Intent.ACTION_EXTERNAL_APPLICATIONS_AVAILABLE);
        visibility.addAction(Intent.ACTION_EXTERNAL_APPLICATIONS_UNAVAILABLE);
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(appChanges, packages, Context.RECEIVER_NOT_EXPORTED);
            registerReceiver(appChanges, visibility, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(appChanges, packages);
            registerReceiver(appChanges, visibility);
        }
    }

    private void invalidateRemoteCatalog() {
        connectionGeneration++;
        catalogChanges.clear();
    }

    private void connect(XposedService bound) {
        try {
            int api = bound.getApiVersion();
            if (api >= 101 && (bound.getFrameworkProperties() & XposedService.PROP_CAP_REMOTE) != 0) {
                if (service != bound) {
                    templates = new ProfileTemplates.Store(() -> bound.getRemotePreferences(ProfileTemplates.PREFERENCES));
                    invalidateRemoteCatalog();
                }
                service = bound;
                connection = "已连接 " + bound.getFrameworkName() + " · API " + api;
                importLegacyBackup();
            } else if (service == null) {
                connection = "当前框架 API " + api + "，需要 API 101+ 和远程配置支持";
            }
        } catch (RuntimeException e) {
            if (service == bound || service == null) {
                service = null;
                templates = null;
                invalidateRemoteCatalog();
                connection = "LSPosed 连接失败，请重新打开配置页";
            }
        }
        notifyObserver();
    }

    private void importLegacyBackup() {
        AtomicFile backup = new AtomicFile(new File(getFilesDir(), "legacy-profile-backup.json"));
        if (!backup.getBaseFile().isFile()) {
            return;
        }
        try {
            JSONObject profiles = new JSONObject(new String(backup.readFully(), StandardCharsets.UTF_8));
            for (Iterator<String> keys = profiles.keys(); keys.hasNext();) {
                String packageName = keys.next();
                if (!Profile.isTargetPackage(packageName)) {
                    continue;
                }
                SharedPreferences remote = preferences(packageName);
                if (remote.contains(Profile.KEY_ENABLED)) {
                    continue;
                }
                JSONObject legacy = profiles.getJSONObject(packageName);
                Profile profile = new Profile(legacy.optBoolean("enabled"), legacy.optBoolean("mask_sim"),
                        legacy.optString("country"), legacy.optString("language"), legacy.optString("time_zone"),
                        false, false, "");
                if (!profile.save(remote)) {
                    connection += " · 旧配置导入待重试";
                    return;
                }
                rememberConfiguredApp(packageName, profile.enabled);
            }
            backup.delete();
            connection += " · 已导入旧配置";
        } catch (Exception e) {
            Log.w("AppPrivacyProfile", "旧配置导入失败", e);
            connection += " · 旧配置导入待重试";
        }
    }

    void setObserver(Runnable listener) {
        observer = listener;
        notifyObserver();
    }

    private void notifyObserver() {
        if (observer != null) {
            observer.run();
        }
    }

    String connection() {
        return connection;
    }

    boolean isConnected() {
        return service != null;
    }

    void loadAppCatalog(Consumer<AppCatalog> callback) {
        catalogCallback = callback;
        if (!catalogLoading) {
            catalogLoading = true;
            main.post(this::startCatalogLoad);
        }
    }

    private void startCatalogLoad() {
        Consumer<AppCatalog> callback = catalogCallback;
        catalogCallback = null;
        XposedService currentService = service;
        ProfileTemplates.Store currentTemplates = templates;
        int installedVersion = installedGeneration;
        int connectionVersion = connectionGeneration;
        Map<String, Boolean> changes = new HashMap<>(catalogChanges);
        catalogChanges.clear();
        catalogWorker.execute(() -> {
            AppCatalog catalog = null;
            try {
                catalog = catalogLoader.load(getPackageManager(), getSystemService(LauncherApps.class),
                        currentService, savedApps(), currentTemplates, installedVersion, connectionVersion, changes);
            } catch (RuntimeException e) {
                Log.w("AppPrivacyProfile", "无法读取应用列表", e);
            }
            AppCatalog result = catalog;
            main.post(() -> {
                if (catalogCallback == null && (installedVersion != installedGeneration
                        || connectionVersion != connectionGeneration || !catalogChanges.isEmpty())) {
                    catalogCallback = callback;
                }
                if (catalogCallback != null) {
                    startCatalogLoad();
                } else {
                    catalogLoading = false;
                    callback.accept(result);
                }
            });
        });
    }

    ProfileTemplates.Store templates() {
        if (templates == null) throw new IllegalStateException(connection);
        return templates;
    }

    void rememberConfiguredApp(String packageName, boolean enabled) {
        savedApps().edit().putBoolean(packageName, true).apply();
        catalogChanges.put(packageName, enabled);
    }

    private SharedPreferences savedApps() {
        return getSharedPreferences("configured_apps", MODE_PRIVATE);
    }

    SharedPreferences preferences(String packageName) {
        if (service == null) {
            throw new IllegalStateException(connection);
        }
        return service.getRemotePreferences(Profile.preferencesName(packageName));
    }

    SharedPreferences systemCellPreferences() {
        XposedService current = service;
        if (current == null) throw new IllegalStateException("请先连接 LSPosed。");
        return current.getRemotePreferences(SystemCellProfile.PREFERENCES);
    }
}
