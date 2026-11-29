package com.aksell.netwatch

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.util.AttributeSet
import android.view.Gravity
import android.view.View
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

/**
 * NetWatch 2026 — SegmentedControl (Spec §5). Track + thumb with overshoot 220ms.
 */
class SegmentedControl @JvmOverloads constructor(
    ctx: Context, attrs: AttributeSet? = null
) : FrameLayout(ctx, attrs) {

    interface OnRangeSelected { fun onSelected(range: String) }

    var listener: OnRangeSelected? = null
    private val row = LinearLayout(ctx)
    private val thumb = View(ctx)
    private val items = arrayOf("Today", "Week", "Month")
    private var selected = 0

    init {
        setBackgroundResource(R.drawable.seg_track)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        addView(row, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        val g = GradientDrawable().apply {
            setColor(0x16FFFFFF)
            cornerRadius = Ui.dp(ctx, 999f).toFloat()
        }
        thumb.background = g
        addView(thumb, LayoutParams(0, Ui.dp(ctx, 36f), Gravity.CENTER_VERTICAL))
        for (i in items.indices) {
            val idx = i
            val tv = TextView(ctx)
            tv.text = items[idx]
            tv.gravity = Gravity.CENTER
            tv.textSize = 12.5f
            tv.setTextColor(if (idx == 0) Ui.color("#F6F8FB") else Ui.color("#9AA3B2"))
            tv.minimumHeight = Ui.dp(ctx, 48f)
            tv.isClickable = true
            tv.isFocusable = true
            Ui.pressFeedback(tv)
            tv.setOnClickListener { select(idx) }
            row.addView(tv, LinearLayout.LayoutParams(0, LayoutParams.MATCH_PARENT, 1f))
        }
        post { layoutThumb() }
    }

    private fun select(idx: Int) {
        selected = idx
        for (i in 0 until row.childCount) {
            (row.getChildAt(i) as TextView).setTextColor(
                if (i == idx) Ui.color("#F6F8FB") else Ui.color("#9AA3B2"))
        }
        layoutThumb()
        listener?.onSelected(items[idx])
    }

    private fun layoutThumb() {
        if (row.childCount == 0) return
        val child = row.getChildAt(selected)
        val x = child.left; val w = child.width
        if (w == 0) { post { layoutThumb() }; return }
        thumb.animate().translationX(x + Ui.dp(context, 4f).toFloat())
            .setDuration(220).setInterpolator(OvershootInterpolator(1.1f)).start()
        val lp = thumb.layoutParams as LayoutParams
        lp.width = w - Ui.dp(context, 8f)
        lp.height = Ui.dp(context, 36f)
        thumb.layoutParams = lp
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        super.onSizeChanged(w, h, ow, oh)
        post { layoutThumb() }
    }
}
