package io.github.appprivacyprofile;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.view.View;
import android.view.animation.LinearInterpolator;

/**
 * Full-screen non-interactive horror vignette, creeping corner veins, drifting soot motes,
 * and brief trauma/reality-tear flash on unsettling interactions.
 */
final class ZwdHorrorOverlay extends View {
    private static final int ASH_COUNT = 16;

    private final Paint vignettePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint veinBleedPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint veinCorePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint flashPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tearCrimsonPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tearCyanPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ashPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path veinPath = new Path();
    private final Path ashPath = new Path();

    private final float[] ashX = new float[ASH_COUNT];
    private final float[] ashY = new float[ASH_COUNT];
    private final float[] ashVx = new float[ASH_COUNT];
    private final float[] ashVy = new float[ASH_COUNT];
    private final float[] ashSize = new float[ASH_COUNT];

    private float dreadLevel = 0.25f;
    private float traumaProgress = -1f;
    private boolean traumaIntense;
    private int traumaSeed;
    private float ashTick;
    private int lastW = -1;
    private int lastH = -1;
    private float lastDread = -1f;
    private float lastIntensity = -1f;
    private ValueAnimator traumaAnim;
    private ValueAnimator ashAnim;

    ZwdHorrorOverlay(Context context) {
        super(context);
        setClickable(false);
        setFocusable(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);

        vignettePaint.setStyle(Paint.Style.FILL);

        veinBleedPaint.setStyle(Paint.Style.STROKE);
        veinBleedPaint.setStrokeCap(Paint.Cap.ROUND);
        veinBleedPaint.setStrokeJoin(Paint.Join.ROUND);
        veinBleedPaint.setStrokeWidth(ZwdDrawables.dpF(context, 2.8f));

        veinCorePaint.setStyle(Paint.Style.STROKE);
        veinCorePaint.setStrokeCap(Paint.Cap.ROUND);
        veinCorePaint.setStrokeJoin(Paint.Join.ROUND);
        veinCorePaint.setStrokeWidth(ZwdDrawables.dpF(context, 1.0f));

        flashPaint.setStyle(Paint.Style.FILL);

        tearCrimsonPaint.setStyle(Paint.Style.STROKE);
        tearCrimsonPaint.setStrokeWidth(ZwdDrawables.dpF(context, 1.5f));
        tearCrimsonPaint.setColor(0xD8C4141A);

        tearCyanPaint.setStyle(Paint.Style.STROKE);
        tearCyanPaint.setStrokeWidth(ZwdDrawables.dpF(context, 1.1f));
        tearCyanPaint.setColor(0xA8336B63);

        ashPaint.setStyle(Paint.Style.FILL);

        for (int i = 0; i < ASH_COUNT; i++) {
            ashX[i] = ZwdInkEngine.hash01(0x8831L, i * 5);
            ashY[i] = ZwdInkEngine.hash01(0x8831L, i * 5 + 1);
            ashVx[i] = 0.004f * ZwdInkEngine.hash(0x8831L, i * 5 + 2);
            ashVy[i] = -(0.008f + 0.014f * ZwdInkEngine.hash01(0x8831L, i * 5 + 3));
            ashSize[i] = ZwdDrawables.dpF(context, 1.2f + 1.8f * ZwdInkEngine.hash01(0x8831L, i * 5 + 4));
        }
    }

    void setDreadLevel(float level) {
        float clamped = Math.max(0f, Math.min(1f, level));
        if (Math.abs(clamped - dreadLevel) > 0.01f) {
            dreadLevel = clamped;
            invalidate();
        }
    }

