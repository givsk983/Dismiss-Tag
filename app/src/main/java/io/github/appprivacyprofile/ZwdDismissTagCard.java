package io.github.appprivacyprofile;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Possession Dossier card: escalates organically from cold ash paper (0) -> creeping blood seep &
 * cracks (1-2) -> full possession with tangled crimson puppet threads, gravity drips, and a violent
 * crimson brush slash across the original package identity (3).
 */
final class ZwdDismissTagCard extends LinearLayout {
    final ImageView targetIcon;
    final ZwdTileView templateTile;
    final TextView targetName;
    final TextView targetPackage;
    final TextView targetScope;
    final LinearLayout extrasContainer;

    private final LinearLayout identityRow;
    private final ZwdDrawables.TornFolioDrawable plateBg;
    private final ZwdGlitchTextView stateTag;
    private final TelemetryChip simChip;
    private final TelemetryChip regionChip;
    private final TelemetryChip privacyChip;
    private final Paint threadPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint brokenThreadPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint knotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint slashBleedPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint slashCorePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path threadPath = new Path();
    private final Path pkgSlashPath = new Path();
    private boolean templateControlled;
    private Boolean scopedState;
    private int erosionLevel;

    ZwdDismissTagCard(Context context) {
        super(context);
        setOrientation(VERTICAL);
        setClipChildren(false);
        setClipToPadding(false);

        threadPaint.setStyle(Paint.Style.STROKE);
        threadPaint.setStrokeCap(Paint.Cap.ROUND);
        threadPaint.setStrokeWidth(ZwdDrawables.dpF(context, 1.0f));
        threadPaint.setColor(context.getColor(R.color.blood_thread));

        brokenThreadPaint.setStyle(Paint.Style.STROKE);
        brokenThreadPaint.setStrokeCap(Paint.Cap.ROUND);
        brokenThreadPaint.setStrokeWidth(ZwdDrawables.dpF(context, 0.95f));
        brokenThreadPaint.setColor(context.getColor(R.color.blood_thread_broken));

        knotPaint.setStyle(Paint.Style.FILL);
        knotPaint.setColor(context.getColor(R.color.blood_fresh));

        slashBleedPaint.setStyle(Paint.Style.STROKE);
        slashBleedPaint.setStrokeCap(Paint.Cap.ROUND);
        slashBleedPaint.setStrokeWidth(ZwdDrawables.dpF(context, 4.5f));
        slashBleedPaint.setColor(0x665A080C);

        slashCorePaint.setStyle(Paint.Style.STROKE);
        slashCorePaint.setStrokeCap(Paint.Cap.ROUND);
        slashCorePaint.setStrokeWidth(ZwdDrawables.dpF(context, 1.9f));
        slashCorePaint.setColor(context.getColor(R.color.blood_fresh));

        plateBg = ZwdDrawables.tornFolio(
                        context,
                        ZwdDrawables.TornFolioDrawable.Style.DOSSIER_SHEET,
                        R.color.surface,
                        R.color.outline)
                .seed(0x8811L)
                .sideBite(true)
                .stitches(true);
        setBackground(plateBg);
        setPadding(
                ZwdDrawables.dp(context, 17),
                ZwdDrawables.dp(context, 16),
                ZwdDrawables.dp(context, 21),
                ZwdDrawables.dp(context, 22));

        identityRow = ZwdUi.row(context);
        identityRow.setGravity(Gravity.CENTER_VERTICAL);
        identityRow.setClipChildren(false);
        identityRow.setClipToPadding(false);

        targetIcon = new ImageView(context);
        targetIcon.setBackground(ZwdDrawables.woundIconFrameDrawable(context, ZwdDrawables.ICON_IDLE, 0x8821L));
        targetIcon.setPadding(ZwdDrawables.dp(context, 5), ZwdDrawables.dp(context, 5),
                ZwdDrawables.dp(context, 5), ZwdDrawables.dp(context, 5));
        targetIcon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LayoutParams iconLp = new LayoutParams(ZwdDrawables.dp(context, 50), ZwdDrawables.dp(context, 50));
        iconLp.setMarginEnd(ZwdDrawables.dp(context, 12));
        identityRow.addView(targetIcon, iconLp);

        templateTile = new ZwdTileView(context);
        templateTile.setCompact(true);
        templateTile.setTileState(true, "面", ZwdTileView.INK_CRIMSON, false);
        templateTile.setRotation(-7f);
        templateTile.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LayoutParams tileLp = new LayoutParams(ZwdDrawables.dp(context, 44), ZwdDrawables.dp(context, 52));
        tileLp.setMarginEnd(ZwdDrawables.dp(context, 12));
        identityRow.addView(templateTile, tileLp);

        LinearLayout titleCol = ZwdUi.column(context);
        targetName = ZwdUi.heading(context, "", 19, R.color.text_main);
        targetName.setSingleLine(true);
        targetName.setEllipsize(TextUtils.TruncateAt.END);
        titleCol.addView(targetName, new LayoutParams(ZwdUi.MATCH, ZwdUi.WRAP));

        targetPackage = ZwdUi.text(context, "", 12, R.color.text_muted, false);
        targetPackage.setTextIsSelectable(true);
        targetPackage.setSingleLine(true);
        targetPackage.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        ZwdUi.add(titleCol, targetPackage, 2);

        LinearLayout badgeRow = ZwdUi.row(context);
        badgeRow.setGravity(Gravity.CENTER_VERTICAL);
        LayoutParams badgeRowLp = new LayoutParams(ZwdUi.MATCH, ZwdUi.WRAP);
        badgeRowLp.topMargin = ZwdDrawables.dp(context, 6);

        targetScope = ZwdUi.skewBadge(context, "", R.color.field, R.color.text_muted, R.color.outline);
        targetScope.setEllipsize(TextUtils.TruncateAt.END);
        badgeRow.addView(targetScope, new LayoutParams(ZwdUi.WRAP, ZwdUi.WRAP));

        stateTag = new ZwdGlitchTextView(context);
        stateTag.setText("未启伪装");
        stateTag.setHallucinationAlternates("真身已亡", "面皮贴骨", "已被替身");
        stateTag.setTextSizeSp(12);
        stateTag.setTextColorRes(R.color.text_muted);
        LayoutParams stateLp = new LayoutParams(ZwdUi.WRAP, ZwdUi.WRAP);
        stateLp.setMarginStart(ZwdDrawables.dp(context, 8));
        badgeRow.addView(stateTag, stateLp);

        titleCol.addView(badgeRow, badgeRowLp);
        identityRow.addView(titleCol, new LayoutParams(0, ZwdUi.WRAP, 1f));
        addView(identityRow, new LayoutParams(ZwdUi.MATCH, ZwdUi.WRAP));

        extrasContainer = ZwdUi.column(context);
        extrasContainer.setVisibility(GONE);
        ZwdUi.add(this, extrasContainer, 8);

        View divider = ZwdDrawables.scarDivider(context, 0x8833L);
        LayoutParams divLp = new LayoutParams(ZwdUi.MATCH, ZwdUi.WRAP);
        divLp.topMargin = ZwdDrawables.dp(context, 8);
        addView(divider, divLp);

        LinearLayout telemetryRow = ZwdUi.row(context);
        telemetryRow.setClipChildren(false);
        telemetryRow.setClipToPadding(false);
        LayoutParams telLp = new LayoutParams(ZwdUi.MATCH, ZwdUi.WRAP);
        telLp.topMargin = ZwdDrawables.dp(context, 10);

        simChip = new TelemetryChip(context, "SIM", 0x8841L, -1.5f);
        regionChip = new TelemetryChip(context, "语区", 0x8842L, 1.1f);
        privacyChip = new TelemetryChip(context, "隐匿", 0x8843L, -1.2f);

        LayoutParams c1 = new LayoutParams(0, ZwdUi.WRAP, 1f);
        c1.setMarginEnd(ZwdDrawables.dp(context, 6));
        LayoutParams c2 = new LayoutParams(0, ZwdUi.WRAP, 1f);
        c2.setMarginEnd(ZwdDrawables.dp(context, 6));
        LayoutParams c3 = new LayoutParams(0, ZwdUi.WRAP, 1f);

        telemetryRow.addView(simChip, c1);
        telemetryRow.addView(regionChip, c2);
        telemetryRow.addView(privacyChip, c3);
        addView(telemetryRow, telLp);
    }

