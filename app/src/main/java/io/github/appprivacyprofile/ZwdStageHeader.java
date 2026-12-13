package io.github.appprivacyprofile;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.LinearInterpolator;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Open-abyss haunted altar header: NO boxed header rectangle. Features a hanging cracked-bone
 * effigy with an interior Watcher Eye, fluttering torn funeral talisman streamers, sagging knotted
 * crimson puppet cords, a secondary lurking rift eye, and hallucinatory possessed typography.
 */
final class ZwdStageHeader extends LinearLayout {
    private static final String[] MOTTOS = {
            "真亦假时假亦真",
            "别信我 · 我是坐忘道",
            "以假修真 · 瞒天过海",
            "红中在此 · 莫辨真伪",
            "无面窥天 · 换皮成真"
    };

    private final FrameLayout tileStage;
    private final TalismanStreamerView streamerLeft;
    private final TalismanStreamerView streamerRight;
    private final ZwdTileView heroTile;
    private final ZwdGlitchTextView mainTitle;
    private final ZwdGlitchTextView dismissTagText;
    private final ZwdGlitchTextView mottoView;
    private final TextView frameworkChip;

    private final Paint candleGlowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fgThreadPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fgKnotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bottomRopePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint riftVoidPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dripPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dripGlintPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path fgThreadPath = new Path();
    private final Path ropePath = new Path();
    private final Path riftPath = new Path();
    private final Path workPath = new Path();

    private int stageFaceIndex;
    private float scrollTension;
    private float fanSpread;
    private float twangOffset;
    private float atmosphereLevel = 0.25f;
    private float idlePhase;
    private float flickerGlow = 0.8f;
    private float lookX = 0.15f;
    private float lookY = 0.05f;
    private float blinkOpen = 0.82f;
    private boolean initialSheenPlayed;
    private Runnable onTraumaTrigger;
    private ValueAnimator fanAnim;
    private ValueAnimator twangAnim;
    private ValueAnimator watcherAnim;
    private int lastGlowW = -1;
    private int lastGlowH = -1;
    private final Runnable initialSheenRunnable = new Runnable() {
        @Override
        public void run() {
            if (!initialSheenPlayed && isAttachedToWindow()) {
                initialSheenPlayed = true;
                heroTile.playSheenSweep();
            }
        }
    };

    ZwdStageHeader(Context context, Runnable onStatusClick, Runnable onHelpClick) {
        this(context, onStatusClick, onHelpClick, null);
    }

