package com.aksell.netwatch

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import android.view.animation.DecelerateInterpolator

/**
 * NetWatch 2026 — HeroRing (Spec §5).
 * Same GaugeView, three changes: stroke 11dp (was 26px), ROUND cap (kept),
 * three-stop gradient instead of flat colour, blurred copy underneath at
 * 55% alpha for glow. Spring stiffness 220, dampingRatio 0.82, 900ms on load.
 *
 * Healthy: #0FD6A0 → #3EE6A8 → #22D3EE. Degraded: #FFB84D → #FF6B81.
 * Progress = % of healthy sources from the last check (0-100).
 * Arc runs 270° starting at 135°.
 */
class GaugeView @JvmOverloads constructor(ctx: Context, attrs: AttributeSet? = null) : View(ctx, attrs) {
    var progress: Int = 0
        set(v) {
            field = v.coerceIn(0, 100)
            contentDescription = "Network health $field out of 100"
            animateTo(field / 100f)
            invalidate()
        }

    private var animated: Float = 0f
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x12FFFFFF; style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND
    }
    private val fgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND
    }
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND
        color = 0x8C3EE6A8.toInt()
        maskFilter = BlurMaskFilter(Ui.dp(context, 7f).toFloat(), BlurMaskFilter.Blur.NORMAL)
    }

    private fun animateTo(target: Float) {
        if (Ui.reducedMotion(context)) { animated = target; return }
        val from = animated
        ValueAnimator.ofFloat(from, target).apply {
            duration = 900
            interpolator = DecelerateInterpolator(1.2f)
            addUpdateListener { animated = it.animatedValue as Float; invalidate() }
            start()
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val stroke = Ui.dp(context, 11f).toFloat()
        val pad = stroke / 2 + Ui.dp(context, 10f)
        val rect = RectF(pad, pad, width - pad, height - pad)
        bgPaint.strokeWidth = stroke
        fgPaint.strokeWidth = stroke
        glowPaint.strokeWidth = stroke

        canvas.drawArc(rect, 135f, 270f, false, bgPaint)

        val healthy = progress >= 70
        val grad = if (healthy) {
            LinearGradient(0f, 0f, width.toFloat(), height.toFloat(),
                intArrayOf(0xFF0FD6A0.toInt(), 0xFF3EE6A8.toInt(), 0xFF22D3EE.toInt()),
                floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
        } else {
            LinearGradient(0f, 0f, width.toFloat(), height.toFloat(),
                intArrayOf(0xFFFFB84D.toInt(), 0xFFFF6B81.toInt()),
                floatArrayOf(0f, 1f), Shader.TileMode.CLAMP)
        }
        fgPaint.shader = grad
        glowPaint.shader = grad
        val sweep = 270f * animated
        canvas.drawArc(rect, 135f, sweep, false, glowPaint)
        canvas.drawArc(rect, 135f, sweep, false, fgPaint)
    }
}
