package com.aksell.netwatch

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.widget.LinearLayout

/**
 * NetWatch 2026 — GlassCard (Spec §5). LinearLayout + rounded glass drawable
 * + 1dp stroke. Depth recipe (§4): fill, border, top specular edge,
 * shadow y+14dp 30dp blur 22% black (via elevation).
 * All cards are this one view with different padding.
 */
class GlassCard @JvmOverloads constructor(
    ctx: Context, attrs: AttributeSet? = null
) : LinearLayout(ctx, attrs) {

    private val topHighlight = Paint(Paint.ANTI_ALIAS_FLAG)
    private val radiusPx = Ui.dp(ctx, 28f).toFloat()

    init {
        orientation = VERTICAL
        setBackgroundResource(R.drawable.card_glass)
        val pad = Ui.dp(ctx, 18f)
        setPadding(pad, pad, pad, pad)
        elevation = Ui.dp(ctx, 6f).toFloat()
        topHighlight.color = 0x24FFFFFF
        topHighlight.strokeWidth = Ui.dp(ctx, 1f).toFloat()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val r = RectF(1f, 1f, width - 1f, height - 1f)
        canvas.drawRoundRect(r, radiusPx, radiusPx, topHighlight)
    }
}
