package io.github.appprivacyprofile;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.icu.text.TimeZoneNames;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.text.format.Formatter;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.LinearInterpolator;
import android.view.inputmethod.InputMethodManager;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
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
    private static final int MATCH = ZwdUi.MATCH;
    private static final int WRAP = ZwdUi.WRAP;

    private static final int FILTER_ALL = 0;
    private static final int FILTER_ENABLED = 1;
    private static final int FILTER_DISABLED = 2;
    private static final int FILTER_UNSCOPED = 3;

    private ScrollView scroll;
    private ZwdUi.TopBar topBar;
    private ZwdStageHeader stageHeader;
    private ZwdDrawables.StageBackdropDrawable pageBackdrop;
    private ZwdHorrorOverlay horrorOverlay;
    private ZwdDrawables.TornDockDrawable footerBg;
    private ValueAnimator footerBleedAnim;
    private LinearLayout picker;
    private LinearLayout editor;
    private LinearLayout footer;
    private LinearLayout carrierGroup;

    // Home folk-horror ritual widgets
    private TextView frameworkTape;
    private LinearLayout chooseAppTile;
    private ZwdDrawables.TornFolioDrawable chooseAppPlate;
    private TextView chooseAppTag;
    private TextView chooseAppTitle;
    private TextView chooseAppSub;
    private TextView chooseAppArrow;
    private ZwdDrawables.TornFolioDrawable configuredTilePlate;
    private TextView configuredCountView;
    private ConfiguredIconsRow configuredIconsPreview;
    private int lastConfiguredCount;
    private ZwdDrawables.TornFolioDrawable locationTilePlate;
    private TextView locationTileBadge;
    private LinearLayout homeLocationHud;
    private TextView homeLocationStatus;
    private Button homeLocationStop;
    private TextView appListStatus;
    private TemplateRopeStrip templateStrip;
    private TextView templateCountBadge;
    private Button createTemplate;

    // Configured apps list page
    private LinearLayout configuredPage;
    private ListView configuredApps;
    private ArrayAdapter<AppCatalog.Entry> configuredAdapter;
    private TextView configuredEmpty;
    private ZwdUi.SearchBoxHolder configuredSearch;
    private final List<Button> configuredFilterChips = new ArrayList<>();
    private int configuredFilter = FILTER_ALL;
    private String configuredQuery = "";
    private boolean showingConfigured;
    private int configuredPosition = -1;
    private int configuredOffset;

    // Update & project footer
    private Button updateButton;
    private Button updateDetails;
    private TextView updateStatus;
    private ReleaseUpdater.Update availableUpdate;

    // Location observer
    private SharedPreferences locationState;
    private final SharedPreferences.OnSharedPreferenceChangeListener locationObserver =
            (preferences, key) -> renderHomeLocation();

    // Editor controls
    private ZwdDismissTagCard maskPreview;
    private LinearLayout templateNameField;
    private LinearLayout templateActionsRow;
    private EditText templateName;
    private Button templateApps;
    private Button deleteTemplate;
    private LinearLayout linkedTemplateBanner;
    private TextView linkedTemplateHint;
    private Button linkedTemplate;
    private Button regionPicker;
    private OnBackInvokedCallback pageBack;
    private boolean pageBackRegistered;
    private Button saveButton;
    private Button appInfo;
    private ZwdSlashStampView saveSeal;
    private TextView status;
    private ZwdSwitchRow enabled;
    private ZwdSwitchRow maskSim;
    private ZwdSwitchRow maskFingerprint;
    private ZwdSwitchRow maskUsage;
    private ZwdSwitchRow protectLocation;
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

        FrameLayout rootStack = new FrameLayout(this);
        LinearLayout page = ZwdUi.column(this);
        pageBackdrop = ZwdDrawables.stageBackdrop(this, "妄");
        page.setBackground(pageBackdrop);
        rootStack.addView(page, new FrameLayout.LayoutParams(MATCH, MATCH));

        horrorOverlay = new ZwdHorrorOverlay(this);
        rootStack.addView(horrorOverlay, new FrameLayout.LayoutParams(MATCH, MATCH));

        topBar = ZwdUi.topBar(this, "‹ 戏台", "", this::navigateBack);
        topBar.root.setVisibility(View.GONE);
        page.addView(topBar.root, new LinearLayout.LayoutParams(MATCH, WRAP));

        if (Build.VERSION.SDK_INT >= 33) {
            pageBack = this::navigateBack;
        }
        scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.setClipChildren(false);
        page.addView(scroll, new LinearLayout.LayoutParams(MATCH, 0, 1));

        LinearLayout content = ZwdUi.column(this);
        content.setPadding(0, 0, 0, dp(24));
        content.setClipChildren(false);
        content.setClipToPadding(false);
        content.setFocusableInTouchMode(true);
        scroll.addView(content, new ScrollView.LayoutParams(MATCH, WRAP));
        setContentView(rootStack);

        picker = ZwdUi.column(this);
        picker.setClipChildren(false);
        picker.setClipToPadding(false);
        ZwdUi.add(content, picker, 0);

        buildStageHeader(picker);
        scroll.setOnScrollChangeListener((v, scrollX, scrollY, oldScrollX, oldScrollY) -> {
            int y = editing ? 0 : scrollY;
            stageHeader.setScrollOffset(y);
            pageBackdrop.setScrollTension(Math.min(1f, Math.max(0f, y / ZwdDrawables.dpF(this, 360f))));
        });
        LinearLayout homeBody = ZwdUi.column(this);
        homeBody.setPadding(dp(14), dp(8), dp(14), dp(6));
        homeBody.setClipChildren(false);
        homeBody.setClipToPadding(false);
        ZwdUi.add(picker, homeBody, 0);

        buildHomeDeck(homeBody);
        buildTemplateGallery(homeBody);
        buildProjectLinks(homeBody);

        buildEditor(content);
        buildConfiguredPage(page);
        buildFooter(page);

        if (state != null) {
            showingConfigured = state.getBoolean("showing_configured");
            configuredPosition = state.getInt("configured_position", -1);
            configuredOffset = state.getInt("configured_offset");
            configuredFilter = state.getInt("configured_filter", FILTER_ALL);
            configuredQuery = state.getString("configured_query", "");
            configuredSearch.setQuery(configuredQuery);
            updateConfiguredFilterChips();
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
            populating = true;
            for (String key : SimProfile.KEYS) {
                simFields.get(key).setText(state.getString("sim_" + key, ""));
            }
            populating = false;
            dirty = state.getBoolean("dirty");
            saved = state.getBoolean("saved");
            showTarget();
            setEditing(state.getBoolean("editing", true));
            showStatus(state.getString("status", ""), state.getBoolean("warning"));
            updateMaskPreview(false);
            scroll.post(() -> scroll.scrollTo(0, state.getInt("scroll")));
            batchTemplateId = state.getString("batch_template");
            ArrayList<String> selection = state.getStringArrayList("batch_selection");
            if (selection != null) batchSelection = new HashSet<>(selection);
            batchQuery = state.getString("batch_query", "");
        }
        renderScreen();
        updateGlobalBloodAtmosphere();
    }

    @Override
    protected void onStart() {
        super.onStart();
        profileApplication().setObserver(this::updateConnection);
        profileApplication().updater.setObserver(this::renderUpdate);
        locationState.registerOnSharedPreferenceChangeListener(locationObserver);
        renderHomeLocation();
        if (editing && dirty) {
            updateFooterBleed(true);
        }
    }

    @Override
    protected void onStop() {
        profileApplication().setObserver(null);
        profileApplication().updater.setObserver(null);
        locationState.unregisterOnSharedPreferenceChangeListener(locationObserver);
        stopFooterBleedAnim();
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        stopFooterBleedAnim();
        super.onDestroy();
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

    private void showInfoDialog(String title, String detail) {
        ZwdUi.styleDialog(this, ZwdUi.dialogBuilder(this, title, detail)
                .setPositiveButton("知道了", null)
                .show());
    }

    private void buildStageHeader(LinearLayout parent) {
        stageHeader = new ZwdStageHeader(this,
                () -> showInfoDialog("LSPosed 框架状态",
                        profileApplication().connection() + "\n\n" + FRAMEWORK_HELP),
                () -> showInfoDialog("如何让配置生效",
                        "1. " + FRAMEWORK_HELP
                                + "\n\n2. 在「择人易形」选定目标应用，开启伪装并保存。"
                                + "\n\n3. 点击底部「应用信息」强行停止目标应用，再重新打开。"),
                this::recreate);
        stageHeader.setOnTraumaTrigger(() -> {
            if (horrorOverlay != null) horrorOverlay.triggerTraumaFlash(false);
        });
        ZwdUi.add(parent, stageHeader, 0);
    }

    private void buildHomeDeck(LinearLayout homeBody) {
        // Conditional exorcism omen banner (hidden when connected)
        frameworkTape = ZwdUi.text(this, "", 12.5f, R.color.danger, true);
        frameworkTape.setBackground(ZwdDrawables.omenBannerDrawable(this, true, 0x1101L));
        frameworkTape.setPadding(dp(26), dp(9), dp(14), dp(9));
        frameworkTape.setClickable(true);
        frameworkTape.setFocusable(true);
        frameworkTape.setOnClickListener(v -> showInfoDialog("等待连接 LSPosed", FRAMEWORK_HELP));
        frameworkTape.setVisibility(View.GONE);
        ZwdUi.add(homeBody, frameworkTape, 0);

        appListStatus = ZwdUi.text(this, "", 12.5f, R.color.danger, true);
        appListStatus.setBackground(ZwdDrawables.omenBannerDrawable(this, true, 0x1102L));
        appListStatus.setPadding(dp(26), dp(9), dp(14), dp(9));
        appListStatus.setVisibility(View.GONE);
        ZwdUi.add(homeBody, appListStatus, 8);

        // 1. Full-width diagonal blood-cloth hero action (breaks symmetric bento box)
        chooseAppTile = ZwdUi.column(this);
        chooseAppTile.setMinimumHeight(dp(134));
        chooseAppTile.setPadding(dp(18), dp(15), dp(22), dp(22));
        chooseAppTile.setRotation(-0.9f);
        chooseAppTile.setClickable(true);
        chooseAppTile.setFocusable(true);
        chooseAppTile.setEnabled(false);
        chooseAppTile.setOnClickListener(v -> {
            ZwdBloodTheme.hapticShudder(v);
            if (horrorOverlay != null) horrorOverlay.triggerTraumaFlash(false);
            chooseInstalledApp();
        });
        ZwdUi.attachRitualPress(chooseAppTile);

        LinearLayout heroTopRow = ZwdUi.row(this);
        heroTopRow.setGravity(Gravity.CENTER_VERTICAL);
        chooseAppTag = ZwdUi.skewBadge(this, "入局", R.color.hero_top, R.color.hero_badge, R.color.blood_fresh);
        heroTopRow.addView(chooseAppTag, new LinearLayout.LayoutParams(WRAP, WRAP));
        View heroSp = new View(this);
        heroTopRow.addView(heroSp, new LinearLayout.LayoutParams(0, 1, 1f));
        chooseAppArrow = ZwdUi.text(this, "▸ 择一入局", 13, R.color.on_accent, true);
        chooseAppArrow.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD));
        heroTopRow.addView(chooseAppArrow, new LinearLayout.LayoutParams(WRAP, WRAP));
        chooseAppTile.addView(heroTopRow, new LinearLayout.LayoutParams(MATCH, WRAP));

        chooseAppTitle = ZwdUi.heading(this, "择 人 易 形", 24, R.color.on_accent);
        chooseAppTitle.setLetterSpacing(0.14f);
        ZwdUi.add(chooseAppTile, chooseAppTitle, 10);

        chooseAppSub = ZwdUi.text(this, "正在读取应用列表…", 12.5f, R.color.on_accent, false);
        chooseAppSub.setAlpha(0.86f);
        ZwdUi.add(chooseAppTile, chooseAppSub, 4);

        applyChooseAppTileStyle(false);
        ZwdUi.add(homeBody, chooseAppTile, 4);

        // 2. Asymmetric staggered hanging talismans row (NO horizontal alignment)
        LinearLayout deck = ZwdUi.row(this);
        deck.setClipChildren(false);
        deck.setClipToPadding(false);
        ZwdUi.add(homeBody, deck, 14);

        // Left hanging funeral talisman slip: Configured Apps
        LinearLayout configuredTile = ZwdUi.column(this);
        configuredTilePlate = ZwdDrawables.tornFolio(
                        this, ZwdDrawables.TornFolioDrawable.Style.FUNERAL_SLIP,
                        R.color.talisman_paper, R.color.outline)
                .seed(0x1201L)
                .watermark("局")
                .stitches(true)
                .hangingCord(true, true)
                .sideBite(true);
        configuredTile.setBackground(configuredTilePlate);
        configuredTile.setPadding(dp(15), dp(18), dp(18), dp(22));
        configuredTile.setRotation(-2.0f);
        configuredTile.setClickable(true);
        configuredTile.setFocusable(true);
        configuredTile.setOnClickListener(v -> {
            showingConfigured = true;
            configuredApps.setSelection(0);
            renderScreen();
        });
        ZwdUi.attachRitualPress(configuredTile);

        LinearLayout cfgTop = ZwdUi.row(this);
        cfgTop.setGravity(Gravity.CENTER_VERTICAL);
        TextView cfgTitle = ZwdUi.heading(this, "已入局", 15.5f, R.color.text_main);
        cfgTop.addView(cfgTitle, new LinearLayout.LayoutParams(0, WRAP, 1f));

        configuredCountView = ZwdUi.heading(this, "0", 26, R.color.blood_fresh);
        cfgTop.addView(configuredCountView, new LinearLayout.LayoutParams(WRAP, WRAP));
        configuredTile.addView(cfgTop, new LinearLayout.LayoutParams(MATCH, WRAP));

        configuredIconsPreview = new ConfiguredIconsRow(this);
        configuredIconsPreview.setGravity(Gravity.CENTER_VERTICAL);
        ZwdUi.add(configuredTile, configuredIconsPreview, 10);
        renderConfiguredPreview(null);

        LinearLayout.LayoutParams cfgLp = new LinearLayout.LayoutParams(0, WRAP, 1.08f);
        cfgLp.setMarginEnd(dp(10));
        deck.addView(configuredTile, cfgLp);

        // Right hanging charred shrine plaque (dropped lower by 20dp): System Location
        LinearLayout locationTile = ZwdUi.column(this);
        locationTilePlate = ZwdDrawables.tornFolio(
                        this, ZwdDrawables.TornFolioDrawable.Style.CHARRED_PLAQUE,
                        R.color.charred_wood, R.color.outline)
                .seed(0x1202L)
                .watermark("遁")
                .hangingCord(true, false)
                .stitches(true)
                .sideBite(true);
        locationTile.setBackground(locationTilePlate);
        locationTile.setPadding(dp(15), dp(18), dp(18), dp(20));
        locationTile.setRotation(2.3f);
        locationTile.setClickable(true);
        locationTile.setFocusable(true);
        locationTile.setOnClickListener(v -> startActivity(new Intent(this, SystemLocationActivity.class)));
        ZwdUi.attachRitualPress(locationTile);

        TextView locTitle = ZwdUi.heading(this, "移形换位", 16f, R.color.text_main);
        locationTile.addView(locTitle, new LinearLayout.LayoutParams(MATCH, WRAP));

        locationTileBadge = ZwdUi.skewBadge(this, "Root 遁法", R.color.field, R.color.text_muted, R.color.outline);
        LinearLayout.LayoutParams locBadgeLp = new LinearLayout.LayoutParams(WRAP, WRAP);
        locBadgeLp.topMargin = dp(10);
        locationTile.addView(locationTileBadge, locBadgeLp);

        LinearLayout.LayoutParams locLp = new LinearLayout.LayoutParams(0, WRAP, 1.0f);
        locLp.topMargin = dp(20);
        deck.addView(locationTile, locLp);

        // 3. Conditional active location quick-stop blood tether HUD
        homeLocationHud = ZwdUi.row(this);
        homeLocationHud.setGravity(Gravity.CENTER_VERTICAL);
        homeLocationHud.setBackground(ZwdDrawables.tornFolio(
                        this, ZwdDrawables.TornFolioDrawable.Style.BLOOD_CLOTH,
                        R.color.accent_soft, R.color.blood_fresh)
                .seed(0x1203L)
                .misregistered(true)
                .bloodSeep(0.95f)
                .crackLevel(0.85f)
                .drips(true)
                .shadowOffset(3, 4));
        homeLocationHud.setPadding(dp(16), dp(12), dp(18), dp(18));
        homeLocationHud.setVisibility(View.GONE);

        homeLocationStatus = ZwdUi.text(this, "", 12.5f, R.color.hero_text, true);
        homeLocationStatus.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        homeLocationHud.addView(homeLocationStatus, new LinearLayout.LayoutParams(0, WRAP, 1f));

        homeLocationStop = ZwdUi.button(this, "停止", this::stopHomeLocation);
        homeLocationStop.setMinHeight(dp(40));
        homeLocationStop.setMinimumHeight(dp(40));
        homeLocationStop.setMinWidth(0);
        homeLocationStop.setMinimumWidth(0);
        ZwdUi.styleDanger(homeLocationStop, this);
        homeLocationStop.setPadding(dp(16), dp(6), dp(16), dp(7));
        LinearLayout.LayoutParams stopLp = new LinearLayout.LayoutParams(WRAP, WRAP);
        stopLp.setMarginStart(dp(10));
        homeLocationHud.addView(homeLocationStop, stopLp);

        ZwdUi.add(homeBody, homeLocationHud, 12);
        renderHomeLocation();
    }

    private void applyChooseAppTileStyle(boolean enabledState) {
        chooseAppPlate = ZwdDrawables.tornFolio(
                        this,
                        enabledState
                                ? ZwdDrawables.TornFolioDrawable.Style.BLOOD_CLOTH
                                : ZwdDrawables.TornFolioDrawable.Style.CHARRED_PLAQUE,
                        enabledState ? R.color.accent_soft : R.color.surface,
                        enabledState ? R.color.blood_fresh : R.color.outline)
                .seed(0x1199L)
                .shadowColor(enabledState ? R.color.accent_deep : R.color.ink_hard)
                .watermark("皮")
                .watermarkColor(enabledState ? R.color.on_accent : R.color.text_main, enabledState ? 28 : 16)
                .misregistered(enabledState)
                .bloodSeep(enabledState ? 0.72f : 0f)
                .crackLevel(enabledState ? 0.65f : 0.15f)
                .drips(enabledState)
                .stitches(enabledState)
                .sideBite(true);
        chooseAppTile.setBackground(chooseAppPlate);
        chooseAppTitle.setTextColor(getColor(enabledState ? R.color.on_accent : R.color.text_muted));
        chooseAppSub.setTextColor(getColor(enabledState ? R.color.on_accent : R.color.text_muted));
        chooseAppArrow.setTextColor(getColor(enabledState ? R.color.hero_badge : R.color.text_muted));
        ZwdUi.styleSkewBadge(chooseAppTag, this,
                enabledState ? R.color.hero_top : R.color.field,
                enabledState ? R.color.hero_badge : R.color.text_muted,
                enabledState ? R.color.blood_fresh : R.color.outline, false);
    }

    private void renderConfiguredPreview(List<AppCatalog.Entry> entries) {
        configuredIconsPreview.removeAllViews();
        if (entries == null || entries.isEmpty()) {
            TextView emptyChip = ZwdUi.skewBadge(this, "尚无皮囊", R.color.field, R.color.text_muted, R.color.outline_subtle);
            emptyChip.setTextSize(10.5f);
            configuredIconsPreview.addView(emptyChip, new LinearLayout.LayoutParams(WRAP, WRAP));
            return;
        }
        int show = Math.min(3, entries.size());
        int size = dp(26);
        for (int i = 0; i < show; i++) {
            AppCatalog.Entry entry = entries.get(i);
            ImageView img = new ImageView(this);
            img.setImageDrawable(entry.application == null
                    ? getPackageManager().getDefaultActivityIcon()
                    : entry.application.loadIcon(getPackageManager()));
            Boolean scoped = catalog == null ? null : catalog.inScope(entry.packageName);
            int iconState = Boolean.FALSE.equals(scoped)
                    ? ZwdDrawables.ICON_SEVERED
                    : (Boolean.TRUE.equals(entry.enabled) ? ZwdDrawables.ICON_BOUND : ZwdDrawables.ICON_IDLE);
            img.setBackground(ZwdDrawables.woundIconFrameDrawable(this, iconState, entry.packageName.hashCode()));
            img.setPadding(dp(2), dp(2), dp(2), dp(2));
            img.setRotation(i == 0 ? -4f : (i == 1 ? 3f : -2f));
            img.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
            if (i > 0) lp.setMarginStart(dp(5));
            lp.topMargin = (i % 2 == 1) ? dp(4) : 0;
            configuredIconsPreview.addView(img, lp);
        }
        if (entries.size() > 3) {
            TextView more = ZwdUi.text(this, "+" + (entries.size() - 3), 11.5f, R.color.blood_fresh, true);
            LinearLayout.LayoutParams moreLp = new LinearLayout.LayoutParams(WRAP, WRAP);
            moreLp.setMarginStart(dp(5));
            configuredIconsPreview.addView(more, moreLp);
        }
    }

    private void buildTemplateGallery(LinearLayout homeBody) {
        LinearLayout headerWrap = ZwdUi.column(this);
        headerWrap.setClipChildren(false);
        headerWrap.setClipToPadding(false);
        ZwdUi.add(homeBody, headerWrap, 20);

        templateCountBadge = ZwdUi.skewBadge(this, "0", R.color.field, R.color.text_muted, R.color.outline);
        createTemplate = ZwdUi.button(this, "+ 造新面", () -> openTemplate(ProfileTemplates.newId(), false));
        createTemplate.setEnabled(false);
        createTemplate.setMinHeight(dp(36));
        createTemplate.setMinimumHeight(dp(36));
        createTemplate.setMinWidth(0);
        createTemplate.setMinimumWidth(0);
        createTemplate.setSingleLine(true);
        ZwdUi.styleBrushButton(createTemplate, this, ZwdDrawables.BrushButtonDrawable.Variant.SECONDARY,
                R.color.charred_wood, R.color.blood_fresh, R.color.outline);
        createTemplate.setPadding(dp(12), dp(4), dp(12), dp(5));

        LinearLayout templateTrailing = ZwdUi.row(this);
        templateTrailing.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams badgeTrailingLp = new LinearLayout.LayoutParams(WRAP, WRAP);
        badgeTrailingLp.setMarginEnd(dp(6));
        templateTrailing.addView(templateCountBadge, badgeTrailingLp);
        templateTrailing.addView(createTemplate, new LinearLayout.LayoutParams(WRAP, WRAP));

        headerWrap.addView(ZwdUi.sectionRibbon(this, "面", "共用假面", templateTrailing,
                () -> showInfoDialog("假面 · 共用模板",
                        "多个应用共用同一套伪装参数，修改模板即可同步影响关联应用。\n\n"
                                + "每个应用仅受一个模板统御；取消勾选或删除模板后，会恢复各自原有的独立配置。")));

        HorizontalScrollView scroller = new HorizontalScrollView(this);
        scroller.setHorizontalScrollBarEnabled(false);
        scroller.setClipChildren(false);
        scroller.setClipToPadding(false);
        ZwdUi.add(homeBody, scroller, 4);

        templateStrip = new TemplateRopeStrip(this);
        templateStrip.setClipChildren(false);
        templateStrip.setClipToPadding(false);
        templateStrip.setPadding(dp(4), dp(8), dp(12), dp(16));
        scroller.addView(templateStrip, new FrameLayout.LayoutParams(WRAP, WRAP));

        renderTemplates();
    }

    private void buildConfiguredPage(LinearLayout page) {
        configuredPage = ZwdUi.column(this);
        configuredPage.setPadding(dp(14), dp(10), dp(14), dp(12));
        page.addView(configuredPage, new LinearLayout.LayoutParams(MATCH, 0, 1));

        configuredSearch = ZwdUi.searchBox(this, "搜索已入局应用名称或包名", query -> {
            configuredQuery = query;
            filterConfiguredApps();
        });
        ZwdUi.add(configuredPage, configuredSearch.container, 0);

        LinearLayout chips = ZwdUi.row(this);
        chips.setClipChildren(false);
        chips.setClipToPadding(false);
        ZwdUi.add(configuredPage, chips, 10);
        String[] chipLabels = {"全部", "已启用", "已关闭", "未勾选"};
        for (int i = 0; i < chipLabels.length; i++) {
            int mode = i;
            Button chip = ZwdUi.button(this, chipLabels[i], () -> {
                configuredFilter = mode;
                updateConfiguredFilterChips();
                filterConfiguredApps();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(WRAP, WRAP);
            if (i > 0) lp.setMarginStart(dp(6));
            chips.addView(chip, lp);
            configuredFilterChips.add(chip);
        }
        updateConfiguredFilterChips();

        FrameLayout results = new FrameLayout(this);
        configuredPage.addView(results, new LinearLayout.LayoutParams(MATCH, 0, 1));
        results.setPadding(0, dp(8), 0, 0);

        configuredApps = new ListView(this);
        configuredApps.setDivider(new ColorDrawable(android.graphics.Color.TRANSPARENT));
        configuredApps.setDividerHeight(dp(8));
        configuredApps.setDrawSelectorOnTop(false);
        configuredApps.setClipToPadding(false);
        configuredApps.setPadding(0, 0, 0, dp(10));
        results.addView(configuredApps, new FrameLayout.LayoutParams(MATCH, MATCH));

        LinearLayout configuredEmptyBox = ZwdUi.column(this);
        configuredEmptyBox.setGravity(Gravity.CENTER);
        ZwdTileView emptyTile = new ZwdTileView(this);
        emptyTile.setCompact(true);
        emptyTile.setTileState(false, "", ZwdTileView.INK_CRIMSON, false);
        emptyTile.setAlpha(0.75f);
        emptyTile.setRotation(-10f);
        emptyTile.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        configuredEmptyBox.addView(emptyTile, new LinearLayout.LayoutParams(dp(44), dp(52)));

        configuredEmpty = ZwdUi.text(this, "正在读取应用列表…", 13.5f, R.color.text_muted, false);
        configuredEmpty.setGravity(Gravity.CENTER);
        ZwdUi.add(configuredEmptyBox, configuredEmpty, 10);
        results.addView(configuredEmptyBox, new FrameLayout.LayoutParams(MATCH, MATCH));
        configuredApps.setEmptyView(configuredEmptyBox);
        configuredAdapter = appRows(false, false);
        configuredApps.setAdapter(configuredAdapter);
        configuredApps.setOnItemClickListener((parent, view, position, id) ->
                select(configuredAdapter.getItem(position).packageName));
    }

    private void updateConfiguredFilterChips() {
        for (int i = 0; i < configuredFilterChips.size(); i++) {
            ZwdUi.styleChip(configuredFilterChips.get(i), this, i == configuredFilter);
        }
    }

    private void filterConfiguredApps() {
        if (catalog == null) return;
        String term = configuredQuery.trim().toLowerCase(Locale.ROOT);
        List<AppCatalog.Entry> filtered = new ArrayList<>();
        for (AppCatalog.Entry entry : catalog.configured) {
            boolean matchesQuery = term.isEmpty()
                    || entry.label.toLowerCase(Locale.ROOT).contains(term)
                    || entry.packageName.toLowerCase(Locale.ROOT).contains(term);
            if (!matchesQuery) continue;
            Boolean scoped = catalog.inScope(entry.packageName);
            boolean matchesFilter = switch (configuredFilter) {
                case FILTER_ENABLED -> Boolean.TRUE.equals(entry.enabled);
                case FILTER_DISABLED -> Boolean.FALSE.equals(entry.enabled);
                case FILTER_UNSCOPED -> Boolean.FALSE.equals(scoped);
                default -> true;
            };
            if (matchesFilter) filtered.add(entry);
        }
        configuredAdapter.setNotifyOnChange(false);
        configuredAdapter.clear();
        configuredAdapter.addAll(filtered);
        configuredAdapter.notifyDataSetChanged();

        if (catalog.configured.isEmpty()) {
            configuredEmpty.setText(!profileApplication().isConnected() ? "连接 LSPosed 后可查看已存配置。"
                    : catalog.configurationScanComplete ? "尚未保存过应用配置。" : "部分配置暂时无法读取。");
        } else {
            configuredEmpty.setText("没有符合筛选条件的应用");
        }
    }

    private void renderHomeLocation() {
        boolean hasSession = SystemLocationService.hasSession(locationState);
        boolean running = SystemLocationService.running();
        boolean starting = SystemLocationService.starting();
        boolean stopping = SystemLocationService.stopping();

        homeLocationHud.setVisibility(hasSession ? View.VISIBLE : View.GONE);
        homeLocationStop.setEnabled(!stopping);
        homeLocationStop.setText(stopping ? "恢复中" : SystemLocationService.stopLabel(locationState));

        String lat = locationState.getString(SystemLocationService.LATITUDE, "").trim();
        String lon = locationState.getString(SystemLocationService.LONGITUDE, "").trim();
        String coordSuffix = !lat.isEmpty() && !lon.isEmpty() ? "\n" + lat + ", " + lon : "";

        locationTilePlate.misregistered(running || starting)
                .hangingCord(true, running || starting)
                .bloodSeep((running || starting) ? 0.90f : 0.25f)
                .crackLevel((running || starting) ? 0.85f : 0.22f)
                .drips(running || starting);
        if (stopping) {
            homeLocationStatus.setText("正在恢复系统定位…" + coordSuffix);
            locationTileBadge.setText("恢复中");
            ZwdUi.styleSkewBadge(locationTileBadge, this, R.color.warning_bg, R.color.warning_text, R.color.gold, false);
        } else if (starting) {
            homeLocationStatus.setText("正在启动虚拟定位…" + coordSuffix);
            locationTileBadge.setText("启动中");
            ZwdUi.styleSkewBadge(locationTileBadge, this, R.color.warning_bg, R.color.warning_text, R.color.gold, true);
        } else if (running) {
            homeLocationStatus.setText("遁形中 · 系统虚拟定位" + coordSuffix);
            locationTileBadge.setText("● 遁形中");
            ZwdUi.styleSkewBadge(locationTileBadge, this, R.color.jade_soft, R.color.jade, R.color.jade, true);
        } else if (hasSession) {
            homeLocationStatus.setText("系统定位待恢复" + coordSuffix);
            locationTileBadge.setText("待恢复");
            ZwdUi.styleSkewBadge(locationTileBadge, this, R.color.warning_bg, R.color.warning_text, R.color.gold, false);
        } else {
            locationTileBadge.setText("Root 遁法");
            ZwdUi.styleSkewBadge(locationTileBadge, this, R.color.field, R.color.text_muted, R.color.outline, false);
        }
        updateGlobalBloodAtmosphere();
    }

    private void updateGlobalBloodAtmosphere() {
        float level = Math.min(1f, (lastConfiguredCount / 6f) * 0.65f
                + (SystemLocationService.running() ? 0.35f : 0f));
        if (pageBackdrop != null) pageBackdrop.setBloodLevel(level);
        if (stageHeader != null) stageHeader.setAtmosphereLevel(level);
        if (horrorOverlay != null) horrorOverlay.setDreadLevel(level);
    }

    private void stopHomeLocation() {
        try {
            ZwdBloodTheme.hapticDanger(homeLocationStop);
            if (horrorOverlay != null) horrorOverlay.triggerTraumaFlash(true);
            SystemLocationService.requestStop(this);
            homeLocationStop.setEnabled(false);
            homeLocationStatus.setText("正在恢复系统定位设置…");
        } catch (RuntimeException e) {
            toast("无法停止系统定位，请在定位页面重试。");
        }
    }

    private void buildProjectLinks(LinearLayout homeBody) {
        // Open-abyss relic footer (NO boxed card)
        ZwdUi.add(homeBody, ZwdDrawables.scarDivider(this, 0x1399L), 14);

        LinearLayout strip = ZwdUi.column(this);
        strip.setPadding(dp(4), dp(4), dp(4), dp(10));
        ZwdUi.add(homeBody, strip, 4);

        LinearLayout row = ZwdUi.row(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        strip.addView(row, new LinearLayout.LayoutParams(MATCH, WRAP));

        TextView version = ZwdUi.skewBadge(this, "v" + BuildConfig.VERSION_NAME,
                R.color.accent_soft, R.color.blood_fresh, R.color.blood_fresh);
        LinearLayout.LayoutParams verLp = new LinearLayout.LayoutParams(WRAP, WRAP);
        verLp.setMarginEnd(dp(8));
        row.addView(version, verLp);

        updateButton = ZwdUi.button(this, "检查更新", () -> profileApplication().updater.check());
        updateButton.setMinHeight(dp(38));
        updateButton.setMinimumHeight(dp(38));
        updateButton.setMinWidth(0);
        updateButton.setMinimumWidth(0);
        updateButton.setSingleLine(true);
        ZwdUi.styleBrushButton(updateButton, this, ZwdDrawables.BrushButtonDrawable.Variant.PRIMARY,
                R.color.accent, R.color.on_accent, R.color.ink_hard);
        updateButton.setPadding(dp(16), dp(5), dp(16), dp(6));
        updateButton.setTextSize(12.5f);
        row.addView(updateButton, new LinearLayout.LayoutParams(WRAP, WRAP));

        View spacer = new View(this);
        row.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));

        Button repository = compactLinkBtn("GitHub", () -> openLink(ReleaseUpdater.REPOSITORY));
        LinearLayout.LayoutParams repoLp = new LinearLayout.LayoutParams(WRAP, WRAP);
        repoLp.setMarginEnd(dp(6));
        row.addView(repository, repoLp);

        Button channel = compactLinkBtn("TG", () -> openLink("https://t.me/mbazhuan"));
        row.addView(channel, new LinearLayout.LayoutParams(WRAP, WRAP));

        updateStatus = ZwdUi.text(this, "", 12, R.color.text_muted, false);
        updateStatus.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        updateStatus.setVisibility(View.GONE);
        ZwdUi.add(strip, updateStatus, 8);

        updateDetails = ZwdUi.button(this, "查看更新详情", this::showUpdateDetails);
        ZwdUi.styleSecondary(updateDetails, this);
        updateDetails.setVisibility(View.GONE);
        ZwdUi.add(strip, updateDetails, 8);
    }

    private Button compactLinkBtn(String text, Runnable action) {
        Button btn = ZwdUi.button(this, text, action);
        btn.setMinHeight(dp(36));
        btn.setMinimumHeight(dp(36));
        btn.setMinWidth(0);
        btn.setMinimumWidth(0);
        btn.setSingleLine(true);
        btn.setTextSize(12);
        ZwdUi.styleBrushButton(btn, this, ZwdDrawables.BrushButtonDrawable.Variant.GHOST,
                0, R.color.text_muted, R.color.outline);
        btn.setPadding(dp(10), dp(4), dp(10), dp(6));
        return btn;
    }

    private void openLink(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (ActivityNotFoundException e) {
            showInfoDialog(null, "没有可打开此链接的应用。");
        }
    }

    private void renderUpdate(boolean busy, String message, ReleaseUpdater.Update update) {
        availableUpdate = update;
        updateButton.setEnabled(!busy);
        updateButton.setText(busy ? "检查中…" : "检查更新");
        ZwdUi.styleBrushButton(updateButton, this,
                busy ? ZwdDrawables.BrushButtonDrawable.Variant.SECONDARY
                        : ZwdDrawables.BrushButtonDrawable.Variant.PRIMARY,
                busy ? R.color.field : R.color.accent,
                busy ? R.color.text_muted : R.color.on_accent,
                busy ? R.color.outline : R.color.ink_hard);
        updateButton.setPadding(dp(16), dp(5), dp(16), dp(6));
        updateButton.setTextSize(12.5f);
        updateStatus.setText(message);
        updateStatus.setVisibility(message.isEmpty() ? View.GONE : View.VISIBLE);
        updateDetails.setVisibility(!busy && update != null ? View.VISIBLE : View.GONE);
    }

    private void showUpdateDetails() {
        ReleaseUpdater.Update update = availableUpdate;
        if (update == null) return;
        String size = Formatter.formatShortFileSize(this, update.size);
        String notes = update.notes.isEmpty() ? "发布者未提供更新说明。" : update.notes;
        ZwdUi.styleDialog(this, ZwdUi.dialogBuilder(this, "更新至 " + update.tag,
                        "下载大小 " + size + "。安装需要 Root 权限，并会重启应用。\n\n" + notes)
                .setNegativeButton("取消", null)
                .setPositiveButton("安装更新", (dialog, which) -> profileApplication().updater.install(update))
                .show());
    }

    private void buildEditor(LinearLayout content) {
        editor = ZwdUi.column(this);
        editor.setPadding(dp(14), dp(12), dp(14), dp(8));
        editor.setClipChildren(false);
        editor.setClipToPadding(false);
        editor.setVisibility(View.GONE);
        ZwdUi.add(content, editor, 0);

        // Top Possession Dossier Card
        maskPreview = new ZwdDismissTagCard(this);
        ZwdUi.add(editor, maskPreview, 0);

        templateNameField = ZwdUi.column(this);
        ZwdUi.add(maskPreview.extrasContainer, templateNameField, 0);
        templateName = ZwdUi.inputField(this, templateNameField, "假面名称", "例如 日本地区", 2);
        templateName.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence t, int start, int count, int after) {}
            public void onTextChanged(CharSequence t, int start, int before, int count) { markEdited(); }
            public void afterTextChanged(Editable t) {}
        });

        templateActionsRow = ZwdUi.row(this);
        ZwdUi.add(maskPreview.extrasContainer, templateActionsRow, 10);
        templateApps = ZwdUi.button(this, "关联应用", this::chooseTemplateApps);
        ZwdUi.styleSecondary(templateApps, this);
        LinearLayout.LayoutParams appsLp = new LinearLayout.LayoutParams(0, WRAP, 1f);
        appsLp.setMarginEnd(dp(8));
        templateActionsRow.addView(templateApps, appsLp);

        deleteTemplate = ZwdUi.button(this, "销毁模板", this::confirmDeleteTemplate);
        ZwdUi.styleDanger(deleteTemplate, this);
        templateActionsRow.addView(deleteTemplate, new LinearLayout.LayoutParams(WRAP, WRAP));

        linkedTemplateBanner = ZwdUi.column(this);
        linkedTemplateBanner.setBackground(ZwdDrawables.omenBannerDrawable(this, false, 0x1811L));
        linkedTemplateBanner.setPadding(dp(26), dp(10), dp(14), dp(10));
        linkedTemplateHint = ZwdUi.text(this, "", 12.5f, R.color.warning_text, true);
        linkedTemplateBanner.addView(linkedTemplateHint, new LinearLayout.LayoutParams(MATCH, WRAP));
        linkedTemplate = ZwdUi.button(this, "去改关联模板  ›", () -> openTemplate(linkedTemplateId, true));
        ZwdUi.styleSecondary(linkedTemplate, this);
        ZwdUi.add(linkedTemplateBanner, linkedTemplate, 8);
        ZwdUi.add(maskPreview.extrasContainer, linkedTemplateBanner, 4);

        // Master switch + Region preset in OPEN dark section (not boxed)
        LinearLayout masterOpen = ZwdUi.column(this);
        masterOpen.setPadding(dp(4), dp(6), dp(4), dp(2));
        ZwdUi.add(editor, masterOpen, 12);

        enabled = new ZwdSwitchRow(this, "启用此伪装", "目标应用下次冷启动时生效");
        enabled.setUseAccentTrack(true);
        enabled.setOnCheckedChangeListener((view, checked) -> {
            markEdited();
            if (!populating) updateMaskPreview(true);
        });
        ZwdUi.add(masterOpen, enabled, 0);

        regionPicker = ZwdUi.button(this, "⚡ 地区预设 · 一键填入运营商 / 语区 / 时区", this::chooseRegion);
        ZwdUi.styleSecondary(regionPicker, this);
        ZwdUi.add(masterOpen, regionPicker, 8);

        ZwdUi.add(editor, ZwdDrawables.scarDivider(this, 0x1821L), 6);

        // Panel 1: SIM & Carrier (Dossier Sheet)
        LinearLayout sim = ZwdUi.card(this, editor, 6,
                ZwdDrawables.TornFolioDrawable.Style.DOSSIER_SHEET, "卡", true, 0x1831L);
        ZwdUi.add(sim, ZwdUi.sectionRibbon(this, "卡", "SIM 假卡身份", null,
                () -> showInfoDialog("SIM 与运营商说明",
                        "运营商字段留空时沿用上方预设；身份字段留空时保持隐藏。\n\n"
                                + "IMSI 的 MCC/MNC 前缀需与运营商一致；号码、IMSI 和 ICCID 由你手动指定，不会自动生成。\n\n"
                                + "系统读取权限限制仍然适用，双卡使用同一份伪装值。")), 0);

        maskSim = new ZwdSwitchRow(this, "伪装 SIM 与运营商", "替换运营商名称、代码、ISO 与卡号");
        ZwdUi.add(sim, maskSim, 6);

        carrierGroup = ZwdUi.column(this);
        ZwdUi.add(sim, carrierGroup, 4);
        carrier = choice(carrierGroup, "运营商预设", 2, null,
                () -> Arrays.stream(CarrierProfile.values()).map(option -> option.country).collect(Collectors.toList()),
                code -> {
                    CarrierProfile option = CarrierProfile.forCountry(code);
                    return option.region + " · " + option.name + "（" + option.operator + "）";
                });
        carrier.setValue(CarrierProfile.US.country);

        Button details = ZwdUi.button(this, "展开 SIM 详细身份  ▾", () -> {});
        LinearLayout advanced = ZwdUi.column(this);
        advanced.setVisibility(View.GONE);
        details.setOnClickListener(v -> {
            boolean show = advanced.getVisibility() != View.VISIBLE;
            advanced.setVisibility(show ? View.VISIBLE : View.GONE);
            details.setText(show ? "收起 SIM 详细身份  ▴" : "展开 SIM 详细身份  ▾");
        });
        ZwdUi.styleBrushButton(details, this, ZwdDrawables.BrushButtonDrawable.Variant.SECONDARY,
                R.color.selected, R.color.blood_fresh, R.color.outline);
        ZwdUi.add(carrierGroup, details, 10);
        ZwdUi.add(carrierGroup, advanced, 4);

        addSimField(advanced, "name", "运营商名称 / SPN", "留空沿用预设", 8);

        LinearLayout opIsoRow = ZwdUi.row(this);
        ZwdUi.add(advanced, opIsoRow, 0);
        LinearLayout opCol = ZwdUi.column(this);
        LinearLayout.LayoutParams opColLp = new LinearLayout.LayoutParams(0, WRAP, 1f);
        opColLp.setMarginEnd(dp(8));
        opIsoRow.addView(opCol, opColLp);
        addSimField(opCol, "operator", "MCC + MNC", "如 310260", 10);

        LinearLayout isoCol = ZwdUi.column(this);
        opIsoRow.addView(isoCol, new LinearLayout.LayoutParams(0, WRAP, 1f));
        addSimField(isoCol, "iso", "国家码 / ISO", "如 us", 10);

        addSimField(advanced, "imsi", "用户识别码 / IMSI", "14~15 位数字；留空隐藏", 10);
        addSimField(advanced, "iccid", "卡片序列号 / ICCID", "18~22 位数字；留空隐藏", 10);
        addSimField(advanced, "number", "手机号码 / MSISDN", "+12025550123；留空隐藏", 10);

        LinearLayout gidRow = ZwdUi.row(this);
        ZwdUi.add(advanced, gidRow, 0);
        LinearLayout gid1Col = ZwdUi.column(this);
        LinearLayout.LayoutParams gid1Lp = new LinearLayout.LayoutParams(0, WRAP, 1f);
        gid1Lp.setMarginEnd(dp(8));
        gidRow.addView(gid1Col, gid1Lp);
        addSimField(gid1Col, "gid1", "用户组 / GID1", "十六进制；留空", 10);

        LinearLayout gid2Col = ZwdUi.column(this);
        gidRow.addView(gid2Col, new LinearLayout.LayoutParams(0, WRAP, 1f));
        addSimField(gid2Col, "gid2", "用户组 / GID2", "十六进制；留空", 10);

        maskSim.setOnCheckedChangeListener((view, checked) -> {
            carrierGroup.setVisibility(checked ? View.VISIBLE : View.GONE);
            markEdited();
            if (!populating) updateMaskPreview(true);
        });

        // Panel 2: Language & Timezone (Funeral Slip)
        LinearLayout region = ZwdUi.card(this, editor, 12,
                ZwdDrawables.TornFolioDrawable.Style.FUNERAL_SLIP, "时", false, 0x1832L);
        ZwdUi.add(region, ZwdUi.sectionRibbon(this, "时", "语区与时辰错位", null, null), 0);
        language = choice(region, "语言与地区", 10, "跟随系统", ProfileActivity::languageTags,
                tag -> choiceLabel(Locale.forLanguageTag(tag).getDisplayName(), tag));
        TimeZoneNames zoneNames = TimeZoneNames.getInstance(Locale.getDefault());
        timeZone = choice(region, "时区", 12, "跟随系统", ZoneId::getAvailableZoneIds,
                id -> choiceLabel(zoneNames.getExemplarLocationName(id), id));

        // Panel 3: Device Privacy (Charred Plaque)
        LinearLayout fingerprint = ZwdUi.card(this, editor, 12,
                ZwdDrawables.TornFolioDrawable.Style.CHARRED_PLAQUE, "隐", true, 0x1833L);
        ZwdUi.add(fingerprint, ZwdUi.sectionRibbon(this, "隐", "抹去痕迹", null,
                () -> showInfoDialog("隐匿与定位边界",
                        "「保护真实位置」会过滤受支持的系统定位与回调，只保留带模拟标记的位置，同时限制 Wi-Fi、基站与蓝牙扫描线索。\n\n"
                                + "应用仍可能依据 IP 地址或本地缓存推断位置。需要系统级模拟位置时，请使用首页「移形换位」。")), 0);

        maskFingerprint = new ZwdSwitchRow(this, "隔离设备标识", "分配独立 Android ID，隐藏广告与无线标识");
        ZwdUi.add(fingerprint, maskFingerprint, 6);
        ZwdUi.add(fingerprint, ZwdDrawables.scarDivider(this, 0x1841L), 2);
        maskUsage = new ZwdSwitchRow(this, "隐藏使用记录", "屏蔽系统使用统计与事件读取");
        ZwdUi.add(fingerprint, maskUsage, 2);
        ZwdUi.add(fingerprint, ZwdDrawables.scarDivider(this, 0x1842L), 2);
        protectLocation = new ZwdSwitchRow(this, "保护真实位置", "仅放行模拟定位，屏蔽 Wi-Fi / 基站 / 蓝牙线索");
        ZwdUi.add(fingerprint, protectLocation, 2);

        maskFingerprint.setOnCheckedChangeListener((view, checked) -> {
            markEdited();
            if (!populating) updateMaskPreview(true);
        });
        maskUsage.setOnCheckedChangeListener((view, checked) -> {
            markEdited();
            if (!populating) updateMaskPreview(true);
        });
        protectLocation.setOnCheckedChangeListener((view, checked) -> {
            markEdited();
            if (!populating) updateMaskPreview(true);
        });
    }

    private void addSimField(LinearLayout parent, String key, String label, String hint, int marginTop) {
        EditText input = ZwdUi.inputField(this, parent, label, hint, marginTop);
        input.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence t, int start, int count, int after) {}
            public void onTextChanged(CharSequence t, int start, int before, int count) { markEdited(); }
            public void afterTextChanged(Editable t) {}
        });
        simFields.put(key, input);
    }

    private void buildFooter(LinearLayout page) {
        footer = ZwdUi.column(this);
        footerBg = ZwdDrawables.tornDockDrawable(this, false);
        footer.setBackground(footerBg);
        footer.setPadding(dp(16), dp(16), dp(16), dp(12));
        footer.setVisibility(View.GONE);
        page.addView(footer, new LinearLayout.LayoutParams(MATCH, WRAP));

        LinearLayout statusRow = ZwdUi.row(this);
        statusRow.setGravity(Gravity.CENTER_VERTICAL);
        status = ZwdUi.text(this, "", 12.5f, R.color.text_muted, false);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        statusRow.addView(status, new LinearLayout.LayoutParams(0, WRAP, 1f));

        saveSeal = new ZwdSlashStampView(this);
        LinearLayout.LayoutParams sealLp = new LinearLayout.LayoutParams(WRAP, WRAP);
        sealLp.setMarginStart(dp(8));
        statusRow.addView(saveSeal, sealLp);
        ZwdUi.add(footer, statusRow, 0);

        LinearLayout actions = ZwdUi.row(this);
        appInfo = ZwdUi.button(this, "应用信息", this::openTargetSettings);
        ZwdUi.styleSecondary(appInfo, this);
        LinearLayout.LayoutParams infoLayout = new LinearLayout.LayoutParams(WRAP, WRAP);
        infoLayout.setMarginEnd(dp(8));
        actions.addView(appInfo, infoLayout);
        saveButton = ZwdUi.button(this, "保存伪装", this::save);
        actions.addView(saveButton, new LinearLayout.LayoutParams(0, WRAP, 1f));
        ZwdUi.add(footer, actions, 8);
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
        state.putInt("configured_filter", configuredFilter);
        state.putString("configured_query", configuredQuery);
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
        LinearLayout content = ZwdUi.column(this);
        content.setPadding(dp(16), dp(8), dp(16), dp(4));

        final int[] pickerFilter = {0};
        List<Button> pickerChips = new ArrayList<>();

        final ZwdUi.SearchBoxHolder searchHolder = ZwdUi.searchBox(this, "搜索应用名称或包名", null);
        if (selectingApps) {
            searchHolder.setQuery(batchQuery);
        }
        ZwdUi.add(content, searchHolder.container, 0);

        LinearLayout chipRow = ZwdUi.row(this);
        chipRow.setClipChildren(false);
        chipRow.setClipToPadding(false);
        ZwdUi.add(content, chipRow, 8);

        TextView selectionSummary = ZwdUi.text(this, "", 12.5f, R.color.text_muted, false);
        if (selectingApps) {
            selectionSummary.setBackground(ZwdDrawables.sealChip(this, R.color.field, R.color.text_muted,
                    R.color.outline_subtle, false, false, 0x2901L));
            selectionSummary.setPadding(dp(12), dp(6), dp(12), dp(6));
            selectionSummary.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
            ZwdUi.add(content, selectionSummary, 8);
        }

        FrameLayout results = new FrameLayout(this);
        int height = Math.min(dp(390), getResources().getDisplayMetrics().heightPixels / 2);
        LinearLayout.LayoutParams resLp = new LinearLayout.LayoutParams(MATCH, height);
        resLp.topMargin = dp(8);
        content.addView(results, resLp);

        ListView list = new ListView(this);
        list.setDivider(new ColorDrawable(android.graphics.Color.TRANSPARENT));
        list.setDividerHeight(dp(6));
        results.addView(list, new FrameLayout.LayoutParams(MATCH, MATCH));

        TextView empty = ZwdUi.text(this, "没有匹配的应用", 14, R.color.text_muted, false);
        empty.setGravity(Gravity.CENTER);
        results.addView(empty, new FrameLayout.LayoutParams(MATCH, MATCH));
        list.setEmptyView(empty);

        ArrayAdapter<AppCatalog.Entry> adapter = appRows(selectingApps, true);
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
            String query = searchHolder.query().trim().toLowerCase(Locale.ROOT);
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
                boolean matchesQuery = app.label.toLowerCase(Locale.ROOT).contains(query)
                        || app.packageName.toLowerCase(Locale.ROOT).contains(query);
                if (!matchesQuery) continue;
                boolean matchesFilter = switch (pickerFilter[0]) {
                    case 1 -> Boolean.TRUE.equals(catalog.inScope(app.packageName));
                    case 2 -> app.configured;
                    default -> true;
                };
                if (matchesFilter) adapter.add(app);
            }
            adapter.notifyDataSetChanged();
            updateSummary.run();
        };

        String[] chipNames = {"全部", "LSPosed 已勾选", "已配置"};
        for (int i = 0; i < chipNames.length; i++) {
            int mode = i;
            Button chip = ZwdUi.button(this, chipNames[i], () -> {
                pickerFilter[0] = mode;
                for (int j = 0; j < pickerChips.size(); j++) {
                    ZwdUi.styleChip(pickerChips.get(j), this, j == mode);
                }
                updateResults.run();
                list.setSelection(0);
            });
            ZwdUi.styleChip(chip, this, i == 0);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(WRAP, WRAP);
            if (i > 0) lp.setMarginStart(dp(6));
            chipRow.addView(chip, lp);
            pickerChips.add(chip);
        }

        searchHolder.input.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                String q = s == null ? "" : s.toString();
                if (selectingApps) batchQuery = q;
                updateResults.run();
                list.setSelection(0);
            }
            public void afterTextChanged(Editable s) {}
        });

        AlertDialog.Builder builder = ZwdUi.dialogBuilder(this, selectingApps ? "批量关联应用" : "择人易形 · 选择应用", null)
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
        ZwdUi.styleDialog(this, dialog);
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
                ZwdUi.styleDialog(this, ZwdUi.dialogBuilder(this, "切换关联的模板？",
                                "其中 " + reassigned + " 个应用正在使用其他模板。保存后，它们会改用当前模板。")
                        .setNegativeButton("取消", null)
                        .setPositiveButton("切换并保存", (confirmation, which) -> applyTemplateApps(id, selected, dialog))
                        .show());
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
            saveSeal.stamp("已牵线");
            if (horrorOverlay != null) horrorOverlay.triggerTraumaFlash(true);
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
        templateStrip.removeAllViews();
        boolean connected = templates != null && profileApplication().isConnected();
        createTemplate.setEnabled(connected);
        ZwdUi.styleBrushButton(createTemplate, this, ZwdDrawables.BrushButtonDrawable.Variant.SECONDARY,
                connected ? R.color.charred_wood : R.color.page,
                connected ? R.color.blood_fresh : R.color.text_muted,
                connected ? R.color.outline : R.color.outline_subtle);
        createTemplate.setPadding(dp(12), dp(4), dp(12), dp(5));

        if (templates == null || templates.names().isEmpty()) {
            templateCountBadge.setText("0");
            LinearLayout emptySlot = ZwdUi.column(this);
            emptySlot.setBackground(ZwdDrawables.tornFolio(
                            this, ZwdDrawables.TornFolioDrawable.Style.HOLLOW_CHALK,
                            R.color.field, R.color.outline)
                    .seed(0x1600L)
                    .hangingCord(true, false));
            emptySlot.setPadding(dp(16), dp(16), dp(18), dp(16));
            emptySlot.setGravity(Gravity.CENTER_VERTICAL);
            emptySlot.setMinimumWidth(dp(236));
            emptySlot.setMinimumHeight(dp(96));
            emptySlot.setRotation(-1.5f);

            String headline = !profileApplication().isConnected() ? "灵脉未通 · 暂不可造面"
                    : templates == null ? "正在读取模板…" : "+ 造一张新假面";
            String subline = !profileApplication().isConnected() ? "点击右上「诀」查看启用步骤"
                    : templates == null ? "请稍候" : "多个应用共用一套伪装参数";
            emptySlot.addView(ZwdUi.heading(this, headline, 14.5f,
                    connected ? R.color.blood_fresh : R.color.text_muted));
            ZwdUi.add(emptySlot, ZwdUi.text(this, subline, 12, R.color.text_muted, false), 4);
            if (connected) {
                emptySlot.setClickable(true);
                emptySlot.setFocusable(true);
                emptySlot.setOnClickListener(v -> openTemplate(ProfileTemplates.newId(), false));
                ZwdUi.attachRitualPress(emptySlot);
            }
            LinearLayout.LayoutParams emptyLp = new LinearLayout.LayoutParams(WRAP, WRAP);
            emptyLp.topMargin = dp(12);
            templateStrip.addView(emptySlot, emptyLp);
            return;
        }

        Map<String, String> names = templates.names();
        templateCountBadge.setText(String.valueOf(names.size()));
        List<String> ids = new ArrayList<>(names.keySet());
        Collator collator = Collator.getInstance();
        ids.sort((first, second) -> collator.compare(names.get(first), names.get(second)));

        float[] tilts = {-2.8f, 2.2f, -1.7f, 2.7f};
        int[] dropsDp = {12, 20, 10, 18};
        for (int idx = 0; idx < ids.size(); idx++) {
            String id = ids.get(idx);
            boolean active = templates.enabled(id);
            int memberCount = templates.members(id).size();

            LinearLayout card = ZwdUi.column(this);
            card.setBackground(ZwdDrawables.tornFolio(
                            this, ZwdDrawables.TornFolioDrawable.Style.FUNERAL_SLIP,
                            R.color.talisman_paper, active ? R.color.blood_fresh : R.color.outline)
                    .seed(id.hashCode())
                    .watermark("面")
                    .misregistered(active)
                    .stitches(active)
                    .drips(active)
                    .bloodSeep(active ? 0.80f : 0.14f)
                    .crackLevel(active ? 0.65f : 0.12f)
                    .hangingCord(true, active)
                    .sideBite(true)
                    .shadowColor(active ? R.color.accent_deep : R.color.ink_hard)
                    .shadowOffset(4f, 5f));
            card.setPadding(dp(14), dp(16), dp(18), dp(20));
            card.setRotation(tilts[idx % tilts.length]);
            card.setClickable(true);
            card.setFocusable(true);
            card.setOnClickListener(v -> openTemplate(id, true));
            ZwdUi.attachRitualPress(card);

            LinearLayout topRow = ZwdUi.row(this);
            topRow.setGravity(Gravity.CENTER_VERTICAL);
            TextView badge = ZwdUi.skewBadge(this, active ? "启" : "停",
                    active ? R.color.accent_deep : R.color.field,
                    active ? R.color.on_accent : R.color.text_muted,
                    active ? R.color.blood_fresh : R.color.outline);
            badge.setTextSize(10.5f);
            topRow.addView(badge, new LinearLayout.LayoutParams(WRAP, WRAP));

            View sp = new View(this);
            topRow.addView(sp, new LinearLayout.LayoutParams(0, 1, 1f));

            TextView arrow = ZwdUi.text(this, "›", 17, active ? R.color.blood_fresh : R.color.text_muted, true);
            topRow.addView(arrow, new LinearLayout.LayoutParams(WRAP, WRAP));
            card.addView(topRow, new LinearLayout.LayoutParams(MATCH, WRAP));

            TextView nameView = ZwdUi.heading(this, names.get(id), 14.5f, R.color.text_main);
            nameView.setMaxLines(2);
            nameView.setEllipsize(TextUtils.TruncateAt.END);
            ZwdUi.add(card, nameView, 8);

            View vSpacer = new View(this);
            card.addView(vSpacer, new LinearLayout.LayoutParams(1, 0, 1f));

            TextView meta = ZwdUi.text(this, memberCount + " 个应用", 11.5f,
                    active ? R.color.blood_fresh : R.color.text_muted, true);
            ZwdUi.add(card, meta, 6);

            LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(dp(156), dp(122));
            cardLp.topMargin = dp(dropsDp[idx % dropsDp.length]);
            if (idx > 0) cardLp.setMarginStart(dp(12));
            templateStrip.addView(card, cardLp);
        }
    }

    private void renderAppCatalog() {
        if (catalog == null) return;
        boolean hasApps = !catalog.installed.isEmpty();
        chooseAppTile.setEnabled(hasApps);
        applyChooseAppTileStyle(hasApps);

        appListStatus.setVisibility(catalog.installedListUnavailable ? View.VISIBLE : View.GONE);
        appListStatus.setText("系统未提供安装列表，请检查本应用的应用列表访问权限。");
        if (!hasApps) {
            chooseAppSub.setText("暂时没有可选择的应用");
            chooseAppArrow.setText("暂不可用");
        } else {
            chooseAppSub.setText(catalog.installedListUnavailable ? "从已知应用中选择目标" : "从已安装应用中择一剥皮换面");
            chooseAppArrow.setText("▸ 择一入局");
        }

        int configuredCount = catalog.configured.size();
        lastConfiguredCount = configuredCount;
        configuredCountView.setText(String.valueOf(configuredCount));
        if (configuredTilePlate != null) {
            configuredTilePlate.bloodSeep(Math.min(0.88f, configuredCount * 0.15f))
                    .crackLevel(Math.min(0.85f, configuredCount * 0.14f))
                    .drips(configuredCount >= 3);
        }
        renderConfiguredPreview(catalog.configured);
        updateGlobalBloodAtmosphere();
        filterConfiguredApps();
        if (configuredPosition >= 0 && !configuredAdapter.isEmpty()) {
            configuredApps.setSelectionFromTop(Math.min(configuredPosition, configuredAdapter.getCount() - 1),
                    configuredOffset);
            configuredPosition = -1;
        }
        if (showingConfigured && !editing) {
            topBar.setBadge(configuredCount + " 项", R.color.field, R.color.text_muted, R.color.outline);
        }
    }

    private ArrayAdapter<AppCatalog.Entry> appRows(boolean selectingApps, boolean inDialog) {
        return new ArrayAdapter<AppCatalog.Entry>(this, 0) {
            @Override
            public View getView(int position, View recycled, ViewGroup parent) {
                AppRow row = recycled instanceof AppRow ? (AppRow) recycled : new AppRow(selectingApps, inDialog);
                row.bind(getItem(position));
                return row;
            }
        };
    }

    private String scopeLabel(Boolean scoped) {
        return scoped == null ? "勾选未知" : scoped ? "LSPosed 已勾选" : "LSPosed 未勾选";
    }

    private final class AppRow extends LinearLayout {
        private final boolean inDialog;
        private final ImageView icon;
        private final TextView name;
        private final TextView packageName;
        private final TextView scopeBadge;
        private final TextView configText;
        private final CheckBox checkBox;

        AppRow(boolean selectingApps, boolean inDialog) {
            super(ProfileActivity.this);
            this.inDialog = inDialog;
            setGravity(Gravity.CENTER_VERTICAL);
            setPadding(dp(18), dp(12), dp(18), dp(15));

            icon = new ImageView(ProfileActivity.this);
            icon.setBackground(ZwdDrawables.woundIconFrameDrawable(ProfileActivity.this, ZwdDrawables.ICON_IDLE, 0x2001L));
            icon.setPadding(dp(4), dp(4), dp(4), dp(4));
            icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            addView(icon, new LinearLayout.LayoutParams(dp(44), dp(44)));

            LinearLayout labels = ZwdUi.column(ProfileActivity.this);
            LinearLayout.LayoutParams labelLayout = new LinearLayout.LayoutParams(0, WRAP, 1f);
            labelLayout.setMarginStart(dp(12));
            addView(labels, labelLayout);

            name = ZwdUi.text(ProfileActivity.this, "", 15, R.color.text_main, true);
            name.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD));
            name.setSingleLine(true);
            name.setEllipsize(TextUtils.TruncateAt.END);
            packageName = ZwdUi.text(ProfileActivity.this, "", 12, R.color.text_muted, false);
            packageName.setSingleLine(true);
            packageName.setEllipsize(TextUtils.TruncateAt.MIDDLE);

            LinearLayout metaRow = ZwdUi.row(ProfileActivity.this);
            metaRow.setGravity(Gravity.CENTER_VERTICAL);
            scopeBadge = ZwdUi.skewBadge(ProfileActivity.this, "", R.color.field, R.color.text_muted, R.color.outline);
            scopeBadge.setTextSize(10.5f);
            metaRow.addView(scopeBadge, new LinearLayout.LayoutParams(WRAP, WRAP));

            configText = ZwdUi.text(ProfileActivity.this, "", 11.5f, R.color.text_muted, false);
            configText.setSingleLine(true);
            configText.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams cfgLp = new LinearLayout.LayoutParams(0, WRAP, 1f);
            cfgLp.setMarginStart(dp(6));
            metaRow.addView(configText, cfgLp);

            ZwdUi.add(labels, name, 0);
            ZwdUi.add(labels, packageName, 2);
            ZwdUi.add(labels, metaRow, 5);

            checkBox = selectingApps ? new CheckBox(ProfileActivity.this) : null;
            if (checkBox != null) {
                checkBox.setClickable(false);
                checkBox.setFocusable(false);
                checkBox.setButtonTintList(ColorStateList.valueOf(getColor(R.color.blood_fresh)));
                checkBox.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                LinearLayout.LayoutParams cbLp = new LinearLayout.LayoutParams(WRAP, WRAP);
                cbLp.setMarginStart(dp(6));
                addView(checkBox, cbLp);
            }
        }

        void bind(AppCatalog.Entry app) {
            long rowSeed = app.packageName.hashCode();
            icon.setImageDrawable(app.application == null ? getPackageManager().getDefaultActivityIcon()
                    : app.application.loadIcon(getPackageManager()));
            name.setText(app.label);
            packageName.setText(app.packageName);
            packageName.setVisibility(app.label.equals(app.packageName) ? View.GONE : View.VISIBLE);

            Boolean scoped = catalog.inScope(app.packageName);
            int iconState = Boolean.FALSE.equals(scoped)
                    ? ZwdDrawables.ICON_SEVERED
                    : ((Boolean.TRUE.equals(app.enabled) || !app.templateName.isEmpty())
                            ? ZwdDrawables.ICON_BOUND : ZwdDrawables.ICON_IDLE);
            icon.setBackground(ZwdDrawables.woundIconFrameDrawable(ProfileActivity.this, iconState, rowSeed));
            scopeBadge.setText(scopeLabel(scoped));
            if (Boolean.TRUE.equals(scoped)) {
                ZwdUi.styleSkewBadge(scopeBadge, ProfileActivity.this,
                        R.color.jade_soft, R.color.jade, R.color.jade, false);
            } else if (Boolean.FALSE.equals(scoped)) {
                ZwdUi.styleSkewBadge(scopeBadge, ProfileActivity.this,
                        R.color.warning_bg, R.color.warning_text, R.color.gold, false);
            } else {
                ZwdUi.styleSkewBadge(scopeBadge, ProfileActivity.this,
                        R.color.field, R.color.text_muted, R.color.outline, false);
            }
            scopeBadge.setTextSize(10.5f);
            scopeBadge.setPadding(dp(8), dp(2), dp(8), dp(2));

            int smearColor = Boolean.TRUE.equals(scoped)
                    ? (Boolean.FALSE.equals(app.enabled) ? R.color.text_muted : R.color.jade)
                    : (Boolean.FALSE.equals(scoped) ? R.color.blood_fresh : R.color.outline);

            StringBuilder cfg = new StringBuilder();
            if (!app.templateName.isEmpty()) {
                cfg.append("模板「").append(app.templateName).append("」");
            } else if (app.configured) {
                cfg.append("独立配置");
            }
            if (Boolean.FALSE.equals(app.enabled)) {
                if (cfg.length() > 0) cfg.append(" · ");
                cfg.append("已关闭");
            }
            if (app.application == null) {
                if (cfg.length() > 0) cfg.append(" · ");
                cfg.append("安装未确认");
            }
            configText.setText(cfg.toString());
            configText.setVisibility(cfg.length() > 0 ? View.VISIBLE : View.GONE);

            boolean selected = checkBox != null && batchSelection.contains(app.packageName);
            if (checkBox != null) {
                checkBox.setChecked(selected);
                setContentDescription(app.label + "，" + (selected ? "已选" : "未选") + "，"
                        + scopeBadge.getText() + (cfg.length() > 0 ? "，" + cfg : ""));
            }

            setBackground(ZwdDrawables.tornFolio(
                            ProfileActivity.this,
                            ZwdDrawables.TornFolioDrawable.Style.DOSSIER_SHEET,
                            selected ? R.color.selected : (inDialog ? R.color.field : R.color.surface),
                            selected ? R.color.blood_fresh : (inDialog ? R.color.outline_subtle : R.color.outline))
                    .seed(rowSeed)
                    .leftSmear(selected ? R.color.blood_fresh : smearColor)
                    .misregistered(selected)
                    .stitches(selected)
                    .bloodSeep(selected ? 0.80f : (Boolean.TRUE.equals(app.enabled) ? 0.42f : 0.10f))
                    .hangingCord(!app.templateName.isEmpty(), !Boolean.FALSE.equals(scoped))
                    .crackLevel(selected ? 0.72f : ((Boolean.TRUE.equals(app.enabled) && Boolean.TRUE.equals(scoped)) ? 0.48f : 0f))
                    .shadowOffset(inDialog ? 2.5f : 3.5f, inDialog ? 3.5f : 4.5f));
        }
    }

    private void chooseRegion() {
        RegionPreset[] regions = RegionPreset.values();
        CharSequence[] labels = Arrays.stream(regions).map(RegionPreset::label).toArray(CharSequence[]::new);
        ZwdUi.styleDialog(this, ZwdUi.dialogBuilder(this, "选择地区预设", null)
                .setItems(labels, (dialog, position) -> previewRegion(regions[position]))
                .setNegativeButton("取消", null)
                .show());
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
        ZwdUi.styleDialog(this, ZwdUi.dialogBuilder(this, "预设与手填的 SIM 字段冲突",
                        "应用预设会清空草稿中的以下字段，保存后生效。\n\n" + conflictList)
                .setNegativeButton("取消", null)
                .setPositiveButton("应用到草稿", (dialog, which) -> applyRegionDraft(region, conflicts))
                .show(), true);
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
        updateMaskPreview(true);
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
                        message = "保存后，关联应用将在下次启动时应用新假面。";
                    } else {
                        populate(true, false, "", "", "", false, false, false);
                        message = "保存模板后即可批量关联应用。";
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
                    message = "受模板「" + linkedTemplateName + "」统御。";
                } else {
                    message = individual.contains(Profile.KEY_ENABLED)
                            ? (profile.enabled ? "当前应用已启用伪装" : "当前应用伪装已关闭")
                            : "尚未保存配置";
                }
            }
        } catch (IllegalArgumentException | ClassCastException e) {
            populate(false, false, "", "", "", false, false, false);
            message = "配置无法读取，可以重新填写并保存。";
            warn = true;
        } catch (RuntimeException e) {
            available = false;
            populate(false, false, "", "", "", false, false, false);
            message = profileApplication().isConnected() ? "远程配置暂时无法读取，请返回首页重试。"
                    : profileApplication().connection();
            warn = true;
        }
        showTarget();
        showStatus(message, warn);
        updateMaskPreview(false);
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
        maskPreview.targetIcon.setVisibility(editingTemplate ? View.GONE : View.VISIBLE);
        maskPreview.templateTile.setVisibility(editingTemplate ? View.VISIBLE : View.GONE);
        templateNameField.setVisibility(editingTemplate ? View.VISIBLE : View.GONE);
        templateActionsRow.setVisibility(editingTemplate && templatePersisted ? View.VISIBLE : View.GONE);
        linkedTemplateBanner.setVisibility(linkedTemplateId.isEmpty() ? View.GONE : View.VISIBLE);
        maskPreview.extrasContainer.setVisibility(
                (editingTemplate || !linkedTemplateId.isEmpty()) ? View.VISIBLE : View.GONE);
        maskPreview.targetScope.setVisibility(editingTemplate ? View.GONE : View.VISIBLE);

        if (editingTemplate) {
            maskPreview.setControlState(false, null);
            String title = templatePersisted ? "编辑假面" : "捏造新面";
            maskPreview.targetName.setText(title);
            maskPreview.targetPackage.setVisibility(View.GONE);
            int count = templates == null ? 0 : templates.members(templateId).size();
            templateApps.setText("关联应用 · " + count + " 个");
            if (editing) topBar.setTitle(title);
            return;
        }
        AppCatalog.Entry app = catalog == null ? null : catalog.byPackage.get(loadedPackage);
        Drawable icon = app == null || app.application == null ? getPackageManager().getDefaultActivityIcon()
                : app.application.loadIcon(getPackageManager());
        maskPreview.targetIcon.setImageDrawable(icon);
        String label = app == null ? loadedPackage : app.label;
        maskPreview.targetName.setText(label);
        maskPreview.targetPackage.setText(loadedPackage);
        maskPreview.targetPackage.setVisibility(app == null || app.label.equals(loadedPackage) ? View.GONE : View.VISIBLE);
        Boolean scoped = catalog == null ? null : catalog.inScope(loadedPackage);
        maskPreview.setControlState(!linkedTemplateId.isEmpty(), scoped);
        maskPreview.targetScope.setText(Boolean.FALSE.equals(scoped) ? "LSPosed 未勾选"
                : scopeLabel(scoped));
        if (Boolean.TRUE.equals(scoped)) {
            ZwdUi.styleSkewBadge(maskPreview.targetScope, this,
                    R.color.jade_soft, R.color.jade, R.color.jade, false);
        } else if (Boolean.FALSE.equals(scoped)) {
            ZwdUi.styleSkewBadge(maskPreview.targetScope, this,
                    R.color.warning_bg, R.color.warning_text, R.color.gold, false);
        } else {
            ZwdUi.styleSkewBadge(maskPreview.targetScope, this,
                    R.color.field, R.color.text_muted, R.color.outline, false);
        }
        linkedTemplateHint.setText("当前受模板「" + linkedTemplateName + "」统御，参数随模板同步。");
        if (editing) topBar.setTitle(label);
    }

    private void updateMaskPreview(boolean animate) {
        if (maskPreview == null) return;
        CarrierProfile cp = CarrierProfile.forCountry(carrier.value);
        String simSummary = cp.region + " · " + cp.operator;
        String lang = language.value == null ? "" : language.value;
        String tz = timeZone.value == null ? "" : timeZone.value;
        boolean hasRegion = !lang.isEmpty() || !tz.isEmpty();
        String regionSummary;
        if (!lang.isEmpty() && !tz.isEmpty()) {
            String shortTz = tz.contains("/") ? tz.substring(tz.lastIndexOf('/') + 1).replace('_', ' ') : tz;
            regionSummary = lang + " · " + shortTz;
        } else if (!lang.isEmpty()) {
            regionSummary = lang;
        } else {
            regionSummary = tz.contains("/") ? tz.substring(tz.lastIndexOf('/') + 1).replace('_', ' ') : tz;
        }
        int privacyCount = (maskFingerprint.isChecked() ? 1 : 0)
                + (maskUsage.isChecked() ? 1 : 0)
                + (protectLocation.isChecked() ? 1 : 0);
        maskPreview.update(enabled.isChecked(), maskSim.isChecked(), simSummary,
                hasRegion, regionSummary, privacyCount, animate);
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
        String destination = editing && showingConfigured ? "返回已入局应用" : "返回戏台";
        topBar.setBack(editing && showingConfigured ? "‹ 列表" : "‹ 戏台", destination);
        topBar.root.setVisibility(subpage ? View.VISIBLE : View.GONE);
        if (list) {
            topBar.setTitle("已入局应用");
            int count = catalog == null ? 0 : catalog.configured.size();
            topBar.setBadge(count > 0 ? count + " 项" : "", R.color.field, R.color.text_muted, R.color.outline);
        } else if (editing) {
            showTarget();
            updateTopBarEditorBadge();
        }
        scroll.setVisibility(list ? View.GONE : View.VISIBLE);
        configuredPage.setVisibility(list ? View.VISIBLE : View.GONE);
        picker.setVisibility(subpage ? View.GONE : View.VISIBLE);
        editor.setVisibility(editing ? View.VISIBLE : View.GONE);
        footer.setVisibility(editing ? View.VISIBLE : View.GONE);
    }

    private void updateTopBarEditorBadge() {
        if (!editing) return;
        if (dirty) {
            topBar.setBadge("待保存", R.color.warning_bg, R.color.warning_text, R.color.gold);
        } else if (!linkedTemplateId.isEmpty()) {
            topBar.setBadge("模板统御", R.color.jade_soft, R.color.jade, R.color.jade);
        } else if (saved) {
            topBar.setBadge("已易形", R.color.jade_soft, R.color.jade, R.color.jade);
        } else {
            topBar.setBadge("", R.color.field, R.color.text_muted, R.color.outline);
        }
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
            ZwdBloodTheme.hapticDanger(footer);
            ZwdUi.styleDialog(this, ZwdUi.dialogBuilder(this, "放弃未保存的修改？", "当前改动尚未保存，返回后将不会保留。")
                    .setNegativeButton("继续编辑", null)
                    .setPositiveButton("放弃修改", (dialog, which) -> closeEditor())
                    .show(), true);
        } else {
            closeEditor();
        }
    }

    private void closeEditor() {
        InputMethodManager imm = getSystemService(InputMethodManager.class);
        if (imm != null) imm.hideSoftInputFromWindow(editor.getWindowToken(), 0);
        editor.clearFocus();
        loadedPackage = null;
        templateId = null;
        linkedTemplateId = "";
        linkedTemplateName = "";
        dirty = false;
        updateFooterBleed(false);
        saveSeal.clear();
        clearBatchPicker();
        setEditing(false);
    }

    private void markEdited() {
        if (!populating && (loadedPackage != null || templateId != null) && available) {
            dirty = true;
            saved = false;
            saveSeal.clear();
            showStatus("有未保存的修改", false);
        }
    }

    private void updateFooterBleed(boolean bleeding) {
        if (footerBg != null) {
            footerBg.setDirtyBleeding(bleeding);
        }
        if (bleeding && ValueAnimator.areAnimatorsEnabled() && ZwdBloodTheme.isRich(this)) {
            if (footerBleedAnim == null) {
                ValueAnimator anim = ValueAnimator.ofFloat(0f, 1f);
                anim.setDuration(2000);
                anim.setRepeatCount(ValueAnimator.INFINITE);
                anim.setInterpolator(new LinearInterpolator());
                anim.addUpdateListener(a -> {
                    if (footerBg != null) footerBg.setPulsePhase((float) a.getAnimatedValue());
                });
                footerBleedAnim = anim;
                anim.start();
            }
        } else {
            stopFooterBleedAnim();
        }
    }

    private void stopFooterBleedAnim() {
        if (footerBleedAnim != null) {
            footerBleedAnim.cancel();
            footerBleedAnim = null;
        }
        if (footerBg != null) {
            footerBg.setPulsePhase(0f);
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
                showStatus("已易形保存。请强行停止目标应用，再重新打开。", false);
                saveSeal.stamp("已易形");
                if (horrorOverlay != null) horrorOverlay.triggerTraumaFlash(true);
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
        showStatus(firstSave ? "模板已保存，可立即关联应用。"
                : "模板已保存。请强行停止关联应用，再重新打开。", false);
        saveSeal.stamp("成假面");
        if (horrorOverlay != null) horrorOverlay.triggerTraumaFlash(true);
        if (firstSave) chooseTemplateApps();
    }

    private void confirmDeleteTemplate() {
        String id = templateId;
        ZwdBloodTheme.hapticDanger(deleteTemplate);
        ZwdUi.styleDialog(this, ZwdUi.dialogBuilder(this, "销毁此假面模板？",
                        "关联应用会解除关联，并恢复各自原有的独立配置。")
                .setNegativeButton("取消", null)
                .setPositiveButton("销毁模板", (dialog, which) -> {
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
                        if (horrorOverlay != null) horrorOverlay.triggerTraumaFlash(true);
                        toast("模板已删除，请重启原来关联的应用。");
                    } catch (RuntimeException e) {
                        showStatus("无法删除模板，请确认 LSPosed 已连接后重试。", true);
                    }
                })
                .show(), true);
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
        boolean connected = app.isConnected();
        String msg = app.connection();
        stageHeader.setFrameworkStatus(connected, msg);
        frameworkTape.setText(msg + " · 点击查看启用步骤");
        frameworkTape.setVisibility(connected ? View.GONE : View.VISIBLE);

        if (!connected) templates = null;
        renderTemplates();
        if (resumed) refreshCatalog();
        if (!editing || available == connected) {
            return;
        }
        available = connected;
        if (!available) {
            showStatus(msg, true);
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
        status.setTextColor(getColor(warn ? R.color.danger : R.color.text_muted));
        status.setBackground(warn ? ZwdDrawables.omenBannerDrawable(this, true, 0x1911L) : null);
        status.setPadding(warn ? dp(24) : 0, warn ? dp(6) : 0, warn ? dp(10) : 0, warn ? dp(6) : 0);
        updateFooterBleed(editing && dirty);

        if (saved && !dirty && linkedTemplateId.isEmpty() && saveSeal.getVisibility() != View.VISIBLE) {
            saveSeal.showStatic(templateId != null ? "成假面" : "已易形");
        } else if (dirty || !saved) {
            saveSeal.clear();
        }

        appInfo.setVisibility(templateId == null && available && !dirty && (saved || enabled.isChecked())
                ? View.VISIBLE : View.GONE);
        saveButton.setVisibility(linkedTemplateId.isEmpty() ? View.VISIBLE : View.GONE);
        saveButton.setEnabled(canEdit && dirty);
        saveButton.setText(saved ? "已保存" : templateId != null ? "保存模板" : "保存伪装");
        ZwdUi.styleBrushButton(saveButton, this,
                saveButton.isEnabled()
                        ? ZwdDrawables.BrushButtonDrawable.Variant.PRIMARY
                        : ZwdDrawables.BrushButtonDrawable.Variant.SECONDARY,
                saveButton.isEnabled() ? R.color.accent : R.color.field,
                saveButton.isEnabled() ? R.color.on_accent : R.color.text_muted,
                saveButton.isEnabled() ? R.color.ink_hard : R.color.outline);
        updateTopBarEditorBadge();
    }

    private ChoiceField choice(LinearLayout parent, String title, int margin, String emptyLabel,
                               Supplier<Collection<String>> options, Function<String, String> label) {
        ChoiceField view = new ChoiceField(title, emptyLabel, options, label);
        view.setId(View.generateViewId());
        TextView caption = ZwdUi.text(this, title, 13f, R.color.text_main, true);
        caption.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD));
        caption.setLabelFor(view.getId());
        ZwdUi.add(parent, caption, margin);
        ZwdUi.add(parent, view, 5);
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
            setMinimumHeight(dp(48));
            setStateListAnimator(null);
            setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
            setSingleLine(true);
            setEllipsize(TextUtils.TruncateAt.END);
            ZwdUi.styleBrushButton(this, ProfileActivity.this, ZwdDrawables.BrushButtonDrawable.Variant.SECONDARY,
                    R.color.field, R.color.text_main, R.color.outline);
            ZwdUi.attachRitualPress(this);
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

            AlertDialog.Builder dialogBuilder = ZwdUi.dialogBuilder(ProfileActivity.this, "选择" + title, null)
                    .setNegativeButton("取消", null);
            if (emptyLabel == null) {
                CharSequence[] items = keys.stream().map(labels::get).toArray(CharSequence[]::new);
                AlertDialog dialog = dialogBuilder.setSingleChoiceItems(items, keys.indexOf(value), (d, position) -> {
                    choose(keys.get(position));
                    d.dismiss();
                }).show();
                ZwdUi.styleDialog(ProfileActivity.this, dialog);
                return;
            }

            LinearLayout content = ZwdUi.column(ProfileActivity.this);
            content.setPadding(dp(16), dp(8), dp(16), dp(4));
            List<String> matches = new ArrayList<>();
            ListView list = new ListView(ProfileActivity.this);
            ArrayAdapter<String> adapter = new ArrayAdapter<>(ProfileActivity.this,
                    android.R.layout.simple_list_item_single_choice);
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

            ZwdUi.SearchBoxHolder searchHolder = ZwdUi.searchBox(ProfileActivity.this, "搜索" + title, updateResults);
            ZwdUi.add(content, searchHolder.container, 0);

            int height = Math.min(dp(360), getResources().getDisplayMetrics().heightPixels / 2);
            LinearLayout.LayoutParams listLp = new LinearLayout.LayoutParams(MATCH, height);
            listLp.topMargin = dp(8);
            content.addView(list, listLp);
            list.setChoiceMode(ListView.CHOICE_MODE_SINGLE);
            list.setAdapter(adapter);
            updateResults.accept("");

            AlertDialog dialog = dialogBuilder.setView(content).create();
            list.setOnItemClickListener((parent, view, position, id) -> {
                choose(matches.get(position));
                dialog.dismiss();
            });
            dialog.show();
            ZwdUi.styleDialog(ProfileActivity.this, dialog);
        }

        private void choose(String selection) {
            if (!selection.equals(value)) {
                setValue(selection);
                markEdited();
                updateMaskPreview(true);
            }
        }
    }

    private final class ConfiguredIconsRow extends LinearLayout {
        private final Paint threadPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint knotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path threadPath = new Path();

        ConfiguredIconsRow(Context context) {
            super(context);
            setWillNotDraw(false);
            setClipChildren(false);
            setClipToPadding(false);
            threadPaint.setStyle(Paint.Style.STROKE);
            threadPaint.setStrokeCap(Paint.Cap.ROUND);
            threadPaint.setStrokeWidth(ZwdDrawables.dpF(context, 1.15f));
            threadPaint.setColor(context.getColor(R.color.blood_thread));
            knotPaint.setStyle(Paint.Style.FILL);
            knotPaint.setColor(context.getColor(R.color.blood_fresh));
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            int count = getChildCount();
            List<View> imgs = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                View child = getChildAt(i);
                if (child instanceof ImageView && child.getVisibility() == VISIBLE) {
                    imgs.add(child);
                }
            }
            if (imgs.size() < 2) return;
            int a = Math.round(205 * (0.45f + 0.55f * ZwdBloodTheme.intensity(getContext())));
            threadPaint.setAlpha(a);
            knotPaint.setAlpha(a);
            for (int i = 0; i < imgs.size() - 1; i++) {
                View v1 = imgs.get(i);
                View v2 = imgs.get(i + 1);
                float sx = v1.getLeft() + v1.getWidth() * 0.5f;
                float sy = v1.getTop() + v1.getHeight() * 0.5f;
                float ex = v2.getLeft() + v2.getWidth() * 0.5f;
                float ey = v2.getTop() + v2.getHeight() * 0.5f;
                float sag = dp(i % 2 == 0 ? 7 : -6);
                threadPath.reset();
                threadPath.moveTo(sx, sy);
                threadPath.quadTo((sx + ex) * 0.5f, (sy + ey) * 0.5f + sag, ex, ey);
                canvas.drawPath(threadPath, threadPaint);
                canvas.drawCircle(sx, sy, ZwdDrawables.dpF(getContext(), 1.5f), knotPaint);
            }
        }
    }

    private final class TemplateRopeStrip extends LinearLayout {
        private final Paint ropePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint knotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path ropePath = new Path();

        TemplateRopeStrip(Context context) {
            super(context);
            setOrientation(HORIZONTAL);
            setWillNotDraw(false);
            ropePaint.setStyle(Paint.Style.STROKE);
            ropePaint.setStrokeCap(Paint.Cap.ROUND);
            ropePaint.setStrokeWidth(ZwdDrawables.dpF(context, 1.4f));
            ropePaint.setColor(context.getColor(R.color.blood_thread));
            knotPaint.setStyle(Paint.Style.FILL);
            knotPaint.setColor(context.getColor(R.color.blood_fresh));
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth();
            if (w <= 0f) return;
            float baseY = ZwdDrawables.dpF(getContext(), 10f);
            ropePath.reset();
            ropePath.moveTo(0f, baseY - ZwdDrawables.dpF(getContext(), 2f));
            int count = getChildCount();
            if (count <= 0) {
                ropePath.quadTo(w * 0.5f, baseY + ZwdDrawables.dpF(getContext(), 5f), w, baseY);
                canvas.drawPath(ropePath, ropePaint);
                return;
            }
            for (int i = 0; i < count; i++) {
                View child = getChildAt(i);
                float cx = child.getLeft() + child.getWidth() * 0.5f;
                float sag = ZwdDrawables.dpF(getContext(), (i % 2 == 0) ? 3.5f : 6.0f);
                ropePath.lineTo(cx, baseY + sag);
                canvas.drawCircle(cx, baseY + sag, ZwdDrawables.dpF(getContext(), 2.1f), knotPaint);
            }
            ropePath.lineTo(w, baseY - ZwdDrawables.dpF(getContext(), 1f));
            canvas.drawPath(ropePath, ropePaint);
        }
    }

    private int dp(int value) {
        return ZwdDrawables.dp(this, value);
    }
}