    ZwdStageHeader(Context context, Runnable onStatusClick, Runnable onHelpClick, Runnable onBloodToggle) {
        super(context);
        setOrientation(VERTICAL);
        setClipChildren(false);
        setClipToPadding(false);
        setWillNotDraw(false);

        setPadding(
                ZwdDrawables.dp(context, 16),
                ZwdDrawables.dp(context, 12),
                ZwdDrawables.dp(context, 16),
                ZwdDrawables.dp(context, 14));

        candleGlowPaint.setStyle(Paint.Style.FILL);

        fgThreadPaint.setStyle(Paint.Style.STROKE);
        fgThreadPaint.setStrokeCap(Paint.Cap.ROUND);
        fgThreadPaint.setStrokeWidth(ZwdDrawables.dpF(context, 0.9f));
        fgThreadPaint.setColor(0xC8981218);

        fgKnotPaint.setStyle(Paint.Style.FILL);
        fgKnotPaint.setColor(0xE8C4141A);

        bottomRopePaint.setStyle(Paint.Style.STROKE);
        bottomRopePaint.setStrokeCap(Paint.Cap.ROUND);
        bottomRopePaint.setStrokeWidth(ZwdDrawables.dpF(context, 1.4f));
        bottomRopePaint.setColor(0xB87B0E14);

        riftVoidPaint.setStyle(Paint.Style.FILL);
        riftVoidPaint.setColor(0xE8040203);

        dripPaint.setStyle(Paint.Style.FILL);
        dripPaint.setColor(context.getColor(R.color.blood_fresh));

        dripGlintPaint.setStyle(Paint.Style.FILL);
        dripGlintPaint.setColor(0x4EE6DCCB);

        // Top micro-HUD: left status seal + right chipped woodblock seals
        LinearLayout topHud = ZwdUi.row(context);
        topHud.setGravity(Gravity.CENTER_VERTICAL);
        topHud.setClipChildren(false);
        topHud.setClipToPadding(false);

        frameworkChip = new TextView(context);
        frameworkChip.setTextSize(11.5f);
        frameworkChip.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        frameworkChip.setSingleLine(true);
        frameworkChip.setClickable(true);
        frameworkChip.setFocusable(true);
        frameworkChip.setOnClickListener(v -> onStatusClick.run());
        ZwdUi.attachRitualPress(frameworkChip);
        topHud.addView(frameworkChip, new LayoutParams(ZwdUi.WRAP, ZwdUi.WRAP));

        View spacer = new View(context);
        topHud.addView(spacer, new LayoutParams(0, 1, 1f));

        if (onBloodToggle != null) {
            boolean rich = ZwdBloodTheme.isRich(context);
            Button bloodBtn = makeSealButton(context, rich ? "癫" : "敛",
                    rich ? "当前为癫狂血墨模式，点击切为敛藏" : "当前为敛藏模式，点击切为癫狂血墨",
                    rich ? R.color.accent_deep : R.color.field,
                    rich ? R.color.hero_text : R.color.hero_muted,
                    rich ? R.color.blood_fresh : R.color.outline,
                    0x4401L, () -> {
                        ZwdBloodTheme.hapticShudder(this);
                        ZwdBloodTheme.toggle(context);
                        onBloodToggle.run();
                    });
            bloodBtn.setRotation(-3.5f);
            LinearLayout.LayoutParams bloodLp = new LinearLayout.LayoutParams(
                    ZwdDrawables.dp(context, 38), ZwdDrawables.dp(context, 34));
            bloodLp.setMarginEnd(ZwdDrawables.dp(context, 8));
            topHud.addView(bloodBtn, bloodLp);
        }

        Button helpBtn = makeSealButton(context, "诀", "法诀帮助",
                R.color.charred_wood, R.color.hero_text, R.color.outline, 0x4402L, onHelpClick);
        helpBtn.setRotation(2.8f);
        topHud.addView(helpBtn, new LayoutParams(ZwdDrawables.dp(context, 38), ZwdDrawables.dp(context, 34)));

        addView(topHud, new LayoutParams(ZwdUi.MATCH, ZwdUi.WRAP));

        // Open-abyss altar row: hanging effigy + streamers on left, possessed typography on right
        LinearLayout stageRow = ZwdUi.row(context);
        stageRow.setGravity(Gravity.TOP);
        stageRow.setClipChildren(false);
        stageRow.setClipToPadding(false);
        LayoutParams stageLp = new LayoutParams(ZwdUi.MATCH, ZwdUi.WRAP);
        stageLp.topMargin = ZwdDrawables.dp(context, 16);

        tileStage = new FrameLayout(context);
        tileStage.setClipChildren(false);
        tileStage.setClipToPadding(false);
        LayoutParams tileStageLp = new LayoutParams(
                ZwdDrawables.dp(context, 102), ZwdDrawables.dp(context, 114));

        streamerLeft = new TalismanStreamerView(context, 0x5511L);
        streamerLeft.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        FrameLayout.LayoutParams sLeftLp = new FrameLayout.LayoutParams(
                ZwdDrawables.dp(context, 28), ZwdDrawables.dp(context, 84), Gravity.TOP | Gravity.START);
        sLeftLp.setMargins(ZwdDrawables.dp(context, 6), ZwdDrawables.dp(context, 12), 0, 0);
        tileStage.addView(streamerLeft, sLeftLp);

        streamerRight = new TalismanStreamerView(context, 0x5522L);
        streamerRight.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        FrameLayout.LayoutParams sRightLp = new FrameLayout.LayoutParams(
                ZwdDrawables.dp(context, 26), ZwdDrawables.dp(context, 78), Gravity.TOP | Gravity.END);
        sRightLp.setMargins(0, ZwdDrawables.dp(context, 18), ZwdDrawables.dp(context, 6), 0);
        tileStage.addView(streamerRight, sRightLp);

        heroTile = new ZwdTileView(context);
        heroTile.setTileState(true, "中", ZwdTileView.INK_CRIMSON, false);
        heroTile.setPeeringEyeEnabled(true);
        heroTile.setBloodCrackLevel(ZwdBloodTheme.isRich(context) ? 0.72f : 0.28f);
        heroTile.setRotation(-8.5f);
        heroTile.setClickable(true);
        heroTile.setFocusable(true);
        heroTile.setContentDescription("坐忘道裂骨红中，点击翻牌");
        heroTile.setOnClickListener(v -> cycleTile());
        ZwdUi.attachRitualPress(heroTile);
        FrameLayout.LayoutParams heroLp = new FrameLayout.LayoutParams(
                ZwdDrawables.dp(context, 76), ZwdDrawables.dp(context, 90), Gravity.CENTER);
        tileStage.addView(heroTile, heroLp);

        // Crooked dangling bone die button
        Button diceBtn = makeSealButton(context, "骰", "翻牌切句",
                R.color.talisman_paper, R.color.hero_badge, R.color.outline, 0x4403L, this::cycleTile);
        diceBtn.setTextSize(11f);
        diceBtn.setRotation(11f);
        FrameLayout.LayoutParams diceLp = new FrameLayout.LayoutParams(
                ZwdDrawables.dp(context, 30), ZwdDrawables.dp(context, 28), Gravity.BOTTOM | Gravity.END);
        diceLp.setMargins(0, 0, ZwdDrawables.dp(context, 2), ZwdDrawables.dp(context, 2));
        tileStage.addView(diceBtn, diceLp);

        applyTileTransforms();
        stageRow.addView(tileStage, tileStageLp);

        LinearLayout copy = ZwdUi.column(context);
        copy.setClipChildren(false);
        copy.setClipToPadding(false);
        copy.setPadding(0, ZwdDrawables.dp(context, 4), 0, ZwdDrawables.dp(context, 10));
        LayoutParams copyLp = new LayoutParams(0, ZwdUi.WRAP, 1f);
        copyLp.setMarginStart(ZwdDrawables.dp(context, 12));
        stageRow.addView(copy, copyLp);

        LinearLayout titleRow = ZwdUi.row(context);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        titleRow.setClipChildren(false);
        titleRow.setClipToPadding(false);

        mainTitle = new ZwdGlitchTextView(context);
        mainTitle.setText(context.getString(R.string.app_name));
        mainTitle.setHallucinationAlternates("皆是假", "莫回头", "我是谁");
        mainTitle.setStaggeredCalligraphy(true);
        mainTitle.setTextSizeSp(34);
        mainTitle.setTextColorRes(R.color.hero_text);
        mainTitle.setLetterSpacing(0.12f);
        mainTitle.setGlitchEnabled(true);
        mainTitle.setIntermittentGlitch(true);
        titleRow.addView(mainTitle, new LayoutParams(ZwdUi.WRAP, ZwdUi.WRAP));

        MiniSealView miniSeal = new MiniSealView(context);
        LayoutParams sealLp = new LayoutParams(
                ZwdDrawables.dp(context, 24), ZwdDrawables.dp(context, 24));
        sealLp.setMarginStart(ZwdDrawables.dp(context, 4));
        titleRow.addView(miniSeal, sealLp);

        copy.addView(titleRow, new LayoutParams(ZwdUi.MATCH, ZwdUi.WRAP));

        LinearLayout tagRow = ZwdUi.row(context);
        tagRow.setGravity(Gravity.CENTER_VERTICAL);
        LayoutParams tagRowLp = new LayoutParams(ZwdUi.MATCH, ZwdUi.WRAP);
        tagRowLp.topMargin = ZwdDrawables.dp(context, 4);

        dismissTagText = new ZwdGlitchTextView(context);
        dismissTagText.setText("DISMISSTAG");
        dismissTagText.setTextSizeSp(11.5f);
        dismissTagText.setTextColorRes(R.color.hero_badge);
        dismissTagText.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        dismissTagText.setLetterSpacing(0.14f);
        dismissTagText.setStruck(true, false);
        tagRow.addView(dismissTagText, new LayoutParams(ZwdUi.WRAP, ZwdUi.WRAP));

        TextView maskTag = new TextView(context);
        maskTag.setText("以假修真");
        maskTag.setTextSize(10.5f);
        maskTag.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        maskTag.setTextColor(context.getColor(R.color.hero_text));
        maskTag.setBackground(ZwdDrawables.sealChip(context, R.color.accent_deep, R.color.hero_text,
                R.color.blood_fresh, true, false, 0x4410L));
        maskTag.setPadding(ZwdDrawables.dp(context, 8), ZwdDrawables.dp(context, 2),
                ZwdDrawables.dp(context, 8), ZwdDrawables.dp(context, 3));
        maskTag.setRotation(-2.2f);
        LayoutParams maskLp = new LayoutParams(ZwdUi.WRAP, ZwdUi.WRAP);
        maskLp.setMarginStart(ZwdDrawables.dp(context, 8));
        tagRow.addView(maskTag, maskLp);

        copy.addView(tagRow, tagRowLp);

        mottoView = new ZwdGlitchTextView(context);
        mottoView.setText(formatMotto(0));
        mottoView.setHallucinationAlternates("你确定这是真的吗", "面具粘在脸上了", "谁在门外笑", "真身早已不见");
        mottoView.setTextSizeSp(13f);
        mottoView.setTextColorRes(R.color.hero_muted);
        mottoView.setTypeface(Typeface.create(Typeface.SERIF, Typeface.NORMAL));
        mottoView.setLetterSpacing(0.08f);
        mottoView.setIntermittentGlitch(true);
        mottoView.setClickable(true);
        mottoView.setOnClickListener(v -> cycleTile());
        ZwdUi.add(copy, mottoView, 8);

        addView(stageRow, stageLp);
        setFrameworkStatus(false, "等待连接");
    }

