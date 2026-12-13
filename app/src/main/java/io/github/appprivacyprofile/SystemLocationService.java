package io.github.appprivacyprofile;

import android.Manifest;
import android.app.AppOpsManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.location.Location;
import android.location.LocationManager;
import android.os.Build;
import android.os.IBinder;
import android.os.SystemClock;
import android.util.Log;

import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

public final class SystemLocationService extends Service {
    static final String STOP = "stop";
    static final String START = "start";
    static final String STATUS = "status";
    static final String LATITUDE = "latitude";
    static final String LONGITUDE = "longitude";
    static final String MATCH_CELL = "match_nearby_lte";
    static final String SYNC_GOOGLE = "sync_google_location";
    static final String CELL_KEY = "opencellid_key";
    // Keep this order so the persisted recovery mask works across upgrades.
    static final List<String> PROVIDERS = Collections.unmodifiableList(Arrays.asList(
            LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, "fused"));

    private static final String CHANNEL = "system_virtual_location";
    private static final int NOTIFICATION = 41;
    private static final String ORIGINAL_MODE = "original_mode";
    private static final String PROVIDER_MASK = "provider_mask";
    private static final String MATCHED_CELL_PENDING = "linked_cell_pending";
    private static final String GOOGLE_MOCK_PENDING = "google_mock_pending";
    private static final ScheduledExecutorService WORK = Executors.newSingleThreadScheduledExecutor();
    private static final ExecutorService CELL_LOOKUP = Executors.newSingleThreadExecutor();
    private static volatile boolean running;
    private static volatile boolean starting;
    private static volatile boolean stopping;

    private SharedPreferences state;
    private LocationManager manager;
    private ScheduledFuture<?> updates;
    private GoogleFusedLocation google;
    private String googleStatus = "";
    private String publicationStatus = "";
    private double latitude;
    private double longitude;
    private int lastStart;
    private volatile int newestRequest;
    private boolean ownsProviders;
    private volatile boolean destroyed;

    static SharedPreferences state(Context context) {
        return context.getSharedPreferences(CHANNEL, MODE_PRIVATE);
    }

    static boolean running() {
        return running;
    }

    static boolean starting() {
        return starting;
    }

    static boolean stopping() {
        return stopping;
    }

    static boolean hasSession(SharedPreferences state) {
        return running || starting || stopping || cleanupPending(state);
    }

    static String stopLabel(SharedPreferences state) {
        return !running && !starting && cleanupPending(state) ? "恢复系统定位设置" : "停止定位";
    }

    static void requestStop(Context context) {
        context.startForegroundService(new Intent(context, SystemLocationService.class).setAction(STOP));
    }

    static boolean cleanupPending(SharedPreferences state) {
        return providerCleanupPending(state) || state.getBoolean(MATCHED_CELL_PENDING, false);
    }

    private static boolean providerCleanupPending(SharedPreferences state) {
        return state.contains(ORIGINAL_MODE) || state.getInt(PROVIDER_MASK, 0) != 0
                || state.getBoolean(GOOGLE_MOCK_PENDING, false);
    }

