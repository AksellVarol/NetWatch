package com.aksell.netwatch

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.os.Build
import android.util.TypedValue
import android.view.View
import android.widget.TextView
import java.util.Locale

/**
 * v2.13.0 — NetWatch 2026 design system glue (Liquid Glass + One UI hybrid).
 *
 * ThemeMode: dark (default), light, or system. Every Activity calls
 * ThemeMode.wrap() in attachBaseContext, which forces the uiMode night bits
 * so values-notnight/ (light tokens) or values/ (dark tokens) resolve.
 * Works on API 21+ without AndroidX.
 *
 * Ui.color(): legacy colours set from code (custom views, rows built in
 * Kotlin) go through here. New code should prefer R.color.nw_*_text tokens
 * directly (Spec §2: fill token + text token, no runtime hex lookup).
 * Unknown hexes pass through.
 */
object ThemeMode {
    const val DARK = "dark"; const val LIGHT = "light"; const val SYSTEM = "system"
    private const val PREF = "netwatch_ui"
    fun get(ctx: Context): String = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString("theme_mode", DARK) ?: DARK
    fun set(ctx: Context, mode: String) { ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString("theme_mode", mode).apply() }
    fun next(mode: String): String = when (mode) { DARK -> LIGHT; LIGHT -> SYSTEM; else -> DARK }

    fun isLight(ctx: Context): Boolean = when (get(ctx)) {
        LIGHT -> true
        SYSTEM -> (ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) != Configuration.UI_MODE_NIGHT_YES
        else -> false
    }

    fun wrap(base: Context): Context {
        val light = try { isLight(base) } catch (e: Exception) { false }
        Ui.light = light
        val cfg = Configuration(base.resources.configuration)
        cfg.uiMode = (cfg.uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or
            (if (light) Configuration.UI_MODE_NIGHT_NO else Configuration.UI_MODE_NIGHT_YES)
        return base.createConfigurationContext(cfg)
    }
}

object Ui {
    @Volatile var light: Boolean = false

    // dark hex (as used in code) -> light design token (2026 light set)
    private val lightMap = mapOf(
        "#F1F5F9" to "#0B0D12", "#E2E8F0" to "#0B0D12", "#F6F8FB" to "#0B0D12",
        "#CBD5E1" to "#5A6274", "#94A3B8" to "#5A6274", "#A8B3C7" to "#5A6274",
        "#9AA3B2" to "#5A6274",
        "#7C8AA0" to "#8A90A0", "#64748B" to "#8A90A0", "#8795AD" to "#8A90A0",
        "#6B7280" to "#8A90A0",
        "#1E293B" to "#120B0D12", "#26324D" to "#120B0D12",
        "#0C1424" to "#FFFFFF", "#0C1526" to "#EEF2F9", "#0D1528" to "#FFFFFF",
        "#05060A" to "#EFF2F8", "#0A1020" to "#EFF2F8",
        "#142E2B" to "#D1FAE5",
        "#22C55E" to "#0B8F6B", "#2DD4BF" to "#0B8F6B", "#34D399" to "#0B8F6B",
        "#3EE6A8" to "#0B8F6B", "#0FD6A0" to "#0B8F6B",
        "#F59E0B" to "#B45309", "#FACC15" to "#B45309", "#FBBF24" to "#B45309",
        "#FFB84D" to "#B45309",
        "#EF4444" to "#B91C1C", "#F87171" to "#B91C1C", "#F97316" to "#C2410C",
        "#FF6B81" to "#B91C1C",
        "#60A5FA" to "#2563EB", "#3B82F6" to "#2563EB", "#4C8DFF" to "#2563EB",
        "#5B8CFF" to "#2563EB",
        "#38BDF8" to "#0369A1", "#06B6D4" to "#0369A1", "#22D3EE" to "#0369A1",
        "#A855F7" to "#7E22CE", "#8B5CF6" to "#7E22CE"
    )

    fun color(hex: String): Int {
        val key = hex.uppercase(Locale.ROOT)
        return Color.parseColor(if (light) lightMap[key] ?: hex else hex)
    }

    // ---- NetWatch 2026 helpers (Spec §3–§7) ----

    fun dp(ctx: Context, v: Float): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, ctx.resources.displayMetrics).toInt()

    fun sp(ctx: Context, v: Float): Float =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v, ctx.resources.displayMetrics)

    /** Tabular numerals so live values don't jitter. API 21+. */
    fun tnum(tv: TextView) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            tv.setFontFeatureSettings("'tnum'")
        }
    }

    /** Load Inter from assets/fonts/ if present, else system sans. */
    fun inter(ctx: Context, weight: Int): Typeface {
        return try {
            val name = when {
                weight >= 800 -> "Inter-Bold.ttf"
                weight >= 600 -> "Inter-SemiBold.ttf"
                else -> "Inter-Regular.ttf"
            }
            Typeface.createFromAsset(ctx.assets, "fonts/$name")
        } catch (e: Exception) {
            Typeface.SANS_SERIF
        }
    }

    /** Honour reduced motion: ANIMATOR_DURATION_SCALE == 0 → jump to end. */
    fun reducedMotion(ctx: Context): Boolean {
        return try {
            val s = android.provider.Settings.Global.getFloat(
                ctx.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
            s == 0f
        } catch (e: Exception) { false }
    }

    /** Press feedback: scale 0.97, 90ms down / 160ms up + haptic (Spec §7). */
    fun pressFeedback(v: View) {
        v.setOnTouchListener { view, ev ->
            when (ev.action) {
                android.view.MotionEvent.ACTION_DOWN -> {
                    view.animate().scaleX(0.97f).scaleY(0.97f).setDuration(90).start()
                    view.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
                }
                android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL -> {
                    view.animate().scaleX(1f).scaleY(1f).setDuration(160).start()
                }
            }
            false
        }
    }
}