    void triggerTraumaFlash(boolean intense) {
        if (!isAttachedToWindow() || !ValueAnimator.areAnimatorsEnabled()) return;
        if (traumaAnim != null) {
            traumaAnim.cancel();
            traumaAnim = null;
        }
        traumaIntense = intense;
        traumaSeed++;
        traumaProgress = 0f;
        ValueAnimator anim = ValueAnimator.ofFloat(0f, 1f);
        anim.setDuration(intense ? 260L : 190L);
        anim.setInterpolator(new LinearInterpolator());
        anim.addUpdateListener(a -> {
            traumaProgress = (float) a.getAnimatedValue();
            invalidate();
        });
        anim.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                if (traumaAnim == animation) traumaAnim = null;
                traumaProgress = -1f;
                invalidate();
            }
        });
        traumaAnim = anim;
        anim.start();
    }

    private void syncAshLoop() {
        boolean shouldRun = isAttachedToWindow() && isShown()
                && ValueAnimator.areAnimatorsEnabled() && ZwdBloodTheme.isRich(getContext());
        if (shouldRun && ashAnim == null) {
            ValueAnimator anim = ValueAnimator.ofFloat(0f, 1f);
            anim.setDuration(9000L);
            anim.setRepeatCount(ValueAnimator.INFINITE);
            anim.setInterpolator(new LinearInterpolator());
            anim.addUpdateListener(a -> {
                ashTick = (float) a.getAnimatedValue();
                invalidate();
            });
            ashAnim = anim;
            anim.start();
        } else if (!shouldRun && ashAnim != null) {
            ashAnim.cancel();
            ashAnim = null;
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        syncAshLoop();
    }

    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (visibility != VISIBLE) {
            if (ashAnim != null) {
                ashAnim.cancel();
                ashAnim = null;
            }
            if (traumaAnim != null) {
                traumaAnim.cancel();
                traumaAnim = null;
            }
            traumaProgress = -1f;
        } else {
            syncAshLoop();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        if (ashAnim != null) {
            ashAnim.cancel();
            ashAnim = null;
        }
        if (traumaAnim != null) {
            traumaAnim.cancel();
            traumaAnim = null;
        }
        traumaProgress = -1f;
        super.onDetachedFromWindow();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        float intensity = ZwdBloodTheme.intensity(getContext());
        float factor = intensity * (0.48f + 0.52f * dreadLevel);

        if (w != lastW || h != lastH
                || Math.abs(dreadLevel - lastDread) > 0.01f
                || Math.abs(intensity - lastIntensity) > 0.01f) {
            lastW = w;
            lastH = h;
            lastDread = dreadLevel;
            lastIntensity = intensity;
            int edgeCrimson = Color.argb(Math.min(185, Math.round(75 + 95 * factor)), 46, 4, 8);
            int midShade = Color.argb(Math.min(120, Math.round(35 + 45 * factor)), 12, 2, 5);
            float rad = Math.max(1f, (float) Math.hypot(w * 0.54f, h * 0.54f));
            vignettePaint.setShader(new RadialGradient(
                    w * 0.5f, h * 0.45f, rad,
                    new int[]{0x00000000, midShade, edgeCrimson},
                    new float[]{0.44f, 0.78f, 1.0f},
                    Shader.TileMode.CLAMP));
        }

        canvas.drawRect(0f, 0f, w, h, vignettePaint);

        // Creeping recursive corner arterial capillaries
        if (factor > 0.20f) {
            int bleedA = Math.min(125, Math.round(85 * factor));
            int coreA = Math.min(165, Math.round(115 * factor));
            veinBleedPaint.setColor(ZwdDrawables.withAlpha(0x5A080C, bleedA));
            veinCorePaint.setColor(ZwdDrawables.withAlpha(0x9E1016, coreA));

            float reach = Math.min(w, h) * (0.14f + 0.14f * dreadLevel);
            ZwdInkEngine.drawBranchingCrack(canvas, 0f, h * 0.08f, 0.52f, reach, 2,
                    0x2101L, veinBleedPaint, veinCorePaint, null, veinPath);
            ZwdInkEngine.drawBranchingCrack(canvas, w, h * 0.14f, 2.55f, reach * 0.85f, 2,
                    0x2102L, veinBleedPaint, veinCorePaint, null, veinPath);
            ZwdInkEngine.drawBranchingCrack(canvas, 0f, h * 0.92f, -0.45f, reach * 0.95f, 2,
                    0x2103L, veinBleedPaint, veinCorePaint, null, veinPath);
            ZwdInkEngine.drawBranchingCrack(canvas, w, h * 0.88f, -2.62f, reach * 1.05f, 2,
                    0x2104L, veinBleedPaint, veinCorePaint, null, veinPath);
        }

        // Drifting charred soot / ember motes
        if (ZwdBloodTheme.isRich(getContext())) {
            for (int i = 0; i < ASH_COUNT; i++) {
                float px = ((ashX[i] + ashVx[i] * ashTick * 4f) % 1f + 1f) % 1f * w;
                float py = ((ashY[i] + ashVy[i] * ashTick * 6f) % 1f + 1f) % 1f * h;
                float sz = ashSize[i];
                boolean ember = (i % 5 == 0);
                ashPaint.setColor(ember ? 0x66C4141A : 0x389D9082);
                ashPath.reset();
                ashPath.moveTo(px - sz, py);
                ashPath.lineTo(px + sz * 0.4f, py - sz * 0.8f);
                ashPath.lineTo(px + sz, py + sz * 0.3f);
                ashPath.lineTo(px - sz * 0.2f, py + sz * 0.9f);
                ashPath.close();
                canvas.drawPath(ashPath, ashPaint);
            }
        }

        // Trauma flash + horizontal reality tear lines
        if (traumaProgress >= 0f && traumaProgress <= 1f) {
            float spike = (float) Math.sin(traumaProgress * Math.PI);
            int washA = Math.round((traumaIntense ? 72f : 42f) * spike);
            flashPaint.setColor(ZwdDrawables.withAlpha(0x8B0A10, washA));
            canvas.drawRect(0f, 0f, w, h, flashPaint);

            float y1 = h * (0.24f + 0.12f * ZwdInkEngine.hash01(traumaSeed, 1));
            float y2 = h * (0.68f + 0.14f * ZwdInkEngine.hash01(traumaSeed, 2));
            float off = ZwdDrawables.dpF(getContext(), 3.2f) * spike;
            tearCyanPaint.setAlpha(Math.round(165 * spike));
            tearCrimsonPaint.setAlpha(Math.round(215 * spike));

            canvas.drawLine(0f, y1 - off, w, y1 - off * 0.4f, tearCyanPaint);
            canvas.drawLine(0f, y1, w, y1 + off * 0.5f, tearCrimsonPaint);
            if (traumaIntense) {
                canvas.drawLine(0f, y2 + off, w, y2, tearCyanPaint);
                canvas.drawLine(0f, y2 - off * 0.5f, w, y2 + off * 0.4f, tearCrimsonPaint);
            }
        }
    }
}
