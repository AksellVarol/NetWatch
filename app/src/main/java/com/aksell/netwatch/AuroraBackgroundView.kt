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
 * NetWatch 2026 — Aurora background (Spec §4).
 * 3 radial blobs, blur 52dp, alpha .42/.34/.22 behind content.
 * API 31+: real blur via RenderEffect on this layer only (never on cards).
 * API 21–30: soft radial gradients, no RenderScript dependency.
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
        canvas.drawColor(Ui.color("#05060A").let { if (Ui.light) Color.parseColor("#EFF2F8") else it })
        val m = minOf(w, h).toFloat()
        blob(canvas, w * 0.22f, h * 0.16f, m * 0.62f, Color.argb((0.42f * 255).toInt(), 0x0F, 0xD6, 0xA0))
        blob(canvas, w * 0.82f, h * 0.38f, m * 0.58f, Color.argb((0.34f * 255).toInt(), 0x5B, 0x8C, 0xFF))
        blob(canvas, w * 0.50f, h * 0.88f, m * 0.66f, Color.argb((0.22f * 255).toInt(), 0x22, 0xD3, 0xEE))
    }

    private fun blob(canvas: Canvas, cx: Float, cy: Float, r: Float, color: Int) {
        val g = RadialGradient(cx, cy, r, color, Color.TRANSPARENT, Shader.TileMode.CLAMP)
        paint.shader = g
        canvas.drawCircle(cx, cy, r, paint)
        paint.shader = null
    }
}