    void setControlState(boolean templateControlled, Boolean scoped) {
        this.templateControlled = templateControlled;
        this.scopedState = scoped;
        refreshIconFrame();
        invalidate();
    }

    private void refreshIconFrame() {
        int iconState = Boolean.FALSE.equals(scopedState)
                ? ZwdDrawables.ICON_SEVERED
                : ((templateControlled || erosionLevel > 0) ? ZwdDrawables.ICON_BOUND : ZwdDrawables.ICON_IDLE);
        targetIcon.setBackground(ZwdDrawables.woundIconFrameDrawable(getContext(), iconState, 0x8821L));
    }

    void update(boolean enabled, boolean maskSim, String simSummary,
                boolean hasRegion, String regionSummary, int privacyCount, boolean animate) {
        int activeCount = (enabled && maskSim ? 1 : 0)
                + (enabled && hasRegion ? 1 : 0)
                + (enabled && privacyCount > 0 ? 1 : 0);
        int prevErosion = erosionLevel;
        erosionLevel = enabled ? activeCount : 0;

        plateBg.misregistered(erosionLevel > 0);
        switch (erosionLevel) {
            case 1 -> {
                plateBg.bloodSeep(0.38f).crackLevel(0.32f).drips(false);
                templateTile.setBloodCrackLevel(0.38f);
            }
            case 2 -> {
                plateBg.bloodSeep(0.72f).crackLevel(0.68f).drips(false);
                templateTile.setBloodCrackLevel(0.72f);
            }
            case 3 -> {
                plateBg.bloodSeep(1.0f).crackLevel(1.0f).drips(true);
                templateTile.setBloodCrackLevel(1.0f);
            }
            default -> {
                plateBg.bloodSeep(0f).crackLevel(0f).drips(false);
                templateTile.setBloodCrackLevel(0f);
            }
        }
        refreshIconFrame();

        if (erosionLevel >= 3) {
            stateTag.setText("真身已死");
            stateTag.setTextColorRes(R.color.danger);
            stateTag.setGlitchEnabled(true);
            stateTag.setIntermittentGlitch(true);
            stateTag.setStruck(true, animate);
            if (animate && prevErosion < 3) {
                stateTag.triggerGlitchBurst();
                templateTile.playSheenSweep();
            }
        } else if (erosionLevel == 2) {
            stateTag.setText("易形过半");
            stateTag.setTextColorRes(R.color.accent);
            stateTag.setGlitchEnabled(true);
            stateTag.setIntermittentGlitch(true);
            stateTag.setStruck(true, animate);
        } else if (erosionLevel == 1) {
            stateTag.setText("剥皮初成");
            stateTag.setTextColorRes(R.color.accent);
            stateTag.setGlitchEnabled(true);
            stateTag.setIntermittentGlitch(false);
            stateTag.setStruck(true, animate);
        } else if (enabled) {
            stateTag.setText("待择皮囊");
            stateTag.setTextColorRes(R.color.warning_text);
            stateTag.setGlitchEnabled(false);
            stateTag.setIntermittentGlitch(false);
            stateTag.setStruck(false, animate);
        } else {
            stateTag.setText("未启伪装");
            stateTag.setTextColorRes(R.color.text_muted);
            stateTag.setGlitchEnabled(false);
            stateTag.setIntermittentGlitch(false);
            stateTag.setStruck(false, animate);
        }

        boolean simOn = enabled && maskSim;
        simChip.update(simOn ? simSummary : "原卡", simOn,
                R.color.accent_deep, R.color.on_accent, R.color.blood_fresh);

        boolean regionOn = enabled && hasRegion;
        regionChip.update(regionOn ? regionSummary : "跟随", regionOn,
                R.color.jade_soft, R.color.jade, R.color.jade);

        boolean privacyOn = enabled && privacyCount > 0;
        privacyChip.update(privacyOn ? privacyCount + "/3 项" : "未启", privacyOn,
                R.color.talisman_paper, R.color.hero_badge, R.color.gold);
        invalidate();
    }

