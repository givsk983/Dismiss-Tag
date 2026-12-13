package io.github.appprivacyprofile;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.View;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.DecelerateInterpolator;

import java.util.Objects;

/**
 * Weathered bone mahjong/effigy tile with fractured fissures, blood seep, and an optional
 * peering Watcher Eye concealed behind the split bone.
 */
final class ZwdTileView extends View {
    static final int INK_CRIMSON = 0xFFB51218;
    static final int INK_JADE = 0xFF3D8B74;
    static final int INK_BRONZE = 0xFF9E7434;
    static final int INK_SLATE = 0xFF2B3E44;

    private final Paint backPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint edgePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint facePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint grainPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint innerFramePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glyphPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glyphBleedPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint backPatternPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pipPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pipRimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint cyanFlashPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint redFlashPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint chasmPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint crackBleedPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint crackCorePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint crackHighlightPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stainPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint sheenPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF workRect = new RectF();
    private final Rect textBounds = new Rect();
    private final Path facePath = new Path();
    private final Path backPath = new Path();
    private final Path edgePath = new Path();
    private final Path chasmPath = new Path();
    private final Path workPath = new Path();
    private final Matrix sheenMatrix = new Matrix();

    private boolean compact;
    private boolean faceUp = true;
    private String glyph = "中";
    private int inkColor;
    private boolean hollowRectStyle;
    private boolean hollowEyeMode;
    private int dicePips;
    private boolean glitchFlash;
    private float bloodCrackLevel;
    private boolean peeringEyeEnabled;
    private float eyeOpenness = 0.72f;
    private float eyeLookX;
    private float eyeLookY;
    private float sheenProgress = -1f;
    private ValueAnimator sheenAnim;
    private LinearGradient sheenShader;
    private float lastSheenW = -1f;
    private float lastSheenH = -1f;
    private ObjectAnimator currentAnim;
    private final Runnable clearFlash = () -> {
        glitchFlash = false;
        invalidate();
    };

