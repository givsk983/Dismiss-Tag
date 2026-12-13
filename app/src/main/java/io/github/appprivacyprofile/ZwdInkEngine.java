package io.github.appprivacyprofile;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathMeasure;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;

/**
 * Procedural organic folk-horror ink, paper tear, splatter, suture, fracture, and watcher-eye primitives.
 * Uses multi-pass translucent strokes/fills and BitmapShaders (zero BlurMaskFilter for GPU compatibility).
 */
final class ZwdInkEngine {
    private static volatile BitmapShader paperGrainShader;
    private static volatile BitmapShader bloodGranuleShader;

    private static final Paint EYE_CAVITY_PAINT = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Paint EYE_SCLERA_PAINT = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Paint EYE_VEIN_PAINT = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Paint EYE_IRIS_PAINT = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Paint EYE_PUPIL_PAINT = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Paint EYE_GLINT_PAINT = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Paint EYE_LID_PAINT = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Paint EYE_RIM_PAINT = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Path EYE_TEMP_PATH = new Path();
    private static final PathMeasure OUTLINE_MEASURE = new PathMeasure();
    private static final Path OUTLINE_SEG_PATH = new Path();

    static {
        EYE_CAVITY_PAINT.setStyle(Paint.Style.FILL);
        EYE_CAVITY_PAINT.setColor(0xFF040203);

        EYE_SCLERA_PAINT.setStyle(Paint.Style.FILL);
        EYE_SCLERA_PAINT.setColor(0xFFD6C9AD);

        EYE_VEIN_PAINT.setStyle(Paint.Style.STROKE);
        EYE_VEIN_PAINT.setStrokeCap(Paint.Cap.ROUND);
        EYE_VEIN_PAINT.setStrokeJoin(Paint.Join.ROUND);

        EYE_IRIS_PAINT.setStyle(Paint.Style.FILL);

        EYE_PUPIL_PAINT.setStyle(Paint.Style.FILL);
        EYE_PUPIL_PAINT.setColor(0xFF030102);

        EYE_GLINT_PAINT.setStyle(Paint.Style.FILL);
        EYE_GLINT_PAINT.setColor(0xDDF4EAD8);

        EYE_LID_PAINT.setStyle(Paint.Style.FILL);
        EYE_LID_PAINT.setColor(0xFF0C0809);

        EYE_RIM_PAINT.setStyle(Paint.Style.STROKE);
        EYE_RIM_PAINT.setStrokeCap(Paint.Cap.ROUND);
        EYE_RIM_PAINT.setColor(0xD85A080C);
    }

    private ZwdInkEngine() {}

    static float hash(long seed, int index) {
        long x = seed ^ (index * 0x9E3779B97F4A7C15L);
        x = (x ^ (x >>> 30)) * 0xBF58476D1CE4E5B9L;
        x = (x ^ (x >>> 27)) * 0x94D049BB133111EBL;
        x = x ^ (x >>> 31);
        return ((x & 0xFFFFL) / 32767.5f) - 1f;
    }

    static float hash01(long seed, int index) {
        return (hash(seed, index) + 1f) * 0.5f;
    }

    static float noise1D(float t, long seed) {
        int i0 = (int) Math.floor(t);
        float f = t - i0;
        float u = f * f * (3f - 2f * f);
        float v0 = hash(seed, i0);
        float v1 = hash(seed, i0 + 1);
        return v0 + (v1 - v0) * u;
    }

    static float fbm1D(float t, long seed) {
        return noise1D(t, seed) * 0.62f
                + noise1D(t * 2.3f + 13.7f, seed ^ 0xA51F3L) * 0.28f
                + noise1D(t * 5.1f + 37.2f, seed ^ 0x71E9BL) * 0.10f;
    }