    @Override
    protected void dispatchDraw(Canvas canvas) {
        super.dispatchDraw(canvas);
        if (getWidth() <= 0) return;

        // Violent crimson slash crossing out original package name at max possession
        if (erosionLevel >= 3 && targetPackage.getVisibility() == VISIBLE && targetPackage.getWidth() > 0) {
            int[] pkgLoc = new int[2];
            int[] selfLoc = new int[2];
            targetPackage.getLocationInWindow(pkgLoc);
            getLocationInWindow(selfLoc);
            float px = pkgLoc[0] - selfLoc[0];
            float py = pkgLoc[1] - selfLoc[1];
            float pw = Math.min(targetPackage.getWidth(), targetPackage.getPaint().measureText(
                    targetPackage.getText().toString()) + ZwdDrawables.dpF(getContext(), 10f));
            float ph = targetPackage.getHeight();
            pkgSlashPath.reset();
            pkgSlashPath.moveTo(px - ZwdDrawables.dpF(getContext(), 2f), py + ph * 0.65f);
            pkgSlashPath.quadTo(px + pw * 0.5f, py + ph * 0.36f, px + pw, py + ph * 0.44f);
            canvas.drawPath(pkgSlashPath, slashBleedPaint);
            canvas.drawPath(pkgSlashPath, slashCorePaint);
        }

        if (!templateControlled && erosionLevel < 2) {
            return;
        }
        View anchor = targetIcon.getVisibility() == VISIBLE ? targetIcon : templateTile;
        if (anchor.getVisibility() != VISIBLE || anchor.getWidth() <= 0) {
            return;
        }

        float ax = identityRow.getLeft() + anchor.getLeft();
        float ay = identityRow.getTop() + anchor.getTop();
        float aw = anchor.getWidth();
        float ah = anchor.getHeight();
        boolean severed = Boolean.FALSE.equals(scopedState);
        int baseThreadAlpha = Math.round((severed ? 150 : 220) * (0.4f + 0.6f * ZwdBloodTheme.intensity(getContext())));
        threadPaint.setColor(ZwdDrawables.withAlpha(getContext().getColor(R.color.blood_thread), baseThreadAlpha));
        knotPaint.setColor(ZwdDrawables.withAlpha(getContext().getColor(R.color.blood_fresh), baseThreadAlpha));

        float yEnd = ay + ZwdDrawables.dpF(getContext(), 3f);
        drawPuppetThread(canvas, ax + aw * 0.16f, 0f, ax + aw * 0.25f, yEnd, -ZwdDrawables.dpF(getContext(), 5f), severed);
        drawPuppetThread(canvas, ax + aw * 0.52f, 0f, ax + aw * 0.50f, yEnd - ZwdDrawables.dpF(getContext(), 1f), ZwdDrawables.dpF(getContext(), 3f), severed);
        drawPuppetThread(canvas, ax + aw * 0.84f, 0f, ax + aw * 0.75f, yEnd, ZwdDrawables.dpF(getContext(), 5f), severed);

        if (templateControlled && extrasContainer.getVisibility() == VISIBLE && extrasContainer.getHeight() > 0) {
            float sx = ax + aw * 0.5f;
            float sy = ay + ah;
            float ex = extrasContainer.getLeft() + ZwdDrawables.dpF(getContext(), 32f);
            float ey = extrasContainer.getTop() + ZwdDrawables.dpF(getContext(), 10f);
            drawPuppetThread(canvas, sx, sy, ex, ey, -ZwdDrawables.dpF(getContext(), 7f), severed);
        }
    }

