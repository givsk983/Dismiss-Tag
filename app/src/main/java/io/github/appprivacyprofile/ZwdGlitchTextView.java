package io.github.appprivacyprofile;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.LinearInterpolator;

/**
 * Folk-horror calligraphy & gaslighting text view: supports staggered trembling strokes,
 * intermittent hallucination word swaps across 3 horizontal knife-tear slices, and a violent brush slash.
 */
final class ZwdGlitchTextView extends View {
    private static final long[] BURST_INTERVALS_MS = {7200L, 11800L, 5900L, 13400L};

    private final Paint mainPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint cyanPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint redPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bleedHaloPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint slashPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint slashShadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint scanlinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint splatterPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path slashPath = new Path();
    private final Path workPath = new Path();

    private String text = "";
    private String[] hallucinationAlternates;
    private boolean staggeredCalligraphy;
    private boolean glitchEnabled;
    private boolean intermittentGlitch;
    private boolean centered;
    private boolean struck;
    private float strikeProgress;
    private float burstAmount;
    private int burstSeed;
    private int intervalIndex;
    private ValueAnimator strikeAnim;
    private ValueAnimator burstAnim;
    private final Runnable scheduleBurstRunnable = new Runnable() {
        @Override
        public void run() {
            if (!intermittentGlitch || !isAttachedToWindow() || !isShown()) {
                return;
            }
            triggerGlitchBurst();
        }
    };