    static BitmapShader paperGrainShader() {
        BitmapShader shader = paperGrainShader;
        if (shader != null) return shader;
        synchronized (ZwdInkEngine.class) {
            if (paperGrainShader != null) return paperGrainShader;
            int size = 160;
            Bitmap bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
            int[] pixels = new int[size * size];
            long seed = 0x5A7701L;
            for (int y = 0; y < size; y++) {
                for (int x = 0; x < size; x++) {
                    seed = seed * 6364136223846793005L + 1442695040888963407L;
                    int r = (int) ((seed >>> 24) & 0xFF);
                    int idx = y * size + x;
                    if (r < 20) {
                        pixels[idx] = 0x1E000000;
                    } else if (r > 243) {
                        pixels[idx] = 0x12E6DCCB;
                    } else if (r > 235 && (x + y) % 3 == 0) {
                        pixels[idx] = 0x105A080C;
                    } else {
                        pixels[idx] = 0x00000000;
                    }
                }
            }
            bmp.setPixels(pixels, 0, size, 0, 0, size, size);
            Canvas c = new Canvas(bmp);
            Paint fiber = new Paint(Paint.ANTI_ALIAS_FLAG);
            fiber.setStyle(Paint.Style.STROKE);
            fiber.setStrokeCap(Paint.Cap.ROUND);
            for (int i = 0; i < 64; i++) {
                float sx = hash01(0x1145L, i * 4) * size;
                float sy = hash01(0x1145L, i * 4 + 1) * size;
                float len = 4f + hash01(0x1145L, i * 4 + 2) * 14f;
                float ang = hash(0x1145L, i * 4 + 3) * 3.14f;
                fiber.setStrokeWidth(0.7f + (i % 2) * 0.5f);
                fiber.setColor((i % 7 == 0) ? 0x164E080C : ((i % 2 == 0) ? 0x18000000 : 0x10D6C9AD));
                c.drawLine(sx, sy, sx + (float) Math.cos(ang) * len, sy + (float) Math.sin(ang) * len, fiber);
            }
            paperGrainShader = new BitmapShader(bmp, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
            return paperGrainShader;
        }
    }

    static BitmapShader bloodGranuleShader() {
        BitmapShader shader = bloodGranuleShader;
        if (shader != null) return shader;
        synchronized (ZwdInkEngine.class) {
            if (bloodGranuleShader != null) return bloodGranuleShader;
            int size = 160;
            Bitmap bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            Paint blot = new Paint(Paint.ANTI_ALIAS_FLAG);
            blot.setStyle(Paint.Style.FILL);
            Path work = new Path();
            for (int i = 0; i < 28; i++) {
                float cx = hash01(0x9913L, i * 3) * size;
                float cy = hash01(0x9913L, i * 3 + 1) * size;
                float rad = 6f + hash01(0x9913L, i * 3 + 2) * 20f;
                blot.setColor((i % 3 == 0) ? 0x249E1016 : 0x1A3B0508);
                buildOrganicBlob(cx, cy, rad, 0x7700L + i, work);
                c.drawPath(work, blot);
            }
            bloodGranuleShader = new BitmapShader(bmp, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
            return bloodGranuleShader;
        }
    }

    static void buildOrganicBlob(float cx, float cy, float radius, long seed, Path out) {
        out.reset();
        int steps = 20;
        float p1 = hash(seed, 1) * 3.14f;
        float p2 = hash(seed, 2) * 3.14f;
        float p3 = hash(seed, 3) * 3.14f;
        for (int i = 0; i < steps; i++) {
            float theta = (float) (i * Math.PI * 2.0 / steps);
            float r = radius * (1f
                    + 0.24f * (float) Math.sin(3f * theta + p1)
                    + 0.16f * (float) Math.cos(5f * theta + p2)
                    + 0.09f * (float) Math.sin(7f * theta + p3));
            float x = cx + (float) Math.cos(theta) * r;
            float y = cy + (float) Math.sin(theta) * r;
            if (i == 0) out.moveTo(x, y);
            else out.lineTo(x, y);
        }
        out.close();
    }

    static void buildTornPaperPath(float l, float t, float r, float b, long seed,
                                    float roughnessPx, float bottomDecklePx, boolean sideBite, Path out) {
        out.reset();
        float w = r - l;
        float h = b - t;
        if (w <= 4f || h <= 4f) return;

        float skewTop = hash(seed, 10) * Math.min(roughnessPx * 0.8f, h * 0.05f);
        float skewBot = hash(seed, 11) * Math.min(roughnessPx * 0.9f, h * 0.05f);
        float biteY1 = t + h * (0.28f + hash01(seed, 12) * 0.24f);
        float biteY2 = t + h * (0.58f + hash01(seed, 13) * 0.24f);
        float biteDepthR = sideBite ? Math.min(w * 0.08f, roughnessPx * 2.1f) : 0f;
        float biteDepthL = sideBite ? Math.min(w * 0.07f, roughnessPx * 1.9f) : 0f;

        int topSegs = Math.max(10, Math.min(28, Math.round(w / 14f)));
        int sideSegs = Math.max(8, Math.min(22, Math.round(h / 12f)));

        // Top edge (left -> right)
        for (int i = 0; i <= topSegs; i++) {
            float u = i / (float) topSegs;
            float x = l + w * u;
            float bow = (float) Math.sin(u * Math.PI) * hash(seed, 20) * roughnessPx * 0.65f;
            float y = t + skewTop * (u - 0.5f) + bow + fbm1D(u * 9.5f, seed + 1) * roughnessPx;
            if (i == 0) out.moveTo(x, y);
            else out.lineTo(x, y);
        }

        // Right edge (top -> bottom)
        for (int i = 1; i <= sideSegs; i++) {
            float v = i / (float) sideSegs;
            float y = t + h * v;
            float xOff = fbm1D(v * 8.5f, seed + 101) * roughnessPx * 0.95f;
            if (sideBite && Math.abs(y - biteY1) < h * 0.07f) {
                float local = 1f - Math.abs(y - biteY1) / (h * 0.07f);
                xOff -= biteDepthR * local;
            }
            out.lineTo(r + xOff, y);
        }

        // Bottom edge (right -> left, optional ragged deckle teeth)
        for (int i = topSegs; i >= 0; i--) {
            float u = i / (float) topSegs;
            float x = l + w * u;
            float deckle = bottomDecklePx > 0.1f
                    ? (Math.abs(hash(seed + 202, i)) * bottomDecklePx * ((i % 2 == 0) ? 1f : -0.35f))
                    : 0f;
            float bow = (float) Math.sin(u * Math.PI) * hash(seed, 21) * roughnessPx * 0.7f;
            float y = b + skewBot * (u - 0.5f) + bow + fbm1D(u * 10.5f, seed + 303) * roughnessPx + deckle;
            out.lineTo(x, y);
        }

        // Left edge (bottom -> top)
        for (int i = sideSegs - 1; i >= 1; i--) {
            float v = i / (float) sideSegs;
            float y = t + h * v;
            float xOff = fbm1D(v * 8.5f, seed + 404) * roughnessPx * 0.95f;
            if (sideBite && Math.abs(y - biteY2) < h * 0.075f) {
                float local = 1f - Math.abs(y - biteY2) / (h * 0.075f);
                xOff += biteDepthL * local;
            }
            out.lineTo(l + xOff, y);
        }
        out.close();
    }

    static void buildBrushSweepPath(float l, float t, float r, float b, long seed, float bristlePx, Path out) {
        out.reset();
        float w = r - l;
        float h = b - t;
        if (w <= 8f || h <= 6f) return;

        int segs = Math.max(12, Math.min(26, Math.round(w / 14f)));
        float leftFlare = Math.min(bristlePx, w * 0.10f);
        float rightFlare = Math.min(bristlePx * 1.15f, w * 0.12f);

        // Start with jagged left dry-bristle entry
        out.moveTo(l + leftFlare * 0.25f, t + h * 0.18f);
        out.lineTo(l + leftFlare * 0.85f, t + h * 0.08f);

        // Top swollen contour
        for (int i = 1; i < segs; i++) {
            float u = i / (float) segs;
            float x = l + leftFlare * 0.6f + (w - leftFlare * 0.6f - rightFlare * 0.8f) * u;
            float swell = (float) Math.sin(u * Math.PI) * h * 0.08f;
            float y = t - swell + fbm1D(u * 7.5f, seed + 51) * bristlePx * 0.55f;
            out.lineTo(x, y);
        }

        // Split dry-brush "飞白" spikes on right tail
        out.lineTo(r - rightFlare * 0.15f, t + h * 0.16f);
        out.lineTo(r - rightFlare * 0.72f, t + h * 0.36f);
        out.lineTo(r, t + h * 0.50f);
        out.lineTo(r - rightFlare * 0.65f, t + h * 0.68f);
        out.lineTo(r - rightFlare * 0.22f, b - h * 0.14f);

        // Bottom contour back to left
        for (int i = segs - 1; i >= 1; i--) {
            float u = i / (float) segs;
            float x = l + leftFlare * 0.4f + (w - leftFlare * 0.4f - rightFlare * 0.7f) * u;
            float swell = (float) Math.sin(u * Math.PI) * h * 0.07f;
            float y = b + swell + fbm1D(u * 8.2f, seed + 89) * bristlePx * 0.55f;
            out.lineTo(x, y);
        }

        // Left tail bristle spike
        out.lineTo(l, b - h * 0.18f);
        out.lineTo(l + leftFlare * 0.55f, t + h * 0.62f);
        out.lineTo(l + leftFlare * 0.08f, t + h * 0.40f);
        out.close();
    }

    static void buildShatteredAperturePath(float l, float t, float r, float b, long seed, float jitterPx, Path out) {
        out.reset();
        float w = r - l;
        float h = b - t;
        if (w <= 4f || h <= 4f) return;

        int pts = 24;
        float cx = (l + r) * 0.5f;
        float cy = (t + b) * 0.5f;
        float rx = w * 0.5f;
        float ry = h * 0.5f;
        for (int i = 0; i < pts; i++) {
            double ang = i * Math.PI * 2.0 / pts;
            double cos = Math.cos(ang);
            double sin = Math.sin(ang);
            // Squircle-ish clamping so it fills rectangular bounds jaggedly
            float maxAxis = (float) Math.max(Math.abs(cos), Math.abs(sin));
            float sx = (float) (cos / Math.max(0.35f, maxAxis * 0.94f));
            float sy = (float) (sin / Math.max(0.35f, maxAxis * 0.94f));
            sx = Math.max(-1f, Math.min(1f, sx));
            sy = Math.max(-1f, Math.min(1f, sy));
            float j = hash(seed, i * 2) * jitterPx;
            float x = cx + sx * (rx - jitterPx * 0.4f) + j * (float) cos;
            float y = cy + sy * (ry - jitterPx * 0.4f) + j * (float) sin;
            x = Math.max(l, Math.min(r, x));
            y = Math.max(t, Math.min(b, y));
            if (i == 0) out.moveTo(x, y);
            else out.lineTo(x, y);
        }
        out.close();
    }

    static void drawBrokenInkOutline(Canvas canvas, Path path, long seed, Paint paint, float baseWidthPx) {
        OUTLINE_MEASURE.setPath(path, false);
        float len = OUTLINE_MEASURE.getLength();
        if (len <= 2f) return;

        int chunks = 16;
        float step = len / chunks;
        float origW = paint.getStrokeWidth();
        int origA = paint.getAlpha();
        for (int i = 0; i < chunks; i++) {
            float r = hash01(seed, i + 700);
            if (r < 0.14f) continue; // dry brush break
            float start = i * step + step * 0.04f * hash01(seed, i + 800);
            float end = (i + 1) * step - step * (r < 0.28f ? 0.22f : 0.02f);
            if (end <= start) continue;
            OUTLINE_SEG_PATH.reset();
            OUTLINE_MEASURE.getSegment(start, end, OUTLINE_SEG_PATH, true);
            paint.setStrokeWidth(baseWidthPx * (0.65f + 0.72f * hash01(seed, i + 900)));
            paint.setAlpha(Math.max(40, Math.round(origA * (0.55f + 0.45f * hash01(seed, i + 950)))));
            canvas.drawPath(OUTLINE_SEG_PATH, paint);
        }
        paint.setStrokeWidth(origW);
        paint.setAlpha(origA);
    }

    static void drawOrganicBloodStain(Canvas canvas, float cx, float cy, float radius,
                                      long seed, Paint paint, Path workPath) {
        int origA = paint.getAlpha();
        paint.setAlpha(Math.round(origA * 0.42f));
        buildOrganicBlob(cx, cy, radius, seed, workPath);
        canvas.drawPath(workPath, paint);

        paint.setAlpha(Math.round(origA * 0.78f));
        buildOrganicBlob(cx + radius * 0.12f, cy + radius * 0.08f, radius * 0.56f, seed ^ 0x331L, workPath);
        canvas.drawPath(workPath, paint);
        paint.setAlpha(origA);
    }

    static void drawGravityDrips(Canvas canvas, float left, float right, float yBase, int count,
                                 float maxLenPx, long seed, float progress,
                                 Paint bodyPaint, Paint glintPaint, Path workPath) {
        if (count <= 0 || maxLenPx <= 1f || progress <= 0.02f) return;
        float span = Math.max(4f, right - left);
        for (int i = 0; i < count; i++) {
            float u = (i + 0.5f + hash(seed, i * 5) * 0.28f) / count;
            u = Math.max(0.08f, Math.min(0.92f, u));
            float x = left + span * u;
            float len = maxLenPx * (0.42f + 0.58f * hash01(seed, i * 5 + 1)) * progress;
            float wTop = 1.6f + hash01(seed, i * 5 + 2) * 1.4f;
            float wMid = wTop * 0.52f;
            float dropR = wTop * (1.12f + 0.35f * hash01(seed, i * 5 + 3));
            float sway = hash(seed, i * 5 + 4) * wTop * 1.1f;

            workPath.reset();
            workPath.moveTo(x - wTop, yBase - 1f);
            workPath.quadTo(x - wMid + sway * 0.4f, yBase + len * 0.55f, x - dropR * 0.72f + sway, yBase + len - dropR);
            workPath.quadTo(x - dropR + sway, yBase + len + dropR * 0.45f, x + sway, yBase + len + dropR * 0.55f);
            workPath.quadTo(x + dropR + sway, yBase + len + dropR * 0.45f, x + dropR * 0.72f + sway, yBase + len - dropR);
            workPath.quadTo(x + wMid + sway * 0.4f, yBase + len * 0.55f, x + wTop, yBase - 1f);
            workPath.close();
            canvas.drawPath(workPath, bodyPaint);

            if (glintPaint != null) {
                canvas.drawCircle(x + sway - dropR * 0.28f, yBase + len - dropR * 0.15f,
                        Math.max(0.8f, dropR * 0.28f), glintPaint);
            }
        }
    }

    static void drawBranchingCrack(Canvas canvas, float startX, float startY, float angleRad,
                                   float length, int depth, long seed,
                                   Paint bleedPaint, Paint corePaint, Paint hiPaint, Path workPath) {
        drawCrackRecursive(canvas, startX, startY, angleRad, length, depth, seed,
                bleedPaint, corePaint, hiPaint, workPath);
    }

    private static void drawCrackRecursive(Canvas canvas, float x0, float y0, float angle,
                                           float len, int depth, long seed,
                                           Paint bleedPaint, Paint corePaint, Paint hiPaint, Path workPath) {
        if (depth <= 0 || len < 4f) return;
        int segs = 3 + depth;
        float step = len / segs;
        float cx = x0;
        float cy = y0;
        float curAngle = angle;

        workPath.reset();
        workPath.moveTo(cx, cy);
        for (int i = 1; i <= segs; i++) {
            curAngle += hash(seed, i * 17 + depth) * 0.48f;
            cx += (float) Math.cos(curAngle) * step;
            cy += (float) Math.sin(curAngle) * step;
            workPath.lineTo(cx, cy);

            if (depth > 1 && i == segs / 2 + 1) {
                float branchAngle = curAngle + ((hash(seed, i * 31) >= 0f) ? 0.65f : -0.65f);
                drawCrackRecursive(canvas, cx, cy, branchAngle, len * 0.54f, depth - 1,
                        seed * 31L + i, bleedPaint, corePaint, hiPaint, new Path());
            }
        }

        float origBleed = bleedPaint.getStrokeWidth();
        float origCore = corePaint.getStrokeWidth();
        float scale = 0.55f + 0.22f * depth;
        bleedPaint.setStrokeWidth(origBleed * scale);
        corePaint.setStrokeWidth(origCore * scale);

        canvas.drawPath(workPath, bleedPaint);
        if (hiPaint != null) {
            canvas.save();
            canvas.translate(0.9f, 0.9f);
            canvas.drawPath(workPath, hiPaint);
            canvas.restore();
        }
        canvas.drawPath(workPath, corePaint);

        bleedPaint.setStrokeWidth(origBleed);
        corePaint.setStrokeWidth(origCore);
    }

    static void drawSutureStitches(Canvas canvas, float x0, float y0, float x1, float y1,
                                   int count, float spanPx, long seed,
                                   Paint holePaint, Paint threadPaint) {
        if (count <= 0) return;
        float dx = x1 - x0;
        float dy = y1 - y0;
        float dist = (float) Math.hypot(dx, dy);
        if (dist < 4f) return;
        float nx = -dy / dist;
        float ny = dx / dist;
        float holeR = Math.max(1.1f, spanPx * 0.14f);

        for (int i = 0; i < count; i++) {
            float u = (i + 0.5f) / count;
            float mx = x0 + dx * u;
            float my = y0 + dy * u;
            float skew = hash(seed, i * 4) * spanPx * 0.35f;
            float ax = mx + nx * spanPx * 0.5f - (dx / dist) * skew;
            float ay = my + ny * spanPx * 0.5f - (dy / dist) * skew;
            float bx = mx - nx * spanPx * 0.5f + (dx / dist) * skew;
            float by = my - ny * spanPx * 0.5f + (dy / dist) * skew;

            canvas.drawCircle(ax, ay, holeR, holePaint);
            canvas.drawCircle(bx, by, holeR, holePaint);
            canvas.drawLine(ax, ay, bx, by, threadPaint);

            if ((i % 2 == 0) && count >= 2) {
                float cx2 = bx + (dx / dist) * (dist / count) * 0.42f;
                float cy2 = by + (dy / dist) * (dist / count) * 0.42f;
                float ax2 = mx + (dx / dist) * (dist / count) * 0.42f + nx * spanPx * 0.48f;
                float ay2 = my + (dy / dist) * (dist / count) * 0.42f + ny * spanPx * 0.48f;
                canvas.drawCircle(ax2, ay2, holeR, holePaint);
                canvas.drawCircle(cx2, cy2, holeR, holePaint);
                canvas.drawLine(ax, ay, cx2, cy2, threadPaint);
                canvas.drawLine(bx, by, ax2, ay2, threadPaint);
            }
        }
    }

    static void drawBallisticSplatter(Canvas canvas, float ox, float oy, float dirAngleRad,
                                      float spreadRad, float minDist, float maxDist, int count,
                                      long seed, Paint paint, Path workPath) {
        if (count <= 0) return;
        for (int i = 0; i < count; i++) {
            float ang = dirAngleRad + hash(seed, i * 3) * spreadRad;
            float dist = minDist + hash01(seed, i * 3 + 1) * (maxDist - minDist);
            float rad = 1.1f + (1f - (dist - minDist) / Math.max(1f, maxDist - minDist)) * 2.1f
                    * (0.65f + 0.5f * hash01(seed, i * 3 + 2));
            float px = ox + (float) Math.cos(ang) * dist;
            float py = oy + (float) Math.sin(ang) * dist;
            float tailLen = rad * (1.8f + 1.4f * hash01(seed, i * 3 + 5));
            float cos = (float) Math.cos(ang);
            float sin = (float) Math.sin(ang);
            float nx = -sin;
            float ny = cos;

            workPath.reset();
            workPath.moveTo(px - cos * tailLen, py - sin * tailLen);
            workPath.quadTo(px + nx * rad * 1.1f, py + ny * rad * 1.1f, px + cos * rad, py + sin * rad);
            workPath.quadTo(px - nx * rad * 1.1f, py - ny * rad * 1.1f, px - cos * tailLen, py - sin * tailLen);
            workPath.close();
            canvas.drawPath(workPath, paint);
        }
    }

    static void drawWatcherEye(Canvas canvas, float cx, float cy, float eyeW, float eyeH,
                               float openness, float lookX, float lookY, float bloodshot,
                               long seed, Path workPath) {
        float open = Math.max(0.04f, Math.min(1.05f, openness));
        float halfW = eyeW * 0.5f;
        float halfH = eyeH * 0.5f * open;

        // 1. Dark torn socket cavity
        workPath.reset();
        workPath.moveTo(cx - halfW * 1.14f, cy);
        workPath.quadTo(cx, cy - halfH * 1.38f, cx + halfW * 1.14f, cy);
        workPath.quadTo(cx, cy + halfH * 1.38f, cx - halfW * 1.14f, cy);
        workPath.close();
        canvas.drawPath(workPath, EYE_CAVITY_PAINT);

        // 2. Eye aperture clip
        workPath.reset();
        workPath.moveTo(cx - halfW, cy);
        workPath.quadTo(cx, cy - halfH * 1.12f, cx + halfW, cy);
        workPath.quadTo(cx, cy + halfH * 1.12f, cx - halfW, cy);
        workPath.close();

        canvas.save();
        canvas.clipPath(workPath);

        // Aged sclera
        canvas.drawRect(cx - halfW, cy - halfH, cx + halfW, cy + halfH, EYE_SCLERA_PAINT);

        // Bloodshot capillaries radiating from corners
        int veinCount = Math.max(3, Math.round(4 + 6 * bloodshot));
        EYE_VEIN_PAINT.setStrokeWidth(Math.max(0.75f, eyeW * 0.022f));
        for (int i = 0; i < veinCount; i++) {
            boolean fromLeft = (i % 2 == 0);
            float sx = fromLeft ? (cx - halfW * 0.96f) : (cx + halfW * 0.96f);
            float sy = cy + hash(seed, i * 7) * halfH * 0.65f;
            float mx = sx + (fromLeft ? 1f : -1f) * halfW * (0.26f + 0.16f * hash01(seed, i * 7 + 1));
            float my = sy + hash(seed, i * 7 + 2) * halfH * 0.25f;
            float ex = mx + (fromLeft ? 1f : -1f) * halfW * 0.22f;
            float ey = my + hash(seed, i * 7 + 3) * halfH * 0.22f;
            EYE_VEIN_PAINT.setColor(ZwdDrawables.withAlpha(0xFF9E1016,
                    Math.min(220, Math.round(110 + 100 * bloodshot))));
            canvas.drawLine(sx, sy, mx, my, EYE_VEIN_PAINT);
            canvas.drawLine(mx, my, ex, ey, EYE_VEIN_PAINT);
        }

        // Iris + dilated pupil shifted by gaze
        float irisR = Math.min(eyeW * 0.29f, eyeH * 0.44f);
        float ix = cx + lookX * halfW * 0.34f;
        float iy = cy + lookY * halfH * 0.28f;
        EYE_IRIS_PAINT.setShader(new RadialGradient(
                ix, iy, Math.max(1f, irisR),
                new int[]{0xFF3E0306, 0xFFB51218, 0xFF420608},
                new float[]{0.2f, 0.72f, 1.0f},
                Shader.TileMode.CLAMP));
        canvas.drawCircle(ix, iy, irisR, EYE_IRIS_PAINT);

        float pupilR = irisR * (0.44f + 0.14f * (1f - open));
        canvas.drawCircle(ix, iy, pupilR, EYE_PUPIL_PAINT);

        // Cold wet crescent highlight
        canvas.drawCircle(ix - irisR * 0.32f, iy - irisR * 0.32f, Math.max(1.1f, irisR * 0.16f), EYE_GLINT_PAINT);

        // Upper lid shadow lip
        RectF shadowLip = new RectF(cx - halfW, cy - halfH * 1.15f, cx + halfW, cy - halfH * 0.48f);
        EYE_LID_PAINT.setAlpha(155);
        canvas.drawOval(shadowLip, EYE_LID_PAINT);
        EYE_LID_PAINT.setAlpha(255);

        canvas.restore();

        // Dark crimson rim
        EYE_RIM_PAINT.setStrokeWidth(Math.max(1.0f, eyeW * 0.032f));
        canvas.drawPath(workPath, EYE_RIM_PAINT);
    }
}
