package com.aksell.netwatch

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import android.view.animation.DecelerateInterpolator

/**
 * NetWatch 2026 — SpeedDial (Spec §5). 270° arc from 135°, healthy gradient.
 * Number counts up, arc lags (spring 0.82 feel).
 */
class SpeedDialView @JvmOverloads constructor(
    ctx: Context, attrs: AttributeSet? = null
) : View(ctx, attrs) {

    var value: Float = 0f
        set(v) { field = v; animateTo(v) }

    private var animatedValue = 0f
    private var animatedArc = 0f
    private val MAX = 1000f

    private val track = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; color = 0x12FFFFFF
    }
    private val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND
    }
    private val big = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val small = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }

    private fun animateTo(target: Float) {
        if (Ui.reducedMotion(context)) { animatedValue = target; animatedArc = target; invalidate(); return }
        ValueAnimator.ofFloat(animatedValue, target).apply {
            duration = 700
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                val v = it.animatedValue as Float
                this@SpeedDialView.animatedValue = v
                animatedArc += (v - animatedArc) * 0.18f
                invalidate()
            }
            start()
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val stroke = Ui.dp(context, 11f).toFloat()
        val pad = stroke / 2 + Ui.dp(context, 12f)
        val rect = RectF(pad, pad, width - pad, height - pad)
        track.strokeWidth = stroke
        arc.strokeWidth = stroke
        canvas.drawArc(rect, 135f, 270f, false, track)
        arc.shader = LinearGradient(0f, 0f, width.toFloat(), height.toFloat(),
            intArrayOf(0xFF0FD6A0.toInt(), 0xFF3EE6A8.toInt(), 0xFF22D3EE.toInt()),
            floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
        val frac = (animatedArc / MAX).coerceIn(0f, 1f)
        canvas.drawArc(rect, 135f, frac * 270f, false, arc)

        big.color = Ui.color("#F6F8FB")
        big.textSize = Ui.sp(context, 62f)
        big.typeface = Ui.inter(context, 800)
        small.color = Ui.color("#9AA3B2")
        small.textSize = Ui.sp(context, 12.5f)
        small.typeface = Ui.inter(context, 400)
        val cx = width / 2f; val cy = height / 2f
        canvas.drawText("${Math.round(animatedValue)}", cx, cy + Ui.sp(context, 16f), big)
        canvas.drawText("Mbps · download", cx, cy + Ui.sp(context, 40f), small)
    }
}
