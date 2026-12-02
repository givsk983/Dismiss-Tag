package io.github.appprivacyprofile;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.icu.text.TimeZoneNames;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.text.format.Formatter;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.SearchView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import android.window.OnBackInvokedCallback;
import android.window.OnBackInvokedDispatcher;

import java.text.Collator;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;

public final class ProfileActivity extends Activity {
    private static final String FRAMEWORK_HELP =
            "请在支持 Modern API 101 或更新版本的 LSPosed 管理器启用模块，勾选目标应用，再重新打开此配置页。";
    private static final int MATCH = LinearLayout.LayoutParams.MATCH_PARENT;
    private static final int WRAP = LinearLayout.LayoutParams.WRAP_CONTENT;

    private ScrollView scroll;
    private LinearLayout picker;
    private LinearLayout editor;
    private LinearLayout footer;
    private LinearLayout carrierGroup;
    private Button chooseApp;
    private Button configuredEntry;
    private LinearLayout configuredPage;
    private ListView configuredApps;
    private ArrayAdapter<AppCatalog.Entry> configuredAdapter;
    private TextView configuredEmpty;
    private boolean showingConfigured;
    private int configuredPosition = -1;
    private int configuredOffset;
    private LinearLayout templateList;
    private Button createTemplate;
    private Button backToApps;
    private Button regionPicker;
    private OnBackInvokedCallback pageBack;
    private boolean pageBackRegistered;
    private Button saveButton;
    private Button appInfo;
    private Button updateButton;
    private Button updateDetails;
    private TextView updateStatus;
    private ReleaseUpdater.Update availableUpdate;
    private TextView homeLocationStatus;
    private Button homeLocationStop;
    private SharedPreferences locationState;
    private final SharedPreferences.OnSharedPreferenceChangeListener locationObserver =
            (preferences, key) -> renderHomeLocation();
    private TextView targetName;
    private TextView targetPackage;
    private TextView targetScope;
    private LinearLayout templateNameField;
    private EditText templateName;
    private Button templateApps;
    private Button deleteTemplate;
    private Button linkedTemplate;
    private TextView status;
    private TextView frameworkStatus;
    private TextView appListStatus;
    private Switch enabled;
    private Switch maskSim;
    private Switch maskFingerprint;
    private Switch maskUsage;
    private Switch protectLocation;
    private final Map<String, EditText> simFields = new java.util.LinkedHashMap<>();
    private ChoiceField carrier;
    private ChoiceField language;
    private ChoiceField timeZone;
    private String loadedPackage;
    private String templateId;
    private boolean templatePersisted;
    private String linkedTemplateId = "";
    private String linkedTemplateName = "";
    private String deviceId = "";
    private boolean available;
    private boolean dirty;
    private boolean saved;
    private boolean warning;
    private boolean populating;
    private boolean editing;
    private boolean resumed;
    private AppCatalog catalog;
    private ProfileTemplates templates;
    private int catalogRequest;
    private Runnable refreshOpenPicker;
    private String batchTemplateId;
    private Set<String> batchSelection;
    private String batchQuery = "";

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        locationState = SystemLocationService.state(this);

        LinearLayout page = column();
        page.setBackgroundColor(getColor(R.color.page));
        backToApps = button("‹  返回首页", this::navigateBack);
        styleButton(backToApps, R.color.field, R.color.accent, R.color.outline, 12);
        backToApps.setVisibility(View.GONE);
        LinearLayout.LayoutParams backLayout = new LinearLayout.LayoutParams(WRAP, WRAP);
        backLayout.setMarginStart(dp(18));
        backLayout.topMargin = dp(6);
        page.addView(backToApps, backLayout);
        if (Build.VERSION.SDK_INT >= 33) {
            pageBack = this::navigateBack;
        }
        scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        page.addView(scroll, new LinearLayout.LayoutParams(MATCH, 0, 1));
        LinearLayout content = column();
        content.setPadding(dp(18), dp(10), dp(18), dp(18));
        content.setFocusableInTouchMode(true);
        scroll.addView(content, new ScrollView.LayoutParams(MATCH, WRAP));
        setContentView(page);

        picker = column();
        add(content, picker, 0);
        buildHero(picker);
        buildSelector(picker);
        buildProjectLinks(picker);
        buildEditor(content);
        buildConfiguredPage(page);
        buildFooter(page);

