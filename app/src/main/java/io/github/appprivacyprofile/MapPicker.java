package io.github.appprivacyprofile;

import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.location.Location;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.webkit.WebResourceRequest;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

final class MapPicker {
    private static final String BASE_URL = "https://appassets.androidplatform.net/dismisstag/map/";
    private static final String AMAP_CONSOLE = "https://console.amap.com/dev/key/app";
    private static final String AMAP_TOOL = "https://lbs.amap.com/tools/picker";
    private static final String KEY = "amap_key";
    private static final String SECURITY_CODE = "amap_security_code";
    private static final String AMAP_SELECTED = "amap_selected";

    interface Selection {
        void picked(String latitude, String longitude);
    }

    private final SystemLocationActivity activity;
    private final Selection selection;
    private final SharedPreferences preferences;
    private final WebView map;
    private final AlertDialog dialog;
    private final Button osmTab;
    private final Button amapTab;
    private final Button amapSettings;
    private final Button confirm;
    private final Button realLocationButton;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable waitForRestore = this::awaitLocationRestore;
    private RealLocationRequest locationRequest;
    private long restoreDeadline;
    private String latitude;
    private String longitude;
    private int zoom = 13;
    private String pageUrl;
    private String initializer;
    private boolean amap;
    private boolean amapRealCenter;
    private boolean ready;
    private int pageGeneration;

