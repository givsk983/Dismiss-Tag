package io.github.appprivacyprofile;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.view.HapticFeedbackConstants;
import android.view.View;

final class ZwdBloodTheme {
    private static final String PREFS = "zwd_theme";
    private static final String KEY_RICH_BLOOD = "rich_blood";

    static final int SPECK_COUNT = 96;
    static final float[] SPECK_X = new float[SPECK_COUNT];
    static final float[] SPECK_Y = new float[SPECK_COUNT];
    static final float[] SPECK_DX = new float[SPECK_COUNT];
    static final boolean[] SPECK_RED = new boolean[SPECK_COUNT];

    static {
        long seed = 0x5A774411L;
        for (int i = 0; i < SPECK_COUNT; i++) {
            seed = seed * 6364136223846793005L + 1442695040888963407L;
            SPECK_X[i] = ((seed >>> 16) & 0xFFFF) / 65535f;
            seed = seed * 6364136223846793005L + 1442695040888963407L;
            SPECK_Y[i] = ((seed >>> 16) & 0xFFFF) / 65535f;
            seed = seed * 6364136223846793005L + 1442695040888963407L;
            SPECK_DX[i] = 0.6f + (((seed >>> 16) & 0xFF) / 255f) * 2.2f;
            SPECK_RED[i] = (i % 3) == 0;
        }
    }

    private ZwdBloodTheme() {}

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static boolean isRich(Context context) {
        return prefs(context).getBoolean(KEY_RICH_BLOOD, true);
    }

    static float intensity(Context context) {
        return isRich(context) ? 1.0f : 0.35f;
    }

    static boolean toggle(Context context) {
        boolean next = !isRich(context);
        prefs(context).edit().putBoolean(KEY_RICH_BLOOD, next).apply();
        return next;
    }

    static void hapticTap(View v) {
        if (v != null) {
            v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
        }
    }

    static void hapticHeavy(View v) {
        if (v != null) {
            int code = Build.VERSION.SDK_INT >= 30
                    ? HapticFeedbackConstants.CONFIRM
                    : HapticFeedbackConstants.LONG_PRESS;
            v.performHapticFeedback(code);
        }
    }

    static void hapticDanger(View v) {
        if (v != null) {
            int code = Build.VERSION.SDK_INT >= 30
                    ? HapticFeedbackConstants.REJECT
                    : HapticFeedbackConstants.LONG_PRESS;
            v.performHapticFeedback(code);
        }
    }

    static void hapticHeartbeat(View v) {
        if (v == null) return;
        v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
        v.postDelayed(() -> {
            if (v.isAttachedToWindow()) {
                v.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK);
            }
        }, 135L);
    }

    static void hapticShudder(View v) {
        if (v == null) return;
        v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
        v.postDelayed(() -> {
            if (v.isAttachedToWindow()) {
                v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
            }
        }, 48L);
        v.postDelayed(() -> {
            if (v.isAttachedToWindow()) {
                int code = Build.VERSION.SDK_INT >= 30
                        ? HapticFeedbackConstants.CONFIRM
                        : HapticFeedbackConstants.LONG_PRESS;
                v.performHapticFeedback(code);
            }
        }, 115L);
    }
}
