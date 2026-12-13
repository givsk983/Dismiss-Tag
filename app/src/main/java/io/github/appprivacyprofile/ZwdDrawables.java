package io.github.appprivacyprofile;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.RippleDrawable;
import android.view.View;

final class ZwdDrawables {
    static final int ICON_IDLE = 0;
    static final int ICON_BOUND = 1;
    static final int ICON_SEVERED = 2;

    private ZwdDrawables() {}

    static int dp(Context context, float value) {
        return Math.round(dpF(context, value));
    }

    static float dpF(Context context, float value) {
        return value * context.getResources().getDisplayMetrics().density;
    }

    static int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | ((Math.max(0, Math.min(255, alpha)) & 0xFF) << 24);
    }

    static StageBackdropDrawable stageBackdrop(Context context, String watermarkGlyph) {
        return new StageBackdropDrawable(context, watermarkGlyph);
    }

    static TornFolioDrawable tornFolio(Context context, TornFolioDrawable.Style style,
                                       int fillRes, int strokeRes) {
        return new TornFolioDrawable(context, style,
                fillRes == 0 ? Color.TRANSPARENT : context.getColor(fillRes),
                strokeRes == 0 ? Color.TRANSPARENT : context.getColor(strokeRes));
    }

    static Drawable brushButton(Context context, BrushButtonDrawable.Variant variant,
                                int fillRes, int inkRes, int strokeRes, long seed) {
        int fill = fillRes == 0 ? Color.TRANSPARENT : context.getColor(fillRes);
        int ink = context.getColor(inkRes);
        int stroke = strokeRes == 0 ? Color.TRANSPARENT : context.getColor(strokeRes);
        BrushButtonDrawable content = new BrushButtonDrawable(context, variant, fill, stroke, seed);
        if (variant == BrushButtonDrawable.Variant.GHOST) {
            return new RippleDrawable(ColorStateList.valueOf(withAlpha(ink, 42)), content, null);
        }
        OrganicMaskDrawable mask = new OrganicMaskDrawable(context, variant == BrushButtonDrawable.Variant.PRIMARY, seed);
        return new RippleDrawable(ColorStateList.valueOf(withAlpha(ink, 48)), content, mask);
    }

    static Drawable sealChip(Context context, int fillRes, int textOrInkRes, int strokeRes,
                             boolean active, boolean interactive, long seed) {
        int fill = fillRes == 0 ? Color.TRANSPARENT : context.getColor(fillRes);
        int ink = context.getColor(textOrInkRes);
        int stroke = strokeRes == 0 ? Color.TRANSPARENT : context.getColor(strokeRes);
        SealChipDrawable chip = new SealChipDrawable(context, fill, stroke, active, seed);
        if (!interactive) {
            return chip;
        }
        OrganicMaskDrawable mask = new OrganicMaskDrawable(context, false, seed);
        return new RippleDrawable(ColorStateList.valueOf(withAlpha(ink, 44)), chip, mask);
    }

    static Drawable inkTroughDrawable(Context context, boolean focused, long seed) {
        return new InkTroughDrawable(context, focused, seed);
    }

    static Drawable woundIconFrameDrawable(Context context, int state, long seed) {
        return new WoundIconFrameDrawable(context, state, seed);
    }

    static TornDockDrawable tornDockDrawable(Context context, boolean topBar) {
        return new TornDockDrawable(context, topBar);
    }

    static Drawable omenBannerDrawable(Context context, boolean danger, long seed) {
        return new OmenBannerDrawable(context, danger, seed);
    }

    static View scarDivider(Context context, long seed) {
        return new ScarDividerView(context, seed);
    }

    private static final class OrganicMaskDrawable extends Drawable {
        private final Context context;
        private final boolean brushSweep;
        private final long seed;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();

        OrganicMaskDrawable(Context context, boolean brushSweep, long seed) {
            this.context = context;
            this.brushSweep = brushSweep;
            this.seed = seed;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.WHITE);
        }

        @Override
        public void draw(Canvas canvas) {
            Rect b = getBounds();
            if (b.isEmpty()) return;
            float pad = dpF(context, 2f);
            float l = b.left + pad;
            float t = b.top + pad;
            float r = b.right - pad;
            float bt = b.bottom - pad;
            if (r <= l + 6f || bt <= t + 6f) return;
            if (brushSweep) {
                ZwdInkEngine.buildBrushSweepPath(l, t, r, bt, seed, dpF(context, 5.5f), path);
            } else {
                ZwdInkEngine.buildTornPaperPath(l, t, r, bt, seed, dpF(context, 1.8f), 0f, false, path);
            }
            canvas.drawPath(path, paint);
        }

        @Override public void setAlpha(int alpha) {}
        @Override public void setColorFilter(ColorFilter colorFilter) {}
        @Override @SuppressWarnings("deprecation") public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    static final class StageBackdropDrawable extends Drawable {
        private final Context context;
        private final String watermarkGlyph;
        private final int pageColor;
        private final int bloodFresh;
        private final int bloodDried;
        private final int threadColor;
        private final Paint bgPaint = new Paint();
        private final Paint grainPaint = new Paint();
        private final Paint moonGlowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint vignettePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint slashBleedPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint slashCorePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint splatterPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint threadPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint glyphBleedPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint glyphPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint veinBleedPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint veinCorePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path workPath = new Path();
        private final Path threadPath = new Path();

        private float bloodLevel = 0.25f;
        private float scrollTension;
        private int lastW = -1;
        private int lastH = -1;
        private float lastBloodLevel = -1f;
        private float lastIntensity = -1f;

        StageBackdropDrawable(Context context, String watermarkGlyph) {
            this.context = context;
            this.watermarkGlyph = watermarkGlyph == null ? "" : watermarkGlyph;
            this.pageColor = context.getColor(R.color.page);
            this.bloodFresh = context.getColor(R.color.blood_fresh);
            this.bloodDried = context.getColor(R.color.blood_dried);
            this.threadColor = context.getColor(R.color.blood_thread);

            bgPaint.setStyle(Paint.Style.FILL);
            bgPaint.setColor(pageColor);

            grainPaint.setStyle(Paint.Style.FILL);
            grainPaint.setShader(ZwdInkEngine.paperGrainShader());
            grainPaint.setAlpha(155);

            moonGlowPaint.setStyle(Paint.Style.FILL);
            vignettePaint.setStyle(Paint.Style.FILL);

            slashBleedPaint.setStyle(Paint.Style.STROKE);
            slashBleedPaint.setStrokeCap(Paint.Cap.ROUND);
            slashBleedPaint.setStrokeWidth(dpF(context, 7.5f));

            slashCorePaint.setStyle(Paint.Style.STROKE);
            slashCorePaint.setStrokeCap(Paint.Cap.ROUND);
            slashCorePaint.setStrokeWidth(dpF(context, 2.0f));

            splatterPaint.setStyle(Paint.Style.FILL);

            threadPaint.setStyle(Paint.Style.STROKE);
            threadPaint.setStrokeCap(Paint.Cap.ROUND);
            threadPaint.setStrokeWidth(dpF(context, 0.85f));

            Typeface serifBold = Typeface.create(Typeface.SERIF, Typeface.BOLD);
            glyphBleedPaint.setTextAlign(Paint.Align.RIGHT);
            glyphBleedPaint.setTypeface(serifBold);

            glyphPaint.setTextAlign(Paint.Align.RIGHT);
            glyphPaint.setTypeface(serifBold);

            veinBleedPaint.setStyle(Paint.Style.STROKE);
            veinBleedPaint.setStrokeCap(Paint.Cap.ROUND);
            veinBleedPaint.setStrokeWidth(dpF(context, 2.4f));

            veinCorePaint.setStyle(Paint.Style.STROKE);
            veinCorePaint.setStrokeCap(Paint.Cap.ROUND);
            veinCorePaint.setStrokeWidth(dpF(context, 0.9f));
        }

        void setBloodLevel(float level) {
            float clamped = Math.max(0f, Math.min(1f, level));
            if (Math.abs(clamped - bloodLevel) > 0.01f) {
                bloodLevel = clamped;
                invalidateSelf();
            }
        }

        void setScrollTension(float tension) {
            float clamped = Math.max(0f, Math.min(1f, tension));
            if (Math.abs(clamped - scrollTension) > 0.01f) {
                scrollTension = clamped;
                invalidateSelf();
            }
        }

        @Override
        public void draw(Canvas canvas) {
            Rect bounds = getBounds();
            if (bounds.isEmpty()) return;
            int wInt = bounds.width();
            int hInt = bounds.height();
            float w = wInt;
            float h = hInt;
            float intensity = ZwdBloodTheme.intensity(context);
            float factor = intensity * (0.50f + 0.50f * bloodLevel);

            if (wInt != lastW || hInt != lastH
                    || Math.abs(bloodLevel - lastBloodLevel) > 0.01f
                    || Math.abs(intensity - lastIntensity) > 0.01f) {
                lastW = wInt;
                lastH = hInt;
                lastBloodLevel = bloodLevel;
                lastIntensity = intensity;

                float moonR = Math.max(1f, Math.max(w * 0.65f, h * 0.50f));
                int mA1 = Math.min(125, Math.round(62 * factor));
                int mA2 = Math.min(60, Math.round(28 * factor));
                moonGlowPaint.setShader(new RadialGradient(
                        bounds.left + w * 0.24f, bounds.top + h * 0.22f, moonR,
                        new int[]{withAlpha(0x64090E, mA1), withAlpha(0x280407, mA2), 0x00000000},
                        new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));

                float vigR = Math.max(1f, (float) Math.hypot(w * 0.54f, h * 0.54f));
                int vEdge = Math.min(220, Math.round(115 + 75 * factor));
                vignettePaint.setShader(new RadialGradient(
                        bounds.exactCenterX(), bounds.exactCenterY(), vigR,
                        new int[]{0x00000000, withAlpha(0x160204, Math.round(vEdge * 0.45f)), withAlpha(0x040102, vEdge)},
                        new float[]{0.35f, 0.72f, 1f}, Shader.TileMode.CLAMP));
            }

            canvas.drawRect(bounds, bgPaint);
            canvas.drawRect(bounds, moonGlowPaint);
            canvas.drawRect(bounds, grainPaint);
            canvas.drawRect(bounds, vignettePaint);

            // Asymmetric crimson dry-brush slash across abyssal background
            float sx0 = bounds.left - w * 0.06f;
            float sy0 = bounds.top + h * 0.68f;
            float sx1 = bounds.right + w * 0.04f;
            float sy1 = bounds.top + h * 0.30f;
            slashBleedPaint.setColor(withAlpha(bloodDried, Math.min(95, Math.round(35 + 48 * factor))));
            slashCorePaint.setColor(withAlpha(bloodFresh, Math.min(90, Math.round(28 + 42 * factor))));
            workPath.reset();
            workPath.moveTo(sx0, sy0);
            workPath.quadTo(bounds.left + w * 0.46f, bounds.top + h * 0.53f, sx1, sy1);
            canvas.drawPath(workPath, slashBleedPaint);
            canvas.drawPath(workPath, slashCorePaint);

            splatterPaint.setColor(withAlpha(bloodFresh, Math.min(100, Math.round(36 + 52 * factor))));
            ZwdInkEngine.drawBallisticSplatter(canvas, bounds.right - dpF(context, 16f), bounds.top + h * 0.31f,
                    2.6f, 0.75f, dpF(context, 5f), dpF(context, 38f), 11, 0x314L, splatterPaint, workPath);

            // Swaying full-height crimson-black puppet threads
            int threadA = Math.min(110, Math.round(38 + 48 * factor));
            threadPaint.setColor(withAlpha(threadColor, threadA));
            float sway = (scrollTension - 0.5f) * dpF(context, 9f);
            float[] anchors = {0.11f, 0.29f, 0.61f, 0.84f, 0.94f};
            for (int i = 0; i < anchors.length; i++) {
                float tx = bounds.left + w * anchors[i];
                float bend = dpF(context, (i % 2 == 0 ? 14f : -16f)) + sway * (i % 2 == 0 ? 1f : -0.7f);
                threadPath.reset();
                threadPath.moveTo(tx, bounds.top);
                threadPath.quadTo(tx + bend, bounds.top + h * 0.48f,
                        tx + ZwdInkEngine.hash(0x41L, i) * dpF(context, 18f), bounds.bottom);
                canvas.drawPath(threadPath, threadPaint);
            }

            if (factor > 0.35f) {
                veinBleedPaint.setColor(withAlpha(bloodDried, Math.min(85, Math.round(48 * factor))));
                veinCorePaint.setColor(withAlpha(bloodFresh, Math.min(105, Math.round(62 * factor))));
                ZwdInkEngine.drawBranchingCrack(canvas, bounds.left, bounds.bottom * 0.78f,
                        -0.38f, dpF(context, 56f), 2, 0x511L, veinBleedPaint, veinCorePaint, null, workPath);
            }

            if (!watermarkGlyph.isEmpty()) {
                float textSize = Math.min(w, h) * 0.62f;
                glyphBleedPaint.setTextSize(textSize);
                glyphPaint.setTextSize(textSize);
                glyphBleedPaint.setColor(withAlpha(bloodFresh, Math.min(48, Math.round(16 + 24 * factor))));
                glyphPaint.setColor(withAlpha(context.getColor(R.color.text_main), 14));
                canvas.save();
                float gx = bounds.right + w * 0.06f;
                float gy = bounds.bottom - h * 0.04f - scrollTension * dpF(context, 16f);
                canvas.rotate(-14f, gx, gy);
                canvas.drawText(watermarkGlyph, gx - dpF(context, 3f), gy - dpF(context, 2f), glyphBleedPaint);
                canvas.drawText(watermarkGlyph, gx, gy, glyphPaint);
                canvas.restore();
            }
        }

        @Override public void setAlpha(int alpha) { bgPaint.setAlpha(alpha); invalidateSelf(); }
        @Override public void setColorFilter(ColorFilter filter) { bgPaint.setColorFilter(filter); invalidateSelf(); }
        @Override @SuppressWarnings("deprecation") public int getOpacity() { return PixelFormat.OPAQUE; }
    }

    static final class TornFolioDrawable extends Drawable {
        enum Style {
            BLOOD_CLOTH,
            FUNERAL_SLIP,
            CHARRED_PLAQUE,
            DOSSIER_SHEET,
            HOLLOW_CHALK
        }

        private final Context context;
        private final Style style;
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint grainPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint bloodTexturePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint washPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint charPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint smearPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint glyphPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint seepPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint crackBleedPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint crackCorePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint crackHiPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint holePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint stitchPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint dripPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint dripGlintPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint cordPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint knotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        private final Path bodyPath = new Path();
        private final Path workPath = new Path();
        private final Path threadPath = new Path();

        private final int bleedColor;
        private final int driedColor;
        private final int freshColor;
        private final int threadColor;
        private final int brokenThreadColor;

        private long seed = 0x5A771001L;
        private float shadowX;
        private float shadowY;
        private float strokeWidthPx;
        private String watermarkGlyph = "";
        private int leftSmearColor;
        private float bloodSeepLevel;
        private float crackLevel;
        private boolean stitches;
        private boolean drips;
        private boolean sideBite;
        private boolean hangingCord;
        private boolean hangingIntact = true;
        private boolean misregistered;
        private Rect explicitPadding;

        private float lastL = Float.NaN, lastT = Float.NaN, lastR = Float.NaN, lastB = Float.NaN;
        private long lastSeed;
        private boolean lastSideBite;

        TornFolioDrawable(Context context, Style style, int fillColor, int strokeColor) {
            this.context = context;
            this.style = style;
            this.bleedColor = context.getColor(R.color.blood_bleed);
            this.driedColor = context.getColor(R.color.blood_dried);
            this.freshColor = context.getColor(R.color.blood_fresh);
            this.threadColor = context.getColor(R.color.blood_thread);
            this.brokenThreadColor = context.getColor(R.color.blood_thread_broken);

            boolean hollow = style == Style.HOLLOW_CHALK;
            this.shadowX = hollow ? 0f : dpF(context, 4.5f);
            this.shadowY = hollow ? 0f : dpF(context, 6f);
            this.strokeWidthPx = dpF(context, style == Style.BLOOD_CLOTH ? 1.8f : 1.45f);

            fillPaint.setStyle(Paint.Style.FILL);
            fillPaint.setColor(hollow ? withAlpha(fillColor, 95) : fillColor);

            grainPaint.setStyle(Paint.Style.FILL);
            grainPaint.setShader(ZwdInkEngine.paperGrainShader());
            grainPaint.setAlpha(style == Style.FUNERAL_SLIP ? 190 : 145);

            bloodTexturePaint.setStyle(Paint.Style.FILL);
            bloodTexturePaint.setShader(ZwdInkEngine.bloodGranuleShader());
            bloodTexturePaint.setAlpha(155);

            strokePaint.setStyle(Paint.Style.STROKE);
            strokePaint.setStrokeCap(Paint.Cap.ROUND);
            strokePaint.setStrokeJoin(Paint.Join.ROUND);
            strokePaint.setColor(strokeColor);

            shadowPaint.setStyle(Paint.Style.FILL);
            shadowPaint.setColor(hollow ? Color.TRANSPARENT : context.getColor(R.color.ink_hard));

            washPaint.setStyle(Paint.Style.FILL);
            charPaint.setStyle(Paint.Style.STROKE);

            smearPaint.setStyle(Paint.Style.FILL);

            glyphPaint.setTextAlign(Paint.Align.RIGHT);
            glyphPaint.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD));
            glyphPaint.setColor(withAlpha(context.getColor(R.color.text_main), 24));

            seepPaint.setStyle(Paint.Style.FILL);

            crackBleedPaint.setStyle(Paint.Style.STROKE);
            crackBleedPaint.setStrokeCap(Paint.Cap.ROUND);
            crackBleedPaint.setStrokeJoin(Paint.Join.ROUND);
            crackBleedPaint.setStrokeWidth(dpF(context, 2.8f));

            crackCorePaint.setStyle(Paint.Style.STROKE);
            crackCorePaint.setStrokeCap(Paint.Cap.ROUND);
            crackCorePaint.setStrokeJoin(Paint.Join.ROUND);
            crackCorePaint.setStrokeWidth(dpF(context, 0.95f));

            crackHiPaint.setStyle(Paint.Style.STROKE);
            crackHiPaint.setStrokeCap(Paint.Cap.ROUND);
            crackHiPaint.setStrokeWidth(dpF(context, 0.5f));
            crackHiPaint.setColor(0x2AE6DCCB);

            holePaint.setStyle(Paint.Style.FILL);
            holePaint.setColor(0xFF030102);

            stitchPaint.setStyle(Paint.Style.STROKE);
            stitchPaint.setStrokeCap(Paint.Cap.ROUND);
            stitchPaint.setStrokeWidth(dpF(context, 1.05f));
            stitchPaint.setColor(threadColor);

            dripPaint.setStyle(Paint.Style.FILL);
            dripGlintPaint.setStyle(Paint.Style.FILL);
            dripGlintPaint.setColor(0x4AE6DCCB);

            cordPaint.setStyle(Paint.Style.STROKE);
            cordPaint.setStrokeCap(Paint.Cap.ROUND);
            cordPaint.setStrokeWidth(dpF(context, 1.0f));

            knotPaint.setStyle(Paint.Style.FILL);
        }

        TornFolioDrawable seed(long seed) {
            if (this.seed != seed) {
                this.seed = seed;
                invalidateSelf();
            }
            return this;
        }

        TornFolioDrawable shadowColor(int colorRes) {
            shadowPaint.setColor(colorRes == 0 ? Color.TRANSPARENT : context.getColor(colorRes));
            invalidateSelf();
            return this;
        }

        TornFolioDrawable shadowOffset(float xDp, float yDp) {
            shadowX = dpF(context, xDp);
            shadowY = dpF(context, yDp);
            invalidateSelf();
            return this;
        }

        TornFolioDrawable misregistered(boolean enabled) {
            if (this.misregistered != enabled) {
                this.misregistered = enabled;
                invalidateSelf();
            }
            return this;
        }

        TornFolioDrawable watermark(String glyph) {
            this.watermarkGlyph = glyph == null ? "" : glyph;
            invalidateSelf();
            return this;
        }

        TornFolioDrawable watermarkColor(int colorRes, int alpha) {
            glyphPaint.setColor(withAlpha(context.getColor(colorRes), alpha));
            invalidateSelf();
            return this;
        }

        TornFolioDrawable leftSmear(int colorRes) {
            this.leftSmearColor = colorRes == 0 ? 0 : context.getColor(colorRes);
            invalidateSelf();
            return this;
        }

        TornFolioDrawable bloodSeep(float level) {
            float clamped = Math.max(0f, Math.min(1f, level));
            if (Math.abs(clamped - bloodSeepLevel) > 0.01f) {
                bloodSeepLevel = clamped;
                invalidateSelf();
            }
            return this;
        }

        TornFolioDrawable crackLevel(float level) {
            float clamped = Math.max(0f, Math.min(1f, level));
            if (Math.abs(clamped - crackLevel) > 0.01f) {
                crackLevel = clamped;
                invalidateSelf();
            }
            return this;
        }

        TornFolioDrawable stitches(boolean enabled) {
            if (this.stitches != enabled) {
                this.stitches = enabled;
                invalidateSelf();
            }
            return this;
        }

        TornFolioDrawable drips(boolean enabled) {
            if (this.drips != enabled) {
                this.drips = enabled;
                invalidateSelf();
            }
            return this;
        }

        TornFolioDrawable sideBite(boolean enabled) {
            if (this.sideBite != enabled) {
                this.sideBite = enabled;
                invalidateSelf();
            }
            return this;
        }

        TornFolioDrawable hangingCord(boolean enabled, boolean intact) {
            if (this.hangingCord != enabled || this.hangingIntact != intact) {
                this.hangingCord = enabled;
                this.hangingIntact = intact;
                invalidateSelf();
            }
            return this;
        }

        TornFolioDrawable strokeWidthDp(float widthDp) {
            this.strokeWidthPx = dpF(context, widthDp);
            invalidateSelf();
            return this;
        }

        TornFolioDrawable contentPadding(int leftDp, int topDp, int rightDp, int bottomDp) {
            explicitPadding = new Rect(dp(context, leftDp), dp(context, topDp),
                    dp(context, rightDp), dp(context, bottomDp));
            return this;
        }

        @Override
        public boolean getPadding(Rect padding) {
            if (explicitPadding != null) {
                padding.set(explicitPadding);
                return true;
            }
            return super.getPadding(padding);
        }

        @Override
        public void draw(Canvas canvas) {
            Rect bounds = getBounds();
            if (bounds.isEmpty()) return;

            float pad = dpF(context, 3f);
            float bottomReserve = drips ? dpF(context, 7f) : dpF(context, 2f);
            float l = bounds.left + pad;
            float t = bounds.top + pad;
            float r = bounds.right - shadowX - pad;
            float b = bounds.bottom - shadowY - bottomReserve;
            if (r - l < dpF(context, 18f) || b - t < dpF(context, 18f)) return;

            if (l != lastL || t != lastT || r != lastR || b != lastB
                    || seed != lastSeed || sideBite != lastSideBite) {
                lastL = l; lastT = t; lastR = r; lastB = b;
                lastSeed = seed; lastSideBite = sideBite;
                float rough = dpF(context, style == Style.FUNERAL_SLIP ? 2.6f
                        : (style == Style.BLOOD_CLOTH ? 2.8f : 2.1f));
                float deckle = style == Style.FUNERAL_SLIP ? dpF(context, 4.0f)
                        : (style == Style.BLOOD_CLOTH ? dpF(context, 2.4f) : dpF(context, 1.2f));
                ZwdInkEngine.buildTornPaperPath(l, t, r, b, seed, rough, deckle, sideBite, bodyPath);
            }

            // 1. Multi-layer deep abyssal drop shadow
            if ((shadowX != 0f || shadowY != 0f) && Color.alpha(shadowPaint.getColor()) > 0) {
                int sColor = shadowPaint.getColor();
                canvas.save();
                canvas.translate(shadowX * 1.15f, shadowY * 1.15f);
                shadowPaint.setColor(withAlpha(sColor, 95));
                canvas.drawPath(bodyPath, shadowPaint);
                canvas.restore();

                canvas.save();
                canvas.translate(shadowX * 0.72f, shadowY * 0.72f);
                shadowPaint.setColor(withAlpha(sColor, 205));
                canvas.drawPath(bodyPath, shadowPaint);
                canvas.restore();
                shadowPaint.setColor(sColor);
            }

            // 2. Bruised cyan & arterial misregister ghost contours
            if (misregistered) {
                float dx = dpF(context, 1.8f);
                float dy = dpF(context, 1.3f);
                int origC = strokePaint.getColor();
                float origW = strokePaint.getStrokeWidth();
                strokePaint.setStrokeWidth(dpF(context, 1.1f));

                canvas.save();
                canvas.translate(-dx, -dy);
                strokePaint.setColor(withAlpha(context.getColor(R.color.misreg_cyan), 140));
                canvas.drawPath(bodyPath, strokePaint);
                canvas.restore();

                canvas.save();
                canvas.translate(dx, dy);
                strokePaint.setColor(withAlpha(freshColor, 145));
                canvas.drawPath(bodyPath, strokePaint);
                canvas.restore();

                strokePaint.setColor(origC);
                strokePaint.setStrokeWidth(origW);
            }

            // 3. Body fill + procedural decaying grain
            canvas.drawPath(bodyPath, fillPaint);
            canvas.save();
            canvas.clipPath(bodyPath);
            canvas.drawRect(l - 4f, t - 4f, r + 4f, b + 6f, grainPaint);

            float w = r - l;
            float h = b - t;
            float intensity = ZwdBloodTheme.intensity(context);

            // Style-specific interior treatment
            if (style == Style.BLOOD_CLOTH) {
                washPaint.setShader(new LinearGradient(l, t, r, b,
                        new int[]{0xAA5A080C, 0x33200406, 0xAA3A0407},
                        new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
                canvas.drawRect(l, t, r, b, washPaint);
                washPaint.setShader(null);
                canvas.drawRect(l, t, r, b, bloodTexturePaint);

                // Diagonal gash + ballistic spray
                crackBleedPaint.setColor(withAlpha(driedColor, Math.round(145 * intensity)));
                crackCorePaint.setColor(withAlpha(freshColor, Math.round(190 * intensity)));
                ZwdInkEngine.drawBranchingCrack(canvas, l + w * 0.14f, b - h * 0.12f,
                        -0.55f, Math.min(w, h) * 0.85f, 2, seed ^ 0x99L,
                        crackBleedPaint, crackCorePaint, crackHiPaint, workPath);
                seepPaint.setColor(withAlpha(freshColor, Math.round(165 * intensity)));
                ZwdInkEngine.drawBallisticSplatter(canvas, r - dpF(context, 24f), t + h * 0.34f,
                        0.4f, 0.9f, dpF(context, 4f), dpF(context, 28f), 10, seed + 19, seepPaint, workPath);
            } else if (style == Style.FUNERAL_SLIP) {
                // Aged ochre corner stain + top pinhole
                seepPaint.setColor(withAlpha(0x3D2614, 75));
                ZwdInkEngine.drawOrganicBloodStain(canvas, r - dpF(context, 14f), b - dpF(context, 14f),
                        dpF(context, 22f), seed + 33, seepPaint, workPath);
                canvas.drawCircle(l + w * 0.5f, t + dpF(context, 7f), dpF(context, 2.3f), holePaint);
            } else if (style == Style.CHARRED_PLAQUE) {
                charPaint.setStrokeWidth(dpF(context, 14f));
                charPaint.setColor(0x88030102);
                canvas.drawPath(bodyPath, charPaint);
            }

            if (leftSmearColor != 0) {
                smearPaint.setColor(withAlpha(leftSmearColor, 175));
                ZwdInkEngine.buildBrushSweepPath(l + dpF(context, 1f), t + dpF(context, 4f),
                        l + dpF(context, 8f), b - dpF(context, 4f), seed + 77, dpF(context, 2.5f), workPath);
                canvas.drawPath(workPath, smearPaint);
            }

            if (!watermarkGlyph.isEmpty()) {
                float textSize = Math.min(w * 0.54f, Math.max(dpF(context, 48f), h * 0.68f));
                glyphPaint.setTextSize(textSize);
                canvas.save();
                float gx = r - dpF(context, 6f);
                float gy = b - dpF(context, 6f);
                canvas.rotate(-11f, gx, gy);
                canvas.drawText(watermarkGlyph, gx, gy, glyphPaint);
                canvas.restore();
            }

            float effSeep = bloodSeepLevel * intensity;
            if (effSeep > 0.01f) {
                canvas.drawRect(l, t, r, b, bloodTexturePaint);
                seepPaint.setColor(withAlpha(driedColor, Math.min(185, Math.round(55 + 115 * effSeep))));
                ZwdInkEngine.drawOrganicBloodStain(canvas, l + dpF(context, 12f), t + dpF(context, 10f),
                        dpF(context, 16f + 16f * effSeep), seed + 11, seepPaint, workPath);
                ZwdInkEngine.drawOrganicBloodStain(canvas, r - dpF(context, 16f), b - dpF(context, 12f),
                        dpF(context, 18f + 18f * effSeep), seed + 22, seepPaint, workPath);
                if (effSeep > 0.55f) {
                    seepPaint.setColor(withAlpha(freshColor, Math.round(130 * effSeep)));
                    ZwdInkEngine.drawBallisticSplatter(canvas, r - dpF(context, 20f), t + dpF(context, 14f),
                            2.4f, 0.85f, dpF(context, 4f), dpF(context, 24f), 8, seed + 55, seepPaint, workPath);
                }
            }

            float effCrack = crackLevel * intensity;
            if (effCrack > 0.05f) {
                crackBleedPaint.setColor(withAlpha(driedColor, Math.min(180, Math.round(110 * effCrack))));
                crackCorePaint.setColor(withAlpha(freshColor, Math.min(220, Math.round(165 * effCrack))));
                float crackLen = Math.min(w, h) * (0.24f + 0.30f * effCrack);
                ZwdInkEngine.drawBranchingCrack(canvas, r - dpF(context, 3f), t + dpF(context, 10f),
                        2.52f, crackLen, effCrack > 0.65f ? 3 : 2, seed + 301,
                        crackBleedPaint, crackCorePaint, crackHiPaint, workPath);
                if (effCrack > 0.55f) {
                    ZwdInkEngine.drawBranchingCrack(canvas, l + dpF(context, 4f), b - dpF(context, 12f),
                            -0.62f, crackLen * 0.72f, 2, seed + 302,
                            crackBleedPaint, crackCorePaint, crackHiPaint, workPath);
                }
            }

            canvas.restore();

            // 4. Variable-pressure broken dry-brush outline
            if (Color.alpha(strokePaint.getColor()) > 0) {
                ZwdInkEngine.drawBrokenInkOutline(canvas, bodyPath, seed + 901, strokePaint, strokeWidthPx);
            }

            // 5. Crooked suture stitches pinning torn margin
            if (stitches) {
                stitchPaint.setColor(withAlpha(threadColor, Math.min(230, Math.round(145 + 85 * intensity))));
                ZwdInkEngine.drawSutureStitches(canvas,
                        r - dpF(context, 6f), t + h * 0.24f,
                        r - dpF(context, 5f), t + h * 0.56f,
                        3, dpF(context, 9f), seed + 404, holePaint, stitchPaint);
            }

            // 6. Gravity blood drips oozing from bottom torn edge
            if (drips && intensity > 0.15f) {
                dripPaint.setColor(withAlpha(freshColor, Math.round(205 * intensity)));
                ZwdInkEngine.drawGravityDrips(canvas,
                        l + w * 0.18f, r - w * 0.18f, b + dpF(context, 1.5f),
                        3, dpF(context, 9f), seed + 505, 1f, dripPaint, dripGlintPaint, workPath);
            }

            // 7. Hanging frayed puppet cord
            if (hangingCord) {
                float cx = l + w * 0.5f;
                float topEdge = bounds.top;
                float holeY = t + dpF(context, 7f);
                if (hangingIntact) {
                    cordPaint.setColor(withAlpha(threadColor, Math.round(215 * (0.45f + 0.55f * intensity))));
                    knotPaint.setColor(withAlpha(freshColor, Math.round(225 * (0.45f + 0.55f * intensity))));
                    threadPath.reset();
                    threadPath.moveTo(cx - dpF(context, 3f), topEdge);
                    threadPath.quadTo(cx + dpF(context, 3f), (topEdge + holeY) * 0.5f, cx, holeY);
                    canvas.drawPath(threadPath, cordPaint);
                    canvas.drawCircle(cx, holeY, dpF(context, 2.0f), knotPaint);
                } else {
                    cordPaint.setColor(brokenThreadColor);
                    canvas.drawLine(cx - dpF(context, 2f), topEdge, cx + dpF(context, 1f), t + dpF(context, 4f), cordPaint);
                    canvas.drawLine(cx + dpF(context, 2f), topEdge, cx - dpF(context, 1.5f), t + dpF(context, 3f), cordPaint);
                }
            }
        }

        @Override public void setAlpha(int alpha) { fillPaint.setAlpha(alpha); invalidateSelf(); }
        @Override public void setColorFilter(ColorFilter filter) { fillPaint.setColorFilter(filter); invalidateSelf(); }
        @Override @SuppressWarnings("deprecation") public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    static final class BrushButtonDrawable extends Drawable {
        enum Variant {
            PRIMARY,
            SECONDARY,
            GHOST,
            DANGER
        }

        private final Context context;
        private final Variant variant;
        private final long seed;
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint grainPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint splatterPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint holePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint stitchPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint bleedPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path bodyPath = new Path();
        private final Path workPath = new Path();

        BrushButtonDrawable(Context context, Variant variant, int fill, int stroke, long seed) {
            this.context = context;
            this.variant = variant;
            this.seed = seed;

            fillPaint.setStyle(Paint.Style.FILL);
            fillPaint.setColor(fill);

            grainPaint.setStyle(Paint.Style.FILL);
            grainPaint.setShader(ZwdInkEngine.paperGrainShader());
            grainPaint.setAlpha(140);

            strokePaint.setStyle(Paint.Style.STROKE);
            strokePaint.setStrokeCap(Paint.Cap.ROUND);
            strokePaint.setColor(stroke);

            splatterPaint.setStyle(Paint.Style.FILL);
            splatterPaint.setColor(context.getColor(R.color.blood_fresh));

            holePaint.setStyle(Paint.Style.FILL);
            holePaint.setColor(0xFF030102);

            stitchPaint.setStyle(Paint.Style.STROKE);
            stitchPaint.setStrokeCap(Paint.Cap.ROUND);
            stitchPaint.setStrokeWidth(dpF(context, 1.0f));
            stitchPaint.setColor(context.getColor(R.color.blood_thread));

            bleedPaint.setStyle(Paint.Style.STROKE);
            bleedPaint.setStrokeCap(Paint.Cap.ROUND);
            bleedPaint.setStrokeWidth(dpF(context, 3.6f));
            bleedPaint.setColor(context.getColor(R.color.blood_bleed));
        }

        @Override
        public void draw(Canvas canvas) {
            Rect bounds = getBounds();
            if (bounds.isEmpty()) return;
            float pad = dpF(context, 2.5f);
            float l = bounds.left + pad;
            float t = bounds.top + pad;
            float r = bounds.right - pad;
            float b = bounds.bottom - pad;
            if (r - l < dpF(context, 14f) || b - t < dpF(context, 12f)) return;

            if (variant == Variant.GHOST) {
                float y = b - dpF(context, 3f);
                workPath.reset();
                workPath.moveTo(l + dpF(context, 8f), y + dpF(context, 0.8f));
                workPath.quadTo((l + r) * 0.5f, y - dpF(context, 1.4f), r - dpF(context, 6f), y + dpF(context, 0.5f));
                strokePaint.setStrokeWidth(dpF(context, 1.4f));
                ZwdInkEngine.drawBrokenInkOutline(canvas, workPath, seed, strokePaint, dpF(context, 1.4f));
                return;
            }

            if (variant == Variant.PRIMARY) {
                ZwdInkEngine.buildBrushSweepPath(l, t, r, b, seed, dpF(context, 6f), bodyPath);
                // Deep dark halo behind wet crimson stroke
                canvas.save();
                canvas.translate(dpF(context, 2.5f), dpF(context, 3.5f));
                int origF = fillPaint.getColor();
                fillPaint.setColor(0xC8030102);
                canvas.drawPath(bodyPath, fillPaint);
                fillPaint.setColor(origF);
                canvas.restore();

                canvas.drawPath(bodyPath, fillPaint);
                canvas.save();
                canvas.clipPath(bodyPath);
                canvas.drawRect(l, t, r, b, grainPaint);
                canvas.restore();

                if (Color.alpha(strokePaint.getColor()) > 0) {
                    ZwdInkEngine.drawBrokenInkOutline(canvas, bodyPath, seed + 13, strokePaint, dpF(context, 1.3f));
                }
                if (ZwdBloodTheme.isRich(context)) {
                    splatterPaint.setAlpha(185);
                    ZwdInkEngine.drawBallisticSplatter(canvas, r - dpF(context, 10f), (t + b) * 0.5f,
                            0.15f, 0.85f, dpF(context, 3f), dpF(context, 14f), 6, seed + 29, splatterPaint, workPath);
                }
                return;
            }

            // SECONDARY or DANGER: Torn charred/arterial slip
            ZwdInkEngine.buildTornPaperPath(l, t, r, b, seed, dpF(context, 2.0f), dpF(context, 1.6f), false, bodyPath);
            if (variant == Variant.DANGER) {
                bleedPaint.setAlpha(Math.round(135 * ZwdBloodTheme.intensity(context)));
                canvas.drawPath(bodyPath, bleedPaint);
            }
            if (Color.alpha(fillPaint.getColor()) > 0) {
                canvas.drawPath(bodyPath, fillPaint);
                canvas.save();
                canvas.clipPath(bodyPath);
                canvas.drawRect(l, t, r, b, grainPaint);
                canvas.restore();
            }
            if (Color.alpha(strokePaint.getColor()) > 0) {
                ZwdInkEngine.drawBrokenInkOutline(canvas, bodyPath, seed + 41, strokePaint, dpF(context, 1.3f));
            }
            // Crooked suture stitches pinning left margin on secondary slips
            float midY = (t + b) * 0.5f;
            ZwdInkEngine.drawSutureStitches(canvas,
                    l + dpF(context, 6f), midY - dpF(context, 7f),
                    l + dpF(context, 6f), midY + dpF(context, 7f),
                    2, dpF(context, 5.5f), seed + 61, holePaint, stitchPaint);
        }

        @Override public void setAlpha(int alpha) { fillPaint.setAlpha(alpha); invalidateSelf(); }
        @Override public void setColorFilter(ColorFilter filter) { fillPaint.setColorFilter(filter); invalidateSelf(); }
        @Override @SuppressWarnings("deprecation") public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    private static final class SealChipDrawable extends Drawable {
        private final Context context;
        private final boolean active;
        private final long seed;
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint bleedPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint grainPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();

        SealChipDrawable(Context context, int fill, int stroke, boolean active, long seed) {
            this.context = context;
            this.active = active;
            this.seed = seed;

            fillPaint.setStyle(Paint.Style.FILL);
            fillPaint.setColor(fill);

            strokePaint.setStyle(Paint.Style.STROKE);
            strokePaint.setStrokeCap(Paint.Cap.ROUND);
            strokePaint.setColor(stroke);

            bleedPaint.setStyle(Paint.Style.STROKE);
            bleedPaint.setStrokeCap(Paint.Cap.ROUND);
            bleedPaint.setStrokeWidth(dpF(context, 3.2f));
            bleedPaint.setColor(context.getColor(R.color.blood_bleed));

            grainPaint.setStyle(Paint.Style.FILL);
            grainPaint.setShader(ZwdInkEngine.paperGrainShader());
            grainPaint.setAlpha(120);
        }

        @Override
        public void draw(Canvas canvas) {
            Rect bounds = getBounds();
            if (bounds.isEmpty()) return;
            float pad = dpF(context, 1.8f);
            float l = bounds.left + pad;
            float t = bounds.top + pad;
            float r = bounds.right - pad;
            float b = bounds.bottom - pad;
            if (r - l < 8f || b - t < 8f) return;

            ZwdInkEngine.buildTornPaperPath(l, t, r, b, seed, dpF(context, 1.3f), dpF(context, 0.8f), false, path);
            if (active) {
                bleedPaint.setAlpha(Math.round(125 * ZwdBloodTheme.intensity(context)));
                canvas.drawPath(path, bleedPaint);
            }
            if (Color.alpha(fillPaint.getColor()) > 0) {
                canvas.drawPath(path, fillPaint);
                canvas.save();
                canvas.clipPath(path);
                canvas.drawRect(l, t, r, b, grainPaint);
                canvas.restore();
            }
            if (Color.alpha(strokePaint.getColor()) > 0) {
                ZwdInkEngine.drawBrokenInkOutline(canvas, path, seed + 17, strokePaint, dpF(context, 1.15f));
            }
        }

        @Override public void setAlpha(int alpha) { fillPaint.setAlpha(alpha); invalidateSelf(); }
        @Override public void setColorFilter(ColorFilter filter) { fillPaint.setColorFilter(filter); invalidateSelf(); }
        @Override @SuppressWarnings("deprecation") public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    private static final class InkTroughDrawable extends Drawable {
        private final Context context;
        private final boolean focused;
        private final long seed;
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint cyanPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint bleedPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path linePath = new Path();
        private final Path fillPath = new Path();

        InkTroughDrawable(Context context, boolean focused, long seed) {
            this.context = context;
            this.focused = focused;
            this.seed = seed;

            fillPaint.setStyle(Paint.Style.FILL);
            fillPaint.setColor(withAlpha(context.getColor(R.color.field), 220));

            strokePaint.setStyle(Paint.Style.STROKE);
            strokePaint.setStrokeCap(Paint.Cap.ROUND);
            strokePaint.setColor(context.getColor(focused ? R.color.blood_fresh : R.color.outline));

            cyanPaint.setStyle(Paint.Style.STROKE);
            cyanPaint.setStrokeCap(Paint.Cap.ROUND);
            cyanPaint.setStrokeWidth(dpF(context, 1.0f));
            cyanPaint.setColor(withAlpha(context.getColor(R.color.misreg_cyan), 145));

            bleedPaint.setStyle(Paint.Style.STROKE);
            bleedPaint.setStrokeCap(Paint.Cap.ROUND);
            bleedPaint.setStrokeWidth(dpF(context, 4.5f));
            bleedPaint.setColor(context.getColor(R.color.blood_bleed));
        }

        @Override
        public void draw(Canvas canvas) {
            Rect bounds = getBounds();
            if (bounds.isEmpty()) return;
            float l = bounds.left + dpF(context, 1f);
            float t = bounds.top + dpF(context, 1f);
            float r = bounds.right - dpF(context, 1f);
            float b = bounds.bottom - dpF(context, 2f);
            if (r - l < 12f || b - t < 12f) return;

            // Sunken dark ink trough (open top/sides, ragged bottom calligraphy stroke)
            ZwdInkEngine.buildTornPaperPath(l, t, r, b, seed, dpF(context, 1.1f), 0f, false, fillPath);
            canvas.drawPath(fillPath, fillPaint);

            float yBase = b - dpF(context, 1f);
            linePath.reset();
            int segs = 12;
            for (int i = 0; i <= segs; i++) {
                float u = i / (float) segs;
                float x = l + (r - l) * u;
                float y = yBase + ZwdInkEngine.fbm1D(u * 8f, seed + 5) * dpF(context, 1.6f);
                if (i == 0) linePath.moveTo(x, y);
                else linePath.lineTo(x, y);
            }

            if (focused) {
                bleedPaint.setAlpha(Math.round(135 * ZwdBloodTheme.intensity(context)));
                canvas.drawPath(linePath, bleedPaint);

                canvas.save();
                canvas.translate(0f, dpF(context, 2.0f));
                canvas.drawPath(linePath, cyanPaint);
                canvas.restore();
            }

            ZwdInkEngine.drawBrokenInkOutline(canvas, linePath, seed + 19, strokePaint,
                    dpF(context, focused ? 2.1f : 1.3f));

            // Small ragged vertical ink tick marks at lower corners (open frame feel)
            float tick = dpF(context, 7f);
            strokePaint.setStrokeWidth(dpF(context, focused ? 1.6f : 1.0f));
            canvas.drawLine(l + dpF(context, 1.5f), b - tick, l + dpF(context, 0.5f), b, strokePaint);
            canvas.drawLine(r - dpF(context, 1.5f), b - tick, r - dpF(context, 0.5f), b, strokePaint);
        }

        @Override public void setAlpha(int alpha) { fillPaint.setAlpha(alpha); invalidateSelf(); }
        @Override public void setColorFilter(ColorFilter filter) { fillPaint.setColorFilter(filter); invalidateSelf(); }
        @Override @SuppressWarnings("deprecation") public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    private static final class WoundIconFrameDrawable extends Drawable {
        private final Context context;
        private final int state;
        private final long seed;
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint bleedPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint threadPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint knotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();

        WoundIconFrameDrawable(Context context, int state, long seed) {
            this.context = context;
            this.state = state;
            this.seed = seed;

            fillPaint.setStyle(Paint.Style.FILL);
            fillPaint.setColor(context.getColor(R.color.field));

            strokePaint.setStyle(Paint.Style.STROKE);
            strokePaint.setStrokeCap(Paint.Cap.ROUND);
            strokePaint.setColor(context.getColor(state == ICON_BOUND ? R.color.blood_fresh
                    : (state == ICON_SEVERED ? R.color.gold : R.color.outline)));

            bleedPaint.setStyle(Paint.Style.STROKE);
            bleedPaint.setStrokeCap(Paint.Cap.ROUND);
            bleedPaint.setStrokeWidth(dpF(context, 3.8f));
            bleedPaint.setColor(context.getColor(R.color.blood_bleed));

            threadPaint.setStyle(Paint.Style.STROKE);
            threadPaint.setStrokeCap(Paint.Cap.ROUND);
            threadPaint.setStrokeWidth(dpF(context, 1.0f));
            threadPaint.setColor(context.getColor(state == ICON_BOUND
                    ? R.color.blood_thread : R.color.blood_thread_broken));

            knotPaint.setStyle(Paint.Style.FILL);
            knotPaint.setColor(context.getColor(R.color.blood_fresh));
        }

        @Override
        public void draw(Canvas canvas) {
            Rect bounds = getBounds();
            if (bounds.isEmpty()) return;
            float pad = dpF(context, 1.8f);
            float l = bounds.left + pad;
            float t = bounds.top + pad;
            float r = bounds.right - pad;
            float b = bounds.bottom - pad;
            if (r - l < 12f || b - t < 12f) return;

            ZwdInkEngine.buildShatteredAperturePath(l, t, r, b, seed, dpF(context, 2.4f), path);
            if (state == ICON_BOUND) {
                bleedPaint.setAlpha(Math.round(125 * ZwdBloodTheme.intensity(context)));
                canvas.drawPath(path, bleedPaint);
            }
            canvas.drawPath(path, fillPaint);
            ZwdInkEngine.drawBrokenInkOutline(canvas, path, seed + 7, strokePaint, dpF(context, 1.3f));

            if (state == ICON_BOUND) {
                canvas.drawLine(l - dpF(context, 1f), t + dpF(context, 8f),
                        l + dpF(context, 9f), t - dpF(context, 1f), threadPaint);
                canvas.drawLine(r - dpF(context, 9f), b + dpF(context, 1f),
                        r + dpF(context, 1f), b - dpF(context, 8f), threadPaint);
                canvas.drawCircle(l + dpF(context, 8f), t + dpF(context, 1f), dpF(context, 1.5f), knotPaint);
                canvas.drawCircle(r - dpF(context, 8f), b - dpF(context, 1f), dpF(context, 1.5f), knotPaint);
            } else if (state == ICON_SEVERED) {
                canvas.drawLine(l + dpF(context, 3f), t - dpF(context, 1.5f),
                        l + dpF(context, 6f), t + dpF(context, 4f), threadPaint);
                canvas.drawLine(r - dpF(context, 6f), t - dpF(context, 1.5f),
                        r - dpF(context, 3f), t + dpF(context, 4f), threadPaint);
            }
        }

        @Override public void setAlpha(int alpha) { fillPaint.setAlpha(alpha); invalidateSelf(); }
        @Override public void setColorFilter(ColorFilter filter) { fillPaint.setColorFilter(filter); invalidateSelf(); }
        @Override @SuppressWarnings("deprecation") public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    static final class TornDockDrawable extends Drawable {
        private final Context context;
        private final boolean topBar;
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint grainPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint bleedEdgePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint edgePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint cyanPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint dripPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint dripGlintPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path fillPath = new Path();
        private final Path tornEdgePath = new Path();
        private final Path workPath = new Path();
        private boolean dirtyBleeding;
        private float pulsePhase;

        TornDockDrawable(Context context, boolean topBar) {
            this.context = context;
            this.topBar = topBar;

            fillPaint.setStyle(Paint.Style.FILL);
            fillPaint.setColor(0xFF090608);

            grainPaint.setStyle(Paint.Style.FILL);
            grainPaint.setShader(ZwdInkEngine.paperGrainShader());
            grainPaint.setAlpha(155);

            bleedEdgePaint.setStyle(Paint.Style.STROKE);
            bleedEdgePaint.setStrokeCap(Paint.Cap.ROUND);
            bleedEdgePaint.setStrokeJoin(Paint.Join.ROUND);

            edgePaint.setStyle(Paint.Style.STROKE);
            edgePaint.setStrokeCap(Paint.Cap.ROUND);
            edgePaint.setColor(context.getColor(R.color.accent));

            cyanPaint.setStyle(Paint.Style.STROKE);
            cyanPaint.setStrokeWidth(dpF(context, 1.0f));
            cyanPaint.setColor(withAlpha(context.getColor(R.color.misreg_cyan), 125));

            dripPaint.setStyle(Paint.Style.FILL);
            dripPaint.setColor(context.getColor(R.color.blood_fresh));

            dripGlintPaint.setStyle(Paint.Style.FILL);
            dripGlintPaint.setColor(0x4CE6DCCB);
        }

        void setDirtyBleeding(boolean dirty) {
            if (this.dirtyBleeding != dirty) {
                this.dirtyBleeding = dirty;
                if (!dirty) this.pulsePhase = 0f;
                invalidateSelf();
            }
        }

        void setPulsePhase(float phase) {
            this.pulsePhase = phase;
            if (dirtyBleeding) invalidateSelf();
        }

        private float cardiacThump(float phase) {
            if (phase < 0.16f) return (float) Math.sin((phase / 0.16f) * Math.PI);
            if (phase >= 0.24f && phase < 0.42f) return 0.78f * (float) Math.sin(((phase - 0.24f) / 0.18f) * Math.PI);
            return 0f;
        }

        @Override
        public void draw(Canvas canvas) {
            Rect bounds = getBounds();
            if (bounds.isEmpty()) return;
            float l = bounds.left;
            float t = bounds.top;
            float r = bounds.right;
            float b = bounds.bottom;
            float w = r - l;

            float baseY = topBar ? b - dpF(context, 4f) : t + dpF(context, 5f);
            float amp = dpF(context, 4.2f);
            long seed = topBar ? 0x6211L : 0x6222L;
            int segs = 28;

            tornEdgePath.reset();
            fillPath.reset();
            if (topBar) {
                fillPath.moveTo(l, t);
                fillPath.lineTo(r, t);
                for (int i = segs; i >= 0; i--) {
                    float u = i / (float) segs;
                    float x = l + w * u;
                    float slope = -u * dpF(context, 5f);
                    float y = baseY + slope + ZwdInkEngine.fbm1D(u * 9f, seed) * amp;
                    fillPath.lineTo(x, y);
                }
                fillPath.close();
                for (int i = 0; i <= segs; i++) {
                    float u = i / (float) segs;
                    float x = l + w * u;
                    float slope = -u * dpF(context, 5f);
                    float y = baseY + slope + ZwdInkEngine.fbm1D(u * 9f, seed) * amp;
                    if (i == 0) tornEdgePath.moveTo(x, y);
                    else tornEdgePath.lineTo(x, y);
                }
            } else {
                for (int i = 0; i <= segs; i++) {
                    float u = i / (float) segs;
                    float x = l + w * u;
                    float slope = (u - 0.5f) * dpF(context, 4f);
                    float y = baseY + slope + ZwdInkEngine.fbm1D(u * 9.5f, seed) * amp;
                    if (i == 0) {
                        fillPath.moveTo(x, y);
                        tornEdgePath.moveTo(x, y);
                    } else {
                        fillPath.lineTo(x, y);
                        tornEdgePath.lineTo(x, y);
                    }
                }
                fillPath.lineTo(r, b);
                fillPath.lineTo(l, b);
                fillPath.close();
            }

            canvas.drawPath(fillPath, fillPaint);
            canvas.save();
            canvas.clipPath(fillPath);
            canvas.drawRect(l, t, r, b, grainPaint);
            canvas.restore();

            float intensity = ZwdBloodTheme.intensity(context);
            float thump = dirtyBleeding ? cardiacThump(pulsePhase) : 0f;
            float bleedW = dpF(context, dirtyBleeding ? (6.0f + 4.5f * thump) : 4.2f);
            int bleedAlpha = Math.min(210, Math.round(115 * (dirtyBleeding ? (0.85f + 0.85f * thump) : 0.6f) * intensity));
            bleedEdgePaint.setStrokeWidth(bleedW);
            bleedEdgePaint.setColor(withAlpha(context.getColor(R.color.blood_dried), bleedAlpha));

            canvas.drawPath(tornEdgePath, bleedEdgePaint);

            canvas.save();
            canvas.translate(0f, topBar ? -dpF(context, 1.8f) : dpF(context, 1.8f));
            canvas.drawPath(tornEdgePath, cyanPaint);
            canvas.restore();

            ZwdInkEngine.drawBrokenInkOutline(canvas, tornEdgePath, seed + 5, edgePaint, dpF(context, 1.8f));

            if (dirtyBleeding && intensity > 0.2f) {
                dripPaint.setAlpha(Math.round((165 + 75 * thump) * intensity));
                ZwdInkEngine.drawGravityDrips(canvas, l + w * 0.14f, r - w * 0.14f,
                        baseY + dpF(context, 2f), 4, dpF(context, 8f + 5f * thump),
                        seed + 91, 1f, dripPaint, dripGlintPaint, workPath);
            }
        }

        @Override public void setAlpha(int alpha) { fillPaint.setAlpha(alpha); invalidateSelf(); }
        @Override public void setColorFilter(ColorFilter filter) { fillPaint.setColorFilter(filter); invalidateSelf(); }
        @Override @SuppressWarnings("deprecation") public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    private static final class OmenBannerDrawable extends Drawable {
        private final Context context;
        private final boolean danger;
        private final long seed;
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint grainPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint bleedPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint clawPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint splatterPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path body = new Path();
        private final Path work = new Path();

        OmenBannerDrawable(Context context, boolean danger, long seed) {
            this.context = context;
            this.danger = danger;
            this.seed = seed;

            fillPaint.setStyle(Paint.Style.FILL);
            fillPaint.setColor(context.getColor(danger ? R.color.danger_soft : R.color.warning_bg));

            grainPaint.setStyle(Paint.Style.FILL);
            grainPaint.setShader(ZwdInkEngine.paperGrainShader());
            grainPaint.setAlpha(155);

            bleedPaint.setStyle(Paint.Style.STROKE);
            bleedPaint.setStrokeCap(Paint.Cap.ROUND);
            bleedPaint.setStrokeWidth(dpF(context, 4.5f));
            bleedPaint.setColor(context.getColor(R.color.blood_bleed));

            clawPaint.setStyle(Paint.Style.STROKE);
            clawPaint.setStrokeCap(Paint.Cap.ROUND);
            clawPaint.setColor(context.getColor(danger ? R.color.blood_fresh : R.color.gold));

            strokePaint.setStyle(Paint.Style.STROKE);
            strokePaint.setStrokeCap(Paint.Cap.ROUND);
            strokePaint.setColor(context.getColor(danger ? R.color.blood_fresh : R.color.gold));

            splatterPaint.setStyle(Paint.Style.FILL);
            splatterPaint.setColor(context.getColor(danger ? R.color.blood_fresh : R.color.gold));
        }

        @Override
        public void draw(Canvas canvas) {
            Rect bounds = getBounds();
            if (bounds.isEmpty()) return;
            float pad = dpF(context, 2f);
            float l = bounds.left + pad;
            float t = bounds.top + pad;
            float r = bounds.right - pad;
            float b = bounds.bottom - pad;
            if (r - l < 18f || b - t < 12f) return;

            ZwdInkEngine.buildTornPaperPath(l, t, r, b, seed, dpF(context, 2.0f), dpF(context, 1.5f), true, body);
            if (danger) {
                bleedPaint.setAlpha(Math.round(130 * ZwdBloodTheme.intensity(context)));
                canvas.drawPath(body, bleedPaint);
            }
            canvas.drawPath(body, fillPaint);

            canvas.save();
            canvas.clipPath(body);
            canvas.drawRect(l, t, r, b, grainPaint);

            // 3 ragged crimson claw-slashes on left
            for (int i = 0; i < 3; i++) {
                float sx = l + dpF(context, 4f + i * 5.2f);
                clawPaint.setStrokeWidth(dpF(context, i == 1 ? 2.4f : 1.5f));
                work.reset();
                work.moveTo(sx + dpF(context, 5f), t - dpF(context, 2f));
                work.quadTo(sx + dpF(context, 1.5f), (t + b) * 0.5f, sx - dpF(context, 2f), b + dpF(context, 2f));
                canvas.drawPath(work, clawPaint);
            }
            if (danger) {
                splatterPaint.setAlpha(165);
                ZwdInkEngine.drawBallisticSplatter(canvas, r - dpF(context, 14f), t + (b - t) * 0.35f,
                        2.5f, 0.9f, dpF(context, 3f), dpF(context, 18f), 6, seed + 12, splatterPaint, work);
            }
            canvas.restore();

            ZwdInkEngine.drawBrokenInkOutline(canvas, body, seed + 3, strokePaint, dpF(context, 1.3f));
        }

        @Override public void setAlpha(int alpha) { fillPaint.setAlpha(alpha); invalidateSelf(); }
        @Override public void setColorFilter(ColorFilter filter) { fillPaint.setColorFilter(filter); invalidateSelf(); }
        @Override @SuppressWarnings("deprecation") public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    private static final class ScarDividerView extends View {
        private final long seed;
        private final Paint bleedPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint scarPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint holePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint stitchPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path scarPath = new Path();

        ScarDividerView(Context context, long seed) {
            super(context);
            this.seed = seed;
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);

            bleedPaint.setStyle(Paint.Style.STROKE);
            bleedPaint.setStrokeCap(Paint.Cap.ROUND);
            bleedPaint.setStrokeWidth(dpF(context, 4.2f));
            bleedPaint.setColor(withAlpha(context.getColor(R.color.blood_dried),
                    Math.round(135 * ZwdBloodTheme.intensity(context))));

            scarPaint.setStyle(Paint.Style.STROKE);
            scarPaint.setStrokeCap(Paint.Cap.ROUND);

            holePaint.setStyle(Paint.Style.FILL);
            holePaint.setColor(0xFF030102);

            stitchPaint.setStyle(Paint.Style.STROKE);
            stitchPaint.setStrokeCap(Paint.Cap.ROUND);
            stitchPaint.setStrokeWidth(dpF(context, 0.95f));
            stitchPaint.setColor(context.getColor(R.color.blood_thread));
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            int h = dp(getContext(), 16);
            setMeasuredDimension(getDefaultSize(getSuggestedMinimumWidth(), widthMeasureSpec),
                    resolveSize(h, heightMeasureSpec));
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            int accent = getContext().getColor(R.color.blood_fresh);
            int outline = withAlpha(getContext().getColor(R.color.outline), 125);
            scarPaint.setShader(new LinearGradient(0f, 0f, Math.max(1f, w), 0f,
                    new int[]{accent, accent, outline, 0x00000000},
                    new float[]{0f, 0.30f, 0.84f, 1f}, Shader.TileMode.CLAMP));
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth();
            float h = getHeight();
            if (w <= 0f || h <= 0f) return;

            float endX = Math.max(dpF(getContext(), 20f), w - dpF(getContext(), 12f));
            float midY = h * 0.52f;
            int segs = 16;
            scarPath.reset();
            for (int i = 0; i <= segs; i++) {
                float u = i / (float) segs;
                float x = endX * u;
                float y = midY + (0.5f - u) * dpF(getContext(), 2.5f)
                        + ZwdInkEngine.fbm1D(u * 9f, seed) * dpF(getContext(), 2.2f);
                if (i == 0) scarPath.moveTo(x, y);
                else scarPath.lineTo(x, y);
            }

            canvas.drawPath(scarPath, bleedPaint);
            ZwdInkEngine.drawBrokenInkOutline(canvas, scarPath, seed + 17, scarPaint, dpF(getContext(), 1.5f));

            // Crooked surgical cross-stitches pinning left wound opening
            float stitchEnd = Math.min(endX * 0.45f, dpF(getContext(), 96f));
            ZwdInkEngine.drawSutureStitches(canvas, dpF(getContext(), 14f), midY + dpF(getContext(), 0.8f),
                    stitchEnd, midY - dpF(getContext(), 0.4f),
                    3, dpF(getContext(), 7.5f), seed + 44, holePaint, stitchPaint);
        }
    }
}