    MapPicker(SystemLocationActivity activity, String latitude, String longitude, Selection selection) {
        this.activity = activity;
        this.selection = selection;
        preferences = activity.getSharedPreferences("map_picker", Context.MODE_PRIVATE);
        try {
            Profile.validateCoordinate(latitude.trim(), 90, "纬度");
            Profile.validateCoordinate(longitude.trim(), 180, "经度");
            this.latitude = latitude.trim();
            this.longitude = longitude.trim();
        } catch (IllegalArgumentException invalid) {
            this.latitude = CityPreset.BEIJING.latitude;
            this.longitude = CityPreset.BEIJING.longitude;
            zoom = 11;
        }

        LinearLayout content = ZwdUi.column(activity);
        content.setPadding(dp(12), dp(8), dp(12), dp(4));
        content.setClipChildren(false);
        content.setClipToPadding(false);

        // Source switch bar using SealChipDrawable
        LinearLayout tabs = ZwdUi.row(activity);
        tabs.setClipChildren(false);
        tabs.setClipToPadding(false);
        content.addView(tabs, new LinearLayout.LayoutParams(-1, -2));
        osmTab = segmentTab(tabs, "OpenStreetMap", () -> {
            if (amap) readPositionThen(() -> load(false));
        }, 0);
        amapTab = segmentTab(tabs, "高德地图", this::selectAmap, 8);

        map = new WebView(activity);
        int height = (int) (activity.getResources().getDisplayMetrics().heightPixels * 0.46f);
        FrameLayout viewport = new FrameLayout(activity);
        viewport.setBackground(ZwdDrawables.tornFolio(
                        activity, ZwdDrawables.TornFolioDrawable.Style.CHARRED_PLAQUE,
                        R.color.charred_wood, R.color.outline)
                .seed(0x9701L)
                .stitches(true)
                .crackLevel(0.48f)
                .shadowOffset(3.5f, 4.5f));
        viewport.setPadding(dp(11), dp(11), dp(14), dp(15));
        viewport.addView(map, new FrameLayout.LayoutParams(-1, -1));

        realLocationButton = new Button(activity);
        realLocationButton.setAllCaps(false);
        realLocationButton.setStateListAnimator(null);
        realLocationButton.setText("◎ 回到真实位置");
        realLocationButton.setTextSize(12.5f);
        realLocationButton.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD));
        realLocationButton.setTextColor(activity.getColor(R.color.blood_fresh));
        realLocationButton.setMinHeight(dp(42));
        realLocationButton.setMinimumHeight(dp(42));
        realLocationButton.setBackground(ZwdDrawables.brushButton(activity,
                ZwdDrawables.BrushButtonDrawable.Variant.SECONDARY,
                R.color.charred_wood, R.color.blood_fresh, R.color.outline, 0x9711L));
        realLocationButton.setPadding(dp(14), 0, dp(14), dp(2));
        realLocationButton.setOnClickListener(view -> requestRealLocation());
        ZwdUi.attachRitualPress(realLocationButton);
        viewport.addView(realLocationButton, new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.END));

        LinearLayout.LayoutParams vpParams = new LinearLayout.LayoutParams(-1, height);
        vpParams.topMargin = dp(8);
        content.addView(viewport, vpParams);

        LinearLayout actions = ZwdUi.row(activity);
        LinearLayout.LayoutParams actionsParams = new LinearLayout.LayoutParams(-1, -2);
        actionsParams.topMargin = dp(8);
        content.addView(actions, actionsParams);
        pillAction(actions, "城市预设", this::chooseCity, 0);
        pillAction(actions, "重试底图", this::retry, 6);
        amapSettings = pillAction(actions, "高德设置", this::showAmapSettings, 6);

        dialog = ZwdUi.dialogBuilder(activity, "选定坐标", null).setView(content)
                .setNegativeButton("取消", null).setPositiveButton("使用此坐标", null).create();
        dialog.setOnDismissListener(view -> {
            main.removeCallbacks(waitForRestore);
            if (locationRequest != null) locationRequest.cancel();
            viewport.removeView(map);
            map.destroy();
            activity.onMapPickerDismissed(this);
        });
        dialog.show();
        ZwdUi.styleDialog(activity, dialog);
        confirm = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
        confirm.setOnClickListener(view -> map.evaluateJavascript("getSelection()", result -> {
            if (!dialog.isShowing()) return;
            if (readPosition(result)) finish();
            else toast(amap ? "请在高德地图中选择一个地点。" : "无法读取地图坐标，请重试底图。");
        }));
        map.getSettings().setJavaScriptEnabled(true);
        map.getSettings().setAllowFileAccess(false);
        map.getSettings().setAllowContentAccess(false);
        map.getSettings().setUserAgentString("DismissTag/" + BuildConfig.VERSION_NAME
                + " (https://github.com/givsk983/Dismiss-Tag)");
        map.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri url = request.getUrl();
                if (request.isForMainFrame() && request.hasGesture()
                        && ("https://www.openstreetmap.org/copyright".equals(url.toString())
                        || "https://www.naturalearthdata.com/about/terms-of-use/".equals(url.toString()))) {
                    open(url.toString());
                }
                return request.isForMainFrame() || !amap || !"https".equals(url.getScheme())
                        || !"m.amap.com".equals(url.getHost());
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                if (!dialog.isShowing() || !url.equals(pageUrl)) return;
                String current = pageUrl;
                view.evaluateJavascript(initializer, result -> {
                    if (dialog.isShowing() && current.equals(pageUrl)) {
                        ready = "true".equals(result);
                        confirm.setEnabled(ready);
                    }
                });
            }
        });
        load(preferences.getBoolean(AMAP_SELECTED, false) && hasAmapKey());
    }

    private void load(boolean useAmap) {
        if (!dialog.isShowing()) return;
        try {
            String page;
            if (useAmap) {
                page = readAsset(activity, "amap_picker.html");
                double[] center = AmapCoordinates.toAmap(activity, Double.parseDouble(longitude), Double.parseDouble(latitude));
                Uri url = Uri.parse("https://m.amap.com/picker/").buildUpon()
                        .appendQueryParameter("center", AmapCoordinates.decimal(center[0]) + "," + AmapCoordinates.decimal(center[1]))
                        .appendQueryParameter("zoom", Integer.toString(Math.max(3, Math.min(18, zoom))))
                        .appendQueryParameter("key", preferences.getString(KEY, ""))
                        .appendQueryParameter("jscode", preferences.getString(SECURITY_CODE, "")).build();
                initializer = "startPicker(" + JSONObject.quote(url.toString()) + "," + amapRealCenter + ")";
            } else {
                page = readAsset(activity, "location_picker.html");
                JSONArray cities = new JSONArray();
                for (CityPreset city : CityPreset.values()) {
                    cities.put(new JSONArray().put(city.label).put(Double.parseDouble(city.latitude))
                            .put(Double.parseDouble(city.longitude)));
                }
                initializer = "setInitialPosition(" + Double.parseDouble(latitude) + "," + Double.parseDouble(longitude)
                        + "," + zoom + "," + readAsset(activity, "offline_land.json") + "," + cities + ")";
            }
            amap = useAmap;
            if (!amap) amapRealCenter = false;
            ready = false;
            confirm.setEnabled(false);
            osmTab.setEnabled(amap);
            amapTab.setEnabled(!amap);
            ZwdUi.styleChip(osmTab, activity, !amap);
            ZwdUi.styleChip(amapTab, activity, amap);
            amapSettings.setVisibility(amap ? View.VISIBLE : View.GONE);
            FrameLayout.LayoutParams buttonLayout = (FrameLayout.LayoutParams) realLocationButton.getLayoutParams();
            buttonLayout.setMarginEnd(dp(6));
            buttonLayout.bottomMargin = dp(amap ? 58 : 50);
            realLocationButton.setLayoutParams(buttonLayout);
            preferences.edit().putBoolean(AMAP_SELECTED, amap).apply();
            pageUrl = BASE_URL + (amap ? "amap" : "street") + "/" + (++pageGeneration);
            map.getSettings().setDomStorageEnabled(amap);
            map.loadDataWithBaseURL(pageUrl, page, "text/html", "UTF-8", null);
        } catch (IOException | JSONException e) {
            toast("无法打开地图。");
        }
    }

    private boolean readPosition(String result) {
        try {
            JSONArray point = new JSONArray(result);
            if (amap) {
                if (point.length() == 0) return amapRealCenter;
                setAmapPoint(point.getString(0));
                amapRealCenter = false;
            } else {
                if (!point.getBoolean(2)) {
                    latitude = point.getString(0);
                    longitude = point.getString(1);
                }
                zoom = point.getInt(3);
            }
            return true;
        } catch (IOException | JSONException | IllegalArgumentException invalid) {
            return false;
        }
    }

    private void setAmapPoint(String text) throws IOException, JSONException {
        double[] point = AmapCoordinates.parse(text);
        double[] wgs = AmapCoordinates.toWgs84(activity, point[0], point[1]);
        latitude = AmapCoordinates.decimal(wgs[1]);
        longitude = AmapCoordinates.decimal(wgs[0]);
    }

    private void readPositionThen(Runnable next) {
        if (!ready) {
            next.run();
            return;
        }
        String current = pageUrl;
        map.evaluateJavascript("getSelection()", result -> {
            if (!dialog.isShowing() || !current.equals(pageUrl)) return;
            readPosition(result);
            next.run();
        });
    }

    void close() {
        dialog.dismiss();
    }

    private void requestRealLocation() {
        realLocationButton.setEnabled(false);
        if (GoogleFusedLocation.hasLocationPermission(activity)) onLocationPermissionResult();
        else activity.requestMapLocationPermission();
    }

    void onLocationPermissionResult() {
        if (!dialog.isShowing()) return;
        if (!GoogleFusedLocation.hasLocationPermission(activity)) {
            locationFailed("请授予位置权限后再试。");
            return;
        }
        LocationManager manager = activity.getSystemService(LocationManager.class);
        if (Build.VERSION.SDK_INT >= 28 && !manager.isLocationEnabled()) {
            locationFailed("请打开 Android 的位置开关后再试。");
            return;
        }
        if (!activity.hasVirtualLocation()) {
            findRealLocation();
            return;
        }
        AlertDialog restore = ZwdUi.dialogBuilder(activity, "停止虚拟定位？",
                        "停止虚拟定位后，将地图移到设备的真实位置。")
                .setNegativeButton("取消", null)
                .setPositiveButton("停止并定位", (view, which) -> stopVirtualLocation())
                .create();
        restore.setOnDismissListener(view -> {
            if (restoreDeadline == 0) realLocationButton.setEnabled(true);
        });
        restore.show();
        ZwdUi.styleDialog(activity, restore);
    }

    private void stopVirtualLocation() {
        if (!activity.restoreLocationForMap()) {
            locationFailed("无法停止虚拟定位，请稍后重试。");
            return;
        }
        realLocationButton.setText("正在恢复定位…");
        restoreDeadline = SystemClock.elapsedRealtime() + 40000;
        main.postDelayed(waitForRestore, 250);
    }

    private void awaitLocationRestore() {
        if (!dialog.isShowing()) return;
        if (!activity.hasVirtualLocation()) {
            restoreDeadline = 0;
            findRealLocation();
        } else if (SystemClock.elapsedRealtime() >= restoreDeadline) {
            restoreDeadline = 0;
            locationFailed("系统定位尚未恢复，请在系统定位页重试恢复。");
        } else {
            main.postDelayed(waitForRestore, 250);
        }
    }

    private void findRealLocation() {
        realLocationButton.setText("正在获取真实位置…");
        locationRequest = new RealLocationRequest(activity, this::showRealLocation);
        locationRequest.start();
    }

    private void showRealLocation(Location location) {
        locationRequest = null;
        if (location == null) {
            locationFailed("暂时无法获取真实位置，请稍后重试。");
            return;
        }
        latitude = AmapCoordinates.decimal(location.getLatitude());
        longitude = AmapCoordinates.decimal(location.getLongitude());
        zoom = 16;
        restoreLocationButton();
        if (amap || !ready) {
            amapRealCenter = amap;
            load(amap);
        } else {
            map.evaluateJavascript("setCenter(" + latitude + "," + longitude + "," + zoom + ")", null);
        }
    }

    private void locationFailed(String message) {
        restoreLocationButton();
        toast(message);
    }

    private void restoreLocationButton() {
        realLocationButton.setText("◎ 回到真实位置");
        realLocationButton.setEnabled(true);
    }

    private void selectAmap() {
        if (hasAmapKey()) readPositionThen(() -> load(true));
        else showAmapSettings();
    }

    private boolean hasAmapKey() {
        return preferences.contains(KEY) && preferences.contains(SECURITY_CODE);
    }

    private void showAmapSettings() {
        LinearLayout fields = ZwdUi.column(activity);
        fields.setPadding(dp(20), dp(8), dp(20), dp(4));
        EditText key = field(fields, "Web 端（JS API）Key", preferences.getString(KEY, ""), 0);
        EditText code = field(fields, "安全密钥（jscode）", preferences.getString(SECURITY_CODE, ""), 8);
        Button consoleBtn = ZwdUi.button(activity, "打开高德开放平台", () -> open(AMAP_CONSOLE));
        ZwdUi.styleSecondary(consoleBtn, activity);
        ZwdUi.add(fields, consoleBtn, 10);

        AlertDialog settings = ZwdUi.dialogBuilder(activity, "高德地图",
                        "在应用内使用高德选址需要 Web 端 Key 和安全密钥。也可以打开官方坐标拾取器，复制坐标后回来粘贴。")
                .setView(fields).setNegativeButton("取消", null)
                .setNeutralButton("打开拾取器", (view, which) -> showAmapImport())
                .setPositiveButton("保存并打开", null).create();
        settings.show();
        ZwdUi.styleDialog(activity, settings);
        settings.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            String token = key.getText().toString().trim();
            String secret = code.getText().toString().trim();
            if (!token.matches("[A-Za-z0-9_-]{1,128}") || !secret.matches("[A-Za-z0-9_-]{1,128}")) {
                toast("请填写高德 Web 端 Key 和安全密钥。");
                return;
            }
            preferences.edit().putString(KEY, token).putString(SECURITY_CODE, secret).apply();
            settings.dismiss();
            readPositionThen(() -> load(true));
        });
    }

    private void showAmapImport() {
        LinearLayout box = ZwdUi.column(activity);
        box.setPadding(dp(20), dp(8), dp(20), dp(4));
        EditText coordinates = field(box, "例如 116.404000,39.915000", "", 0);
        coordinates.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);

        AlertDialog importer = ZwdUi.dialogBuilder(activity, "粘贴高德坐标",
                        "复制拾取器显示的「经度,纬度」。高德未认证账号的坐标可能仅有两位小数。")
                .setView(box).setNegativeButton("取消", null).setPositiveButton("使用此坐标", null).create();
        importer.show();
        ZwdUi.styleDialog(activity, importer);
        importer.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            try {
                setAmapPoint(coordinates.getText().toString());
                importer.dismiss();
                finish();
            } catch (IllegalArgumentException invalid) {
                coordinates.setError(invalid.getMessage());
            } catch (IOException | JSONException e) {
                toast("无法转换高德坐标。");
            }
        });
        open(AMAP_TOOL);
    }

    private void chooseCity() {
        CityPreset[] cities = CityPreset.values();
        String[] names = new String[cities.length];
        for (int i = 0; i < cities.length; i++) names[i] = cities[i].label;
        ZwdUi.styleDialog(activity, ZwdUi.dialogBuilder(activity, "使用城市预设", null)
                .setItems(names, (view, selected) -> {
                    latitude = cities[selected].latitude;
                    longitude = cities[selected].longitude;
                    finish();
                }).setNegativeButton("取消", null).show());
    }

    private void retry() {
        if (!ready || amap) readPositionThen(() -> load(amap));
        else map.evaluateJavascript("retryTiles()", null);
    }

    private void finish() {
        selection.picked(latitude, longitude);
        dialog.dismiss();
    }

    private void open(String url) {
        try {
            activity.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (ActivityNotFoundException e) {
            toast("没有可打开该链接的浏览器。");
        }
    }

    private void toast(String message) {
        Toast.makeText(activity, message, Toast.LENGTH_SHORT).show();
    }

    private int dp(int value) {
        return ZwdDrawables.dp(activity, value);
    }

    private Button segmentTab(LinearLayout row, String text, Runnable event, int startMarginDp) {
        Button button = ZwdUi.button(activity, text, event);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
        lp.setMarginStart(dp(startMarginDp));
        row.addView(button, lp);
        return button;
    }

    private Button pillAction(LinearLayout row, String text, Runnable event, int startMarginDp) {
        Button button = ZwdUi.button(activity, text, event);
        button.setMinHeight(dp(40));
        button.setMinimumHeight(dp(40));
        button.setTextSize(12.5f);
        ZwdUi.styleBrushButton(button, activity, ZwdDrawables.BrushButtonDrawable.Variant.SECONDARY,
                R.color.field, R.color.blood_fresh, R.color.outline);
        button.setPadding(dp(10), dp(4), dp(10), dp(6));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, -2, 1);
        params.setMarginStart(dp(startMarginDp));
        row.addView(button, params);
        return button;
    }

    private EditText field(LinearLayout content, String hint, String value, int topMarginDp) {
        EditText field = new EditText(activity);
        field.setSingleLine(true);
        field.setHint(hint);
        field.setTextSize(14);
        field.setTextColor(activity.getColor(R.color.text_main));
        field.setHintTextColor(activity.getColor(R.color.text_muted));
        field.setMinHeight(dp(48));
        field.setPadding(dp(14), dp(8), dp(14), dp(10));
        long seed = hint == null ? 0x9731L : hint.hashCode();
        field.setBackground(ZwdDrawables.inkTroughDrawable(activity, false, seed));
        field.setOnFocusChangeListener((v, focused) ->
                v.setBackground(ZwdDrawables.inkTroughDrawable(activity, focused, seed)));
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        field.setText(value);
        ZwdUi.add(content, field, topMarginDp);
        return field;
    }

    static String readAsset(Context context, String name) throws IOException {
        try (InputStreamReader reader = new InputStreamReader(context.getAssets().open(name), StandardCharsets.UTF_8)) {
            StringBuilder result = new StringBuilder();
            char[] buffer = new char[4096];
            int length;
            while ((length = reader.read(buffer)) != -1) result.append(buffer, 0, length);
            return result.toString();
        }
    }
}