    private void drawPuppetThread(Canvas canvas, float sx, float sy, float ex, float ey,
                                  float bendX, boolean severed) {
        if (severed) {
            float mx1 = sx + (ex - sx) * 0.36f + bendX * 0.35f;
            float my1 = sy + (ey - sy) * 0.36f;
            float mx2 = sx + (ex - sx) * 0.64f + bendX * 0.25f;
            float my2 = sy + (ey - sy) * 0.64f;
            canvas.drawLine(sx, sy, mx1, my1, brokenThreadPaint);
            canvas.drawLine(mx2, my2, ex, ey, brokenThreadPaint);
            return;
        }
        threadPath.reset();
        threadPath.moveTo(sx, sy);
        threadPath.quadTo((sx + ex) * 0.5f + bendX, (sy + ey) * 0.5f, ex, ey);
        canvas.drawPath(threadPath, threadPaint);
        canvas.drawCircle(ex, ey, ZwdDrawables.dpF(getContext(), 1.7f), knotPaint);
    }

    private static final class TelemetryChip extends LinearLayout {
        private final TextView labelView;
        private final TextView valueView;
        private final long seed;

        TelemetryChip(Context context, String label, long seed, float tiltDeg) {
            super(context);
            this.seed = seed;
            setOrientation(VERTICAL);
            setGravity(Gravity.CENTER_HORIZONTAL);
            setRotation(tiltDeg);

            labelView = new TextView(context);
            labelView.setText(label);
            labelView.setTextSize(9.5f);
            labelView.setLetterSpacing(0.08f);
            labelView.setSingleLine(true);
            labelView.setGravity(Gravity.CENTER);
            labelView.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD));
            addView(labelView, new LayoutParams(ZwdUi.MATCH, ZwdUi.WRAP));

            valueView = new TextView(context);
            valueView.setTextSize(11.5f);
            valueView.setSingleLine(true);
            valueView.setEllipsize(TextUtils.TruncateAt.END);
            valueView.setGravity(Gravity.CENTER);
            valueView.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            LayoutParams valLp = new LayoutParams(ZwdUi.MATCH, ZwdUi.WRAP);
            valLp.topMargin = ZwdDrawables.dp(context, 1);
            addView(valueView, valLp);
        }

        void update(String value, boolean active, int fillRes, int textRes, int strokeRes) {
            Context context = getContext();
            valueView.setText(value);
            int actualFill = active ? fillRes : R.color.field;
            int actualText = active ? textRes : R.color.text_muted;
            int actualStroke = active ? strokeRes : R.color.outline_subtle;

            labelView.setTextColor(ZwdDrawables.withAlpha(context.getColor(actualText), active ? 210 : 165));
            valueView.setTextColor(context.getColor(actualText));
            setBackground(ZwdDrawables.sealChip(context, actualFill, actualText, actualStroke, active, false, seed));
            setPadding(
                    ZwdDrawables.dp(context, 10),
                    ZwdDrawables.dp(context, 6),
                    ZwdDrawables.dp(context, 10),
                    ZwdDrawables.dp(context, 6));
        }
    }
}
