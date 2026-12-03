package io.github.appprivacyprofile;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.location.Location;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.text.InputType;
import android.text.SpannableString;
import android.text.method.LinkMovementMethod;
import android.text.style.URLSpan;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;
import java.util.concurrent.TimeUnit;

public final class SystemLocationActivity extends Activity {
    private static final int LOCATION_CHECK_PERMISSION = 1;
    private static final int LOCATION_START_PERMISSION = 2;
    private static final int MAP_LOCATION_PERMISSION = 3;
    private static final int NOTIFICATION_PERMISSION = 4;
    private static final String NOTIFICATION_REQUESTED = "notification_permission_requested";
    private final SharedPreferences.OnSharedPreferenceChangeListener locationObserver =
            (preferences, key) -> renderLocationState();
    private EditText latitude;
    private EditText longitude;
    private TextView locationStatus;
    private Button stopLocation;
    private Switch matchCell;
    private Switch syncGoogle;
    private SharedPreferences locationState;
    private MapPicker mapPicker;

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        locationState = SystemLocationService.state(this);
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        LinearLayout page = column();
        page.setPadding(dp(16), dp(10), dp(16), dp(24));
        scroll.addView(page);
        setContentView(scroll);

        button(page, "返回", this::finish, false);
        LinearLayout position = card(page);
        add(position, label("系统虚拟定位", 22, true), 0);
        add(position, label("需要 Root 授权。系统会标记模拟位置。", 14, false), 6);
        latitude = field(position, "纬度（−90 至 90）", "例如 39.9042", true);
        longitude = field(position, "经度（−180 至 180）", "例如 116.4074", true);
        latitude.setText(locationState.getString(SystemLocationService.LATITUDE, ""));
        longitude.setText(locationState.getString(SystemLocationService.LONGITUDE, ""));
        button(position, "在地图上选点", () -> mapPicker = new MapPicker(this, value(latitude), value(longitude), (lat, lon) -> {
            latitude.setText(lat);
            longitude.setText(lon);
        }), false);
        syncGoogle = new Switch(this);
        syncGoogle.setText("同步 Google Play 融合定位");
        syncGoogle.setTextColor(getColor(R.color.text_main));
        syncGoogle.setMinHeight(dp(48));
        syncGoogle.setChecked(locationState.getBoolean(SystemLocationService.SYNC_GOOGLE, false));
        syncGoogle.setOnCheckedChangeListener((view, checked) ->
                locationState.edit().putBoolean(SystemLocationService.SYNC_GOOGLE, checked).apply());
        add(position, syncGoogle, 8);
        add(position, label("影响所有使用 Google Play 定位的应用。停止定位时退出模拟模式。", 13, false), 0);
        matchCell = new Switch(this);
        matchCell.setText("定位时同步附近 LTE 小区");
        matchCell.setTextColor(getColor(R.color.text_main));
        matchCell.setMinHeight(dp(48));
        matchCell.setChecked(locationState.getBoolean(SystemLocationService.MATCH_CELL, false));
        matchCell.setOnCheckedChangeListener((view, checked) ->
                locationState.edit().putBoolean(SystemLocationService.MATCH_CELL, checked).apply());
        add(position, matchCell, 8);
        button(position, "设置 OpenCellID Key", this::configureCellLookup, false);
        button(position, "开始 / 更新定位", this::startLocation, true);
        locationStatus = label("", 14, false);
        locationStatus.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        add(position, locationStatus, 8);
        button(position, "检查系统定位", this::checkSystemLocation, false);
        stopLocation = button(position, "停止定位", () -> sendLocationCommand(SystemLocationService.STOP), false);

        add(position, label("开始或更新定位时，使用选定坐标查询 OpenCellID 附近的小区。"
                + "基站模拟需要 LSPosed 的「系统框架」和「电话服务」作用域。", 13, false), 0);
        String credit = "基站数据来自 OpenCellID · CC BY-SA 4.0";
        SpannableString attribution = new SpannableString(credit);
        attribution.setSpan(new URLSpan("https://opencellid.org"), credit.indexOf("OpenCellID"),
                credit.indexOf("OpenCellID") + "OpenCellID".length(), 0);
        attribution.setSpan(new URLSpan("https://creativecommons.org/licenses/by-sa/4.0/"),
                credit.indexOf("CC BY-SA"), credit.length(), 0);
        TextView source = label("", 12, false);
        source.setText(attribution);
        source.setMovementMethod(LinkMovementMethod.getInstance());
        add(position, source, 2);