    private static String formatMotto(int index) {
        return "「 " + MOTTOS[index] + " 」";
    }

    private Button makeSealButton(Context context, String label, String desc,
                                  int fillRes, int textRes, int strokeRes, long seed, Runnable action) {
        Button btn = new Button(context);
        btn.setText(label);
        btn.setContentDescription(desc);
        btn.setAllCaps(false);
        btn.setStateListAnimator(null);
        btn.setMinWidth(0);
        btn.setMinimumWidth(0);
        btn.setMinHeight(0);
        btn.setMinimumHeight(0);
        btn.setTextSize(12.5f);
        btn.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD));
        btn.setTextColor(context.getColor(textRes));
        btn.setBackground(ZwdDrawables.sealChip(context, fillRes, textRes, strokeRes, false, true, seed));
        btn.setPadding(0, 0, 0, 0);
        btn.setOnClickListener(v -> action.run());
        ZwdUi.attachRitualPress(btn);
        return btn;
    }

    void setOnTraumaTrigger(Runnable onTraumaTrigger) {
        this.onTraumaTrigger = onTraumaTrigger;
    }

    void setFrameworkStatus(boolean connected, String message) {
        Context context = getContext();
        String shortLabel = connected ? "● 附灵已连" : "○ 灵脉未通";
        frameworkChip.setText(shortLabel);
        frameworkChip.setTextColor(context.getColor(connected ? R.color.jade : R.color.warning_text));
        frameworkChip.setBackground(ZwdDrawables.sealChip(context,
                connected ? R.color.jade_soft : R.color.warning_bg,
                connected ? R.color.jade : R.color.gold,
                connected ? R.color.jade : R.color.gold,
                connected, true, 0x4420L));
        frameworkChip.setPadding(
                ZwdDrawables.dp(context, 11),
                ZwdDrawables.dp(context, 4),
                ZwdDrawables.dp(context, 11),
                ZwdDrawables.dp(context, 4));
        frameworkChip.setContentDescription(message == null ? shortLabel : message);
    }

    void setAtmosphereLevel(float level) {
        float clamped = Math.max(0f, Math.min(1f, level));
        this.atmosphereLevel = clamped;
        boolean rich = ZwdBloodTheme.isRich(getContext());
        heroTile.setBloodCrackLevel(rich ? (0.60f + 0.40f * clamped) : (0.24f + 0.16f * clamped));
        invalidate();
    }

    void setScrollOffset(int scrollY) {
        float maxScroll = ZwdDrawables.dpF(getContext(), 140f);
        float nextTension = Math.min(1f, Math.max(0f, scrollY / maxScroll));
        if (Math.abs(nextTension - scrollTension) < 0.002f) return;
        scrollTension = nextTension;
        applyTileTransforms();
        invalidate();
    }

    private void applyTileTransforms() {
        float p = scrollTension;
        float f = fanSpread;
        streamerLeft.setRotation(-12f - 4f * p - 6f * f);
        streamerLeft.setTranslationX(-ZwdDrawables.dpF(getContext(), 6f + 3f * p + 4f * f));
        streamerRight.setRotation(10f + 3.5f * p + 6f * f);
        streamerRight.setTranslationX(ZwdDrawables.dpF(getContext(), 8f + 3f * p + 4f * f));
    }

    private void cycleTile() {
        ZwdBloodTheme.hapticShudder(heroTile);
        stageFaceIndex = (stageFaceIndex + 1) % MOTTOS.length;
        switch (stageFaceIndex) {
            case 0 -> heroTile.flipTo(true, "中", ZwdTileView.INK_CRIMSON, false, true);
            case 1 -> heroTile.flipToDice(1, true);
            case 2 -> heroTile.flipTo(true, "發", ZwdTileView.INK_JADE, false, true);
            case 3 -> heroTile.flipTo(true, "白", ZwdTileView.INK_SLATE, true, true);
            default -> heroTile.flipToHollowEye(true);
        }
        dismissTagText.setStruck(false, false);
        dismissTagText.setStruck(true, true);
        mottoView.setText(formatMotto(stageFaceIndex));
        mainTitle.triggerGlitchBurst();
        mottoView.triggerGlitchBurst();
        triggerFanSpread();
        triggerThreadTwang();
        if (onTraumaTrigger != null) onTraumaTrigger.run();
    }

    private void triggerFanSpread() {
        if (!isAttachedToWindow() || !ValueAnimator.areAnimatorsEnabled()) return;
        if (fanAnim != null) {
            fanAnim.cancel();
            fanAnim = null;
        }
        ValueAnimator anim = ValueAnimator.ofFloat(0f, 1f, 0f);
        anim.setDuration(280);
        anim.setInterpolator(new DecelerateInterpolator());
        anim.addUpdateListener(a -> {
            fanSpread = (float) a.getAnimatedValue();
            applyTileTransforms();
        });
        anim.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                if (fanAnim == animation) fanAnim = null;
                fanSpread = 0f;
                applyTileTransforms();
            }
        });
        fanAnim = anim;
        anim.start();
    }

    private void triggerThreadTwang() {
        if (!isAttachedToWindow() || !ValueAnimator.areAnimatorsEnabled()) return;
        if (twangAnim != null) {
            twangAnim.cancel();
            twangAnim = null;
        }
        ValueAnimator anim = ValueAnimator.ofFloat(0f, 1f);
        anim.setDuration(460);
        anim.setInterpolator(new LinearInterpolator());
        anim.addUpdateListener(a -> {
            float t = (float) a.getAnimatedValue();
            twangOffset = (float) (Math.sin(t * Math.PI * 5.0) * Math.exp(-3.0 * t));
            invalidate();
        });
        anim.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                if (twangAnim == animation) twangAnim = null;
                twangOffset = 0f;
                invalidate();
            }
        });
        twangAnim = anim;
        anim.start();
    }

    private void syncWatcherLoop() {
        boolean shouldRun = isAttachedToWindow() && isShown() && ValueAnimator.areAnimatorsEnabled();
        if (shouldRun && watcherAnim == null) {
            ValueAnimator anim = ValueAnimator.ofFloat(0f, 1f);
            anim.setDuration(7200L);
            anim.setRepeatCount(ValueAnimator.INFINITE);
            anim.setInterpolator(new LinearInterpolator());
            anim.addUpdateListener(a -> {
                idlePhase = (float) a.getAnimatedValue();
                float w = idlePhase * (float) (Math.PI * 2.0);
                flickerGlow = 0.72f + 0.18f * (float) Math.sin(w * 5.0) + 0.10f * (float) Math.cos(w * 11.0);
                lookX = 0.55f * (float) Math.sin(w * 1.0 + 0.4f);
                lookY = 0.30f * (float) Math.cos(w * 2.0);
                // Quick blink around phase 0.72..0.76
                float blinkDist = Math.abs(idlePhase - 0.74f);
                blinkOpen = blinkDist < 0.03f ? Math.max(0.08f, blinkDist / 0.03f) : (0.78f + 0.16f * atmosphereLevel);
                heroTile.setWatcherState(blinkOpen, lookX, lookY);
                invalidate();
            });
            watcherAnim = anim;
            anim.start();
        } else if (!shouldRun && watcherAnim != null) {
            watcherAnim.cancel();
            watcherAnim = null;
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        float intensity = ZwdBloodTheme.intensity(getContext());
        if (w != lastGlowW || h != lastGlowH) {
            lastGlowW = w;
            lastGlowH = h;
            float gx = w * 0.22f;
            float gy = h * 0.58f;
            float r = Math.max(1f, Math.max(w * 0.38f, h * 0.75f));
            candleGlowPaint.setShader(new RadialGradient(
                    gx, gy, r,
                    new int[]{0x7A7A0A10, 0x342B0407, 0x00000000},
                    new float[]{0f, 0.52f, 1f},
                    Shader.TileMode.CLAMP));
        }

        candleGlowPaint.setAlpha(Math.min(255, Math.round(255 * flickerGlow * (0.55f + 0.45f * atmosphereLevel) * intensity)));
        canvas.drawRect(0f, 0f, w, h, candleGlowPaint);

        // Secondary Watcher Rift lurking in the upper-right abyss
        if (intensity > 0.25f) {
            float rx = w * 0.88f;
            float ry = h * 0.28f;
            float rw = ZwdDrawables.dpF(getContext(), 28f);
            float rh = ZwdDrawables.dpF(getContext(), 15f);
            ZwdInkEngine.buildShatteredAperturePath(rx - rw * 0.5f, ry - rh * 0.5f,
                    rx + rw * 0.5f, ry + rh * 0.5f, 0x9301L, ZwdDrawables.dpF(getContext(), 2f), riftPath);
            canvas.drawPath(riftPath, riftVoidPaint);
            canvas.save();
            canvas.clipPath(riftPath);
            ZwdInkEngine.drawWatcherEye(canvas, rx, ry, rw * 0.76f, rh * 0.65f,
                    blinkOpen * (0.45f + 0.55f * atmosphereLevel), -lookX, lookY,
                    0.85f, 0x9302L, workPath);
            canvas.restore();
        }
    }

    @Override
    protected void dispatchDraw(Canvas canvas) {
        super.dispatchDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        if (w <= 0f || h <= 0f || heroTile.getWidth() <= 0) return;

        View row = getChildCount() > 1 ? getChildAt(1) : null;
        if (row == null) return;
        float tileL = row.getLeft() + tileStage.getLeft() + heroTile.getLeft();
        float tileT = row.getTop() + tileStage.getTop() + heroTile.getTop();
        float tileW = heroTile.getWidth();
        float tileH = heroTile.getHeight();

        float sag = ZwdDrawables.dpF(getContext(), 8f) * (1f - scrollTension * 0.65f);
        float twang = ZwdDrawables.dpF(getContext(), 3.2f) * twangOffset;

        // 3 knotted crimson puppet cords suspending the effigy from above the screen
        drawCord(canvas, w * 0.14f, 0f, tileL + tileW * 0.18f, tileT + tileH * 0.10f, sag + twang);
        drawCord(canvas, w * 0.26f, 0f, tileL + tileW * 0.72f, tileT + tileH * 0.08f, -sag * 0.8f - twang);
        drawCord(canvas, w * 0.20f, 0f, tileL + tileW * 0.45f, tileT + tileH * 0.14f, sag * 0.4f + twang * 0.6f);

        // Gravity blood drips from fractured bottom edge of effigy
        if (atmosphereLevel > 0.25f && ZwdBloodTheme.isRich(getContext())) {
            ZwdInkEngine.drawGravityDrips(canvas, tileL + tileW * 0.22f, tileL + tileW * 0.82f,
                    tileT + tileH * 0.94f, 2, ZwdDrawables.dpF(getContext(), 7f + 4f * atmosphereLevel),
                    0x6111L, 1f, dripPaint, dripGlintPaint, workPath);
        }

        // Sagging knotted crimson hemp rope draping the bottom of the open altar (no straight bar!)
        float ropeYLeft = h - ZwdDrawables.dpF(getContext(), 7f);
        float ropeYRight = h - ZwdDrawables.dpF(getContext(), 11f);
        float ropeDip = ZwdDrawables.dpF(getContext(), 6f) + twang * 0.8f;
        ropePath.reset();
        ropePath.moveTo(0f, ropeYLeft);
        ropePath.quadTo(w * 0.34f, ropeYLeft + ropeDip, w * 0.56f, ropeYRight + ropeDip * 0.4f);
        ropePath.quadTo(w * 0.78f, ropeYRight - ropeDip * 0.3f, w, ropeYRight);
        canvas.drawPath(ropePath, bottomRopePaint);
    }

    private void drawCord(Canvas canvas, float sx, float sy, float ex, float ey, float bendX) {
        fgThreadPath.reset();
        fgThreadPath.moveTo(sx, sy);
        fgThreadPath.quadTo((sx + ex) * 0.5f + bendX, (sy + ey) * 0.5f, ex, ey);
        canvas.drawPath(fgThreadPath, fgThreadPaint);
        canvas.drawCircle(ex, ey, ZwdDrawables.dpF(getContext(), 1.9f), fgKnotPaint);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (!initialSheenPlayed) {
            removeCallbacks(initialSheenRunnable);
            postDelayed(initialSheenRunnable, 420L);
        }
        syncWatcherLoop();
    }

    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (visibility != VISIBLE) {
            if (watcherAnim != null) {
                watcherAnim.cancel();
                watcherAnim = null;
            }
        } else {
            syncWatcherLoop();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        removeCallbacks(initialSheenRunnable);
        if (fanAnim != null) {
            fanAnim.cancel();
            fanAnim = null;
        }
        if (twangAnim != null) {
            twangAnim.cancel();
            twangAnim = null;
        }
        if (watcherAnim != null) {
            watcherAnim.cancel();
            watcherAnim = null;
        }
        fanSpread = 0f;
        twangOffset = 0f;
        super.onDetachedFromWindow();
    }

    private static final class TalismanStreamerView extends View {
        private final long seed;
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint grainPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint runePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path bodyPath = new Path();

        TalismanStreamerView(Context context, long seed) {
            super(context);
            this.seed = seed;
            fillPaint.setStyle(Paint.Style.FILL);
            fillPaint.setColor(context.getColor(R.color.talisman_paper));

            grainPaint.setStyle(Paint.Style.FILL);
            grainPaint.setShader(ZwdInkEngine.paperGrainShader());
            grainPaint.setAlpha(185);

            strokePaint.setStyle(Paint.Style.STROKE);
            strokePaint.setStrokeCap(Paint.Cap.ROUND);
            strokePaint.setColor(context.getColor(R.color.outline));

            runePaint.setStyle(Paint.Style.STROKE);
            runePaint.setStrokeCap(Paint.Cap.ROUND);
            runePaint.setStrokeWidth(ZwdDrawables.dpF(context, 1.3f));
            runePaint.setColor(ZwdDrawables.withAlpha(context.getColor(R.color.blood_fresh), 175));
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth();
            float h = getHeight();
            if (w <= 4f || h <= 6f) return;
            ZwdInkEngine.buildTornPaperPath(ZwdDrawables.dpF(getContext(), 1.5f), ZwdDrawables.dpF(getContext(), 1.5f),
                    w - ZwdDrawables.dpF(getContext(), 1.5f), h - ZwdDrawables.dpF(getContext(), 3f),
                    seed, ZwdDrawables.dpF(getContext(), 1.8f), ZwdDrawables.dpF(getContext(), 3.6f), false, bodyPath);
            canvas.drawPath(bodyPath, fillPaint);
            canvas.save();
            canvas.clipPath(bodyPath);
            canvas.drawRect(0f, 0f, w, h, grainPaint);
            // Scrawled vertical crimson talisman squiggles
            float cx = w * 0.5f;
            canvas.drawLine(cx, h * 0.16f, cx - w * 0.08f, h * 0.72f, runePaint);
            canvas.drawLine(w * 0.28f, h * 0.28f, w * 0.74f, h * 0.24f, runePaint);
            canvas.drawLine(w * 0.24f, h * 0.44f, w * 0.72f, h * 0.48f, runePaint);
            canvas.drawLine(w * 0.30f, h * 0.60f, w * 0.70f, h * 0.56f, runePaint);
            canvas.restore();
            ZwdInkEngine.drawBrokenInkOutline(canvas, bodyPath, seed + 5, strokePaint,
                    ZwdDrawables.dpF(getContext(), 1.0f));
        }
    }

    private static final class MiniSealView extends View {
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path sealPath = new Path();
        private final Rect textBounds = new Rect();

        MiniSealView(Context context) {
            super(context);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            setRotation(6.5f);

            fillPaint.setStyle(Paint.Style.FILL);
            fillPaint.setColor(0xD88E1015);

            borderPaint.setStyle(Paint.Style.STROKE);
            borderPaint.setStrokeCap(Paint.Cap.ROUND);
            borderPaint.setColor(ZwdDrawables.withAlpha(context.getColor(R.color.hero_text), 195));

            textPaint.setTextAlign(Paint.Align.CENTER);
            textPaint.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD));
            textPaint.setTextSize(ZwdDrawables.dpF(context, 13f));
            textPaint.setColor(context.getColor(R.color.hero_text));
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth();
            float h = getHeight();
            if (w <= 0f || h <= 0f) return;

            float pad = ZwdDrawables.dpF(getContext(), 1.5f);
            ZwdInkEngine.buildTornPaperPath(pad, pad, w - pad, h - pad, 0x3311L,
                    ZwdDrawables.dpF(getContext(), 1.2f), 0f, false, sealPath);
            canvas.drawPath(sealPath, fillPaint);
            ZwdInkEngine.drawBrokenInkOutline(canvas, sealPath, 0x3312L, borderPaint,
                    ZwdDrawables.dpF(getContext(), 1.2f));

            textPaint.getTextBounds("妄", 0, 1, textBounds);
            canvas.drawText("妄", w * 0.5f, h * 0.5f - textBounds.exactCenterY(), textPaint);
        }
    }
}
