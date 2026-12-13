package io.github.appprivacyprofile;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;

/**
 * Carved vermilion blood-seal stamp with explosive ballistic spray, spreading wet ink halo,
 * and slow downward blood drips.
 */
final class ZwdSlashStampView extends View {
    private final Paint haloPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint splatPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint slashPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dripPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path framePath = new Path();
    private final Path workPath = new Path();
    private final Rect textBounds = new Rect();
    private final int freshColor;
    private final int driedColor;
    private String label = "已易形";
    private float bleedProgress;
    private AnimatorSet activeAnim;
    private ValueAnimator bleedAnim;

    ZwdSlashStampView(Context context) {
        super(context);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        int accent = context.getColor(R.color.blood_fresh);
        freshColor = accent;
        driedColor = context.getColor(R.color.blood_dried);

        haloPaint.setStyle(Paint.Style.FILL);
        splatPaint.setStyle(Paint.Style.FILL);

        fillPaint.setStyle(Paint.Style.FILL);
        fillPaint.setColor(ZwdDrawables.withAlpha(context.getColor(R.color.accent_soft), 235));

        borderPaint.setStyle(Paint.Style.STROKE);
        borderPaint.setStrokeCap(Paint.Cap.ROUND);
        borderPaint.setColor(accent);

        slashPaint.setStyle(Paint.Style.STROKE);
        slashPaint.setStrokeCap(Paint.Cap.ROUND);
        slashPaint.setStrokeWidth(ZwdDrawables.dpF(context, 1.5f));
        slashPaint.setColor(ZwdDrawables.withAlpha(accent, 145));

        dripPaint.setStyle(Paint.Style.FILL);
        dripPaint.setColor(accent);

        textPaint.setColor(context.getColor(R.color.hero_text));
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD));
        textPaint.setTextSize(ZwdDrawables.dpF(context, 12f));
        textPaint.setLetterSpacing(0.10f);

        setRotation(-9f);
        setVisibility(GONE);
    }

    void stamp(String sealText) {
        ZwdBloodTheme.hapticShudder(this);
        if (activeAnim != null) {
            activeAnim.cancel();
            activeAnim = null;
        }
        if (bleedAnim != null) {
            bleedAnim.cancel();
            bleedAnim = null;
        }
        label = sealText == null ? "已易形" : sealText;
        bleedProgress = ValueAnimator.areAnimatorsEnabled() ? 0f : 1f;
        invalidate();
        setVisibility(VISIBLE);
        setScaleX(1.9f);
        setScaleY(1.9f);
        setAlpha(0f);
        setRotation(-22f);
        setTranslationX(ZwdDrawables.dpF(getContext(), -5f));

        AnimatorSet set = new AnimatorSet();
        set.playTogether(
                ObjectAnimator.ofFloat(this, View.SCALE_X, 1.9f, 1.0f),
                ObjectAnimator.ofFloat(this, View.SCALE_Y, 1.9f, 1.0f),
                ObjectAnimator.ofFloat(this, View.ALPHA, 0f, 1f),
                ObjectAnimator.ofFloat(this, View.ROTATION, -22f, -9f),
                ObjectAnimator.ofFloat(this, View.TRANSLATION_X,
                        ZwdDrawables.dpF(getContext(), -5f), ZwdDrawables.dpF(getContext(), 2f), 0f)
        );
        set.setDuration(250);
        set.setInterpolator(new OvershootInterpolator(1.6f));
        activeAnim = set;
        set.start();

        if (ValueAnimator.areAnimatorsEnabled()) {
            ValueAnimator bleed = ValueAnimator.ofFloat(0f, 1f);
            bleed.setDuration(460);
            bleed.setInterpolator(new DecelerateInterpolator());
            bleed.addUpdateListener(a -> {
                bleedProgress = (float) a.getAnimatedValue();
                invalidate();
            });
            bleed.addListener(new AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(Animator animation) {
                    if (bleedAnim == animation) bleedAnim = null;
                    bleedProgress = 1f;
                    invalidate();
                }
            });
            bleedAnim = bleed;
            bleed.start();
        }
    }

    void showStatic(String sealText) {
        if (activeAnim != null) {
            activeAnim.cancel();
            activeAnim = null;
        }
        if (bleedAnim != null) {
            bleedAnim.cancel();
            bleedAnim = null;
        }
        label = sealText == null ? "已易形" : sealText;
        bleedProgress = 1f;
        setScaleX(1f);
        setScaleY(1f);
        setAlpha(1f);
        setRotation(-9f);
        setTranslationX(0f);
        setVisibility(VISIBLE);
        invalidate();
    }

    void clear() {
        if (activeAnim != null) {
            activeAnim.cancel();
            activeAnim = null;
        }
        if (bleedAnim != null) {
            bleedAnim.cancel();
            bleedAnim = null;
        }
        bleedProgress = 0f;
        setVisibility(GONE);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int w = ZwdDrawables.dp(getContext(), 76);
        int h = ZwdDrawables.dp(getContext(), 42);
        setMeasuredDimension(resolveSize(w, widthMeasureSpec), resolveSize(h, heightMeasureSpec));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) return;

        float padH = ZwdDrawables.dpF(getContext(), 7f);
        float padT = ZwdDrawables.dpF(getContext(), 5f);
        float padB = ZwdDrawables.dpF(getContext(), 9f);
        float l = padH;
        float t = padT;
        float r = w - padH;
        float b = h - padB;

        float intensity = ZwdBloodTheme.intensity(getContext());
        if (bleedProgress > 0.01f && intensity > 0.05f) {
            int haloColor = blendColor(freshColor, driedColor, bleedProgress);
            haloPaint.setColor(ZwdDrawables.withAlpha(haloColor, Math.round(78 * intensity)));
            ZwdInkEngine.drawOrganicBloodStain(canvas, w * 0.5f, (t + b) * 0.5f,
                    Math.min(w, h) * (0.42f + 0.22f * bleedProgress), 0x9711L, haloPaint, workPath);

            splatPaint.setColor(ZwdDrawables.withAlpha(haloColor, Math.round(195 * intensity)));
            float maxDist = ZwdDrawables.dpF(getContext(), 6f + 12f * bleedProgress);
            ZwdInkEngine.drawBallisticSplatter(canvas, w * 0.5f, (t + b) * 0.5f, 0f, 3.14f,
                    ZwdDrawables.dpF(getContext(), 8f), maxDist + ZwdDrawables.dpF(getContext(), 12f),
                    10, 0x9712L, splatPaint, workPath);
        }

        ZwdInkEngine.buildTornPaperPath(l, t, r, b, 0x9701L,
                ZwdDrawables.dpF(getContext(), 1.6f), ZwdDrawables.dpF(getContext(), 1.2f), false, framePath);
        canvas.drawPath(framePath, fillPaint);

        ZwdInkEngine.drawBrokenInkOutline(canvas, framePath, 0x9702L, borderPaint,
                ZwdDrawables.dpF(getContext(), 1.8f));

        // Scratched diagonal ink stroke behind seal text
        canvas.drawLine(l + ZwdDrawables.dpF(getContext(), 4f), b - ZwdDrawables.dpF(getContext(), 3f),
                r - ZwdDrawables.dpF(getContext(), 4f), t + ZwdDrawables.dpF(getContext(), 3f), slashPaint);

        if (bleedProgress > 0.35f && intensity > 0.15f) {
            dripPaint.setAlpha(Math.round(200 * intensity));
            ZwdInkEngine.drawGravityDrips(canvas, l + ZwdDrawables.dpF(getContext(), 8f),
                    r - ZwdDrawables.dpF(getContext(), 8f), b,
                    2, ZwdDrawables.dpF(getContext(), 6f), 0x9731L,
                    (bleedProgress - 0.35f) / 0.65f, dripPaint, null, workPath);
        }

        textPaint.getTextBounds(label, 0, label.length(), textBounds);
        canvas.drawText(label, w * 0.5f, (t + b) * 0.5f - textBounds.exactCenterY(), textPaint);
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
        if (activeAnim != null) {
            activeAnim.cancel();
            activeAnim = null;
        }
        if (bleedAnim != null) {
            bleedAnim.cancel();
            bleedAnim = null;
        }
        super.onDetachedFromWindow();
    }
}