    @Override public void onCreate() {
        super.onCreate();
        state = state(this);
        manager = getSystemService(LocationManager.class);
        getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel(
                CHANNEL, "系统虚拟定位", NotificationManager.IMPORTANCE_LOW));
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null) {
            stopSelf(startId);
            return START_NOT_STICKY;
        }
        newestRequest = startId;
        starting = START.equals(intent.getAction());
        stopping = STOP.equals(intent.getAction());
        foreground(starting && intent.getBooleanExtra(SYNC_GOOGLE, false));
        status(stopping ? "正在恢复系统定位设置…" : "正在处理系统定位…");
        WORK.execute(() -> {
            if (!isCurrent(startId)) return;
            lastStart = startId;
            if (STOP.equals(intent.getAction())) finish("系统虚拟定位已停止。");
            else if (START.equals(intent.getAction())) start(intent, startId);
        });
        return START_NOT_STICKY;
    }

    private void foreground(boolean syncGoogle) {
        Notification initial = notification("正在处理系统定位…");
        if (Build.VERSION.SDK_INT < 29) {
            startForeground(NOTIFICATION, initial);
            return;
        }
        int types = Build.VERSION.SDK_INT >= 34 ? ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE : 0;
        if (syncGoogle && GoogleFusedLocation.hasLocationPermission(this) && manager.isLocationEnabled()) {
            try {
                startForeground(NOTIFICATION, initial, types | ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION);
                return;
            } catch (SecurityException e) {
                Log.w(CHANNEL, "Unable to start Google Play location foreground service", e);
            }
        }
        startForeground(NOTIFICATION, initial, types);
    }

    private boolean isCurrent(int startId) {
        return !destroyed && newestRequest == startId;
    }

    private void start(Intent intent, int startId) {
        double lat = Double.parseDouble(intent.getStringExtra(LATITUDE));
        double lon = Double.parseDouble(intent.getStringExtra(LONGITUDE));
        try {
            if (updates == null) {
                status("正在等待 Root 授权…");
                RootLocationAccess.requireRoot();
                if (!isCurrent(startId)) return;
                if (providerCleanupPending(state)) restoreProviders();
                createTestProviders();
            }
            latitude = lat;
            longitude = lon;
            publish();
            if (updates == null) updates = WORK.scheduleWithFixedDelay(this::tick, 1, 1, TimeUnit.SECONDS);
            running = true;
        } catch (IOException | RuntimeException e) {
            Log.w(CHANNEL, "System location start failed", e);
            finish(e instanceof IOException ? e.getMessage() : "系统定位操作失败，请检查系统限制。");
            return;
        }
        if (!isCurrent(startId)) return;
        starting = false;

        int mask = state.getInt(PROVIDER_MASK, 0);
        StringBuilder names = new StringBuilder();
        for (int i = 0; i < PROVIDERS.size(); i++) {
            if ((mask & (1 << i)) == 0) continue;
            if (names.length() > 0) names.append(" / ");
            names.append(PROVIDERS.get(i));
        }
        String summary = "正在发布 " + lat + "，" + lon + "（" + names + "）";
        showPublication(summary);
        updateGoogle(intent.getBooleanExtra(SYNC_GOOGLE, false));
        if (!isCurrent(startId)) return;
        matchNearbyCell(intent, startId, lat, lon, summary);
    }

    private void createTestProviders() throws IOException {
        ownsProviders = true;
        int original = RootLocationAccess.mode(this);
        if (original != AppOpsManager.MODE_ALLOWED) {
            persist(state.edit().putInt(ORIGINAL_MODE, original));
            RootLocationAccess.setMode(this, AppOpsManager.MODE_ALLOWED);
        }
        List<String> available = manager.getAllProviders();
        int mask = 0;
        for (int i = 0; i < PROVIDERS.size(); i++) {
            String provider = PROVIDERS.get(i);
            if (!available.contains(provider)) continue;
            mask |= 1 << i;
            persist(state.edit().putInt(PROVIDER_MASK, mask));
            manager.addTestProvider(provider, i == 1, i == 0, i == 1, false,
                    false, false, false, i == 0 ? 3 : 1, i == 0 ? 1 : 2);
            manager.setTestProviderEnabled(provider, true);
        }
        if (mask == 0) throw new IOException("设备没有可用的系统定位提供器。");
    }

    private void matchNearbyCell(Intent intent, int startId, double lat, double lon, String summary) {
        try {
            clearMatchedCell();
        } catch (IOException | RuntimeException e) {
            Log.w(CHANNEL, "Unable to clear previous matched cell", e);
            showPublication(summary + "\n上一次基站配置待恢复。连接 LSPosed 后可重试。");
            return;
        }
        if (!intent.getBooleanExtra(MATCH_CELL, false)) {
            return;
        }
        String key = state.getString(CELL_KEY, "");
        if (key.isEmpty()) {
            showPublication(summary + "\n请设置 OpenCellID Key。当前仅发布定位。");
            return;
        }
        if (!((ProfileApplication) getApplication()).isConnected()) {
            showPublication(summary + "\nLSPosed 未连接。当前仅发布定位。");
            return;
        }
        showPublication(summary + "\n正在匹配附近 LTE 小区…");
        CELL_LOOKUP.execute(() -> {
            if (!isCurrent(startId)) return;
            OpenCellIdLookup.Match match = null;
            String note = "";
            try {
                match = OpenCellIdLookup.find(key, lat, lon, () -> isCurrent(startId));
                if (match == null) note = "900 米内未找到有记录的 LTE 小区。当前仅发布定位。";
            } catch (OpenCellIdLookup.Unavailable e) {
                note = e.getMessage() + " 当前仅发布定位。";
            } catch (IOException | RuntimeException e) {
                note = "无法连接 OpenCellID。当前仅发布定位。";
            }
            OpenCellIdLookup.Match result = match;
            String message = note;
            WORK.execute(() -> {
                if (!isCurrent(startId) || !running) return;
                String cellStatus = result == null ? message : saveMatchedCell(result);
                showPublication(summary + "\n" + cellStatus);
            });
        });
    }

    private String saveMatchedCell(OpenCellIdLookup.Match match) {
        try {
            applyMatchedCell(match.profile);
            return "已匹配 " + match.summary() + "（OpenCellID）";
        } catch (IOException | RuntimeException e) {
            String message = "无法保存匹配的 LTE 小区。请检查 LSPosed 连接。";
            try {
                clearMatchedCell();
            } catch (IOException | RuntimeException cleanupFailed) {
                message += " 有待恢复的基站配置。";
            }
            return message;
        }
    }

    private void showPublication(String summary) {
        publicationStatus = summary;
        String full = googleStatus.isEmpty() ? summary : summary + "\n" + googleStatus;
        status(full);
        if (Build.VERSION.SDK_INT < 33
                || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
            getSystemService(NotificationManager.class).notify(NOTIFICATION, notification("系统虚拟定位正在运行。"));
        }
    }

    private void updateGoogle(boolean enabled) {
        try {
            if (!enabled) {
                stopGoogle();
                googleStatus = "";
            } else if (!GoogleFusedLocation.hasLocationPermission(this)) {
                googleStatus = "Google Play 同步需要 DismissTag 的前台位置权限。";
            } else if (google == null && !GoogleFusedLocation.available(this)) {
                googleStatus = "Google Play 融合定位不可用。";
            } else {
                if (google == null) {
                    google = new GoogleFusedLocation(this);
                    persist(state.edit().putBoolean(GOOGLE_MOCK_PENDING, true));
                    google.setMockMode(true);
                }
                google.publish(location("fused", 8));
                googleStatus = "已同步 Google Play 融合定位。";
            }
        } catch (IOException | RuntimeException e) {
            googleFailed(e);
            return;
        }
        showPublication(publicationStatus);
    }

    private void googleFailed(Exception e) {
        Log.w(CHANNEL, "Google Play mock location failed", e);
        googleStatus = "Google Play 融合定位同步失败。";
        try {
            stopGoogle();
        } catch (IOException | RuntimeException cleanupFailed) {
            Log.w(CHANNEL, "Google Play mock location cleanup failed", cleanupFailed);
            googleStatus += " Google Play 模拟模式待恢复。";
        }
        showPublication(publicationStatus);
    }

    private void stopGoogle() throws IOException {
        GoogleFusedLocation client = google;
        google = null;
        if (!state.getBoolean(GOOGLE_MOCK_PENDING, false)) return;
        if (client == null) client = new GoogleFusedLocation(this);
        client.setMockMode(false);
        persist(state.edit().remove(GOOGLE_MOCK_PENDING));
    }

    private void publish() {
        int mask = state.getInt(PROVIDER_MASK, 0);
        for (int i = 0; i < PROVIDERS.size(); i++) {
            if ((mask & (1 << i)) == 0) continue;
            String provider = PROVIDERS.get(i);
            manager.setTestProviderLocation(provider, location(provider, i == 1 ? 30 : 8));
        }
    }

    private Location location(String provider, float accuracy) {
        Location location = new Location(provider);
        location.setLatitude(latitude);
        location.setLongitude(longitude);
        location.setAccuracy(accuracy);
        location.setTime(System.currentTimeMillis());
        location.setElapsedRealtimeNanos(SystemClock.elapsedRealtimeNanos());
        return location;
    }

    private void tick() {
        try {
            if (RootLocationAccess.mode(this) != AppOpsManager.MODE_ALLOWED) {
                throw new IllegalStateException("Mock location AppOp was revoked");
            }
            publish();
        } catch (RuntimeException e) {
            Log.w(CHANNEL, "System location update failed", e);
            finish("系统定位发布已中断。");
            return;
        }
        if (google != null) {
            try {
                google.publish(location("fused", 8));
            } catch (IOException | RuntimeException e) {
                googleFailed(e);
            }
        }
    }

    private void finish(String summary) {
        if (isCurrent(lastStart)) {
            stopping = true;
            starting = false;
            status("正在恢复系统定位设置…");
        }
        try {
            restore();
        } catch (IOException | RuntimeException e) {
            Log.w(CHANNEL, "System location cleanup failed", e);
            summary += " 有待恢复的系统设置，请重试停止。";
        }
        if (isCurrent(lastStart)) {
            stopping = false;
            status(summary);
        }
        stopSelf(lastStart);
    }

    private void applyMatchedCell(SystemCellProfile profile) throws IOException {
        SharedPreferences.Editor editor = cellPreferences().edit();
        profile.write(editor);
        persist(state.edit().putBoolean(MATCHED_CELL_PENDING, true));
        if (!editor.commit()) throw new IOException("无法保存匹配的 LTE 小区。");
    }

    private void clearMatchedCell() throws IOException {
        if (!state.getBoolean(MATCHED_CELL_PENDING, false)) return;
        if (!cellPreferences().edit().putBoolean(SystemCellProfile.LINKED, false)
                .putBoolean(SystemCellProfile.ENABLED, false).commit()) {
            throw new IOException("无法停止基站模拟。");
        }
        persist(state.edit().remove(MATCHED_CELL_PENDING));
    }

    private SharedPreferences cellPreferences() {
        return ((ProfileApplication) getApplication()).systemCellPreferences();
    }

    private void restore() throws IOException {
        if (updates != null) {
            updates.cancel(false);
            updates = null;
        }
        running = false;
        boolean cellCleanupFailed = false;
        try {
            clearMatchedCell();
        } catch (IOException | RuntimeException e) {
            cellCleanupFailed = true;
            Log.w(CHANNEL, "Unable to clear matched cell configuration", e);
        }
        boolean googleRestored = restoreProviders();
        if (!googleRestored) throw new IOException("Google Play 模拟模式仍待恢复。");
        if (cellCleanupFailed) throw new IOException("基站配置仍待恢复。");
    }

    private boolean restoreProviders() throws IOException {
        int mask = state.getInt(PROVIDER_MASK, 0);
        int original = state.getInt(ORIGINAL_MODE, AppOpsManager.MODE_ALLOWED);
        boolean googlePending = state.getBoolean(GOOGLE_MOCK_PENDING, false);
        if (mask != 0 || googlePending) {
            int current = RootLocationAccess.mode(this);
            if (current != AppOpsManager.MODE_ALLOWED) {
                persist(state.edit().putInt(ORIGINAL_MODE, current));
                original = current;
                RootLocationAccess.setMode(this, AppOpsManager.MODE_ALLOWED);
            }
        }
        boolean googleRestored = true;
        if (googlePending) {
            try {
                stopGoogle();
            } catch (IOException | RuntimeException e) {
                googleRestored = false;
                Log.w(CHANNEL, "Unable to restore Google Play location", e);
            }
        }
        if (mask != 0) {
            for (int i = 0; i < PROVIDERS.size(); i++) {
                if ((mask & (1 << i)) == 0) continue;
                String provider = PROVIDERS.get(i);
                try {
                    manager.removeTestProvider(provider);
                } catch (IllegalArgumentException e) {
                    // Older releases throw if the mock provider is already gone.
                    Log.d(CHANNEL, "No mock provider to remove: " + provider, e);
                }
                mask &= ~(1 << i);
                persist(state.edit().putInt(PROVIDER_MASK, mask));
            }
        }
        if (state.contains(ORIGINAL_MODE)) {
            if (RootLocationAccess.mode(this) == AppOpsManager.MODE_ALLOWED) RootLocationAccess.setMode(this, original);
            persist(state.edit().remove(ORIGINAL_MODE));
        }
        ownsProviders = false;
        return googleRestored;
    }

    private static void persist(SharedPreferences.Editor write) throws IOException {
        if (!write.commit()) throw new IOException("无法保存系统定位的恢复设置。");
    }

    private void status(String status) {
        state.edit().putString(STATUS, status).apply();
    }

    private Notification notification(String summary) {
        int flags = PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT;
        PendingIntent open = PendingIntent.getActivity(this, 0, new Intent(this, SystemLocationActivity.class), flags);
        PendingIntent stop = PendingIntent.getService(this, 0, new Intent(this, SystemLocationService.class)
                .setAction(STOP), flags);
        return new Notification.Builder(this, CHANNEL).setSmallIcon(R.drawable.ic_stat_location)
                .setColor(getColor(R.color.accent))
                .setContentTitle("坐忘道 · 移形换位（Root）").setContentText(summary).setOngoing(true)
                .setVisibility(Notification.VISIBILITY_PRIVATE)
                .setContentIntent(open).addAction(new Notification.Action.Builder(null, "停止定位", stop).build()).build();
    }

    @Override public void onDestroy() {
        destroyed = true;
        starting = false;
        stopping = false;
        WORK.execute(() -> {
            if (!ownsProviders) return;
            String summary = "系统虚拟定位已停止。";
            try {
                restore();
            } catch (IOException | RuntimeException e) {
                summary = "有待恢复的系统设置，请重试停止。";
            }
            status(summary);
        });
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) {
        return null;
    }
}