        if (state != null) {
            showingConfigured = state.getBoolean("showing_configured");
            configuredPosition = state.getInt("configured_position", -1);
            configuredOffset = state.getInt("configured_offset");
        }
        if (state != null && (state.getString("target") != null || state.getString("template") != null)) {
            loadedPackage = state.getString("target");
            templateId = state.getString("template");
            templatePersisted = state.getBoolean("template_persisted");
            linkedTemplateId = state.getString("linked_template", "");
            linkedTemplateName = state.getString("linked_template_name", "");
            templateName.setText(state.getString("template_name", ""));
            available = state.getBoolean("available");
            deviceId = state.getString("device_id", "");
            populate(state.getBoolean("enabled"), state.getBoolean("sim"),
                    state.getString("country", ""), state.getString("language", ""),
                    state.getString("zone", ""), state.getBoolean("fingerprint"), state.getBoolean("usage"),
                    state.getBoolean("protect_location"));
            for (String key : SimProfile.KEYS) simFields.get(key).setText(state.getString("sim_" + key, ""));
            dirty = state.getBoolean("dirty");
            saved = state.getBoolean("saved");
            showTarget();
            setEditing(state.getBoolean("editing", true));
            showStatus(state.getString("status", ""), state.getBoolean("warning"));
            scroll.post(() -> scroll.scrollTo(0, state.getInt("scroll")));
            batchTemplateId = state.getString("batch_template");
            ArrayList<String> selection = state.getStringArrayList("batch_selection");
            if (selection != null) batchSelection = new HashSet<>(selection);
            batchQuery = state.getString("batch_query", "");
        }
        renderScreen();
    }

    @Override
    protected void onStart() {
        super.onStart();
        profileApplication().setObserver(this::updateConnection);
        profileApplication().updater.setObserver(this::renderUpdate);
        locationState.registerOnSharedPreferenceChangeListener(locationObserver);
        renderHomeLocation();
    }

    @Override
    protected void onStop() {
        profileApplication().setObserver(null);
        profileApplication().updater.setObserver(null);
        locationState.unregisterOnSharedPreferenceChangeListener(locationObserver);
        super.onStop();
    }

    @Override
    protected void onResume() {
        super.onResume();
        resumed = true;
        refreshCatalog();
    }

    @Override
    protected void onPause() {
        resumed = false;
        super.onPause();
    }

    @Override
    public void onBackPressed() {
        if (editing || showingConfigured) navigateBack();
        else super.onBackPressed();
    }

    private void buildHero(LinearLayout content) {
        LinearLayout hero = column();
        hero.setBackgroundResource(R.drawable.bg_hero);
        hero.setPadding(dp(18), dp(12), dp(18), dp(20));
        add(content, hero, 0);

        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView brand = text("坐 忘 道  ·  身 份 法 帖", 13, R.color.hero_badge, true);
        row.addView(brand, new LinearLayout.LayoutParams(0, WRAP, 1));
        Button help = button("设置帮助", () -> new AlertDialog.Builder(this)
                .setTitle("如何让配置生效")
                .setMessage("1. " + FRAMEWORK_HELP
                        + "\n\n2. 选择目标应用，启用配置并保存。"
                        + "\n\n3. 在系统应用信息中强行停止目标应用，再重新打开。")
                .setPositiveButton("知道了", null)
                .show());
        styleButton(help, R.color.hero_top, R.color.hero_badge, R.color.hero_rule, 8);
        row.addView(help, new LinearLayout.LayoutParams(WRAP, WRAP));
        add(hero, row, 0);

        LinearLayout identity = new LinearLayout(this);
        identity.setGravity(Gravity.CENTER_VERTICAL);
        ImageView tile = new ImageView(this);
        tile.setImageResource(R.drawable.ic_privacy);
        tile.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        identity.addView(tile, new LinearLayout.LayoutParams(dp(70), dp(70)));
        LinearLayout copy = column();
        LinearLayout.LayoutParams copyLayout = new LinearLayout.LayoutParams(0, WRAP, 1);
        copyLayout.setMarginStart(dp(14));
        identity.addView(copy, copyLayout);
        TextView title = heading(getString(R.string.app_name), 30, R.color.hero_text);
        title.setTypeface(Typeface.create("serif", Typeface.BOLD));
        add(copy, title, 0);
        add(copy, text("以假修真 · 随应用易形换面", 14, R.color.hero_muted, false), 5);
        add(hero, identity, 12);
        TextView motto = text("真亦假时假亦真", 19, R.color.hero_text, true);
        motto.setTypeface(Typeface.create("serif", Typeface.NORMAL));
        motto.setLetterSpacing(0.18f);
        add(hero, motto, 18);
        TextView tiles = text("红 中  /  白 板  /  发 财", 12, R.color.hero_badge, true);
        tiles.setLetterSpacing(0.12f);
        add(hero, tiles, 6);
    }

    private void buildSelector(LinearLayout content) {
        LinearLayout systemLocation = card(content, 14);
        add(systemLocation, heading("系统虚拟定位", 18, R.color.text_main), 0);
        Button openSystemLocation = button("系统定位与基站 · Root",
                () -> startActivity(new Intent(this, SystemLocationActivity.class)));
        styleButton(openSystemLocation, R.color.field, R.color.accent, R.color.outline, 12);
        add(systemLocation, openSystemLocation, 8);
        homeLocationStatus = text("", 13, R.color.text_muted, false);
        homeLocationStatus.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        add(systemLocation, homeLocationStatus, 8);
        homeLocationStop = button("停止定位", this::stopHomeLocation);
        styleButton(homeLocationStop, R.color.field, R.color.accent, R.color.outline, 12);
        add(systemLocation, homeLocationStop, 6);
        renderHomeLocation();

        LinearLayout selector = card(content, 14);
        add(selector, heading("入局 · 选择应用", 18, R.color.text_main), 0);
        frameworkStatus = text("", 13, R.color.text_muted, false);
        frameworkStatus.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        add(selector, frameworkStatus, 5);
        chooseApp = button("从已安装应用选择", this::chooseInstalledApp);
        chooseApp.setEnabled(false);
        styleButton(chooseApp, R.color.accent, R.color.on_accent, 0, 12);
        add(selector, chooseApp, 10);
        appListStatus = text("", 13, R.color.text_muted, false);
        appListStatus.setVisibility(View.GONE);
        add(selector, appListStatus, 6);

        LinearLayout shared = card(content, 10);
        add(shared, heading("配置模板", 18, R.color.text_main), 0);
        createTemplate = button("新建模板", () -> openTemplate(ProfileTemplates.newId(), false));
        createTemplate.setEnabled(false);
        styleButton(createTemplate, R.color.field, R.color.accent, R.color.outline, 12);
        add(shared, createTemplate, 8);
        templateList = column();
        add(shared, templateList, 4);
        renderTemplates();

        configuredEntry = button("已配置应用  ›", () -> {
            showingConfigured = true;
            configuredApps.setSelection(0);
            renderScreen();
        });
        styleButton(configuredEntry, R.color.surface, R.color.accent, R.color.outline, 12);
        add(content, configuredEntry, 10);
        renderAppCatalog();
    }

    private void buildConfiguredPage(LinearLayout page) {
        configuredPage = column();
        configuredPage.setPadding(dp(18), dp(10), dp(18), dp(18));
        page.addView(configuredPage, new LinearLayout.LayoutParams(MATCH, 0, 1));
        add(configuredPage, heading("已配置应用", 21, R.color.text_main), 0);

        FrameLayout results = new FrameLayout(this);
        configuredPage.addView(results, new LinearLayout.LayoutParams(MATCH, 0, 1));
        results.setPadding(0, dp(8), 0, 0);
        configuredApps = new ListView(this);
        configuredApps.setDivider(new ColorDrawable(android.graphics.Color.TRANSPARENT));
        configuredApps.setDividerHeight(dp(6));
        configuredApps.setDrawSelectorOnTop(true);
        results.addView(configuredApps, new FrameLayout.LayoutParams(MATCH, MATCH));

        configuredEmpty = text("正在读取应用列表…", 13, R.color.text_muted, false);
        configuredEmpty.setGravity(Gravity.CENTER);
        results.addView(configuredEmpty, new FrameLayout.LayoutParams(MATCH, MATCH));
        configuredApps.setEmptyView(configuredEmpty);
        configuredAdapter = appRows(false);
        configuredApps.setAdapter(configuredAdapter);
        configuredApps.setOnItemClickListener((parent, view, position, id) ->
                select(configuredAdapter.getItem(position).packageName));
    }

    private void renderHomeLocation() {
        boolean hasSession = SystemLocationService.hasSession(locationState);
        homeLocationStatus.setVisibility(hasSession ? View.VISIBLE : View.GONE);
        homeLocationStop.setVisibility(hasSession ? View.VISIBLE : View.GONE);
        homeLocationStop.setEnabled(!SystemLocationService.stopping());
        homeLocationStop.setText(SystemLocationService.stopLabel(locationState));
        if (SystemLocationService.stopping()) {
            homeLocationStatus.setText("正在恢复系统定位设置…");
        } else if (SystemLocationService.starting()) {
            homeLocationStatus.setText("正在启动系统虚拟定位…");
        } else if (SystemLocationService.running()) {
            homeLocationStatus.setText("系统虚拟定位运行中");
        } else if (hasSession) {
            homeLocationStatus.setText("系统定位待恢复");
        }
    }

    private void stopHomeLocation() {
        try {
            SystemLocationService.requestStop(this);
            homeLocationStop.setEnabled(false);
            homeLocationStatus.setText("正在恢复系统定位设置…");
        } catch (RuntimeException e) {
            toast("无法停止系统定位，请在定位页面重试。");
        }
    }

    private void buildProjectLinks(LinearLayout content) {
        LinearLayout project = card(content, 14);
        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.addView(heading("道牒 · 关于", 18, R.color.text_main),
                new LinearLayout.LayoutParams(0, WRAP, 1));
        TextView version = text("版本 " + BuildConfig.VERSION_NAME, 12, R.color.accent, true);
        version.setBackground(rounded(R.color.selected, 12, 0));
        version.setPadding(dp(10), dp(5), dp(10), dp(5));
        header.addView(version, new LinearLayout.LayoutParams(WRAP, WRAP));
        add(project, header, 0);

        updateButton = button("检查更新", () -> profileApplication().updater.check());
        styleButton(updateButton, R.color.accent, R.color.on_accent, 0, 14);
        add(project, updateButton, 12);
        updateStatus = text("", 13, R.color.text_muted, false);
        updateStatus.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        updateStatus.setVisibility(View.GONE);
        add(project, updateStatus, 6);
        updateDetails = button("查看更新详情", this::showUpdateDetails);
        styleButton(updateDetails, R.color.field, R.color.accent, R.color.outline, 12);
        updateDetails.setVisibility(View.GONE);
        add(project, updateDetails, 6);

        LinearLayout links = new LinearLayout(this);
        Button repository = button("GitHub 仓库", () -> openLink(ReleaseUpdater.REPOSITORY));
        Button channel = button("Telegram 频道", () -> openLink("https://t.me/mbazhuan"));
        styleButton(repository, R.color.field, R.color.accent, R.color.outline, 12);
        styleButton(channel, R.color.field, R.color.accent, R.color.outline, 12);
        LinearLayout.LayoutParams first = new LinearLayout.LayoutParams(0, MATCH, 1);
        first.setMarginEnd(dp(8));
        links.addView(repository, first);
        links.addView(channel, new LinearLayout.LayoutParams(0, MATCH, 1));
        add(project, links, 8);
    }

    private void openLink(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (ActivityNotFoundException e) {
            new AlertDialog.Builder(this).setMessage("没有可打开此链接的应用。")
                    .setPositiveButton("知道了", null).show();
        }
    }

    private void renderUpdate(boolean busy, String message, ReleaseUpdater.Update update) {
        availableUpdate = update;
        updateButton.setEnabled(!busy);
        updateButton.setText(busy ? "处理中…" : "检查更新");
        styleButton(updateButton, busy ? R.color.field : R.color.accent,
                busy ? R.color.text_muted : R.color.on_accent, 0, 14);
        updateStatus.setText(message);
        updateStatus.setVisibility(message.isEmpty() ? View.GONE : View.VISIBLE);
        updateDetails.setVisibility(!busy && update != null ? View.VISIBLE : View.GONE);
    }

    private void showUpdateDetails() {
        ReleaseUpdater.Update update = availableUpdate;
        if (update == null) return;
        String size = Formatter.formatShortFileSize(this, update.size);
        String notes = update.notes.isEmpty() ? "发布者未提供更新说明。" : update.notes;
        new AlertDialog.Builder(this)
                .setTitle("更新至 " + update.tag)
                .setMessage("下载大小 " + size + "。安装需要 Root 权限，并会重启应用。\n\n" + notes)
                .setNegativeButton("取消", null)
                .setPositiveButton("安装更新", (dialog, which) -> profileApplication().updater.install(update))
                .show();
    }

    private void buildEditor(LinearLayout content) {
        editor = column();
        editor.setVisibility(View.GONE);
        add(content, editor, 0);

        LinearLayout profile = card(editor, 0);
        targetName = heading("", 21, R.color.text_main);
        add(profile, targetName, 0);
        targetPackage = text("", 13, R.color.text_muted, false);
        targetPackage.setTextIsSelectable(true);
        add(profile, targetPackage, 3);
        targetScope = text("", 13, R.color.text_muted, true);
        add(profile, targetScope, 4);
        templateNameField = column();
        add(profile, templateNameField, 0);
        templateName = field(templateNameField, "模板名称", "例如 日本地区", 6);
        templateName.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence t, int start, int count, int after) {}
            public void onTextChanged(CharSequence t, int start, int before, int count) { markEdited(); }
            public void afterTextChanged(Editable t) {}
        });
        templateApps = button("选择应用", this::chooseTemplateApps);
        styleButton(templateApps, R.color.field, R.color.accent, R.color.outline, 12);
        add(profile, templateApps, 8);
        deleteTemplate = button("删除模板", this::confirmDeleteTemplate);
        styleButton(deleteTemplate, R.color.field, R.color.warning_text, R.color.outline, 12);
        add(profile, deleteTemplate, 6);
        linkedTemplate = button("编辑关联模板", () -> openTemplate(linkedTemplateId, true));
        styleButton(linkedTemplate, R.color.field, R.color.accent, R.color.outline, 12);
        add(profile, linkedTemplate, 8);
        enabled = toggle(profile, "启用配置", 10);
        enabled.setOnCheckedChangeListener((view, checked) -> markEdited());
        regionPicker = button("选择地区预设", this::chooseRegion);
        styleButton(regionPicker, R.color.field, R.color.accent, R.color.outline, 12);
        add(profile, regionPicker, 8);
        add(profile, text("将运营商、语言与地区和时区填入草稿。确认后点击保存。",
                13, R.color.text_muted, false), 4);

        LinearLayout sim = card(editor, 10);
        add(sim, heading("壹 · 易名换姓", 17, R.color.text_main), 0);
        maskSim = toggle(sim, "伪装 SIM 与运营商", 4);
        carrierGroup = column();
        add(sim, carrierGroup, 8);
        carrier = choice(carrierGroup, "显示给应用的运营商", 0, null,
                () -> Arrays.stream(CarrierProfile.values()).map(option -> option.country).collect(Collectors.toList()),
                code -> {
                    CarrierProfile option = CarrierProfile.forCountry(code);
                    return option.region + " · " + option.name + "（" + option.operator + "）";
                });
        carrier.setValue(CarrierProfile.US.country);
        add(carrierGroup, text("运营商字段留空时使用上方预设，身份字段留空时隐藏。",
                13, R.color.text_muted, false), 8);
        Button details = button("展开 / 收起 SIM 详细身份", () -> {});
        LinearLayout advanced = column();
        advanced.setVisibility(View.GONE);
        details.setOnClickListener(v -> advanced.setVisibility(
                advanced.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE));
        styleButton(details, R.color.selected, R.color.accent, R.color.outline, 6);
        add(carrierGroup, details, 10);
        add(carrierGroup, advanced, 0);
        String[] labels = {"运营商名称 / SPN", "运营商代码 / MCC + MNC", "SIM 国家码 / ISO",
                "用户识别码 / IMSI", "卡片序列号 / ICCID", "手机号码 / MSISDN", "用户组 / GID1", "用户组 / GID2"};
        String[] hints = {"留空使用预设名称", "5 或 6 位数字，例如 310260", "两位字母，例如 us",
                "14 或 15 位数字；留空隐藏", "18 至 22 位数字；留空隐藏", "+12025550123；留空隐藏", "十六进制；留空隐藏", "十六进制；留空隐藏"};
        for (int i = 0; i < SimProfile.KEYS.length; i++) {
            EditText input = field(advanced, labels[i], hints[i], 10);
            input.addTextChangedListener(new TextWatcher() {
                public void beforeTextChanged(CharSequence t, int start, int count, int after) {}
                public void onTextChanged(CharSequence t, int start, int before, int count) { markEdited(); }
                public void afterTextChanged(Editable t) {}
            });
            simFields.put(SimProfile.KEYS[i], input);
        }
        add(advanced, text("IMSI 的 MCC/MNC 前缀需与运营商一致。号码、IMSI 和 ICCID 由你指定；不会自动生成真实号码。系统权限限制仍然适用，双卡使用同一份伪装值。",
                12, R.color.text_muted, false), 10);
        maskSim.setOnCheckedChangeListener((view, checked) -> {
            carrierGroup.setVisibility(checked ? View.VISIBLE : View.GONE);
            markEdited();
        });

        LinearLayout region = card(editor, 10);
        add(region, heading("贰 · 移星换斗 · 语言与时区", 17, R.color.text_main), 0);
        language = choice(region, "语言与地区", 12, "跟随系统", ProfileActivity::languageTags,
                tag -> choiceLabel(Locale.forLanguageTag(tag).getDisplayName(), tag));
        TimeZoneNames zoneNames = TimeZoneNames.getInstance(Locale.getDefault());
        timeZone = choice(region, "时区", 12, "跟随系统", ZoneId::getAvailableZoneIds,
                id -> choiceLabel(zoneNames.getExemplarLocationName(id), id));

        LinearLayout fingerprint = card(editor, 10);
        add(fingerprint, heading("叁 · 隐去来处 · 设备隐私", 17, R.color.text_main), 0);
        maskFingerprint = toggle(fingerprint, "隔离设备标识", 6);
        add(fingerprint, text("为此应用分配独立的 Android ID，隐藏部分广告和无线网络标识。",
                13, R.color.text_muted, false), 0);
        maskUsage = toggle(fingerprint, "隐藏系统使用记录", 8);
        add(fingerprint, text("屏蔽 Android 使用统计和事件读取。", 13, R.color.text_muted, false), 0);
        protectLocation = toggle(fingerprint, "保护真实位置", 8);
        add(fingerprint, text("过滤受支持的系统定位结果，只接收带模拟标记的位置。"
                + "隐藏 Wi-Fi、基站和蓝牙扫描线索。应用仍可能使用 IP 地址或已有定位记录。",
                13, R.color.text_muted, false), 0);
        maskFingerprint.setOnCheckedChangeListener((view, checked) -> markEdited());
        maskUsage.setOnCheckedChangeListener((view, checked) -> markEdited());
        protectLocation.setOnCheckedChangeListener((view, checked) -> markEdited());
    }

    private void buildFooter(LinearLayout page) {
        footer = column();
        footer.setBackgroundColor(getColor(R.color.surface));
        footer.setElevation(dp(6));
        footer.setPadding(dp(18), dp(10), dp(18), dp(10));
        footer.setVisibility(View.GONE);
        add(page, footer, 0);

        status = text("", 13, R.color.text_muted, false);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        add(footer, status, 0);

        LinearLayout actions = new LinearLayout(this);
        appInfo = button("应用信息", this::openTargetSettings);
        styleButton(appInfo, R.color.field, R.color.accent, R.color.outline, 12);
        LinearLayout.LayoutParams infoLayout = new LinearLayout.LayoutParams(WRAP, WRAP);
        infoLayout.setMarginEnd(dp(8));
        actions.addView(appInfo, infoLayout);
        saveButton = button("保存配置", this::save);
        actions.addView(saveButton, new LinearLayout.LayoutParams(0, WRAP, 1));
        add(footer, actions, 8);
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putString("target", loadedPackage);
        state.putString("template", templateId);
        state.putBoolean("template_persisted", templatePersisted);
        state.putString("template_name", templateName.getText().toString());
        state.putString("linked_template", linkedTemplateId);
        state.putString("linked_template_name", linkedTemplateName);
        state.putString("batch_template", batchTemplateId);
        state.putString("batch_query", batchQuery);
        if (batchSelection != null) state.putStringArrayList("batch_selection", new ArrayList<>(batchSelection));
        state.putBoolean("available", available);
        state.putBoolean("enabled", enabled.isChecked());
        state.putBoolean("sim", maskSim.isChecked());
        for (String key : SimProfile.KEYS) state.putString("sim_" + key, simFields.get(key).getText().toString());
        state.putString("country", carrier.value);
        state.putString("language", language.value);
        state.putString("zone", timeZone.value);
        state.putBoolean("fingerprint", maskFingerprint.isChecked());
        state.putBoolean("usage", maskUsage.isChecked());
        state.putBoolean("protect_location", protectLocation.isChecked());
        state.putString("device_id", deviceId);
        state.putBoolean("dirty", dirty);
        state.putBoolean("saved", saved);
        state.putBoolean("warning", warning);
        state.putBoolean("editing", editing);
        state.putBoolean("showing_configured", showingConfigured);
        if (showingConfigured) {
            View first = configuredApps.getChildAt(0);
            state.putInt("configured_position", first == null ? configuredPosition : configuredApps.getFirstVisiblePosition());
            state.putInt("configured_offset", first == null ? configuredOffset : first.getTop());
        }
        state.putString("status", status.getText().toString());
        state.putInt("scroll", scroll.getScrollY());
    }

    private void chooseInstalledApp() {
        showAppPicker(null);
    }

    private void chooseTemplateApps() {
        try {
            ProfileTemplates current = profileApplication().templates().snapshot();
            if (current.name(templateId).isEmpty()) {
                showStatus("此模板已不存在。", true);
                return;
            }
            batchTemplateId = templateId;
            batchSelection = current.members(templateId);
            batchQuery = "";
            if (catalog != null) showAppPicker(templateId);
        } catch (RuntimeException e) {
            showStatus("暂时无法读取模板关联，请重试。", true);
        }
    }

    private void showAppPicker(String batchId) {
        boolean selectingApps = batchId != null;
        LinearLayout content = column();
        SearchView search = new SearchView(this);
        search.setIconifiedByDefault(false);
        search.setQueryHint("搜索应用名称或包名");
        add(content, search, 0);
        TextView selectionSummary = text("", 13, R.color.text_muted, false);
        if (selectingApps) {
            selectionSummary.setPadding(dp(16), 0, dp(16), dp(8));
            selectionSummary.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
            add(content, selectionSummary, 0);
            search.setQuery(batchQuery, false);
        }

        FrameLayout results = new FrameLayout(this);
        int height = Math.min(dp(420), getResources().getDisplayMetrics().heightPixels / 2);
        content.addView(results, new LinearLayout.LayoutParams(MATCH, height));
        ListView list = new ListView(this);
        results.addView(list, new FrameLayout.LayoutParams(MATCH, MATCH));
        TextView empty = text("没有匹配的应用", 14, R.color.text_muted, false);
        empty.setGravity(Gravity.CENTER);
        results.addView(empty, new FrameLayout.LayoutParams(MATCH, MATCH));
        list.setEmptyView(empty);

        ArrayAdapter<AppCatalog.Entry> adapter = appRows(selectingApps);
        list.setAdapter(adapter);
        Runnable updateSummary = () -> {
            if (!selectingApps) return;
            long unscoped = batchSelection.stream().filter(name -> Boolean.FALSE.equals(catalog.inScope(name))).count();
            boolean scopeUnknown = batchSelection.stream().anyMatch(name -> catalog.inScope(name) == null);
            selectionSummary.setText("已选 " + batchSelection.size() + " 个应用"
                    + (unscoped > 0 ? " · " + unscoped + " 个未在 LSPosed 勾选" : "")
                    + (scopeUnknown ? " · LSPosed 勾选状态未知" : ""));
        };
        Runnable updateResults = () -> {
            String query = search.getQuery().toString().trim().toLowerCase(Locale.ROOT);
            adapter.setNotifyOnChange(false);
            adapter.clear();
            List<AppCatalog.Entry> candidates = new ArrayList<>(catalog.installed);
            if (selectingApps) {
                Set<String> assigned = templates == null ? batchSelection : templates.members(batchId);
                for (AppCatalog.Entry app : catalog.configured) {
                    if (assigned.contains(app.packageName) && !candidates.contains(app)) candidates.add(app);
                }
            }
            for (AppCatalog.Entry app : candidates) {
                if (app.label.toLowerCase(Locale.ROOT).contains(query)
                        || app.packageName.toLowerCase(Locale.ROOT).contains(query)) {
                    adapter.add(app);
                }
            }
            adapter.notifyDataSetChanged();
            updateSummary.run();
        };
        search.setOnQueryTextListener(new SearchView.OnQueryTextListener() {
            @Override
            public boolean onQueryTextChange(String query) {
                if (selectingApps) batchQuery = query;
                updateResults.run();
                list.setSelection(0);
                return true;
            }

            @Override
            public boolean onQueryTextSubmit(String query) {
                search.clearFocus();
                return true;
            }
        });
        AlertDialog.Builder builder = new AlertDialog.Builder(this)
                .setTitle(selectingApps ? "批量选择应用" : "选择应用")
                .setView(content)
                .setNegativeButton("取消", null);
        if (selectingApps) builder.setPositiveButton("保存关联", null);
        AlertDialog dialog = builder.create();
        list.setOnItemClickListener((parent, view, position, id) -> {
            AppCatalog.Entry app = adapter.getItem(position);
            if (selectingApps) {
                if (!batchSelection.remove(app.packageName)) batchSelection.add(app.packageName);
                ((AppRow) view).bind(app);
                updateSummary.run();
            } else {
                dialog.dismiss();
                select(app.packageName);
            }
        });
        dialog.setOnDismissListener(ignored -> {
            refreshOpenPicker = null;
            if (selectingApps) clearBatchPicker();
        });
        refreshOpenPicker = updateResults;
        updateResults.run();
        content.setFocusableInTouchMode(true);
        content.requestFocus();
        dialog.show();
        if (selectingApps) {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> saveTemplateApps(batchId, dialog));
        }
    }

    private void clearBatchPicker() {
        batchTemplateId = null;
        batchSelection = null;
        batchQuery = "";
    }

    private void saveTemplateApps(String id, AlertDialog dialog) {
        Set<String> selected = new HashSet<>(batchSelection);
        try {
            ProfileTemplates current = profileApplication().templates().snapshot();
            long reassigned = selected.stream().map(current::assignedTo)
                    .filter(other -> !other.isEmpty() && !other.equals(id)).count();
            if (reassigned > 0) {
                new AlertDialog.Builder(this)
                        .setTitle("切换关联的模板？")
                        .setMessage("其中 " + reassigned + " 个应用正在使用其他模板。保存后，它们会改用当前模板。")
                        .setNegativeButton("取消", null)
                        .setPositiveButton("切换并保存", (confirmation, which) -> applyTemplateApps(id, selected, dialog))
                        .show();
            } else {
                applyTemplateApps(id, selected, dialog);
            }
        } catch (RuntimeException e) {
            toast("暂时无法读取模板关联，请重试。");
        }
    }

    private void applyTemplateApps(String id, Set<String> selected, AlertDialog dialog) {
        try {
            ProfileTemplates.Store store = profileApplication().templates();
            if (!store.assign(id, selected)) {
                toast("关联写入失败，请重试。");
                return;
            }
            templates = store.snapshot();
            dialog.dismiss();
            renderTemplates();
            showTarget();
            refreshCatalog();
            showStatus("已保存关联。请强行停止受影响的应用，再重新打开。", false);
        } catch (RuntimeException e) {
            toast("无法保存关联，请确认 LSPosed 已连接后重试。");
        }
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    private void refreshCatalog() {
        int request = ++catalogRequest;
        profileApplication().loadAppCatalog(result -> {
            if (request != catalogRequest || isFinishing() || isDestroyed()) return;
            if (result == null) {
                appListStatus.setText("暂时无法读取应用列表，请重新进入应用重试。");
                appListStatus.setVisibility(View.VISIBLE);
                return;
            }
            catalog = result;
            templates = result.templates;
            renderAppCatalog();
            renderTemplates();
            if (editing) showTarget();
            if (refreshOpenPicker != null) {
                refreshOpenPicker.run();
            } else if (resumed && batchTemplateId != null && templates != null) {
                if (templates.name(batchTemplateId).isEmpty()) clearBatchPicker();
                else showAppPicker(batchTemplateId);
            }
        });
    }

    private void renderTemplates() {
        templateList.removeAllViews();
        createTemplate.setEnabled(templates != null && profileApplication().isConnected());
        if (templates == null) {
            String message = "连接 LSPosed 后可管理配置模板。";
            if (profileApplication().isConnected()) {
                message = catalog == null ? "正在读取模板…" : "暂时无法读取模板，请重新打开应用。";
            }
            add(templateList, text(message, 13, R.color.text_muted, false), 4);
            return;
        }
        Map<String, String> names = templates.names();
        List<String> ids = new ArrayList<>(names.keySet());
        Collator collator = Collator.getInstance();
        ids.sort((first, second) -> collator.compare(names.get(first), names.get(second)));
        for (String id : ids) {
            Button item = button(names.get(id) + " · " + templates.members(id).size() + " 个应用"
                    + (templates.enabled(id) ? "" : " · 已关闭"), () -> openTemplate(id, true));
            styleButton(item, R.color.field, R.color.accent, R.color.outline, 12);
            add(templateList, item, 6);
        }
    }

    private void renderAppCatalog() {
        if (catalog == null) return;
        chooseApp.setEnabled(!catalog.installed.isEmpty());
        appListStatus.setVisibility(catalog.installedListUnavailable ? View.VISIBLE : View.GONE);
        appListStatus.setText("系统未提供安装列表，请检查本应用的应用列表访问权限。");
        if (catalog.installed.isEmpty()) {
            chooseApp.setText("暂时没有可选择的应用");
        } else {
            chooseApp.setText(catalog.installedListUnavailable ? "从已知应用选择" : "从已安装应用选择");
        }
        configuredEntry.setText("已配置应用 · " + catalog.configured.size() + " 个  ›");
        configuredEmpty.setText(!profileApplication().isConnected() ? "连接 LSPosed 后可查找以前保存的配置。"
                : catalog.configurationScanComplete ? "还没有已保存的应用配置。" : "部分配置暂时无法读取。");
        configuredAdapter.setNotifyOnChange(false);
        configuredAdapter.clear();
        configuredAdapter.addAll(catalog.configured);
        configuredAdapter.notifyDataSetChanged();
        if (configuredPosition >= 0 && !catalog.configured.isEmpty()) {
            configuredApps.setSelectionFromTop(Math.min(configuredPosition, catalog.configured.size() - 1),
                    configuredOffset);
            configuredPosition = -1;
        }
    }

    private ArrayAdapter<AppCatalog.Entry> appRows(boolean selectingApps) {
        return new ArrayAdapter<AppCatalog.Entry>(this, 0) {
            @Override
            public View getView(int position, View recycled, ViewGroup parent) {
                AppRow row = recycled instanceof AppRow ? (AppRow) recycled : new AppRow(selectingApps);
                if (recycled == null && parent == configuredApps) {
                    row.setBackground(rounded(R.color.field, 10, R.color.outline));
                }
                row.bind(getItem(position));
                return row;
            }
        };
    }

    private String scopeLabel(Boolean scoped) {
        return scoped == null ? "LSPosed 勾选状态未知" : scoped ? "LSPosed 已勾选" : "LSPosed 未勾选";
    }

    private final class AppRow extends LinearLayout {
        private final ImageView icon;
        private final TextView name;
        private final TextView packageName;
        private final TextView details;
        private final CheckBox checkBox;

        AppRow(boolean selectingApps) {
            super(ProfileActivity.this);
            setGravity(Gravity.CENTER_VERTICAL);
            setPadding(dp(12), dp(9), dp(12), dp(9));
            icon = new ImageView(ProfileActivity.this);
            icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            addView(icon, new LinearLayout.LayoutParams(dp(36), dp(36)));
            LinearLayout labels = column();
            LinearLayout.LayoutParams labelLayout = new LinearLayout.LayoutParams(0, WRAP, 1);
            labelLayout.setMarginStart(dp(12));
            addView(labels, labelLayout);
            name = text("", 15, R.color.text_main, true);
            packageName = text("", 12, R.color.text_muted, false);
            packageName.setSingleLine(true);
            packageName.setEllipsize(TextUtils.TruncateAt.MIDDLE);
            details = text("", 12, R.color.text_muted, false);
            add(labels, name, 0);
            add(labels, packageName, 2);
            add(labels, details, 3);
            checkBox = selectingApps ? new CheckBox(ProfileActivity.this) : null;
            if (checkBox != null) {
                checkBox.setClickable(false);
                checkBox.setFocusable(false);
                checkBox.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                addView(checkBox, new LinearLayout.LayoutParams(WRAP, WRAP));
            }
        }

        void bind(AppCatalog.Entry app) {
            icon.setImageDrawable(app.application == null ? getPackageManager().getDefaultActivityIcon()
                    : app.application.loadIcon(getPackageManager()));
            name.setText(app.label);
            packageName.setText(app.packageName);
            packageName.setVisibility(app.label.equals(app.packageName) ? View.GONE : View.VISIBLE);
            Boolean scoped = catalog.inScope(app.packageName);
            String configuration = app.templateName.isEmpty()
                    ? (app.configured ? " · 独立配置" : "") : " · 模板「" + app.templateName + "」";
            if (Boolean.FALSE.equals(app.enabled)) configuration += " · 已关闭";
            String installation = app.application == null ? " · 安装状态未确认" : "";
            details.setText(scopeLabel(scoped) + configuration + installation);
            details.setTextColor(getColor(Boolean.TRUE.equals(scoped) ? R.color.accent : R.color.text_muted));
            if (checkBox != null) {
                boolean selected = batchSelection.contains(app.packageName);
                checkBox.setChecked(selected);
                setContentDescription(app.label + "，" + (selected ? "已选" : "未选") + "，" + details.getText());
            }
        }
    }

    private void chooseRegion() {
        RegionPreset[] regions = RegionPreset.values();
        CharSequence[] labels = Arrays.stream(regions).map(RegionPreset::label).toArray(CharSequence[]::new);
        new AlertDialog.Builder(this)
                .setTitle("选择地区预设")
                .setItems(labels, (dialog, position) -> previewRegion(regions[position]))
                .setNegativeButton("取消", null)
                .show();
    }

    private void previewRegion(RegionPreset region) {
        List<String> conflicts = SimProfile.regionConflicts(readSimDraft(), region.carrier);
        if (conflicts.isEmpty()) {
            applyRegionDraft(region, conflicts);
            return;
        }
        String conflictList = conflicts.stream().map(key -> switch (key) {
            case "name" -> "运营商名称（SPN）";
            case "operator" -> "运营商代码（MCC/MNC）";
            case "iso" -> "SIM 国家码（ISO）";
            case "imsi" -> "用户识别码（IMSI）";
            default -> key;
        }).collect(Collectors.joining("\n"));
        new AlertDialog.Builder(this)
                .setTitle("预设与手填的 SIM 字段冲突")
                .setMessage("应用预设会清空草稿中的以下字段，保存后生效。\n\n" + conflictList)
                .setNegativeButton("取消", null)
                .setPositiveButton("应用到草稿", (dialog, which) -> applyRegionDraft(region, conflicts))
                .show();
    }

    private void applyRegionDraft(RegionPreset region, List<String> conflicts) {
        if (!available || !linkedTemplateId.isEmpty()) return;
        populating = true;
        enabled.setChecked(true);
        maskSim.setChecked(true);
        carrierGroup.setVisibility(View.VISIBLE);
        carrier.setValue(region.carrier.country);
        language.setValue(region.language);
        timeZone.setValue(region.timeZone);
        for (String key : conflicts) simFields.get(key).setText("");
        populating = false;
        markEdited();
    }

    private Map<String, String> readSimDraft() {
        Map<String, String> values = new HashMap<>();
        for (String key : SimProfile.KEYS) values.put(key, simFields.get(key).getText().toString());
        return values;
    }

    private void select(String name) {
        loadedPackage = name;
        templateId = null;
        available = profileApplication().isConnected();
        dirty = false;
        saved = false;
        deviceId = "";
        readTarget();
        setEditing(true);
    }

    private void openTemplate(String id, boolean persisted) {
        loadedPackage = null;
        templateId = id;
        templatePersisted = persisted;
        available = profileApplication().isConnected();
        dirty = false;
        saved = false;
        deviceId = "";
        readTarget();
        setEditing(true);
    }

    private void readTarget() {
        linkedTemplateId = "";
        linkedTemplateName = "";
        String message;
        boolean warn = false;
        try {
            if (templateId != null) {
                ProfileTemplates current = profileApplication().templates().snapshot();
                String name = current.name(templateId);
                if (templatePersisted && name.isEmpty()) {
                    available = false;
                    message = "此模板已不存在。";
                    warn = true;
                } else {
                    populating = true;
                    templateName.setText(name);
                    populating = false;
                    if (templatePersisted) {
                        populate(current.read(templateId));
                        message = "保存修改后，关联应用会在下次启动时使用新配置。";
                    } else {
                        populate(true, false, "", "", "", false, false, false);
                        message = "设置模板并保存后，即可批量勾选应用。";
                    }
                }
            } else {
                SharedPreferences individual = profileApplication().preferences(loadedPackage);
                ProfileTemplates current = profileApplication().templates().snapshot();
                linkedTemplateId = current.assignedTo(loadedPackage);
                linkedTemplateName = current.name(linkedTemplateId);
                Profile profile = current.effectiveProfile(loadedPackage, individual);
                deviceId = profile.deviceId;
                populate(profile);
                if (!linkedTemplateId.isEmpty()) {
                    message = "此应用正在使用模板「" + linkedTemplateName + "」。";
                } else {
                    message = individual.contains(Profile.KEY_ENABLED)
                            ? (profile.enabled ? "此应用的配置已启用" : "此应用的配置已关闭")
                            : "此应用尚未保存配置";
                }
            }
        } catch (IllegalArgumentException | ClassCastException e) {
            populate(false, false, "", "", "", false, false, false);
            message = "配置无法读取，可以重新填写并保存。";
            warn = true;
        } catch (RuntimeException e) {
            available = false;
            populate(false, false, "", "", "", false, false, false);
            message = profileApplication().isConnected() ? "远程配置暂时无法读取，请返回首页后重试。"
                    : profileApplication().connection();
            warn = true;
        }
        showTarget();
        showStatus(message, warn);
    }

    private void populate(Profile profile) {
        populate(profile.enabled, profile.maskSim, profile.carrier.country,
                profile.language, profile.timeZone, profile.maskFingerprint, profile.maskUsage, profile.protectLocation);
        populateSim(profile.sim);
    }

    private void populate(boolean isEnabled, boolean hideSim, String iso, String locale,
                          String zone, boolean hideFingerprint, boolean hideUsage, boolean shieldLocation) {
        populating = true;
        for (EditText field : simFields.values()) field.setText("");
        enabled.setChecked(isEnabled);
        maskSim.setChecked(hideSim);
        carrierGroup.setVisibility(hideSim ? View.VISIBLE : View.GONE);
        carrier.setValue(CarrierProfile.forCountry(iso).country);
        language.setValue(locale);
        timeZone.setValue(zone);
        maskFingerprint.setChecked(hideFingerprint);
        maskUsage.setChecked(hideUsage);
        protectLocation.setChecked(shieldLocation);
        populating = false;
    }

    private void populateSim(SimProfile sim) {
        populating = true;
        for (String key : SimProfile.KEYS) simFields.get(key).setText(sim.get(key));
        populating = false;
    }

    private void showTarget() {
        boolean editingTemplate = templateId != null;
        templateNameField.setVisibility(editingTemplate ? View.VISIBLE : View.GONE);
        templateApps.setVisibility(editingTemplate && templatePersisted ? View.VISIBLE : View.GONE);
        deleteTemplate.setVisibility(templateApps.getVisibility());
        linkedTemplate.setVisibility(linkedTemplateId.isEmpty() ? View.GONE : View.VISIBLE);
        targetScope.setVisibility(editingTemplate ? View.GONE : View.VISIBLE);
        if (editingTemplate) {
            targetName.setText(templatePersisted ? "编辑模板" : "新建模板");
            targetPackage.setVisibility(View.GONE);
            int count = templates == null ? 0 : templates.members(templateId).size();
            templateApps.setText("选择应用 · 已关联 " + count + " 个");
            return;
        }
        AppCatalog.Entry app = catalog == null ? null : catalog.byPackage.get(loadedPackage);
        targetName.setText(app == null ? loadedPackage : app.label);
        targetPackage.setText(loadedPackage);
        targetPackage.setVisibility(app == null || app.label.equals(loadedPackage) ? View.GONE : View.VISIBLE);
        Boolean scoped = catalog == null ? null : catalog.inScope(loadedPackage);
        targetScope.setText(Boolean.FALSE.equals(scoped) ? "LSPosed 未勾选，请在管理器中勾选此应用"
                : scopeLabel(scoped));
        targetScope.setTextColor(getColor(Boolean.FALSE.equals(scoped) ? R.color.warning_text : R.color.text_muted));
    }

    private void setEditing(boolean show) {
        editing = show;
        renderScreen();
        if (show || !showingConfigured) scroll.post(() -> scroll.scrollTo(0, 0));
    }

    private void renderScreen() {
        boolean subpage = editing || showingConfigured;
        if (Build.VERSION.SDK_INT >= 33 && pageBackRegistered != subpage) {
            OnBackInvokedDispatcher dispatcher = getOnBackInvokedDispatcher();
            if (subpage) {
                dispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, pageBack);
            } else {
                dispatcher.unregisterOnBackInvokedCallback(pageBack);
            }
            pageBackRegistered = subpage;
        }
        boolean list = showingConfigured && !editing;
        String destination = editing && showingConfigured ? "返回已配置应用" : "返回首页";
        backToApps.setText("‹  " + destination);
        backToApps.setContentDescription(destination);
        backToApps.setVisibility(subpage ? View.VISIBLE : View.GONE);
        scroll.setVisibility(list ? View.GONE : View.VISIBLE);
        configuredPage.setVisibility(list ? View.VISIBLE : View.GONE);
        picker.setVisibility(subpage ? View.GONE : View.VISIBLE);
        editor.setVisibility(editing ? View.VISIBLE : View.GONE);
        footer.setVisibility(editing ? View.VISIBLE : View.GONE);
    }

    private void navigateBack() {
        if (editing) {
            returnToPicker();
        } else if (showingConfigured) {
            showingConfigured = false;
            configuredPosition = -1;
            renderScreen();
        }
    }

    private void returnToPicker() {
        if (dirty) {
            new AlertDialog.Builder(this)
                    .setTitle("放弃未保存的修改？")
                    .setNegativeButton("继续编辑", null)
                    .setPositiveButton("放弃修改", (dialog, which) -> closeEditor())
                    .show();
        } else {
            closeEditor();
        }
    }

    private void closeEditor() {
        getSystemService(InputMethodManager.class).hideSoftInputFromWindow(editor.getWindowToken(), 0);
        editor.clearFocus();
        loadedPackage = null;
        templateId = null;
        linkedTemplateId = "";
        linkedTemplateName = "";
        dirty = false;
        clearBatchPicker();
        setEditing(false);
    }

    private void markEdited() {
        if (!populating && (loadedPackage != null || templateId != null) && available) {
            dirty = true;
            saved = false;
            showStatus("有未保存的修改", false);
        }
    }

    private void save() {
        if (!available || !linkedTemplateId.isEmpty()) return;
        try {
            if (templateId == null && maskFingerprint.isChecked() && deviceId.isEmpty()) {
                deviceId = Profile.newDeviceId();
            }
            Profile profile = new Profile(enabled.isChecked(), maskSim.isChecked(),
                    carrier.value, language.value, timeZone.value,
                    maskFingerprint.isChecked(), maskUsage.isChecked(), protectLocation.isChecked(), deviceId);
            profile.sim = new SimProfile(readSimDraft());
            if (profile.maskSim) profile.sim.validate(profile.carrier);
            if (profile.enabled && !profile.applies()) {
                showStatus("请至少选择一项要隐藏或替换的信息。", true);
                return;
            }
            if (templateId != null) {
                saveTemplate(profile);
            } else if (profile.save(profileApplication().preferences(loadedPackage))) {
                profileApplication().rememberConfiguredApp(loadedPackage, profile.enabled);
                if (catalog != null && catalog.recordSavedApp(loadedPackage, profile.enabled)) {
                    renderAppCatalog();
                } else {
                    refreshCatalog();
                }
                populate(profile);
                dirty = false;
                saved = true;
                showStatus("已保存。请强行停止目标应用，再重新打开。", false);
            } else {
                showStatus("写入失败，请重试。", true);
            }
        } catch (IllegalArgumentException e) {
            showStatus(e.getMessage(), true);
        } catch (RuntimeException e) {
            showStatus("无法写入远程配置，请确认 LSPosed 已连接后重试。", true);
        }
    }

    private void saveTemplate(Profile profile) {
        ProfileTemplates.Store store = profileApplication().templates();
        if (!store.save(templateId, templateName.getText().toString(), profile)) {
            showStatus("模板写入失败，请重试。", true);
            return;
        }
        boolean firstSave = !templatePersisted;
        templatePersisted = true;
        templates = store.snapshot();
        populate(profile);
        populating = true;
        templateName.setText(templates.name(templateId));
        populating = false;
        dirty = false;
        saved = true;
        renderTemplates();
        showTarget();
        refreshCatalog();
        showStatus(firstSave ? "模板已保存，可以批量选择应用。"
                : "模板已保存。请强行停止关联应用，再重新打开。", false);
        if (firstSave) chooseTemplateApps();
    }

    private void confirmDeleteTemplate() {
        String id = templateId;
        new AlertDialog.Builder(this)
                .setTitle("删除此模板？")
                .setMessage("关联应用会解除关联，并恢复各自原有的独立配置。")
                .setNegativeButton("取消", null)
                .setPositiveButton("删除模板", (dialog, which) -> {
                    try {
                        ProfileTemplates.Store store = profileApplication().templates();
                        if (!store.delete(id)) {
                            showStatus("删除失败，请重试。", true);
                            return;
                        }
                        templates = store.snapshot();
                        closeEditor();
                        renderTemplates();
                        refreshCatalog();
                        toast("模板已删除，请重新启动原来关联的应用。");
                    } catch (RuntimeException e) {
                        showStatus("无法删除模板，请确认 LSPosed 已连接后重试。", true);
                    }
                })
                .show();
    }

    private void openTargetSettings() {
        Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", loadedPackage, null));
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException e) {
            showStatus("请在系统设置中手动打开目标应用的信息页。", true);
        }
    }

    private ProfileApplication profileApplication() {
        return (ProfileApplication) getApplication();
    }

    private void updateConnection() {
        ProfileApplication app = profileApplication();
        frameworkStatus.setText(app.connection());
        if (!app.isConnected()) templates = null;
        renderTemplates();
        if (resumed) refreshCatalog();
        if (!editing || available == app.isConnected()) {
            return;
        }
        available = app.isConnected();
        if (!available) {
            showStatus(app.connection(), true);
        } else if (dirty) {
            showStatus("有未保存的修改", false);
        } else {
            readTarget();
        }
    }

    private void showStatus(String message, boolean warn) {
        warning = warn;
        boolean canEdit = available && linkedTemplateId.isEmpty();
        enabled.setEnabled(canEdit);
        regionPicker.setEnabled(canEdit);
        maskSim.setEnabled(canEdit);
        carrier.setEnabled(canEdit);
        for (EditText field : simFields.values()) field.setEnabled(canEdit);
        language.setEnabled(canEdit);
        timeZone.setEnabled(canEdit);
        maskFingerprint.setEnabled(canEdit);
        maskUsage.setEnabled(canEdit);
        protectLocation.setEnabled(canEdit);
        templateName.setEnabled(canEdit);
        templateApps.setEnabled(available && !dirty);
        deleteTemplate.setEnabled(available && !dirty);
        linkedTemplate.setEnabled(available);
        status.setText(message);
        status.setTextColor(getColor(warn ? R.color.warning_text : R.color.text_muted));
        status.setBackground(warn ? rounded(R.color.warning_bg, 10, 0) : null);
        status.setPadding(warn ? dp(10) : 0, warn ? dp(7) : 0, warn ? dp(10) : 0, warn ? dp(7) : 0);
        appInfo.setVisibility(templateId == null && available && !dirty && (saved || enabled.isChecked())
                ? View.VISIBLE : View.GONE);
        saveButton.setVisibility(linkedTemplateId.isEmpty() ? View.VISIBLE : View.GONE);
        saveButton.setEnabled(canEdit && dirty);
        saveButton.setText(saved ? "已保存" : templateId != null ? "保存模板" : "保存配置");
        styleButton(saveButton, saveButton.isEnabled() ? R.color.accent : R.color.field,
                saveButton.isEnabled() ? R.color.on_accent : R.color.text_muted, 0, 14);
    }

    private LinearLayout card(LinearLayout parent, int margin) {
        LinearLayout card = column();
        card.setBackground(rounded(R.color.surface, 6, R.color.outline));
        card.setPadding(dp(16), dp(14), dp(16), dp(14));
        add(parent, card, margin);
        return card;
    }

    private LinearLayout column() {
        LinearLayout group = new LinearLayout(this);
        group.setOrientation(LinearLayout.VERTICAL);
        return group;
    }

    private TextView heading(String title, int size, int color) {
        TextView view = text(title, size, color, true);
        view.setTypeface(Typeface.create("serif", Typeface.BOLD));
        if (Build.VERSION.SDK_INT >= 28) {
            view.setAccessibilityHeading(true);
        }
        return view;
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(getColor(color));
        if (bold) {
            view.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        }
        return view;
    }

    private Button button(String title, Runnable action) {
        Button view = new Button(this);
        view.setText(title);
        view.setAllCaps(false);
        view.setMinHeight(dp(48));
        view.setMinimumHeight(dp(48));
        view.setStateListAnimator(null);
        view.setOnClickListener(v -> action.run());
        return view;
    }

    private void styleButton(Button view, int fill, int ink, int stroke, int radius) {
        view.setTextSize(14);
        view.setTextColor(getColor(ink));
        view.setBackground(new RippleDrawable(ColorStateList.valueOf(
                (getColor(ink) & 0x00ffffff) | 0x26000000), rounded(fill, radius, stroke), null));
        view.setPadding(dp(12), dp(8), dp(12), dp(8));
    }

    private Switch toggle(LinearLayout parent, String title, int margin) {
        Switch view = new Switch(this);
        view.setText(title);
        view.setTextSize(15);
        view.setTextColor(getColor(R.color.text_main));
        view.setSwitchPadding(dp(16));
        view.setMinHeight(dp(48));
        add(parent, view, margin);
        return view;
    }

    private EditText field(LinearLayout parent, String label, String hint, int margin) {
        EditText view = new EditText(this);
        view.setId(View.generateViewId());
        view.setSingleLine(true);
        view.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        view.setTextSize(15);
        view.setTextColor(getColor(R.color.text_main));
        view.setHintTextColor(getColor(R.color.text_muted));
        view.setHint(hint);
        view.setSelectAllOnFocus(true);
        view.setMinHeight(dp(48));
        view.setBackground(rounded(R.color.field, 12, R.color.outline));
        view.setPadding(dp(12), dp(8), dp(12), dp(8));
        view.setOnFocusChangeListener((field, focused) ->
                field.setBackground(rounded(R.color.field, 12, focused ? R.color.accent : R.color.outline)));
        TextView caption = text(label, 14, R.color.text_main, true);
        caption.setLabelFor(view.getId());
        add(parent, caption, margin);
        add(parent, view, 5);
        return view;
    }

    private ChoiceField choice(LinearLayout parent, String title, int margin, String emptyLabel,
                               Supplier<Collection<String>> options, Function<String, String> label) {
        ChoiceField view = new ChoiceField(title, emptyLabel, options, label);
        view.setId(View.generateViewId());
        TextView caption = text(title, 14, R.color.text_main, true);
        caption.setLabelFor(view.getId());
        add(parent, caption, margin);
        add(parent, view, 5);
        return view;
    }

    private static Collection<String> languageTags() {
        List<String> tags = new ArrayList<>();
        for (Locale locale : Locale.getAvailableLocales()) {
            if (!locale.getLanguage().isEmpty()) {
                tags.add(locale.toLanguageTag());
            }
        }
        return tags;
    }

    private static String choiceLabel(String name, String code) {
        return name == null || name.isEmpty() || name.equals(code) ? code : name + "（" + code + "）";
    }

    private final class ChoiceField extends Button {
        private final String title;
        private final Supplier<Collection<String>> options;
        private final Function<String, String> label;
        private final String emptyLabel;
        private String value = "";

        ChoiceField(String title, String emptyLabel, Supplier<Collection<String>> options,
                    Function<String, String> label) {
            super(ProfileActivity.this);
            this.title = title;
            this.emptyLabel = emptyLabel;
            this.options = options;
            this.label = label;
            setAllCaps(false);
            setMinHeight(dp(48));
            setStateListAnimator(null);
            setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
            styleButton(this, R.color.field, R.color.text_main, R.color.outline, 12);
            if (emptyLabel != null) {
                setValue("");
            }
            setOnClickListener(view -> showChoices());
        }

        void setValue(String value) {
            this.value = value;
            setText((value.isEmpty() ? emptyLabel : label.apply(value)) + "  ▾");
        }

        private void showChoices() {
            Map<String, String> labels = new HashMap<>();
            for (String option : options.get()) {
                labels.put(option, label.apply(option));
            }
            if (!value.isEmpty()) {
                labels.put(value, label.apply(value));
            }
            List<String> keys = new ArrayList<>(labels.keySet());
            Collator collator = Collator.getInstance();
            keys.sort((left, right) -> collator.compare(labels.get(left), labels.get(right)));
            if (emptyLabel != null) {
                keys.add(0, "");
                labels.put("", emptyLabel);
            }

            AlertDialog.Builder dialogBuilder = new AlertDialog.Builder(ProfileActivity.this)
                    .setTitle("选择" + title)
                    .setNegativeButton("取消", null);
            if (emptyLabel == null) {
                CharSequence[] items = keys.stream().map(labels::get).toArray(CharSequence[]::new);
                dialogBuilder.setSingleChoiceItems(items, keys.indexOf(value), (dialog, position) -> {
                    choose(keys.get(position));
                    dialog.dismiss();
                }).show();
                return;
            }

            LinearLayout content = column();
            SearchView search = new SearchView(ProfileActivity.this);
            search.setIconifiedByDefault(false);
            search.setQueryHint("搜索" + title);
            add(content, search, 0);
            ListView list = new ListView(ProfileActivity.this);
            int height = Math.min(dp(360), getResources().getDisplayMetrics().heightPixels / 2);
            content.addView(list, new LinearLayout.LayoutParams(MATCH, height));
            list.setChoiceMode(ListView.CHOICE_MODE_SINGLE);
            ArrayAdapter<String> adapter = new ArrayAdapter<>(ProfileActivity.this,
                    android.R.layout.simple_list_item_single_choice);
            list.setAdapter(adapter);
            List<String> matches = new ArrayList<>();
            Consumer<String> updateResults = query -> {
                String term = query.trim().toLowerCase(Locale.ROOT);
                matches.clear();
                adapter.setNotifyOnChange(false);
                adapter.clear();
                for (String key : keys) {
                    String name = labels.get(key);
                    if (name.toLowerCase(Locale.ROOT).contains(term)) {
                        matches.add(key);
                        adapter.add(name);
                    }
                }
                list.clearChoices();
                adapter.notifyDataSetChanged();
                int selected = matches.indexOf(value);
                if (selected >= 0) {
                    list.setItemChecked(selected, true);
                }
                list.setSelection(term.isEmpty() && selected >= 0 ? selected : 0);
            };
            updateResults.accept("");
            search.setOnQueryTextListener(new SearchView.OnQueryTextListener() {
                @Override
                public boolean onQueryTextChange(String query) {
                    updateResults.accept(query);
                    return true;
                }

                @Override
                public boolean onQueryTextSubmit(String query) {
                    search.clearFocus();
                    return true;
                }
            });
            AlertDialog dialog = dialogBuilder.setView(content).create();
            list.setOnItemClickListener((parent, view, position, id) -> {
                choose(matches.get(position));
                dialog.dismiss();
            });
            dialog.show();
        }

        private void choose(String selection) {
            if (!selection.equals(value)) {
                setValue(selection);
                markEdited();
            }
        }
    }

    private GradientDrawable rounded(int fill, int radius, int outline) {
        GradientDrawable background = new GradientDrawable();
        background.setColor(getColor(fill));
        background.setCornerRadius(dp(radius));
        if (outline != 0) {
            background.setStroke(dp(1), getColor(outline));
        }
        return background;
    }

    private void add(LinearLayout parent, View child, int margin) {
        LinearLayout.LayoutParams layout = new LinearLayout.LayoutParams(MATCH, WRAP);
        layout.topMargin = dp(margin);
        parent.addView(child, layout);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

}