    ZwdGlitchTextView(Context context) {
        super(context);
        mainPaint.setTextSize(ZwdDrawables.dpF(context, 24));
        mainPaint.setColor(context.getColor(R.color.text_main));
        mainPaint.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD));

        cyanPaint.setColor(ZwdDrawables.withAlpha(context.getColor(R.color.misreg_cyan), 185));
        redPaint.setColor(ZwdDrawables.withAlpha(context.getColor(R.color.blood_fresh), 210));
        bleedHaloPaint.setColor(ZwdDrawables.withAlpha(context.getColor(R.color.blood_dried), 115));

        slashPaint.setStyle(Paint.Style.FILL);
        slashPaint.setColor(context.getColor(R.color.accent));

        slashShadowPaint.setStyle(Paint.Style.FILL);
        slashShadowPaint.setColor(context.getColor(R.color.ink_hard));

        scanlinePaint.setStyle(Paint.Style.STROKE);
        scanlinePaint.setStrokeWidth(ZwdDrawables.dpF(context, 1.1f));
        scanlinePaint.setColor(0xBCC4141A);

        splatterPaint.setStyle(Paint.Style.FILL);
        splatterPaint.setColor(context.getColor(R.color.blood_fresh));
    }

    void setText(String text) {
        this.text = text == null ? "" : text;
        requestLayout();
        invalidate();
    }

    void setHallucinationAlternates(String... alternates) {
        this.hallucinationAlternates = alternates;
    }

    void setStaggeredCalligraphy(boolean enabled) {
        if (this.staggeredCalligraphy != enabled) {
            this.staggeredCalligraphy = enabled;
            requestLayout();
            invalidate();
        }
    }

    void setTextSizeSp(float sp) {
        mainPaint.setTextSize(sp * getResources().getDisplayMetrics().scaledDensity);
        requestLayout();
        invalidate();
    }

    void setTextColorRes(int colorRes) {
        mainPaint.setColor(getContext().getColor(colorRes));
        invalidate();
    }

    void setTypeface(Typeface typeface) {
        mainPaint.setTypeface(typeface);
        requestLayout();
        invalidate();
    }

    void setLetterSpacing(float spacing) {
        mainPaint.setLetterSpacing(spacing);
        requestLayout();
        invalidate();
    }

    void setGlitchEnabled(boolean enabled) {
        if (this.glitchEnabled == enabled) return;
        this.glitchEnabled = enabled;
        requestLayout();
        invalidate();
    }

    void setIntermittentGlitch(boolean enabled) {
        if (this.intermittentGlitch == enabled) return;
        this.intermittentGlitch = enabled;
        if (enabled && isAttachedToWindow() && isShown()) {
            scheduleNextBurst();
        } else {
            stopBurstLoop();
        }
    }

    void triggerGlitchBurst() {
        if (!isAttachedToWindow() || !isShown() || !ValueAnimator.areAnimatorsEnabled()) {
            return;
        }
        removeCallbacks(scheduleBurstRunnable);
        if (burstAnim != null) {
            burstAnim.cancel();
            burstAnim = null;
        }
        burstSeed++;
        burstAmount = 0f;
        ValueAnimator anim = ValueAnimator.ofFloat(0f, 1f, 0f);
        anim.setDuration(240);
        anim.setInterpolator(new LinearInterpolator());
        anim.addUpdateListener(a -> {
            burstAmount = (float) a.getAnimatedValue();
            invalidate();
        });
        anim.addListener(new AnimatorListenerAdapter() {
            private boolean cancelled;

            @Override
            public void onAnimationCancel(Animator animation) {
                cancelled = true;
            }

            @Override
            public void onAnimationEnd(Animator animation) {
                if (burstAnim == animation) burstAnim = null;
                burstAmount = 0f;
                if (!cancelled) {
                    invalidate();
                    if (intermittentGlitch && isAttachedToWindow() && isShown()) {
                        scheduleNextBurst();
                    }
                }
            }
        });
        burstAnim = anim;
        anim.start();
    }

    private void scheduleNextBurst() {
        removeCallbacks(scheduleBurstRunnable);
        if (!intermittentGlitch || !isAttachedToWindow() || !isShown() || !ValueAnimator.areAnimatorsEnabled()) {
            return;
        }
        long delay = BURST_INTERVALS_MS[intervalIndex % BURST_INTERVALS_MS.length];
        intervalIndex++;
        postDelayed(scheduleBurstRunnable, delay);
    }

    private void stopBurstLoop() {
        removeCallbacks(scheduleBurstRunnable);
        if (burstAnim != null) {
            burstAnim.cancel();
            burstAnim = null;
        }
        if (burstAmount != 0f) {
            burstAmount = 0f;
            invalidate();
        }
    }

    void setCentered(boolean centered) {
        this.centered = centered;
        invalidate();
    }

    void setStruck(boolean struck, boolean animate) {
        if (this.struck == struck && strikeAnim == null) {
            strikeProgress = struck ? 1f : 0f;
            invalidate();
            return;
        }
        this.struck = struck;
        if (strikeAnim != null) {
            strikeAnim.cancel();
            strikeAnim = null;
        }
        float target = struck ? 1f : 0f;
        if (!animate || !isAttachedToWindow()) {
            strikeProgress = target;
            invalidate();
            return;
        }
        strikeAnim = ValueAnimator.ofFloat(strikeProgress, target);
        strikeAnim.setDuration(230);
        strikeAnim.setInterpolator(new DecelerateInterpolator(1.6f));
        strikeAnim.addUpdateListener(anim -> {
            strikeProgress = (float) anim.getAnimatedValue();
            invalidate();
        });
        strikeAnim.start();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        float padH = ZwdDrawables.dpF(getContext(), 9f);
        float padV = ZwdDrawables.dpF(getContext(), 5f);
        String longest = text;
        if (hallucinationAlternates != null) {
            for (String alt : hallucinationAlternates) {
                if (alt != null && mainPaint.measureText(alt) > mainPaint.measureText(longest)) {
                    longest = alt;
                }
            }
        }
        Paint.FontMetrics fm = mainPaint.getFontMetrics();
        int desiredW = (int) Math.ceil(mainPaint.measureText(longest) + padH * 2f);
        int desiredH = (int) Math.ceil((fm.descent - fm.ascent) + padV * 2f);
        setMeasuredDimension(resolveSize(desiredW, widthMeasureSpec),
                resolveSize(desiredH, heightMeasureSpec));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (text.isEmpty()) return;

        float w = getWidth();
        float h = getHeight();
        boolean swapToHallucination = burstAmount > 0.42f
                && hallucinationAlternates != null && hallucinationAlternates.length > 0;
        String activeText = swapToHallucination
                ? hallucinationAlternates[Math.abs(burstSeed) % hallucinationAlternates.length]
                : text;
        if (activeText == null || activeText.isEmpty()) activeText = text;

        float textW = mainPaint.measureText(activeText);
        float padH = ZwdDrawables.dpF(getContext(), 6f);
        float x = centered ? (w - textW) * 0.5f : padH;
        Paint.FontMetrics fm = mainPaint.getFontMetrics();
        float baseline = (h - (fm.ascent + fm.descent)) * 0.5f;

        if (glitchEnabled || burstAmount > 0.01f || staggeredCalligraphy) {
            syncPaint(cyanPaint);
            syncPaint(redPaint);
            syncPaint(bleedHaloPaint);
        }

        if (burstAmount > 0.01f) {
            float cut1 = h * 0.34f;
            float cut2 = h * 0.67f;
            float dir = (burstSeed & 1) == 0 ? 1f : -1f;
            float s1 = ZwdDrawables.dpF(getContext(), -4.0f) * burstAmount * dir;
            float s2 = ZwdDrawables.dpF(getContext(), 5.2f) * burstAmount * dir;
            float s3 = ZwdDrawables.dpF(getContext(), -2.6f) * burstAmount * dir;
            float ghostX = ZwdDrawables.dpF(getContext(), 2.5f) * burstAmount;
            float ghostY = ZwdDrawables.dpF(getContext(), 1.1f);

            Paint primary = swapToHallucination ? redPaint : mainPaint;
            drawSlice(canvas, activeText, 0f, 0f, w, cut1, x + s1, baseline, ghostX, ghostY, primary);
            drawSlice(canvas, activeText, 0f, cut1, w, cut2, x + s2, baseline, -ghostX, ghostY, primary);
            drawSlice(canvas, activeText, 0f, cut2, w, h, x + s3, baseline, ghostX * 0.85f, ghostY, primary);

            if (burstAmount > 0.35f) {
                float seamY = (burstSeed & 2) == 0 ? cut1 : cut2;
                canvas.drawLine(0f, seamY, w, seamY + ZwdDrawables.dpF(getContext(), 1f), scanlinePaint);
            }
        } else {
            if (glitchEnabled) {
                float dx = ZwdDrawables.dpF(getContext(), 1.5f);
                float dy = ZwdDrawables.dpF(getContext(), 0.9f);
                canvas.drawText(activeText, x - dx, baseline - dy, cyanPaint);
                canvas.drawText(activeText, x + dx, baseline + dy, redPaint);
            }
            if (staggeredCalligraphy) {
                drawStaggeredText(canvas, activeText, x, baseline);
            } else {
                canvas.drawText(activeText, x, baseline, mainPaint);
            }
        }

        if (strikeProgress > 0.01f) {
            float startX = Math.max(0f, x - ZwdDrawables.dpF(getContext(), 5f));
            float fullEndX = Math.min(w, x + textW + ZwdDrawables.dpF(getContext(), 7f));
            float endX = startX + (fullEndX - startX) * strikeProgress;
            float yStart = h * 0.66f;
            float yEnd = h * 0.32f;
            float yCur = yStart + (yEnd - yStart) * strikeProgress;
            float halfThick = Math.max(ZwdDrawables.dpF(getContext(), 1.7f), mainPaint.getTextSize() * 0.095f);

            ZwdInkEngine.buildBrushSweepPath(startX, Math.min(yStart, yCur) - halfThick,
                    Math.max(startX + 10f, endX), Math.max(yStart, yCur) + halfThick,
                    0x8844L, ZwdDrawables.dpF(getContext(), 3.2f), slashPath);

            // Diagonal taper sweep across text
            slashPath.reset();
            slashPath.moveTo(startX, yStart - halfThick * 0.55f);
            slashPath.quadTo((startX + endX) * 0.5f, (yStart + yCur) * 0.5f - halfThick * 1.15f,
                    endX, yCur - halfThick * 0.35f);
            slashPath.lineTo(endX - ZwdDrawables.dpF(getContext(), 4f), yCur + halfThick * 0.55f);
            slashPath.quadTo((startX + endX) * 0.5f, (yStart + yCur) * 0.5f + halfThick * 0.85f,
                    startX + ZwdDrawables.dpF(getContext(), 2.5f), yStart + halfThick);
            slashPath.close();

            canvas.save();
            canvas.translate(ZwdDrawables.dpF(getContext(), 1.2f), ZwdDrawables.dpF(getContext(), 1.4f));
            canvas.drawPath(slashPath, slashShadowPaint);
            canvas.restore();
            canvas.drawPath(slashPath, slashPaint);

            if (strikeProgress > 0.7f && ZwdBloodTheme.isRich(getContext())) {
                ZwdInkEngine.drawBallisticSplatter(canvas, endX, yCur, -0.35f, 0.7f,
                        ZwdDrawables.dpF(getContext(), 2f), ZwdDrawables.dpF(getContext(), 9f),
                        4, 0x9922L, splatterPaint, workPath);
            }
        }
    }

    private void drawStaggeredText(Canvas canvas, String value, float startX, float baseline) {
        float cursorX = startX;
        int len = value.length();
        float charCenterY = baseline - mainPaint.getTextSize() * 0.34f;
        for (int i = 0; i < len; i++) {
            String ch = value.substring(i, i + 1);
            float cw = mainPaint.measureText(ch);
            float dy = ZwdInkEngine.hash(0x3100L, i) * ZwdDrawables.dpF(getContext(), 2.1f);
            float rot = ZwdInkEngine.hash(0x3100L, i + 40) * 3.8f;
            float cx = cursorX + cw * 0.5f;

            canvas.save();
            canvas.rotate(rot, cx, charCenterY + dy);
            canvas.drawText(ch, cursorX + ZwdDrawables.dpF(getContext(), 1.2f),
                    baseline + dy + ZwdDrawables.dpF(getContext(), 1.2f), bleedHaloPaint);
            canvas.drawText(ch, cursorX, baseline + dy, mainPaint);
            canvas.restore();
            cursorX += cw;
        }
    }

    private void drawSlice(Canvas canvas, String activeText, float l, float t, float r, float b,
                           float sliceX, float baseline, float ghostX, float ghostY, Paint primary) {
        canvas.save();
        canvas.clipRect(l, t, r, b);
        canvas.drawText(activeText, sliceX - ghostX, baseline - ghostY, cyanPaint);
        canvas.drawText(activeText, sliceX + ghostX, baseline + ghostY, redPaint);
        canvas.drawText(activeText, sliceX, baseline, primary);
        canvas.restore();
    }

    private void syncPaint(Paint target) {
        target.setTextSize(mainPaint.getTextSize());
        target.setTypeface(mainPaint.getTypeface());
        target.setLetterSpacing(mainPaint.getLetterSpacing());
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (intermittentGlitch && isShown()) {
            scheduleNextBurst();
        }
    }

    @Override
    protected void onVisibilityChanged(View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        if (!isShown() || !isAttachedToWindow()) {
            stopBurstLoop();
        } else if (intermittentGlitch) {
            scheduleNextBurst();
        }
    }

    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (visibility != VISIBLE) {
            stopBurstLoop();
        } else if (intermittentGlitch && isAttachedToWindow() && isShown()) {
            scheduleNextBurst();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        if (strikeAnim != null) {
            strikeAnim.cancel();
            strikeAnim = null;
        }
        stopBurstLoop();
        super.onDetachedFromWindow();
    }
}
