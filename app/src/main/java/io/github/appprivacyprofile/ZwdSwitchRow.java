package io.github.appprivacyprofile;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.animation.DecelerateInterpolator;
import android.widget.Button;
import android.widget.Checkable;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

import java.util.function.BiConsumer;

/**
 * Bone-latch ritual toggle: carved gouged slot + cracked bone slider that leaves a wet blood-smear
 * wake and fires directional ballistic splatter when snapped into place.
 */
final class ZwdSwitchRow extends LinearLayout implements Checkable {
    private final TextView titleView;
    private final TextView subtitleView;
    private final BoneLatchTrack track;
    private final LinearLayout rightGroup;
    private Button infoBtn;
    private boolean checked;
    private BiConsumer<ZwdSwitchRow, Boolean> listener;

    ZwdSwitchRow(Context context, String title, String subtitle) {
        super(context);
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
        setClipChildren(false);
        setClipToPadding(false);
        int hPad = ZwdDrawables.dp(context, 4);
        int vPad = ZwdDrawables.dp(context, 8);
        setPadding(hPad, vPad, hPad, vPad);
        setMinimumHeight(ZwdDrawables.dp(context, 52));
        setBackground(ZwdDrawables.brushButton(context, ZwdDrawables.BrushButtonDrawable.Variant.GHOST,
                0, R.color.blood_fresh, 0, title == null ? 0x2201L : title.hashCode()));
        setClickable(true);
        setFocusable(true);

        LinearLayout copy = new LinearLayout(context);
        copy.setOrientation(VERTICAL);
        LayoutParams copyParams = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
        copyParams.setMarginEnd(ZwdDrawables.dp(context, 10));
        addView(copy, copyParams);

        titleView = new TextView(context);
        titleView.setText(title);
        titleView.setTextSize(15);
        titleView.setTextColor(context.getColor(R.color.text_main));
        titleView.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD));
        copy.addView(titleView);

        subtitleView = new TextView(context);
        subtitleView.setTextSize(12);
        subtitleView.setTextColor(context.getColor(R.color.text_muted));
        subtitleView.setLineSpacing(ZwdDrawables.dpF(context, 1.8f), 1f);
        LayoutParams subParams = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        subParams.topMargin = ZwdDrawables.dp(context, 2);
        copy.addView(subtitleView, subParams);
        setSubtitle(subtitle);

        rightGroup = new LinearLayout(context);
        rightGroup.setOrientation(HORIZONTAL);
        rightGroup.setGravity(Gravity.CENTER_VERTICAL);
        rightGroup.setClipChildren(false);
        rightGroup.setClipToPadding(false);
        addView(rightGroup, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));

        track = new BoneLatchTrack(context, title == null ? 0x7701L : title.hashCode());
        track.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        rightGroup.addView(track, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));

        setOnClickListener(view -> {
            if (!isEnabled()) return;
            if (!checked && track.isUseAccent()) {
                ZwdBloodTheme.hapticShudder(view);
            } else {
                ZwdBloodTheme.hapticTap(view);
            }
            setCheckedInternal(!checked, true, true);
        });
    }

    void setSubtitle(String subtitle) {
        boolean hasText = subtitle != null && !subtitle.isEmpty();
        subtitleView.setText(hasText ? subtitle : "");
        subtitleView.setVisibility(hasText ? VISIBLE : GONE);
    }

    void setInfoTip(String dialogTitle, String dialogDetail) {
        if (infoBtn != null) {
            rightGroup.removeView(infoBtn);
            infoBtn = null;
        }
        if (dialogDetail == null || dialogDetail.isEmpty()) return;
        infoBtn = ZwdUi.infoTipButton(getContext(), dialogTitle, dialogDetail);
        LayoutParams lp = new LayoutParams(ZwdDrawables.dp(getContext(), 34), ZwdDrawables.dp(getContext(), 34));
        lp.setMarginEnd(ZwdDrawables.dp(getContext(), 8));
        rightGroup.addView(infoBtn, 0, lp);
    }

    void setUseAccentTrack(boolean useAccent) {
        track.setUseAccentTrack(useAccent);
    }

    void setOnCheckedChangeListener(BiConsumer<ZwdSwitchRow, Boolean> listener) {
        this.listener = listener;
    }

    @Override
    public boolean isChecked() {
        return checked;
    }

    @Override
    public void setChecked(boolean checked) {
        setCheckedInternal(checked, false, true);
    }

    @Override
    public void toggle() {
        setCheckedInternal(!checked, true, true);
    }

    private void setCheckedInternal(boolean target, boolean animate, boolean notify) {
        if (this.checked == target) return;
        this.checked = target;
        track.setProgress(target ? 1f : 0f, animate);
        if (notify && listener != null) {
            listener.accept(this, target);
        }
    }

    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        setClickable(enabled);
        titleView.setAlpha(enabled ? 1f : 0.45f);
        subtitleView.setAlpha(enabled ? 1f : 0.45f);
        track.setAlpha(enabled ? 1f : 0.45f);
        if (infoBtn != null) infoBtn.setAlpha(1f);
    }

    @Override
    public CharSequence getAccessibilityClassName() {
        return Switch.class.getName();
    }

    @Override
    public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.setClassName(Switch.class.getName());
        info.setCheckable(true);
        info.setChecked(checked);
    }

    private static final class BoneLatchTrack extends View {
        private final long seed;
        private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint trackBorderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint thumbPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint thumbBorderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint crackBleedPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint crackCorePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint smearPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint splatterPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path workPath = new Path();
        private final Path splatterWork = new Path();
        private final int offTrackColor;
        private final int offBorderColor;
        private final int jadeColor;
        private final int accentColor;
        private final int bloodFreshColor;
        private final int bloodDriedColor;
        private boolean useAccent;
        private float progress;
        private float splatterProgress = -1f;
        private ValueAnimator animator;
        private ValueAnimator splatterAnim;

        BoneLatchTrack(Context context, long seed) {
            super(context);
            this.seed = seed;
            offTrackColor = context.getColor(R.color.field);
            offBorderColor = context.getColor(R.color.outline);
            jadeColor = context.getColor(R.color.jade);
            accentColor = context.getColor(R.color.accent);
            bloodFreshColor = context.getColor(R.color.blood_fresh);
            bloodDriedColor = context.getColor(R.color.blood_dried);

            trackPaint.setStyle(Paint.Style.FILL);
            trackBorderPaint.setStyle(Paint.Style.STROKE);
            trackBorderPaint.setStrokeCap(Paint.Cap.ROUND);

            thumbPaint.setStyle(Paint.Style.FILL);
            thumbPaint.setColor(context.getColor(R.color.tile_face));

            thumbBorderPaint.setStyle(Paint.Style.STROKE);
            thumbBorderPaint.setStrokeCap(Paint.Cap.ROUND);
            thumbBorderPaint.setColor(context.getColor(R.color.ink_hard));

            shadowPaint.setStyle(Paint.Style.FILL);
            shadowPaint.setColor(context.getColor(R.color.ink_hard));

            crackBleedPaint.setStyle(Paint.Style.STROKE);
            crackBleedPaint.setStrokeCap(Paint.Cap.ROUND);
            crackBleedPaint.setStrokeWidth(ZwdDrawables.dpF(context, 2.2f));

            crackCorePaint.setStyle(Paint.Style.STROKE);
            crackCorePaint.setStrokeCap(Paint.Cap.ROUND);
            crackCorePaint.setStrokeWidth(ZwdDrawables.dpF(context, 1.0f));

            smearPaint.setStyle(Paint.Style.FILL);
            splatterPaint.setStyle(Paint.Style.FILL);
        }

        boolean isUseAccent() {
            return useAccent;
        }

        void setUseAccentTrack(boolean useAccent) {
            this.useAccent = useAccent;
            invalidate();
        }

        void setProgress(float target, boolean animate) {
            if (animator != null) {
                animator.cancel();
                animator = null;
            }
            if (target < 0.5f) cancelSplatter();
            if (!animate || !isAttachedToWindow()) {
                progress = target;
                invalidate();
                return;
            }
            animator = ValueAnimator.ofFloat(progress, target);
            animator.setDuration(180);
            animator.setInterpolator(new DecelerateInterpolator());
            animator.addUpdateListener(anim -> {
                progress = (float) anim.getAnimatedValue();
                invalidate();
            });
            animator.start();

            if (target > 0.5f && ValueAnimator.areAnimatorsEnabled() && ZwdBloodTheme.isRich(getContext())) {
                playSplatter();
            }
        }

        private void playSplatter() {
            cancelSplatter();
            splatterProgress = 0f;
            ValueAnimator anim = ValueAnimator.ofFloat(0f, 1f);
            anim.setDuration(260);
            anim.setInterpolator(new DecelerateInterpolator());
            anim.addUpdateListener(a -> {
                splatterProgress = (float) a.getAnimatedValue();
                invalidate();
            });
            anim.addListener(new AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(Animator animation) {
                    if (splatterAnim == animation) splatterAnim = null;
                    splatterProgress = -1f;
                    invalidate();
                }
            });
            splatterAnim = anim;
            anim.start();
        }

        private void cancelSplatter() {
            splatterProgress = -1f;
            if (splatterAnim != null) {
                splatterAnim.cancel();
                splatterAnim = null;
            }
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            int w = ZwdDrawables.dp(getContext(), 56);
            int h = ZwdDrawables.dp(getContext(), 30);
            setMeasuredDimension(resolveSize(w, widthMeasureSpec), resolveSize(h, heightMeasureSpec));
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth();
            float h = getHeight();
            if (w <= 0 || h <= 0) return;

            int activeColor = useAccent ? accentColor : jadeColor;
            int trackColor = blendColor(offTrackColor, activeColor, progress * 0.72f);
            int borderColor = blendColor(offBorderColor, activeColor, progress);

            float shadowOff = ZwdDrawables.dpF(getContext(), 2.0f);
            float pad = ZwdDrawables.dpF(getContext(), 1.5f);
            float tl = pad;
            float tt = pad;
            float tr = w - shadowOff - pad;
            float tb = h - shadowOff - pad;

            // Hand-gouged organic bone slot
            ZwdInkEngine.buildTornPaperPath(tl, tt, tr, tb, seed, ZwdDrawables.dpF(getContext(), 1.2f), 0f, false, workPath);
            canvas.save();
            canvas.translate(shadowOff, shadowOff);
            canvas.drawPath(workPath, shadowPaint);
            canvas.restore();

            trackPaint.setColor(trackColor);
            trackBorderPaint.setColor(borderColor);
            canvas.drawPath(workPath, trackPaint);

            float intensity = ZwdBloodTheme.intensity(getContext());
            if (progress > 0.15f) {
                canvas.save();
                canvas.clipPath(workPath);
                smearPaint.setColor(ZwdDrawables.withAlpha(bloodDriedColor,
                        Math.round((useAccent ? 185 : 120) * progress * intensity)));
                ZwdInkEngine.buildBrushSweepPath(tl, tt + ZwdDrawables.dpF(getContext(), 2f),
                        tl + (tr - tl) * Math.min(1f, progress + 0.18f), tb - ZwdDrawables.dpF(getContext(), 2f),
                        seed + 7, ZwdDrawables.dpF(getContext(), 2f), splatterWork);
                canvas.drawPath(splatterWork, smearPaint);
                canvas.restore();
            }
            ZwdInkEngine.drawBrokenInkOutline(canvas, workPath, seed + 13, trackBorderPaint,
                    ZwdDrawables.dpF(getContext(), 1.3f));

            // Chipped bone-tile thumb
            float inset = ZwdDrawables.dpF(getContext(), 3.0f);
            float thumbW = ZwdDrawables.dpF(getContext(), 22f);
            float travel = Math.max(0f, (tr - tl) - thumbW - inset * 2f);
            float left = tl + inset + progress * travel;
            float right = left + thumbW;
            float top = tt + inset;
            float bot = tb - inset;

            ZwdInkEngine.buildTornPaperPath(left, top, right, bot, seed + 21,
                    ZwdDrawables.dpF(getContext(), 1.1f), 0f, false, workPath);
            canvas.drawPath(workPath, thumbPaint);
            ZwdInkEngine.drawBrokenInkOutline(canvas, workPath, seed + 22, thumbBorderPaint,
                    ZwdDrawables.dpF(getContext(), 1.2f));

            // Carved branching blood fissure across the bone thumb
            float cx = (left + right) * 0.5f;
            float cy = (top + bot) * 0.5f;
            int coreColor = progress > 0.2f
                    ? blendColor(offBorderColor, bloodFreshColor, (progress - 0.2f) / 0.8f)
                    : offBorderColor;
            crackBleedPaint.setColor(ZwdDrawables.withAlpha(bloodDriedColor, Math.round(135 * progress * intensity)));
            crackCorePaint.setColor(coreColor);
            ZwdInkEngine.drawBranchingCrack(canvas, cx + ZwdDrawables.dpF(getContext(), 2f), top + ZwdDrawables.dpF(getContext(), 2f),
                    1.75f, (bot - top) * 0.78f, progress > 0.5f ? 2 : 1, seed + 35,
                    crackBleedPaint, crackCorePaint, null, splatterWork);

            if (splatterProgress >= 0f && splatterProgress <= 1f) {
                int spAlpha = Math.round((1f - splatterProgress) * 220f);
                splatterPaint.setColor(ZwdDrawables.withAlpha(bloodFreshColor, spAlpha));
                ZwdInkEngine.drawBallisticSplatter(canvas, cx, cy, 0f, 3.14f,
                        ZwdDrawables.dpF(getContext(), 3f + 4f * splatterProgress),
                        ZwdDrawables.dpF(getContext(), 8f + 9f * splatterProgress),
                        7, seed + 51, splatterPaint, splatterWork);
            }
        }

        private static int blendColor(int from, int to, float ratio) {
            float inv = 1f - ratio;
            int a = Math.round(((from >>> 24) & 0xFF) * inv + ((to >>> 24) & 0xFF) * ratio);
            int r = Math.round(((from >>> 16) & 0xFF) * inv + ((to >>> 16) & 0xFF) * ratio);
            int g = Math.round(((from >>> 8) & 0xFF) * inv + ((to >>> 8) & 0xFF) * ratio);
            int b = Math.round((from & 0xFF) * inv + (to & 0xFF) * ratio);
            return (a << 24) | (r << 16) | (g << 8) | b;
        }

        @Override
        protected void onDetachedFromWindow() {
            if (animator != null) {
                animator.cancel();
                animator = null;
            }
            cancelSplatter();
            super.onDetachedFromWindow();
        }
    }
}
