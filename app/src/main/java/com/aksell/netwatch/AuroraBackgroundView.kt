package com.aksell.netwatch

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import android.util.AttributeSet
import android.view.View

/**
 * NetWatch 2026 — Aurora background matching mockup (deep purple/navy).
 * Violet top, azure mid, mint bottom — subtle, not green-dominant.
 * API 31+: RenderEffect blur on this layer only. API 21–30: gradients.
 */
class AuroraBackgroundView @JvmOverloads constructor(
    ctx: Context, attrs: AttributeSet? = null
) : View(ctx, attrs) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    init {
        isFocusable = false
        isClickable = false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            setRenderEffect(RenderEffect.createBlurEffect(26f, 26f, Shader.TileMode.CLAMP))
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width; val h = height
        if (w == 0 || h == 0) return
        val base = if (Ui.light) Color.parseColor("#EFF2F8") else Color.parseColor("#05060A")
        canvas.drawColor(base)
        val m = minOf(w, h).toFloat()
        // Mockup: violet glow top-center, azure mid-right, mint bottom (subtle)
        blob(canvas, w * 0.50f, h * 0.08f, m * 0.70f, Color.argb((0.38f * 255).toInt(), 0x8B, 0x5C, 0xF6))
        blob(canvas, w * 0.85f, h * 0.42f, m * 0.60f, Color.argb((0.30f * 255).toInt(), 0x5B, 0x8C, 0xFF))
        blob(canvas, w * 0.15f, h * 0.85f, m * 0.55f, Color.argb((0.20f * 255).toInt(), 0x0F, 0xD6, 0xA0))
    }

    private fun blob(canvas: Canvas, cx: Float, cy: Float, r: Float, color: Int) {
        val g = RadialGradient(cx, cy, r, color, Color.TRANSPARENT, Shader.TileMode.CLAMP)
        paint.shader = g
        canvas.drawCircle(cx, cy, r, paint)
        paint.shader = null
    }
}
