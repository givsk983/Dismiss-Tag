package io.github.appprivacyprofile;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.text.InputType;
import android.view.View;
import android.webkit.WebResourceRequest;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.EditText;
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

    private final Activity activity;
    private final Selection selection;
    private final SharedPreferences preferences;
    private final WebView map;
    private final AlertDialog dialog;
    private final Button osmTab;
    private final Button amapTab;
    private final Button amapSettings;
    private final Button confirm;
    private String latitude;
    private String longitude;
    private int zoom = 13;
    private String pageUrl;
    private String initializer;
    private boolean amap;
    private boolean ready;

    static void show(Activity activity, String latitude, String longitude, Selection selection) {
        new MapPicker(activity, latitude, longitude, selection);
    }

    private MapPicker(Activity activity, String latitude, String longitude, Selection selection) {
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

        LinearLayout content = new LinearLayout(activity);
        content.setOrientation(LinearLayout.VERTICAL);
        LinearLayout tabs = row(content);
        osmTab = action(tabs, "OpenStreetMap", () -> {
            if (amap) readPositionThen(() -> load(false));
        });
        amapTab = action(tabs, "高德地图", this::selectAmap);
        map = new WebView(activity);
        int height = (int) (activity.getResources().getDisplayMetrics().heightPixels * 0.46f);
        content.addView(map, new LinearLayout.LayoutParams(-1, height));
        LinearLayout actions = row(content);
        action(actions, "城市预设", this::chooseCity);
        action(actions, "重试底图", this::retry);
        amapSettings = action(actions, "高德设置", this::showAmapSettings);

        dialog = new AlertDialog.Builder(activity).setTitle("在地图上选点").setView(content)
                .setNegativeButton("取消", null).setPositiveButton("使用此坐标", null).create();
        dialog.setOnDismissListener(view -> {
            content.removeView(map);
            map.destroy();
        });
        dialog.show();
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
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri url = request.getUrl();
                if (request.isForMainFrame() && request.hasGesture()
                        && ("https://www.openstreetmap.org/copyright".equals(url.toString())
                        || "https://www.naturalearthdata.com/about/terms-of-use/".equals(url.toString()))) {
                    open(url.toString());
                }
                return request.isForMainFrame() || !amap || !"https".equals(url.getScheme())
                        || !"m.amap.com".equals(url.getHost());
            }

            @Override public void onPageFinished(WebView view, String url) {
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
                initializer = "startPicker(" + JSONObject.quote(url.toString()) + ")";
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
            ready = false;
            confirm.setEnabled(false);
            osmTab.setEnabled(amap);
            amapTab.setEnabled(!amap);
            amapSettings.setVisibility(amap ? View.VISIBLE : View.GONE);
            preferences.edit().putBoolean(AMAP_SELECTED, amap).apply();
            pageUrl = BASE_URL + (amap ? "amap" : "street");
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
                setAmapPoint(point.getString(0));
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
        map.evaluateJavascript("getSelection()", result -> {
            if (!dialog.isShowing()) return;
            readPosition(result);
            next.run();
        });
    }

    private void selectAmap() {
        if (hasAmapKey()) readPositionThen(() -> load(true));
        else showAmapSettings();
    }

    private boolean hasAmapKey() {
        return preferences.contains(KEY) && preferences.contains(SECURITY_CODE);
    }

    private void showAmapSettings() {
        LinearLayout fields = new LinearLayout(activity);
        fields.setOrientation(LinearLayout.VERTICAL);
        int padding = Math.round(activity.getResources().getDisplayMetrics().density * 24);
        fields.setPadding(padding, 0, padding, 0);
        EditText key = field(fields, "Web 端（JS API）Key", preferences.getString(KEY, ""));
        EditText code = field(fields, "安全密钥（jscode）", preferences.getString(SECURITY_CODE, ""));
        action(row(fields), "打开高德开放平台", () -> open(AMAP_CONSOLE));
        AlertDialog settings = new AlertDialog.Builder(activity).setTitle("高德地图")
                .setMessage("在应用内使用高德选址需要 Web 端 Key 和安全密钥。也可以打开官方坐标拾取器，复制坐标后回来粘贴。")
                .setView(fields).setNegativeButton("取消", null)
                .setNeutralButton("打开拾取器", (view, which) -> showAmapImport())
                .setPositiveButton("保存并打开", null).create();
        settings.show();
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
        EditText coordinates = new EditText(activity);
        coordinates.setSingleLine(true);
        coordinates.setHint("例如 116.404000,39.915000");
        coordinates.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        AlertDialog importer = new AlertDialog.Builder(activity).setTitle("粘贴高德坐标")
                .setMessage("复制拾取器显示的「经度,纬度」。高德未认证账号的坐标可能仅有两位小数。")
                .setView(coordinates).setNegativeButton("取消", null).setPositiveButton("使用此坐标", null).create();
        importer.show();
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
        new AlertDialog.Builder(activity).setTitle("使用城市预设").setItems(names, (view, selected) -> {
            latitude = cities[selected].latitude;
            longitude = cities[selected].longitude;
            finish();
        }).setNegativeButton("取消", null).show();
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

    private LinearLayout row(LinearLayout content) {
        LinearLayout row = new LinearLayout(activity);
        content.addView(row);
        return row;
    }

    private Button action(LinearLayout row, String text, Runnable event) {
        Button button = new Button(activity, null, android.R.attr.borderlessButtonStyle);
        button.setText(text);
        button.setAllCaps(false);
        button.setOnClickListener(view -> event.run());
        row.addView(button, new LinearLayout.LayoutParams(0, -2, 1));
        return button;
    }

    private EditText field(LinearLayout content, String hint, String value) {
        EditText field = new EditText(activity);
        field.setSingleLine(true);
        field.setHint(hint);
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        field.setText(value);
        content.addView(field);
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
