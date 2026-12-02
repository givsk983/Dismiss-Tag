package io.github.appprivacyprofile;

import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.LauncherActivityInfo;
import android.content.pm.LauncherApps;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Process;
import android.os.SystemClock;
import android.util.Log;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import io.github.libxposed.service.XposedService;

final class AppCatalog {
    private static final String TAG = "AppPrivacyProfile";
    final Map<String, Entry> byPackage = new HashMap<>();
    final List<Entry> installed = new ArrayList<>();
    final List<Entry> configured = new ArrayList<>();
    ProfileTemplates templates;
    // A failed or unavailable scope query is distinct from an empty scope.
    private Set<String> scope;
    boolean configurationScanComplete;
    boolean installedListUnavailable;

    static final class Loader {
        private static final long INSTALLED_CACHE_MILLIS = 60_000;
        private Map<String, LocalApp> localApps = new HashMap<>();
        private final Map<String, Boolean> independentProfiles = new HashMap<>();
        private int loadedGeneration = -1;
        private int loadedConnection = -1;
        private long scannedAt;

        AppCatalog load(PackageManager packages, LauncherApps launcher, XposedService service,
                        SharedPreferences savedApps, ProfileTemplates.Store templates, int installedGeneration,
                        int connectionGeneration, Map<String, Boolean> savedChanges) {
            if (loadedConnection != connectionGeneration) {
                independentProfiles.clear();
                loadedConnection = connectionGeneration;
            }
            independentProfiles.putAll(savedChanges);
            long now = SystemClock.elapsedRealtime();
            if (loadedGeneration != installedGeneration || localApps.isEmpty()
                    || now - scannedAt >= INSTALLED_CACHE_MILLIS) {
                localApps = installedApps(packages, launcher);
                loadedGeneration = installedGeneration;
                scannedAt = now;
            }
            return AppCatalog.load(packages, localApps, service, savedApps, templates, independentProfiles);
        }
    }

    private static AppCatalog load(PackageManager packages, Map<String, LocalApp> installed,
                                   XposedService service, SharedPreferences savedApps, ProfileTemplates.Store templates,
                                   Map<String, Boolean> independentProfiles) {
        AppCatalog result = new AppCatalog();
        if (service != null) {
            try {
                result.templates = templates.snapshot();
            } catch (RuntimeException ignored) {
                // The independent profiles can still be listed.
            }
            try {
                result.scope = new HashSet<>(service.getScope());
            } catch (RuntimeException ignored) {
                // Keep the package list usable when the framework cannot report scope.
            }
        }

        result.installedListUnavailable = installed.isEmpty();
        Set<String> saved = savedApps.getAll().keySet();
        Set<String> candidates = new HashSet<>(installed.keySet());
        candidates.addAll(saved);
        if (result.scope != null) candidates.addAll(result.scope);
        if (result.templates != null) candidates.addAll(result.templates.assignedApps());

        result.configurationScanComplete = service != null && result.templates != null;
        SharedPreferences.Editor index = savedApps.edit();
        boolean foundSavedApp = false;
        for (String name : candidates) {
            if (!Profile.isTargetPackage(name)) continue;
            LocalApp app = installed.get(name);
            if (app == null) {
                try {
                    app = new LocalApp(packages, packages.getApplicationInfo(name, 0));
                } catch (PackageManager.NameNotFoundException ignored) {
                    // A package may be uninstalled or hidden by package visibility filtering.
                }
            }
            boolean configured = saved.contains(name);
            Boolean enabled = null;
            String templateId = result.templates == null ? "" : result.templates.assignedTo(name);
            if (!templateId.isEmpty()) {
                configured = true;
                enabled = result.templates.enabled(templateId);
            } else if (service != null) {
                try {
                    if (!independentProfiles.containsKey(name)) {
                        SharedPreferences remote = service.getRemotePreferences(Profile.preferencesName(name));
                        independentProfiles.put(name, remote.contains(Profile.KEY_ENABLED)
                                ? remote.getBoolean(Profile.KEY_ENABLED, false) : null);
                    }
                    enabled = independentProfiles.get(name);
                    configured = enabled != null;
                    if (configured && !saved.contains(name)) {
                        index.putBoolean(name, true);
                        foundSavedApp = true;
                    }
                } catch (RuntimeException ignored) {
                    result.configurationScanComplete = false;
                }
            }
            boolean known = Boolean.TRUE.equals(result.inScope(name)) || configured;
            if (app == null && !known) continue;
            String label = app == null ? name : app.label;
            String templateName = templateId.isEmpty() ? "" : result.templates.name(templateId);
            Entry entry = new Entry(name, label, app == null ? null : app.info, configured, enabled, templateName);
            result.byPackage.put(name, entry);
            if (app != null || (result.installedListUnavailable && known)) result.installed.add(entry);
            if (configured) result.configured.add(entry);
        }
        if (foundSavedApp) index.apply();

        Comparator<Entry> byLabel = byLabel();
        result.installed.sort(byLabel);
        result.configured.sort(byLabel);
        return result;
    }

