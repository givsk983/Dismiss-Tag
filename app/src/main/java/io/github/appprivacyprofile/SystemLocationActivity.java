package io.github.appprivacyprofile;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.text.Editable;
import android.text.InputType;
import android.text.SpannableString;
import android.text.TextWatcher;
import android.text.method.LinkMovementMethod;
import android.text.style.URLSpan;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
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

    private ZwdUi.TopBar topBar;
    private ZwdDrawables.StageBackdropDrawable pageBackdrop;
    private ZwdHorrorOverlay horrorOverlay;
    private ZwdDrawables.TornFolioDrawable controlCardPlate;
    private ZwdLocationRadarCard radarCard;
    private EditText latitude;
    private EditText longitude;
    private TextView locationStatus;
    private Button stopLocation;
    private Button cellKeyButton;
    private ZwdSwitchRow matchCell;
    private ZwdSwitchRow syncGoogle;
    private SharedPreferences locationState;
    private MapPicker mapPicker;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        locationState = SystemLocationService.state(this);

        FrameLayout rootStack = new FrameLayout(this);
        LinearLayout root = ZwdUi.column(this);
        pageBackdrop = ZwdDrawables.stageBackdrop(this, "遁");
        root.setBackground(pageBackdrop);
        rootStack.addView(root, new FrameLayout.LayoutParams(ZwdUi.MATCH, ZwdUi.MATCH));

        horrorOverlay = new ZwdHorrorOverlay(this);
        rootStack.addView(horrorOverlay, new FrameLayout.LayoutParams(ZwdUi.MATCH, ZwdUi.MATCH));

        topBar = ZwdUi.topBar(this, "‹ 戏台", "移形换位 · Root", this::finish);
        root.addView(topBar.root, new LinearLayout.LayoutParams(ZwdUi.MATCH, ZwdUi.WRAP));

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.setClipChildren(false);
        root.addView(scroll, new LinearLayout.LayoutParams(ZwdUi.MATCH, 0, 1));
        scroll.setOnScrollChangeListener((v, scrollX, scrollY, oldScrollX, oldScrollY) ->
                pageBackdrop.setScrollTension(Math.min(1f, Math.max(0f, scrollY / ZwdDrawables.dpF(this, 360f)))));

        LinearLayout page = ZwdUi.column(this);
        page.setPadding(dp(14), dp(12), dp(14), dp(24));
        page.setClipChildren(false);
        page.setClipToPadding(false);
        page.setFocusableInTouchMode(true);
        page.requestFocus();
        scroll.addView(page, new ScrollView.LayoutParams(ZwdUi.MATCH, ZwdUi.WRAP));
        setContentView(rootStack);

        // Card 1: Haunted Fengshui Scrying Mirror & Blood Compass
        radarCard = new ZwdLocationRadarCard(this,
                () -> mapPicker = new MapPicker(this, value(latitude), value(longitude), (lat, lon) -> {
                    latitude.setText(lat);
                    longitude.setText(lon);
                }));
        ZwdUi.add(page, radarCard, 0);

        // Card 2: Manual Coordinates (Dossier Sheet)
        LinearLayout coordsCard = ZwdUi.card(this, page, 12,
                ZwdDrawables.TornFolioDrawable.Style.DOSSIER_SHEET, "标", false, 0x9601L);
        ZwdUi.add(coordsCard, ZwdUi.sectionRibbon(this, "经", "手填坐标", null,
                () -> ZwdUi.styleDialog(this, ZwdUi.dialogBuilder(this, "系统虚拟定位说明",
                                "需要 Root 授权以发布系统级模拟位置，定位结果附带系统模拟标记。\n\n"
                                        + "在地图选点或手填 WGS84 坐标后，点击「启动 / 更新定位」即可生效。")
                        .setPositiveButton("知道了", null)
                        .show())), 0);

        LinearLayout coordRow = ZwdUi.row(this);
        ZwdUi.add(coordsCard, coordRow, 8);

        LinearLayout latCol = ZwdUi.column(this);
        LinearLayout.LayoutParams latLp = new LinearLayout.LayoutParams(0, ZwdUi.WRAP, 1f);
        latLp.setMarginEnd(dp(8));
        coordRow.addView(latCol, latLp);
        latitude = coordinateField(latCol, "纬度（−90 至 90）", "39.9042");

        LinearLayout lonCol = ZwdUi.column(this);
        coordRow.addView(lonCol, new LinearLayout.LayoutParams(0, ZwdUi.WRAP, 1f));
        longitude = coordinateField(lonCol, "经度（−180 至 180）", "116.4074");

        TextWatcher coordWatcher = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                radarCard.setCoordinates(value(latitude), value(longitude));
            }
            @Override public void afterTextChanged(Editable s) {}
        };
        latitude.addTextChangedListener(coordWatcher);
        longitude.addTextChangedListener(coordWatcher);

        latitude.setText(locationState.getString(SystemLocationService.LATITUDE, ""));
        longitude.setText(locationState.getString(SystemLocationService.LONGITUDE, ""));

        // Card 3: Sync Options (Funeral Slip)
        LinearLayout syncCard = ZwdUi.card(this, page, 12,
                ZwdDrawables.TornFolioDrawable.Style.FUNERAL_SLIP, "联", false, 0x9602L);
        ZwdUi.add(syncCard, ZwdUi.sectionRibbon(this, "联", "融合与基站", null, null), 0);

        syncGoogle = new ZwdSwitchRow(this, "同步 Google Play 融合定位",
                "接管使用 Google Play 定位的服务");
        syncGoogle.setInfoTip("Google Play 融合定位",
                "开启后会影响所有通过 Google Play 获取融合定位的应用，停止定位时自动退出模拟模式。\n\n首次启动会请求大致位置权限。");
        syncGoogle.setChecked(locationState.getBoolean(SystemLocationService.SYNC_GOOGLE, false));
        syncGoogle.setOnCheckedChangeListener((view, checked) -> {
            locationState.edit().putBoolean(SystemLocationService.SYNC_GOOGLE, checked).apply();
            radarCard.setLinkFlags(checked, matchCell.isChecked());
        });
        ZwdUi.add(syncCard, syncGoogle, 6);

        ZwdUi.add(syncCard, ZwdDrawables.scarDivider(this, 0x9611L), 2);

        matchCell = new ZwdSwitchRow(this, "定位时同步附近 LTE 小区",
                "查询 OpenCellID 附近最近有效基站");
        matchCell.setInfoTip("LTE 基站联动说明",
                "开始或更新定位时查询选定坐标 900 米内的 OpenCellID LTE 记录。\n\n"
                        + "需要在 LSPosed 勾选「系统框架」和「电话服务（com.android.phone）」并重启设备。\n\n"
                        + "Key 仅保存于本机并用于向 OpenCellID 请求数据。");
        matchCell.setChecked(locationState.getBoolean(SystemLocationService.MATCH_CELL, false));
        matchCell.setOnCheckedChangeListener((view, checked) -> {
            locationState.edit().putBoolean(SystemLocationService.MATCH_CELL, checked).apply();
            radarCard.setLinkFlags(syncGoogle.isChecked(), checked);
        });
        ZwdUi.add(syncCard, matchCell, 2);
        radarCard.setLinkFlags(syncGoogle.isChecked(), matchCell.isChecked());

        cellKeyButton = ZwdUi.button(this, "设置 OpenCellID Key", this::configureCellLookup);
        ZwdUi.styleSecondary(cellKeyButton, this);
        ZwdUi.add(syncCard, cellKeyButton, 10);

        // Card 4: Ritual Control & Diagnostics (Charred Plaque)
        LinearLayout controlCard = ZwdUi.card(this, page, 12,
                ZwdDrawables.TornFolioDrawable.Style.CHARRED_PLAQUE, "阵", true, 0x9603L);
        controlCardPlate = (ZwdDrawables.TornFolioDrawable) controlCard.getBackground();
        ZwdUi.add(controlCard, ZwdUi.sectionRibbon(this, "阵", "执行与查验", null, null), 0);

        locationStatus = ZwdUi.text(this, "", 13, R.color.text_main, true);
        locationStatus.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        locationStatus.setBackground(ZwdDrawables.inkTroughDrawable(this, false, 0x9621L));
        locationStatus.setPadding(dp(12), dp(9), dp(12), dp(10));
        ZwdUi.add(controlCard, locationStatus, 10);

        Button startBtn = ZwdUi.button(this, "启动 / 更新定位", this::startLocation);
        ZwdUi.stylePrimary(startBtn, this);
        ZwdUi.add(controlCard, startBtn, 12);

        LinearLayout secondaryActions = ZwdUi.row(this);
        ZwdUi.add(controlCard, secondaryActions, 8);

        Button checkBtn = ZwdUi.button(this, "查验定位", this::checkSystemLocation);
        ZwdUi.styleSecondary(checkBtn, this);
        LinearLayout.LayoutParams checkLp = new LinearLayout.LayoutParams(0, ZwdUi.WRAP, 1f);
        checkLp.setMarginEnd(dp(8));
        secondaryActions.addView(checkBtn, checkLp);

        stopLocation = ZwdUi.button(this, "停止定位", () -> sendLocationCommand(SystemLocationService.STOP));
        secondaryActions.addView(stopLocation, new LinearLayout.LayoutParams(0, ZwdUi.WRAP, 1f));

        String credit = "基站数据来自 OpenCellID · CC BY-SA 4.0";
        SpannableString attribution = new SpannableString(credit);
        attribution.setSpan(new URLSpan("https://opencellid.org"), credit.indexOf("OpenCellID"),
                credit.indexOf("OpenCellID") + "OpenCellID".length(), 0);
        attribution.setSpan(new URLSpan("https://creativecommons.org/licenses/by-sa/4.0/"),
                credit.indexOf("CC BY-SA"), credit.length(), 0);
        TextView source = ZwdUi.text(this, "", 11.5f, R.color.text_muted, false);
        source.setText(attribution);
        source.setLinkTextColor(getColor(R.color.blood_fresh));
        source.setMovementMethod(LinkMovementMethod.getInstance());
        ZwdUi.add(controlCard, source, 12);

        if (saved != null) {
            latitude.setText(saved.getString(SystemLocationService.LATITUDE, ""));
            longitude.setText(saved.getString(SystemLocationService.LONGITUDE, ""));
        }
        radarCard.setCoordinates(value(latitude), value(longitude));
    }

    @Override
    protected void onStart() {
        super.onStart();
        locationState.registerOnSharedPreferenceChangeListener(locationObserver);
        renderLocationState();
    }

    @Override
    protected void onStop() {
        locationState.unregisterOnSharedPreferenceChangeListener(locationObserver);
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        if (mapPicker != null) mapPicker.close();
        super.onDestroy();
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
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
                ZwdBloodTheme.hapticDanger(stopLocation);
                if (horrorOverlay != null) horrorOverlay.triggerTraumaFlash(true);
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
                ZwdBloodTheme.hapticHeartbeat(radarCard);
                if (horrorOverlay != null) horrorOverlay.triggerTraumaFlash(true);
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
        boolean starting = SystemLocationService.starting();
        boolean stopping = SystemLocationService.stopping();
        boolean pending = SystemLocationService.cleanupPending(locationState);
        boolean canStop = SystemLocationService.hasSession(locationState) && !stopping;

        stopLocation.setEnabled(canStop);
        stopLocation.setText(SystemLocationService.stopLabel(locationState));
        ZwdUi.styleBrushButton(stopLocation, this,
                canStop ? ZwdDrawables.BrushButtonDrawable.Variant.DANGER
                        : ZwdDrawables.BrushButtonDrawable.Variant.SECONDARY,
                canStop ? R.color.danger_soft : R.color.field,
                canStop ? R.color.danger : R.color.text_muted,
                canStop ? R.color.blood_fresh : R.color.outline_subtle);

        boolean hasKey = !locationState.getString(SystemLocationService.CELL_KEY, "").isEmpty();
        cellKeyButton.setText(hasKey ? "● OpenCellID Key 已配置（点击修改）" : "设置 OpenCellID Key");

        String status = locationState.getString(SystemLocationService.STATUS, "系统虚拟定位未启用。");
        if (!active && !starting && !stopping && status.startsWith("正在")) {
            status = pending ? "上次定位会话已中断，可点击恢复系统定位设置。" : "系统虚拟定位未启用。";
        }
        locationStatus.setText(status);

        boolean alertState = pending || stopping || status.contains("失败")
                || status.contains("中断") || status.contains("待恢复");
        if (alertState) {
            locationStatus.setBackground(ZwdDrawables.omenBannerDrawable(this, true, 0x9622L));
            locationStatus.setTextColor(getColor(R.color.danger));
            locationStatus.setPadding(dp(24), dp(9), dp(12), dp(9));
        } else {
            locationStatus.setBackground(ZwdDrawables.inkTroughDrawable(this, active, 0x9621L));
            locationStatus.setTextColor(getColor(R.color.text_main));
            locationStatus.setPadding(dp(12), dp(9), dp(12), dp(10));
        }
        float dread = (active || starting) ? 0.92f : 0.28f;
        if (pageBackdrop != null) pageBackdrop.setBloodLevel(dread);
        if (horrorOverlay != null) horrorOverlay.setDreadLevel(dread);
        if (controlCardPlate != null) {
            controlCardPlate.bloodSeep(active ? 0.72f : 0.16f)
                    .crackLevel(active ? 0.72f : 0.16f)
                    .drips(active);
        }

        if (stopping) {
            topBar.setBadge("恢复中", R.color.warning_bg, R.color.warning_text, R.color.gold);
            radarCard.setStatus("恢复中", R.color.warning_bg, R.color.warning_text, R.color.gold, false);
        } else if (starting) {
            topBar.setBadge("启动中", R.color.warning_bg, R.color.warning_text, R.color.gold);
            radarCard.setStatus("启动中", R.color.warning_bg, R.color.warning_text, R.color.gold, true);
        } else if (active) {
            topBar.setBadge("遁形中", R.color.jade_soft, R.color.jade, R.color.jade);
            radarCard.setStatus("● 遁形中", R.color.jade_soft, R.color.jade, R.color.jade, true);
        } else if (pending) {
            topBar.setBadge("待恢复", R.color.warning_bg, R.color.warning_text, R.color.gold);
            radarCard.setStatus("待恢复", R.color.warning_bg, R.color.warning_text, R.color.gold, false);
        } else {
            topBar.setBadge("待命", R.color.field, R.color.text_muted, R.color.outline);
            radarCard.setStatus("待命", R.color.field, R.color.text_muted, R.color.outline, false);
        }
    }

    private void checkSystemLocation() {
        LocationManager manager = getSystemService(LocationManager.class);
        if (!SystemLocationService.running()) {
            showLocationCheck("系统虚拟定位未运行。请先点「启动 / 更新定位」。");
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

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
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
        AlertDialog dialog = ZwdUi.dialogBuilder(this, "系统定位查验", message)
                .setPositiveButton(android.R.string.ok, null).show();
        return ZwdUi.styleDialog(this, dialog);
    }

    private void configureCellLookup() {
        LinearLayout form = ZwdUi.column(this);
        form.setPadding(dp(20), dp(8), dp(20), dp(4));
        EditText key = new EditText(this);
        key.setSingleLine(true);
        key.setHint("OpenCellID API Key");
        key.setTextColor(getColor(R.color.text_main));
        key.setHintTextColor(getColor(R.color.text_muted));
        key.setMinHeight(dp(48));
        key.setPadding(dp(14), dp(8), dp(14), dp(10));
        key.setBackground(ZwdDrawables.inkTroughDrawable(this, false, 0x9641L));
        key.setOnFocusChangeListener((v, focused) ->
                v.setBackground(ZwdDrawables.inkTroughDrawable(this, focused, 0x9641L)));
        key.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        key.setText(locationState.getString(SystemLocationService.CELL_KEY, ""));
        ZwdUi.add(form, key, 0);

        AlertDialog settings = ZwdUi.dialogBuilder(this, "OpenCellID 基站匹配",
                        "请粘贴账户后台 API Access Tokens 中显示的完整 Token，包含 pk. 前缀。\n"
                                + "启用同步后，开始或更新定位会把选定坐标附近的范围发送给 OpenCellID。"
                                + "Key 保存在本机，仅提交给 OpenCellID。清空 Key 并保存即可移除。")
                .setView(form).setNegativeButton("取消", null)
                .setNeutralButton("获取 Key", (dialog, which) ->
                        open("https://docs.opencellid.org/docs/getting-started/first-lookup"))
                .setPositiveButton("保存", null).create();
        settings.show();
        ZwdUi.styleDialog(this, settings);
        settings.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            String value = value(key);
            if (!value.isEmpty() && (value.length() > 128 || !value.matches("(?:pk\\.)?[A-Za-z0-9_-]+"))) {
                key.setError("请从 OpenCellID 账户后台复制完整的 Token。");
                return;
            }
            locationState.edit().putString(SystemLocationService.CELL_KEY, value).apply();
            matchCell.setChecked(!value.isEmpty());
            radarCard.setLinkFlags(syncGoogle.isChecked(), matchCell.isChecked());
            renderLocationState();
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

    private EditText coordinateField(LinearLayout group, String title, String hint) {
        EditText input = ZwdUi.inputField(this, group, title, hint, 0);
        input.setInputType(InputType.TYPE_CLASS_NUMBER
                | InputType.TYPE_NUMBER_FLAG_SIGNED | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        return input;
    }

    private int dp(int value) {
        return ZwdDrawables.dp(this, value);
    }

    private static String value(EditText field) {
        return field.getText().toString().trim();
    }
}