        page.setFocusableInTouchMode(true);
        page.requestFocus();
        if (saved != null) {
            latitude.setText(saved.getString(SystemLocationService.LATITUDE, ""));
            longitude.setText(saved.getString(SystemLocationService.LONGITUDE, ""));
        }
    }

    @Override protected void onStart() {
        super.onStart();
        locationState.registerOnSharedPreferenceChangeListener(locationObserver);
        renderLocationState();
    }

    @Override protected void onStop() {
        locationState.unregisterOnSharedPreferenceChangeListener(locationObserver);
        super.onStop();
    }

    @Override protected void onDestroy() {
        if (mapPicker != null) mapPicker.close();
        super.onDestroy();
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putString(SystemLocationService.LATITUDE, value(latitude));
        out.putString(SystemLocationService.LONGITUDE, value(longitude));
    }

    private void startLocation() {
        startLocation(true);
    }

    private void startLocation(boolean requestGooglePermission) {
        if (((ProfileApplication) getApplication()).updater.installing()) {
            locationStatus.setText("正在安装更新，请完成后再启动系统定位。");
            return;
        }
        if (SystemLocationService.stopping()) {
            locationStatus.setText("正在恢复系统定位设置，请稍后重试。");
            return;
        }
        try {
            Profile.validateCoordinate(value(latitude), 90, "纬度");
            Profile.validateCoordinate(value(longitude), 180, "经度");
            if (Build.VERSION.SDK_INT >= 33
                    && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                    && !locationState.getBoolean(NOTIFICATION_REQUESTED, false)) {
                locationState.edit().putBoolean(NOTIFICATION_REQUESTED, true).apply();
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, NOTIFICATION_PERMISSION);
                return;
            }
            if (requestGooglePermission && syncGoogle.isChecked() && GoogleFusedLocation.available(this)
                    && !GoogleFusedLocation.hasLocationPermission(this)) {
                requestLocationPermission(LOCATION_START_PERMISSION);
                return;
            }
            sendLocationCommand(SystemLocationService.START);
        } catch (IllegalArgumentException e) {
            locationStatus.setText(e.getMessage());
        }
    }

    boolean restoreLocationForMap() {
        return sendLocationCommand(SystemLocationService.STOP);
    }

    boolean hasVirtualLocation() {
        return SystemLocationService.hasSession(locationState);
    }

    private boolean sendLocationCommand(String action) {
        try {
            if (SystemLocationService.STOP.equals(action)) {
                SystemLocationService.requestStop(this);
                stopLocation.setEnabled(false);
            } else {
                String lat = value(latitude);
                String lon = value(longitude);
                locationState.edit().putString(SystemLocationService.LATITUDE, lat)
                        .putString(SystemLocationService.LONGITUDE, lon).apply();
                startForegroundService(new Intent(this, SystemLocationService.class).setAction(action)
                        .putExtra(SystemLocationService.LATITUDE, lat).putExtra(SystemLocationService.LONGITUDE, lon)
                        .putExtra(SystemLocationService.MATCH_CELL, matchCell.isChecked())
                        .putExtra(SystemLocationService.SYNC_GOOGLE, syncGoogle.isChecked()));
            }
            locationStatus.setText("正在处理系统定位…");
            return true;
        } catch (RuntimeException e) {
            locationStatus.setText("无法启动系统定位服务，请检查系统限制。");
            return false;
        }
    }

    private void renderLocationState() {
        boolean active = SystemLocationService.running();
        boolean pending = SystemLocationService.cleanupPending(locationState);
        stopLocation.setEnabled(SystemLocationService.hasSession(locationState) && !SystemLocationService.stopping());
        stopLocation.setText(SystemLocationService.stopLabel(locationState));
        String status = locationState.getString(SystemLocationService.STATUS, "系统虚拟定位未启用。");
        if (!active && !SystemLocationService.starting() && !SystemLocationService.stopping()
                && status.startsWith("正在")) {
            status = pending ? "上次定位会话已中断。可恢复系统定位设置，或重新开始。" : "系统虚拟定位未启用。";
        }
        locationStatus.setText(status);
    }

    private void checkSystemLocation() {
        LocationManager manager = getSystemService(LocationManager.class);
        if (!SystemLocationService.running()) {
            showLocationCheck("系统虚拟定位未运行。请先点「开始 / 更新定位」。");
        } else if (Build.VERSION.SDK_INT >= 28 && !manager.isLocationEnabled()) {
            showLocationCheck("Android 的位置开关已关闭。开启后可检查系统定位结果。");
        } else if (GoogleFusedLocation.hasLocationPermission(this)) {
            showLocationReadback(manager);
        } else {
            requestLocationPermission(LOCATION_CHECK_PERMISSION);
        }
    }

    private void requestLocationPermission(int requestCode) {
        requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION}, requestCode);
    }

    void requestMapLocationPermission() {
        requestLocationPermission(MAP_LOCATION_PERMISSION);
    }

    void onMapPickerDismissed(MapPicker picker) {
        if (mapPicker == picker) mapPicker = null;
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        if (requestCode == NOTIFICATION_PERMISSION) {
            startLocation(true);
        } else if (requestCode == LOCATION_START_PERMISSION) {
            startLocation(false);
        } else if (requestCode == LOCATION_CHECK_PERMISSION) {
            if (GoogleFusedLocation.hasLocationPermission(this)) checkSystemLocation();
            else showLocationCheck("检查需要前台位置权限。可在系统的应用权限页授权后重试。");
        } else if (requestCode == MAP_LOCATION_PERMISSION && mapPicker != null) {
            mapPicker.onLocationPermissionResult();
        }
    }

    private void showLocationReadback(LocationManager manager) {
        boolean precise = checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
        StringBuilder result = new StringBuilder(precise ? "精确位置权限" : "大致位置权限");
        List<String> available = manager.getAllProviders();
        for (String provider : SystemLocationService.PROVIDERS) {
            result.append('\n').append(provider).append("  ");
            result.append(available.contains(provider) ? describeLastLocation(manager, provider) : "系统未提供");
        }
        String platform = result.toString();
        String hint = "\n\n地图应用也可能使用 Wi-Fi、基站或缓存独立定位。";
        if (!GoogleFusedLocation.available(this)) {
            showLocationCheck(platform + hint);
            return;
        }
        String heading = platform + "\nGoogle Play 融合定位  ";
        AlertDialog dialog = showLocationCheck(heading + "检查中…" + hint);
        try {
            new GoogleFusedLocation(this).lastLocation().addOnCompleteListener(this, task -> {
                if (dialog.isShowing()) {
                    String google = task.isSuccessful() ? describeLocation(task.getResult()) : "暂不可读取";
                    dialog.setMessage(heading + google + hint);
                }
            });
        } catch (RuntimeException e) {
            dialog.setMessage(heading + "暂不可读取" + hint);
        }
    }

    private String describeLastLocation(LocationManager manager, String provider) {
        try {
            if (!manager.isProviderEnabled(provider)) return "已关闭";
            return describeLocation(manager.getLastKnownLocation(provider));
        } catch (IllegalArgumentException | SecurityException e) {
            return "暂不可读取";
        }
    }

    @SuppressWarnings("deprecation")
    private static String describeLocation(Location last) {
        if (last == null) return "暂无位置";
        boolean mock = Build.VERSION.SDK_INT >= 31 ? last.isMock() : last.isFromMockProvider();
        long age = TimeUnit.NANOSECONDS.toSeconds(Math.max(0, SystemClock.elapsedRealtimeNanos()
                - last.getElapsedRealtimeNanos()));
        return (mock ? "模拟位置" : "系统未标记为模拟") + " · " + (age == 0 ? "刚更新" : age + " 秒前");
    }

    private AlertDialog showLocationCheck(String message) {
        return new AlertDialog.Builder(this).setTitle("系统定位检查").setMessage(message)
                .setPositiveButton(android.R.string.ok, null).show();
    }

    private void configureCellLookup() {
        LinearLayout form = column();
        form.setPadding(dp(24), 0, dp(24), 0);
        EditText key = new EditText(this);
        key.setSingleLine(true);
        key.setHint("OpenCellID API Key");
        key.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        key.setText(locationState.getString(SystemLocationService.CELL_KEY, ""));
        add(form, key, 0);
        AlertDialog settings = new AlertDialog.Builder(this).setTitle("OpenCellID 基站匹配")
                .setMessage("请粘贴账户后台 API Access Tokens 中显示的完整 Token，包含 pk. 前缀。\n"
                        + "启用同步后，开始或更新定位会把选定坐标附近的范围发送给 OpenCellID。"
                        + "Key 保存在本机，仅提交给 OpenCellID。清空 Key 并保存即可移除。")
                .setView(form).setNegativeButton("取消", null)
                .setNeutralButton("获取 Key", (dialog, which) ->
                        open("https://docs.opencellid.org/docs/getting-started/first-lookup"))
                .setPositiveButton("保存", null).create();
        settings.show();
        settings.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            String value = value(key);
            if (!value.isEmpty() && (value.length() > 128 || !value.matches("(?:pk\\.)?[A-Za-z0-9_-]+"))) {
                key.setError("请从 OpenCellID 账户后台复制完整的 Token。");
                return;
            }
            locationState.edit().putString(SystemLocationService.CELL_KEY, value).apply();
            matchCell.setChecked(!value.isEmpty());
            settings.dismiss();
        });
    }

    private void open(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, "没有可打开该链接的应用。", Toast.LENGTH_SHORT).show();
        }
    }

    private EditText field(LinearLayout group, String title, String hint, boolean coordinate) {
        TextView caption = label(title, 14, true);
        add(group, caption, 8);
        EditText input = new EditText(this);
        input.setId(View.generateViewId());
        caption.setLabelFor(input.getId());
        input.setSingleLine(true);
        input.setTextColor(getColor(R.color.text_main));
        input.setHintTextColor(getColor(R.color.text_muted));
        input.setHint(hint);
        input.setInputType(InputType.TYPE_CLASS_NUMBER
                | (coordinate ? InputType.TYPE_NUMBER_FLAG_SIGNED | InputType.TYPE_NUMBER_FLAG_DECIMAL : 0));
        add(group, input, 0);
        return input;
    }

    private LinearLayout card(LinearLayout page) {
        LinearLayout card = column();
        GradientDrawable background = new GradientDrawable();
        background.setColor(getColor(R.color.surface));
        background.setStroke(dp(1), getColor(R.color.outline));
        background.setCornerRadius(dp(10));
        card.setBackground(background);
        card.setPadding(dp(16), dp(14), dp(16), dp(14));
        add(page, card, 12);
        return card;
    }

    private Button button(LinearLayout group, String title, Runnable action, boolean primary) {
        Button button = new Button(this);
        button.setText(title);
        button.setAllCaps(false);
        button.setBackgroundTintList(ColorStateList.valueOf(getColor(primary ? R.color.accent : R.color.field)));
        button.setTextColor(getColor(primary ? R.color.on_accent : R.color.accent));
        button.setOnClickListener(view -> action.run());
        add(group, button, 4);
        return button;
    }

    private TextView label(String title, int size, boolean bold) {
        TextView view = new TextView(this);
        view.setText(title);
        view.setTextSize(size);
        view.setTextColor(getColor(bold ? R.color.text_main : R.color.text_muted));
        if (bold) view.setTypeface(view.getTypeface(), Typeface.BOLD);
        return view;
    }

    private LinearLayout column() {
        LinearLayout group = new LinearLayout(this);
        group.setOrientation(LinearLayout.VERTICAL);
        return group;
    }

    private void add(LinearLayout group, View child, int margin) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(margin);
        group.addView(child, params);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private static String value(EditText field) {
        return field.getText().toString().trim();
    }
}