    boolean recordSavedApp(String packageName, boolean enabled) {
        Entry previous = byPackage.get(packageName);
        if (previous == null || !previous.templateName.isEmpty()) return false;
        Entry updated = new Entry(packageName, previous.label, previous.application, true, enabled, "");
        byPackage.put(packageName, updated);
        int installedIndex = installed.indexOf(previous);
        if (installedIndex >= 0) installed.set(installedIndex, updated);
        int configuredIndex = configured.indexOf(previous);
        if (configuredIndex >= 0) {
            configured.set(configuredIndex, updated);
        } else {
            configured.add(updated);
            configured.sort(byLabel());
        }
        return true;
    }

    private static Comparator<Entry> byLabel() {
        Collator collator = Collator.getInstance();
        return (left, right) -> {
            int byName = collator.compare(left.label, right.label);
            return byName == 0 ? left.packageName.compareTo(right.packageName) : byName;
        };
    }

    Boolean inScope(String packageName) {
        return scope == null ? null : scope.contains(packageName);
    }

    private static Map<String, LocalApp> installedApps(PackageManager packages, LauncherApps launcher) {
        Map<String, ApplicationInfo> apps = new HashMap<>();
        try {
            for (ApplicationInfo app : packages.getInstalledApplications(0)) addApp(apps, app);
        } catch (SecurityException e) {
            Log.w(TAG, "系统安装列表不可用", e);
        }
        try {
            for (ResolveInfo activity : packages.queryIntentActivities(
                    new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)) {
                if (activity.activityInfo != null) addApp(apps, activity.activityInfo.applicationInfo);
            }
        } catch (SecurityException e) {
            Log.w(TAG, "启动器应用查询不可用", e);
        }
        if (apps.isEmpty() && launcher != null) {
            try {
                for (LauncherActivityInfo activity : launcher.getActivityList(null, Process.myUserHandle())) {
                    addApp(apps, activity.getApplicationInfo());
                }
            } catch (SecurityException e) {
                Log.w(TAG, "启动器应用列表不可用", e);
            }
        }
        Map<String, LocalApp> result = new HashMap<>();
        apps.forEach((name, info) -> result.put(name, new LocalApp(packages, info)));
        return result;
    }

    private static void addApp(Map<String, ApplicationInfo> apps, ApplicationInfo app) {
        if (app.uid % 100000 >= 10000 && Profile.isTargetPackage(app.packageName)) {
            apps.putIfAbsent(app.packageName, app);
        }
    }

    private static final class LocalApp {
        final ApplicationInfo info;
        final String label;

        LocalApp(PackageManager packages, ApplicationInfo info) {
            this.info = info;
            this.label = info.loadLabel(packages).toString();
        }
    }

    static final class Entry {
        final String packageName;
        final String label;
        final ApplicationInfo application;
        final boolean configured;
        final Boolean enabled;
        final String templateName;

        Entry(String packageName, String label, ApplicationInfo application, boolean configured,
              Boolean enabled, String templateName) {
            this.packageName = packageName;
            this.label = label;
            this.application = application;
            this.configured = configured;
            this.enabled = enabled;
            this.templateName = templateName;
        }
    }
}
