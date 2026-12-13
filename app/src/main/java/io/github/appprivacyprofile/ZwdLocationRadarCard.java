package io.github.appprivacyprofile;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.animation.LinearInterpolator;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Haunted Fengshui Scrying Mirror & Blood-Thread Compass: jagged shattered mirror opening submerged
 * in pitch-black water, broken hand-scratched Bagua/compass arcs, pulsing central crimson scrying
 * eye with erratic compass needle, and parasitic blood tendrils to Google/Cell nodes.
 */
final class ZwdLocationRadarCard extends LinearLayout {
    private final ZwdDrawables.TornFolioDrawable cardPlate;
    private final ScryingMirrorViewport radar;
    private final TextView statusBadge;
    private final TextView coordReadout;

    ZwdLocationRadarCard(Context context, Runnable onOpenMapClick) {
        super(context);
        setOrientation(VERTICAL);
        cardPlate = ZwdDrawables.tornFolio(
                        context, ZwdDrawables.TornFolioDrawable.Style.CHARRED_PLAQUE,
                        R.color.charred_wood, R.color.outline)
                .seed(0x9501L)
                .watermark("遁")
                .stitches(true)
                .bloodSeep(0.28f);
        setBackground(cardPlate);
        setPadding(
                ZwdDrawables.dp(context, 16),
                ZwdDrawables.dp(context, 16),
                ZwdDrawables.dp(context, 20),
                ZwdDrawables.dp(context, 22));

        FrameLayout viewport = new FrameLayout(context);
        radar = new ScryingMirrorViewport(context);
        viewport.addView(radar, new FrameLayout.LayoutParams(
                ZwdUi.MATCH, ZwdDrawables.dp(context, 196)));

        statusBadge = ZwdUi.skewBadge(context, "待命", R.color.field, R.color.text_muted, R.color.outline);
        FrameLayout.LayoutParams badgeLp = new FrameLayout.LayoutParams(
                ZwdUi.WRAP, ZwdUi.WRAP, Gravity.TOP | Gravity.START);
        badgeLp.setMargins(ZwdDrawables.dp(context, 12), ZwdDrawables.dp(context, 12), 0, 0);
        viewport.addView(statusBadge, badgeLp);

        coordReadout = new TextView(context);
        coordReadout.setTextSize(15f);
        coordReadout.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        coordReadout.setTextColor(context.getColor(R.color.hero_text));
        coordReadout.setGravity(Gravity.CENTER_HORIZONTAL);
        coordReadout.setShadowLayer(ZwdDrawables.dpF(context, 5f), 0f, 0f, context.getColor(R.color.ink_hard));
        FrameLayout.LayoutParams coordLp = new FrameLayout.LayoutParams(
                ZwdUi.MATCH, ZwdUi.WRAP, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        coordLp.bottomMargin = ZwdDrawables.dp(context, 12);
        viewport.addView(coordReadout, coordLp);

        addView(viewport, new LayoutParams(ZwdUi.MATCH, ZwdUi.WRAP));

        Button openMap = ZwdUi.button(context, "⊕ 展开阴图 · 落点寻踪", onOpenMapClick);
        ZwdUi.stylePrimary(openMap, context);
        ZwdUi.add(this, openMap, 12);

        setCoordinates("", "");
    }

    void setCoordinates(String latRaw, String lonRaw) {
        String lat = latRaw == null ? "" : latRaw.trim();
        String lon = lonRaw == null ? "" : lonRaw.trim();
        if (lat.isEmpty() || lon.isEmpty()) {
            coordReadout.setText("尚未落点 · 点击展开阴图或手填坐标");
            coordReadout.setTextSize(12.5f);
            coordReadout.setTextColor(getContext().getColor(R.color.hero_muted));
            return;
        }
        try {
            double latVal = Double.parseDouble(lat);
            double lonVal = Double.parseDouble(lon);
            if (!Double.isFinite(latVal) || !Double.isFinite(lonVal)
                    || Math.abs(latVal) > 90 || Math.abs(lonVal) > 180) {
                throw new NumberFormatException();
            }
            String ns = latVal >= 0 ? "N" : "S";
            String ew = lonVal >= 0 ? "E" : "W";
            coordReadout.setText(String.format(java.util.Locale.US, "%.4f° %s  /  %.4f° %s",
                    Math.abs(latVal), ns, Math.abs(lonVal), ew));
            coordReadout.setTextSize(15f);
            coordReadout.setTextColor(getContext().getColor(R.color.hero_text));
        } catch (NumberFormatException ignored) {
            coordReadout.setText(lat + ", " + lon);
            coordReadout.setTextSize(13.5f);
            coordReadout.setTextColor(getContext().getColor(R.color.hero_badge));
        }
    }

    void setStatus(String label, int fillRes, int textRes, int strokeRes, boolean pulseActive) {
        statusBadge.setText(label);
        ZwdUi.styleSkewBadge(statusBadge, getContext(), fillRes, textRes, strokeRes, pulseActive);
        cardPlate.bloodSeep(pulseActive ? 0.90f : 0.25f)
                .crackLevel(pulseActive ? 0.90f : 0.22f)
                .drips(pulseActive)
                .misregistered(pulseActive);
        radar.setPulseActive(pulseActive);
    }

    void setLinkFlags(boolean syncGoogle, boolean matchCell) {
        radar.setLinkFlags(syncGoogle, matchCell);
    }

    private static final class ScryingMirrorViewport extends View {
        private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint bloodGlowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint tickPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint cardinalPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint crackBleedPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint crackCorePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint linkThreadPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint linkNodePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint needlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint slitRimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint pulseRedPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint pulseCyanPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint readoutWashPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path clipPath = new Path();
        private final Path workPath = new Path();
        private final Path threadPath = new Path();
        private final RectF arcRect = new RectF();

        private boolean pulseActive;
        private boolean syncGoogle;
        private boolean matchCell;
        private float pulsePhase;
        private ValueAnimator pulseAnim;
        private float lastW = -1f;
        private float lastH = -1f;

        ScryingMirrorViewport(Context context) {
            super(context);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);

            bgPaint.setStyle(Paint.Style.FILL);
            bgPaint.setColor(0xFF040205);

            bloodGlowPaint.setStyle(Paint.Style.FILL);

            borderPaint.setStyle(Paint.Style.STROKE);
            borderPaint.setStrokeCap(Paint.Cap.ROUND);
            borderPaint.setColor(context.getColor(R.color.outline));

            ringPaint.setStyle(Paint.Style.STROKE);
            ringPaint.setStrokeCap(Paint.Cap.ROUND);
            ringPaint.setStrokeWidth(ZwdDrawables.dpF(context, 1.15f));
            ringPaint.setColor(ZwdDrawables.withAlpha(context.getColor(R.color.hero_muted), 68));

            tickPaint.setStyle(Paint.Style.STROKE);
            tickPaint.setStrokeCap(Paint.Cap.ROUND);
            tickPaint.setStrokeWidth(ZwdDrawables.dpF(context, 1.0f));
            tickPaint.setColor(ZwdDrawables.withAlpha(context.getColor(R.color.blood_fresh), 115));

            cardinalPaint.setTextSize(ZwdDrawables.dpF(context, 10.5f));
            cardinalPaint.setTextAlign(Paint.Align.CENTER);
            cardinalPaint.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD));
            cardinalPaint.setColor(ZwdDrawables.withAlpha(context.getColor(R.color.hero_badge), 195));

