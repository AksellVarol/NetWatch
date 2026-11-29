package com.netwatch.app;

import android.content.Context;
import android.graphics.Typeface;
import android.os.Build;
import android.util.TypedValue;
import android.view.View;
import android.widget.TextView;

/**
 * NetWatch 2026 — UI helpers.
 * Zero-dependency: framework only. Inter is bundled in assets/fonts/ (not a dependency).
 */
public final class Ui {

    private Ui() {}

    public static int dp(Context c, float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                c.getResources().getDisplayMetrics());
    }

    public static float sp(Context c, float v) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v,
                c.getResources().getDisplayMetrics());
    }

    public static int color(Context c, int resId) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            return c.getColor(resId);
        }
        return c.getResources().getColor(resId);
    }

    /** Tabular numerals so live values don't jitter. API 21+. */
    public static void tnum(TextView tv) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            tv.setFontFeatureSettings("'tnum'");
        }
    }

    /** Load Inter from assets if present, else fall back to system sans. */
    public static Typeface inter(Context c, int weight) {
        try {
            String name = weight >= 800 ? "Inter-Bold.ttf"
                    : weight >= 600 ? "Inter-SemiBold.ttf" : "Inter-Regular.ttf";
            return Typeface.createFromAsset(c.getAssets(), "fonts/" + name);
        } catch (Exception e) {
            return Typeface.SANS_SERIF;
        }
    }

    public static void applyInter(TextView tv, int weight) {
        tv.setTypeface(inter(tv.getContext(), weight));
        tnum(tv);
    }

    /** Honour reduced motion: Settings.Global.ANIMATOR_DURATION_SCALE == 0 → jump to end. */
    public static boolean reducedMotion(Context c) {
        try {
            float s = android.provider.Settings.Global.getFloat(
                    c.getContentResolver(), android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f);
            return s == 0f;
        } catch (Exception e) {
            return false;
        }
    }

    public static void pressFeedback(View v) {
        v.setOnTouchListener((view, ev) -> {
            switch (ev.getAction()) {
                case android.view.MotionEvent.ACTION_DOWN:
                    view.animate().scaleX(0.97f).scaleY(0.97f).setDuration(90).start();
                    view.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP);
                    break;
                case android.view.MotionEvent.ACTION_UP:
                case android.view.MotionEvent.ACTION_CANCEL:
                    view.animate().scaleX(1f).scaleY(1f).setDuration(160).start();
                    break;
            }
            return false;
        });
    }
}