    ZwdTileView(Context context) {
        super(context);
        inkColor = INK_CRIMSON;
        backPaint.setStyle(Paint.Style.FILL);
        backPaint.setColor(context.getColor(R.color.tile_back));

        edgePaint.setStyle(Paint.Style.FILL);
        edgePaint.setColor(context.getColor(R.color.tile_edge));

        facePaint.setStyle(Paint.Style.FILL);
        facePaint.setColor(context.getColor(R.color.tile_face));

        grainPaint.setStyle(Paint.Style.FILL);
        grainPaint.setShader(ZwdInkEngine.paperGrainShader());
        grainPaint.setAlpha(155);

        borderPaint.setStyle(Paint.Style.STROKE);
        borderPaint.setStrokeCap(Paint.Cap.ROUND);
        borderPaint.setColor(context.getColor(R.color.ink_hard));

        innerFramePaint.setStyle(Paint.Style.STROKE);
        innerFramePaint.setStrokeCap(Paint.Cap.ROUND);

        glyphPaint.setTextAlign(Paint.Align.CENTER);
        glyphPaint.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD));

        glyphBleedPaint.setTextAlign(Paint.Align.CENTER);
        glyphBleedPaint.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD));
        glyphBleedPaint.setColor(0x555A080C);

        backPatternPaint.setStyle(Paint.Style.STROKE);
        backPatternPaint.setStrokeCap(Paint.Cap.ROUND);
        backPatternPaint.setColor(ZwdDrawables.withAlpha(context.getColor(R.color.blood_fresh), 170));

        pipPaint.setStyle(Paint.Style.FILL);
        pipRimPaint.setStyle(Paint.Style.STROKE);
        pipRimPaint.setColor(0x705A080C);

        cyanFlashPaint.setStyle(Paint.Style.STROKE);
        cyanFlashPaint.setStrokeWidth(ZwdDrawables.dpF(context, 1.5f));
        cyanFlashPaint.setColor(ZwdDrawables.withAlpha(context.getColor(R.color.misreg_cyan), 205));

        redFlashPaint.setStyle(Paint.Style.STROKE);
        redFlashPaint.setStrokeWidth(ZwdDrawables.dpF(context, 1.5f));
        redFlashPaint.setColor(ZwdDrawables.withAlpha(context.getColor(R.color.blood_fresh), 215));

        chasmPaint.setStyle(Paint.Style.FILL);
        chasmPaint.setColor(0xFF0A0406);

        crackBleedPaint.setStyle(Paint.Style.STROKE);
        crackBleedPaint.setStrokeCap(Paint.Cap.ROUND);
        crackBleedPaint.setStrokeJoin(Paint.Join.ROUND);
        crackBleedPaint.setStrokeWidth(ZwdDrawables.dpF(context, 2.4f));

        crackCorePaint.setStyle(Paint.Style.STROKE);
        crackCorePaint.setStrokeCap(Paint.Cap.ROUND);
        crackCorePaint.setStrokeJoin(Paint.Join.ROUND);
        crackCorePaint.setStrokeWidth(ZwdDrawables.dpF(context, 0.95f));

        crackHighlightPaint.setStyle(Paint.Style.STROKE);
        crackHighlightPaint.setStrokeCap(Paint.Cap.ROUND);
        crackHighlightPaint.setStrokeWidth(ZwdDrawables.dpF(context, 0.55f));
        crackHighlightPaint.setColor(0x3AE6DCCB);

        stainPaint.setStyle(Paint.Style.FILL);
        sheenPaint.setStyle(Paint.Style.FILL);

        setCameraDistance(8500f * context.getResources().getDisplayMetrics().density);
    }

    void setCompact(boolean compact) {
        this.compact = compact;
        requestLayout();
        invalidate();
    }

    void setBloodCrackEnabled(boolean enabled) {
        setBloodCrackLevel(enabled ? 0.7f : 0f);
    }

    void setBloodCrackLevel(float level) {
        float clamped = Math.max(0f, Math.min(1f, level));
        if (Math.abs(clamped - bloodCrackLevel) <= 0.01f) return;
        this.bloodCrackLevel = clamped;
        invalidate();
    }

    void setPeeringEyeEnabled(boolean enabled) {
        if (this.peeringEyeEnabled != enabled) {
            this.peeringEyeEnabled = enabled;
            invalidate();
        }
    }

    void setWatcherState(float openness, float lookX, float lookY) {
        this.eyeOpenness = Math.max(0.05f, Math.min(1.0f, openness));
        this.eyeLookX = Math.max(-1f, Math.min(1f, lookX));
        this.eyeLookY = Math.max(-1f, Math.min(1f, lookY));
        invalidate();
    }

    void playSheenSweep() {
        if (!isAttachedToWindow() || !ValueAnimator.areAnimatorsEnabled()) {
            return;
        }
        cancelSheen();
        sheenProgress = 0f;
        ValueAnimator anim = ValueAnimator.ofFloat(0f, 1f);
        anim.setDuration(560);
        anim.setInterpolator(new DecelerateInterpolator());
        anim.addUpdateListener(a -> {
            sheenProgress = (float) a.getAnimatedValue();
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
                if (sheenAnim == animation) sheenAnim = null;
                sheenProgress = -1f;
                if (!cancelled) invalidate();
            }
        });
        sheenAnim = anim;
        anim.start();
    }

    void setTileState(boolean faceUp, String glyph, int inkColor, boolean hollowRectStyle) {
        cancelFlip();
        this.faceUp = faceUp;
        this.glyph = glyph == null ? "" : glyph;
        this.inkColor = inkColor;
        this.hollowRectStyle = hollowRectStyle;
        this.hollowEyeMode = false;
        this.dicePips = 0;
        setRotationY(0f);
        invalidate();
    }

    void flipTo(boolean targetFaceUp, String targetGlyph, int targetInkColor,
                boolean targetHollowRect, boolean animate) {
        flipInternal(targetFaceUp, targetGlyph, targetInkColor, targetHollowRect, false, 0, animate);
    }

    void flipToDice(int pips, boolean animate) {
        int clamped = Math.max(1, Math.min(6, pips));
        flipInternal(true, "", INK_CRIMSON, false, false, clamped, animate);
    }

    void flipToHollowEye(boolean animate) {
        flipInternal(true, "", INK_CRIMSON, false, true, 0, animate);
    }

    private void flipInternal(boolean targetFaceUp, String targetGlyph, int targetInkColor,
                              boolean targetHollowRect, boolean targetHollowEye, int targetDicePips,
                              boolean animate) {
        String safeGlyph = targetGlyph == null ? "" : targetGlyph;
        if (targetFaceUp == faceUp && Objects.equals(safeGlyph, glyph)
                && targetInkColor == inkColor && targetHollowRect == hollowRectStyle
                && targetHollowEye == hollowEyeMode && targetDicePips == dicePips) {
            return;
        }
        if (!animate || !isAttachedToWindow()) {
            cancelFlip();
            faceUp = targetFaceUp;
            glyph = safeGlyph;
            inkColor = targetInkColor;
            hollowRectStyle = targetHollowRect;
            hollowEyeMode = targetHollowEye;
            dicePips = targetDicePips;
            setRotationY(0f);
            invalidate();
            return;
        }
        cancelFlip();
        ObjectAnimator out = ObjectAnimator.ofFloat(this, View.ROTATION_Y, getRotationY(), 90f);
        out.setDuration(105);
        out.setInterpolator(new AccelerateInterpolator());
        out.addListener(new AnimatorListenerAdapter() {
            private boolean cancelled;

            @Override
            public void onAnimationCancel(Animator animation) {
                cancelled = true;
            }

            @Override
            public void onAnimationEnd(Animator animation) {
                if (cancelled || !isAttachedToWindow()) return;
                faceUp = targetFaceUp;
                glyph = safeGlyph;
                inkColor = targetInkColor;
                hollowRectStyle = targetHollowRect;
                hollowEyeMode = targetHollowEye;
                dicePips = targetDicePips;
                glitchFlash = true;
                invalidate();
                setRotationY(-90f);
                ObjectAnimator in = ObjectAnimator.ofFloat(ZwdTileView.this, View.ROTATION_Y, -90f, 0f);
                in.setDuration(125);
                in.setInterpolator(new DecelerateInterpolator());
                in.addListener(new AnimatorListenerAdapter() {
                    private boolean inCancelled;

                    @Override
                    public void onAnimationCancel(Animator animation) {
                        inCancelled = true;
                    }

                    @Override
                    public void onAnimationEnd(Animator animation) {
                        if (currentAnim == animation) currentAnim = null;
                        if (!inCancelled && bloodCrackLevel > 0.05f) playSheenSweep();
                    }
                });
                currentAnim = in;
                in.start();
                removeCallbacks(clearFlash);
                postDelayed(clearFlash, 145);
            }
        });
        currentAnim = out;
        out.start();
    }

    private void cancelFlip() {
        removeCallbacks(clearFlash);
        glitchFlash = false;
        if (currentAnim != null) {
            currentAnim.cancel();
            currentAnim = null;
        }
    }

    private void cancelSheen() {
        sheenProgress = -1f;
        if (sheenAnim != null) {
            sheenAnim.cancel();
            sheenAnim = null;
        }
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int defW = ZwdDrawables.dp(getContext(), compact ? 42 : 76);
        int defH = ZwdDrawables.dp(getContext(), compact ? 50 : 90);
        setMeasuredDimension(resolveSize(defW, widthMeasureSpec), resolveSize(defH, heightMeasureSpec));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        if (w <= 0f || h <= 0f) return;

        float pad = ZwdDrawables.dpF(getContext(), 2f);
        float lip = ZwdDrawables.dpF(getContext(), compact ? 3.5f : 5.5f);
        float faceW = Math.max(8f, w - lip - pad);
        float faceH = Math.max(8f, h - lip - pad);
        float ox = pad * 0.5f;
        float oy = pad * 0.5f;
        long seed = compact ? 0x7102L : 0x7101L;
        float chipRough = ZwdDrawables.dpF(getContext(), compact ? 1.1f : 1.7f);

        // Chipped irregular bone silhouette (never neat rounded rectangles)
        ZwdInkEngine.buildTornPaperPath(lip, lip, w - pad, h - pad, seed + 1, chipRough, 0f, false, backPath);
        canvas.drawPath(backPath, backPaint);

        float bevel = lip * 0.48f;
        ZwdInkEngine.buildTornPaperPath(ox + bevel, oy + bevel, ox + faceW + bevel, oy + faceH + bevel,
                seed + 2, chipRough, 0f, false, edgePath);
        canvas.drawPath(edgePath, edgePaint);

        ZwdInkEngine.buildTornPaperPath(ox, oy, ox + faceW, oy + faceH,
                seed, chipRough, 0f, !compact, facePath);

        if (glitchFlash) {
            float dx = ZwdDrawables.dpF(getContext(), 2.2f);
            float dy = ZwdDrawables.dpF(getContext(), 1.4f);
            canvas.save();
            canvas.translate(-dx, -dy);
            canvas.drawPath(facePath, cyanFlashPaint);
            canvas.restore();
            canvas.save();
            canvas.translate(dx, dy);
            canvas.drawPath(facePath, redFlashPaint);
            canvas.restore();
        }

        if (faceUp) {
            canvas.drawPath(facePath, facePaint);
            canvas.save();
            canvas.clipPath(facePath);
            canvas.drawRect(ox, oy, ox + faceW, oy + faceH, grainPaint);

            // Weathered bone edge stain
            stainPaint.setColor(0x2E382414);
            ZwdInkEngine.drawOrganicBloodStain(canvas, ox + faceW * 0.85f, oy + faceH * 0.14f,
                    faceW * 0.28f, seed + 9, stainPaint, workPath);

            // Broken carved inner groove
            float inset = ZwdDrawables.dpF(getContext(), compact ? 3.2f : 4.8f);
            ZwdInkEngine.buildTornPaperPath(ox + inset, oy + inset, ox + faceW - inset, oy + faceH - inset,
                    seed + 5, chipRough * 0.55f, 0f, false, workPath);
            innerFramePaint.setColor(ZwdDrawables.withAlpha(getContext().getColor(R.color.tile_edge), 150));
            ZwdInkEngine.drawBrokenInkOutline(canvas, workPath, seed + 14, innerFramePaint,
                    ZwdDrawables.dpF(getContext(), 0.85f));

            if (hollowEyeMode) {
                drawHollowEyeFace(canvas, ox, oy, faceW, faceH, seed);
            } else if (dicePips > 0) {
                drawDicePips(canvas, ox, oy, faceW, faceH, dicePips);
            } else if (hollowRectStyle) {
                drawWhiteBoardFrame(canvas, ox, oy, faceW, faceH, seed);
            } else if (!glyph.isEmpty()) {
                float textSize = faceH * (compact ? 0.50f : 0.48f);
                glyphPaint.setTextSize(textSize);
                glyphPaint.setColor(inkColor);
                glyphBleedPaint.setTextSize(textSize);
                glyphPaint.getTextBounds(glyph, 0, glyph.length(), textBounds);
                float cx = ox + faceW * 0.5f;
                float cy = oy + faceH * 0.5f - textBounds.exactCenterY();
                float off = ZwdDrawables.dpF(getContext(), 1.0f);
                canvas.drawText(glyph, cx + off, cy + off, glyphBleedPaint);
                canvas.drawText(glyph, cx, cy, glyphPaint);
            }

            if ((bloodCrackLevel > 0.12f || peeringEyeEnabled) && !hollowEyeMode) {
                drawFissureAndWatcher(canvas, ox, oy, faceW, faceH, Math.max(bloodCrackLevel, 0.35f), seed);
            }

            if (sheenProgress >= 0f && sheenProgress <= 1f) {
                drawSheenSweep(canvas, ox, oy, faceW, faceH);
            }
            canvas.restore();

            ZwdInkEngine.drawBrokenInkOutline(canvas, facePath, seed + 22, borderPaint,
                    ZwdDrawables.dpF(getContext(), compact ? 1.25f : 1.6f));
        } else {
            canvas.drawPath(facePath, backPaint);
            canvas.save();
            canvas.clipPath(facePath);
            canvas.drawRect(ox, oy, ox + faceW, oy + faceH, grainPaint);
            float inset = ZwdDrawables.dpF(getContext(), compact ? 3.5f : 5.5f);
            ZwdInkEngine.buildTornPaperPath(ox + inset, oy + inset, ox + faceW - inset, oy + faceH - inset,
                    seed + 18, chipRough * 0.5f, 0f, false, workPath);
            ZwdInkEngine.drawBrokenInkOutline(canvas, workPath, seed + 29, backPatternPaint,
                    ZwdDrawables.dpF(getContext(), 1.0f));
            // Scratched cursed talisman X across back
            canvas.drawLine(ox + faceW * 0.30f, oy + faceH * 0.28f,
                    ox + faceW * 0.70f, oy + faceH * 0.72f, backPatternPaint);
            canvas.drawLine(ox + faceW * 0.72f, oy + faceH * 0.30f,
                    ox + faceW * 0.28f, oy + faceH * 0.68f, backPatternPaint);
            canvas.restore();
            ZwdInkEngine.drawBrokenInkOutline(canvas, facePath, seed + 30, borderPaint,
                    ZwdDrawables.dpF(getContext(), 1.2f));
        }
    }

    private void drawHollowEyeFace(Canvas canvas, float ox, float oy, float faceW, float faceH, long seed) {
        float cx = ox + faceW * 0.5f;
        float cy = oy + faceH * 0.5f;
        // Jagged black hollow cavity busted out of the center of the bone
        ZwdInkEngine.buildShatteredAperturePath(ox + faceW * 0.14f, oy + faceH * 0.24f,
                ox + faceW * 0.86f, oy + faceH * 0.76f, seed + 61, ZwdDrawables.dpF(getContext(), 3.2f), chasmPath);
        canvas.drawPath(chasmPath, chasmPaint);

        ZwdInkEngine.drawWatcherEye(canvas, cx, cy, faceW * 0.64f, faceH * 0.34f,
                Math.max(0.75f, eyeOpenness), eyeLookX, eyeLookY, 1.0f, seed + 62, workPath);

        crackBleedPaint.setColor(0x905A080C);
        crackCorePaint.setColor(0xE8C4141A);
        ZwdInkEngine.drawBranchingCrack(canvas, ox + faceW * 0.82f, oy + faceH * 0.28f,
                -0.6f, faceW * 0.34f, 2, seed + 63, crackBleedPaint, crackCorePaint, crackHighlightPaint, workPath);
        ZwdInkEngine.drawBranchingCrack(canvas, ox + faceW * 0.18f, oy + faceH * 0.70f,
                2.4f, faceW * 0.36f, 2, seed + 64, crackBleedPaint, crackCorePaint, crackHighlightPaint, workPath);
    }

    private void drawFissureAndWatcher(Canvas canvas, float ox, float oy, float faceW, float faceH,
                                       float level, long seed) {
        float intensity = ZwdBloodTheme.intensity(getContext());
        if (peeringEyeEnabled && !compact) {
            // Split dark vertical cavity along right-center of bone face revealing peering eye
            float fx = ox + faceW * 0.66f;
            float fy = oy + faceH * 0.44f;
            float slitW = faceW * (0.19f + 0.08f * level);
            float slitH = faceH * 0.36f;
            chasmPath.reset();
            chasmPath.moveTo(fx - slitW * 0.15f, oy + faceH * 0.06f);
            chasmPath.lineTo(fx + slitW * 0.75f, fy - slitH * 0.42f);
            chasmPath.lineTo(fx + slitW * 0.90f, fy + slitH * 0.08f);
            chasmPath.lineTo(fx + slitW * 0.35f, fy + slitH * 0.68f);
            chasmPath.lineTo(fx - slitW * 0.30f, fy + slitH * 0.18f);
            chasmPath.lineTo(fx - slitW * 0.55f, fy - slitH * 0.26f);
            chasmPath.close();
            canvas.drawPath(chasmPath, chasmPaint);

            canvas.save();
            canvas.clipPath(chasmPath);
            ZwdInkEngine.drawWatcherEye(canvas, fx + slitW * 0.15f, fy - slitH * 0.04f,
                    faceW * 0.42f, faceH * 0.22f, eyeOpenness, eyeLookX, eyeLookY,
                    0.75f + 0.25f * level, seed + 88, workPath);
            canvas.restore();
        }

        int bleedA = Math.min(145, Math.round(95 * (0.4f + 0.6f * level) * intensity));
        int coreA = Math.min(245, Math.round(210 * (0.45f + 0.55f * level) * intensity));
        crackBleedPaint.setColor(ZwdDrawables.withAlpha(0x5A080C, bleedA));
        crackCorePaint.setColor(ZwdDrawables.withAlpha(0xC4141A, coreA));

        ZwdInkEngine.drawBranchingCrack(canvas, ox + faceW * 0.88f, oy + faceH * 0.10f,
                2.32f, faceW * (0.45f + 0.25f * level), level > 0.6f ? 3 : 2, seed + 71,
                crackBleedPaint, crackCorePaint, crackHighlightPaint, workPath);

        if (level >= 0.62f) {
            ZwdInkEngine.drawBranchingCrack(canvas, ox + faceW * 0.10f, oy + faceH * 0.86f,
                    -0.68f, faceW * 0.44f, 2, seed + 72,
                    crackBleedPaint, crackCorePaint, crackHighlightPaint, workPath);
            stainPaint.setColor(ZwdDrawables.withAlpha(0x8A0E14, Math.round(135 * intensity)));
            ZwdInkEngine.drawBallisticSplatter(canvas, ox + faceW * 0.72f, oy + faceH * 0.28f,
                    2.4f, 1.1f, ZwdDrawables.dpF(getContext(), 3f), ZwdDrawables.dpF(getContext(), 14f),
                    5, seed + 73, stainPaint, workPath);
        }
    }

    private void drawDicePips(Canvas canvas, float ox, float oy, float faceW, float faceH, int pips) {
        float cx = ox + faceW * 0.5f;
        float cy = oy + faceH * 0.5f;
        float dx = faceW * 0.23f;
        float dy = faceH * 0.23f;
        float r = Math.min(faceW, faceH) * (pips == 1 ? 0.18f : 0.09f);
        int darkInk = 0xFF140D10;

        if (pips == 1) {
            pipPaint.setColor(INK_CRIMSON);
            canvas.drawCircle(cx, cy, r, pipPaint);
            pipRimPaint.setStrokeWidth(ZwdDrawables.dpF(getContext(), 2.2f));
            canvas.drawCircle(cx, cy, r * 1.14f, pipRimPaint);
            pipPaint.setColor(0x44FAF0DC);
            canvas.drawCircle(cx - r * 0.28f, cy - r * 0.28f, r * 0.22f, pipPaint);
            return;
        }
        pipPaint.setColor(pips == 4 ? INK_CRIMSON : darkInk);
        if (pips >= 2) {
            canvas.drawCircle(cx - dx, cy - dy, r, pipPaint);
            canvas.drawCircle(cx + dx, cy + dy, r, pipPaint);
        }
        if (pips >= 4) {
            canvas.drawCircle(cx + dx, cy - dy, r, pipPaint);
            canvas.drawCircle(cx - dx, cy + dy, r, pipPaint);
        }
        if (pips == 3 || pips == 5) {
            canvas.drawCircle(cx, cy, r, pipPaint);
        }
        if (pips == 6) {
            canvas.drawCircle(cx - dx, cy, r, pipPaint);
            canvas.drawCircle(cx + dx, cy, r, pipPaint);
        }
    }

    private void drawWhiteBoardFrame(Canvas canvas, float ox, float oy, float faceW, float faceH, long seed) {
        float px = ox + faceW * 0.22f;
        float py = oy + faceH * 0.19f;
        float frameW = faceW * 0.56f;
        float frameH = faceH * 0.62f;
        innerFramePaint.setColor(inkColor);
        ZwdInkEngine.buildTornPaperPath(px, py, px + frameW, py + frameH, seed + 45,
                ZwdDrawables.dpF(getContext(), 1.1f), 0f, false, workPath);
        ZwdInkEngine.drawBrokenInkOutline(canvas, workPath, seed + 46, innerFramePaint,
                ZwdDrawables.dpF(getContext(), compact ? 1.8f : 2.5f));
    }

    private void drawSheenSweep(Canvas canvas, float ox, float oy, float faceW, float faceH) {
        if (sheenShader == null || Math.abs(faceW - lastSheenW) > 0.5f
                || Math.abs(faceH - lastSheenH) > 0.5f) {
            lastSheenW = faceW;
            lastSheenH = faceH;
            sheenShader = new LinearGradient(
                    0f, 0f, faceW * 0.48f, faceH * 0.30f,
                    new int[]{0x00F1E8DA, 0x2AE6DCCB, 0x26B51218, 0x00F1E8DA},
                    new float[]{0f, 0.45f, 0.72f, 1f},
                    Shader.TileMode.CLAMP);
            sheenPaint.setShader(sheenShader);
        }
        float startX = ox - faceW * 0.65f;
        float endX = ox + faceW * 1.2f;
        sheenMatrix.setTranslate(startX + (endX - startX) * sheenProgress, oy);
        sheenShader.setLocalMatrix(sheenMatrix);
        canvas.drawRect(ox, oy, ox + faceW, oy + faceH, sheenPaint);
    }

    @Override
    protected void onDetachedFromWindow() {
        cancelFlip();
        cancelSheen();
        super.onDetachedFromWindow();
    }
}