            crackBleedPaint.setStyle(Paint.Style.STROKE);
            crackBleedPaint.setStrokeCap(Paint.Cap.ROUND);
            crackBleedPaint.setStrokeJoin(Paint.Join.ROUND);
            crackBleedPaint.setStrokeWidth(ZwdDrawables.dpF(context, 2.6f));
            crackBleedPaint.setColor(0x665A080C);

            crackCorePaint.setStyle(Paint.Style.STROKE);
            crackCorePaint.setStrokeCap(Paint.Cap.ROUND);
            crackCorePaint.setStrokeJoin(Paint.Join.ROUND);
            crackCorePaint.setStrokeWidth(ZwdDrawables.dpF(context, 0.95f));
            crackCorePaint.setColor(0xC8C4141A);

            linkThreadPaint.setStyle(Paint.Style.STROKE);
            linkThreadPaint.setStrokeCap(Paint.Cap.ROUND);
            linkThreadPaint.setStrokeWidth(ZwdDrawables.dpF(context, 1.1f));
            linkThreadPaint.setColor(context.getColor(R.color.blood_thread));

            linkNodePaint.setStyle(Paint.Style.FILL);
            linkNodePaint.setColor(context.getColor(R.color.blood_fresh));

            needlePaint.setStyle(Paint.Style.FILL);
            needlePaint.setColor(0xD8C4141A);

            slitRimPaint.setStyle(Paint.Style.STROKE);
            slitRimPaint.setStrokeCap(Paint.Cap.ROUND);
            slitRimPaint.setStrokeWidth(ZwdDrawables.dpF(context, 1.8f));
            slitRimPaint.setColor(context.getColor(R.color.blood_fresh));

            pulseRedPaint.setStyle(Paint.Style.STROKE);
            pulseRedPaint.setStrokeWidth(ZwdDrawables.dpF(context, 1.9f));

            pulseCyanPaint.setStyle(Paint.Style.STROKE);
            pulseCyanPaint.setStrokeWidth(ZwdDrawables.dpF(context, 1.3f));

            readoutWashPaint.setStyle(Paint.Style.FILL);
            readoutWashPaint.setColor(0xC4030103);
        }

        void setLinkFlags(boolean syncGoogle, boolean matchCell) {
            if (this.syncGoogle != syncGoogle || this.matchCell != matchCell) {
                this.syncGoogle = syncGoogle;
                this.matchCell = matchCell;
                invalidate();
            }
        }

        void setPulseActive(boolean active) {
            if (this.pulseActive == active) return;
            this.pulseActive = active;
            if (active && isAttachedToWindow() && ValueAnimator.areAnimatorsEnabled()) {
                startPulse();
            } else {
                stopPulse();
            }
            invalidate();
        }

        private void startPulse() {
            if (pulseAnim != null || !ValueAnimator.areAnimatorsEnabled()) return;
            pulseAnim = ValueAnimator.ofFloat(0f, 1f);
            pulseAnim.setDuration(2000L);
            pulseAnim.setRepeatCount(ValueAnimator.INFINITE);
            pulseAnim.setInterpolator(new LinearInterpolator());
            pulseAnim.addUpdateListener(anim -> {
                pulsePhase = (float) anim.getAnimatedValue();
                invalidate();
            });
            pulseAnim.start();
        }

        private void stopPulse() {
            if (pulseAnim != null) {
                pulseAnim.cancel();
                pulseAnim = null;
            }
            pulsePhase = 0f;
        }

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            if (pulseActive && ValueAnimator.areAnimatorsEnabled()) startPulse();
        }

        @Override
        protected void onDetachedFromWindow() {
            stopPulse();
            super.onDetachedFromWindow();
        }

        private static float heartbeatWindow(float phase) {
            return phase < 0.72f ? phase / 0.72f : -1f;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth();
            float h = getHeight();
            if (w <= 0f || h <= 0f) return;

            float pad = ZwdDrawables.dpF(getContext(), 2f);
            float l = pad;
            float t = pad;
            float r = w - pad;
            float b = h - pad;

            float cx = w * 0.5f;
            float cy = h * 0.43f;
            float maxR = Math.min(w * 0.40f, h * 0.43f);

            if (Math.abs(w - lastW) > 0.5f || Math.abs(h - lastH) > 0.5f) {
                lastW = w;
                lastH = h;
                bloodGlowPaint.setShader(new RadialGradient(
                        cx, cy, Math.max(1f, maxR * 1.25f),
                        new int[]{0xFF7A090F, 0x552E0407, 0x00000000},
                        new float[]{0f, 0.56f, 1f},
                        Shader.TileMode.CLAMP));
            }

            // Irregular shattered scrying-mirror opening
            ZwdInkEngine.buildShatteredAperturePath(l, t, r, b, 0x9521L,
                    ZwdDrawables.dpF(getContext(), 4.5f), clipPath);

            canvas.save();
            canvas.clipPath(clipPath);
            canvas.drawRect(l, t, r, b, bgPaint);

            float lub = pulseActive ? heartbeatWindow(pulsePhase) : -1f;
            float dub = pulseActive ? heartbeatWindow((pulsePhase + 0.80f) % 1f) : -1f;
            float beatBoost = 0f;
            if (lub >= 0f && lub < 0.35f) beatBoost = Math.max(beatBoost, 1f - lub / 0.35f);
            if (dub >= 0f && dub < 0.35f) beatBoost = Math.max(beatBoost, (1f - dub / 0.35f) * 0.85f);

            float intensity = ZwdBloodTheme.intensity(getContext());
            int glowAlpha = Math.round((pulseActive ? (105 + 90 * beatBoost) : 62) * intensity);
            bloodGlowPaint.setAlpha(Math.min(255, glowAlpha));
            canvas.drawCircle(cx, cy, maxR * 1.25f, bloodGlowPaint);

            // Broken hand-scratched Fengshui compass arcs
            float creepDeg = pulseActive ? (pulsePhase * 36f + (float) Math.sin(pulsePhase * 18.8f) * 3f) : 0f;
            drawBrokenCompassRing(canvas, cx, cy, maxR * 0.38f, 18f - creepDeg, 0x9531L);
            drawBrokenCompassRing(canvas, cx, cy, maxR * 0.70f, creepDeg * 0.6f, 0x9532L);
            drawBrokenCompassRing(canvas, cx, cy, maxR, -12f, 0x9533L);

            // Uneven compass ticks
            for (int i = 0; i < 16; i++) {
                if (ZwdInkEngine.hash01(0x9540L, i) < 0.22f) continue;
                double ang = (i * Math.PI * 2.0 / 16.0) + ZwdInkEngine.hash(0x9541L, i) * 0.05;
                float rIn = maxR * 0.88f;
                float rOut = maxR * (0.98f + 0.06f * ZwdInkEngine.hash01(0x9542L, i));
                canvas.drawLine(cx + (float) Math.cos(ang) * rIn, cy + (float) Math.sin(ang) * rIn,
                        cx + (float) Math.cos(ang) * rOut, cy + (float) Math.sin(ang) * rOut, tickPaint);
            }

            // Glass-shatter recursive corner fractures
            if (intensity > 0.1f) {
                ZwdInkEngine.drawBranchingCrack(canvas, r - ZwdDrawables.dpF(getContext(), 2f),
                        t + ZwdDrawables.dpF(getContext(), 10f), 2.45f, maxR * 0.85f, 3, 0x9551L,
                        crackBleedPaint, crackCorePaint, null, workPath);
                ZwdInkEngine.drawBranchingCrack(canvas, l + ZwdDrawables.dpF(getContext(), 2f),
                        b - ZwdDrawables.dpF(getContext(), 14f), -0.65f, maxR * 0.72f, 2, 0x9552L,
                        crackBleedPaint, crackCorePaint, null, workPath);
            }

            // Fengshui cardinal characters
            canvas.drawText("坎·北", cx, cy - maxR - ZwdDrawables.dpF(getContext(), 6f), cardinalPaint);
            canvas.drawText("震·东", cx + maxR + ZwdDrawables.dpF(getContext(), 17f),
                    cy + ZwdDrawables.dpF(getContext(), 3.5f), cardinalPaint);
            canvas.drawText("兑·西", cx - maxR - ZwdDrawables.dpF(getContext(), 17f),
                    cy + ZwdDrawables.dpF(getContext(), 3.5f), cardinalPaint);

            // Parasitic branching tendrils to external sync nodes
            if (syncGoogle) {
                drawLinkTendril(canvas, cx, cy, cx + maxR * 0.64f, cy - maxR * 0.45f,
                        -ZwdDrawables.dpF(getContext(), 12f), pulseActive, beatBoost);
            }
            if (matchCell) {
                drawLinkTendril(canvas, cx, cy, cx - maxR * 0.60f, cy + maxR * 0.42f,
                        ZwdDrawables.dpF(getContext(), 12f), pulseActive, beatBoost);
            }

            if (pulseActive) {
                if (lub >= 0f) drawPulseRing(canvas, cx, cy, maxR, lub, false);
                if (dub >= 0f) drawPulseRing(canvas, cx, cy, maxR, dub, true);
            }

            // Centerpiece: closed rusted slit when idle, wide staring Scrying Eye + trembling needle when active
            if (pulseActive) {
                float needleAng = (float) Math.sin(pulsePhase * Math.PI * 6.0) * 0.24f - 0.52f;
                float nLen = maxR * 0.78f;
                float nx = cx + (float) Math.cos(needleAng) * nLen;
                float ny = cy + (float) Math.sin(needleAng) * nLen;
                float px = -(float) Math.sin(needleAng) * ZwdDrawables.dpF(getContext(), 2.6f);
                float py = (float) Math.cos(needleAng) * ZwdDrawables.dpF(getContext(), 2.6f);
                workPath.reset();
                workPath.moveTo(nx, ny);
                workPath.lineTo(cx + px, cy + py);
                workPath.lineTo(cx - px, cy - py);
                workPath.close();
                canvas.drawPath(workPath, needlePaint);

                float eyeW = ZwdDrawables.dpF(getContext(), 36f + 4f * beatBoost);
                float eyeH = ZwdDrawables.dpF(getContext(), 20f + 3f * beatBoost);
                float gazeX = (float) Math.sin(pulsePhase * Math.PI * 2.0) * 0.55f;
                float gazeY = (float) Math.cos(pulsePhase * Math.PI * 4.0) * 0.25f;
                ZwdInkEngine.drawWatcherEye(canvas, cx, cy, eyeW, eyeH, 0.90f, gazeX, gazeY, 1.0f, 0x9561L, workPath);
            } else {
                float slitHalf = ZwdDrawables.dpF(getContext(), 14f);
                canvas.drawLine(cx - slitHalf, cy + ZwdDrawables.dpF(getContext(), 1.5f),
                        cx + slitHalf, cy - ZwdDrawables.dpF(getContext(), 1.5f), slitRimPaint);
                canvas.drawCircle(cx, cy, ZwdDrawables.dpF(getContext(), 2.5f), linkNodePaint);
            }

            // Dark ink wash behind bottom coordinates
            ZwdInkEngine.buildBrushSweepPath(l + ZwdDrawables.dpF(getContext(), 6f), b - ZwdDrawables.dpF(getContext(), 34f),
                    r - ZwdDrawables.dpF(getContext(), 6f), b - ZwdDrawables.dpF(getContext(), 4f),
                    0x9570L, ZwdDrawables.dpF(getContext(), 4f), workPath);
            canvas.drawPath(workPath, readoutWashPaint);

            canvas.restore();
            ZwdInkEngine.drawBrokenInkOutline(canvas, clipPath, 0x9522L, borderPaint,
                    ZwdDrawables.dpF(getContext(), 1.6f));
        }

        private void drawBrokenCompassRing(Canvas canvas, float cx, float cy, float radius,
                                           float startOffsetDeg, long seed) {
            arcRect.set(cx - radius, cy - radius, cx + radius, cy + radius);
            int arcs = 5;
            for (int i = 0; i < arcs; i++) {
                if (ZwdInkEngine.hash01(seed, i) < 0.24f) continue;
                float sweep = 36f + 24f * ZwdInkEngine.hash01(seed, i + 10);
                float start = startOffsetDeg + i * (360f / arcs) + ZwdInkEngine.hash(seed, i + 20) * 8f;
                canvas.drawArc(arcRect, start, sweep, false, ringPaint);
            }
        }

        private void drawLinkTendril(Canvas canvas, float sx, float sy, float ex, float ey,
                                     float bendY, boolean active, float beatBoost) {
            threadPath.reset();
            threadPath.moveTo(sx, sy);
            threadPath.quadTo((sx + ex) * 0.5f, (sy + ey) * 0.5f + bendY, ex, ey);
            linkThreadPaint.setAlpha(active ? 235 : 145);
            canvas.drawPath(threadPath, linkThreadPaint);

            float nodeR = ZwdDrawables.dpF(getContext(), active ? (3.0f + 1.1f * beatBoost) : 2.3f);
            linkNodePaint.setAlpha(active ? 250 : 165);
            canvas.drawCircle(ex, ey, nodeR, linkNodePaint);
        }

        private void drawPulseRing(Canvas canvas, float cx, float cy, float maxR, float p, boolean secondary) {
            float radius = maxR * (0.16f + 0.88f * p);
            int alpha = Math.round((1f - p) * (secondary ? 165f : 230f));
            pulseCyanPaint.setColor(ZwdDrawables.withAlpha(getContext().getColor(R.color.misreg_cyan),
                    Math.round(alpha * 0.65f)));
            pulseRedPaint.setColor(ZwdDrawables.withAlpha(getContext().getColor(R.color.blood_fresh), alpha));
            float off = ZwdDrawables.dpF(getContext(), 2.0f);
            canvas.drawCircle(cx - off, cy - off * 0.6f, radius, pulseCyanPaint);
            canvas.drawCircle(cx + off, cy + off * 0.6f, radius, pulseRedPaint);
        }
    }
}
