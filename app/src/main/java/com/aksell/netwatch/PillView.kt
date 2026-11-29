package com.aksell.netwatch

import android.content.Context
import android.util.AttributeSet
import android.widget.TextView

/**
 * NetWatch 2026 — Pill (Spec §5). g healthy · a warning · r danger · w neutral.
 * 14% tint fill, 24% tint border, 9sp/700.
 */
class PillView @JvmOverloads constructor(
    ctx: Context, attrs: AttributeSet? = null
) : TextView(ctx, attrs) {

    enum class State { HEALTHY, WARNING, DANGER, NEUTRAL }

    init {
        textSize = 9f
        typeface = Ui.inter(ctx, 700)
        val padH = Ui.dp(ctx, 10f); val padV = Ui.dp(ctx, 6f)
        setPadding(padH, padV, padH, padV)
        setState(State.NEUTRAL)
    }

    fun setState(s: State) {
        when (s) {
            State.HEALTHY -> {
                setBackgroundResource(R.drawable.pill_healthy)
                setTextColor(Ui.color("#3EE6A8"))
            }
            State.WARNING -> {
                setBackgroundResource(R.drawable.pill_warning)
                setTextColor(Ui.color("#FFB84D"))
            }
            State.DANGER -> {
                setBackgroundResource(R.drawable.pill_danger)
                setTextColor(Ui.color("#FF6B81"))
            }
            State.NEUTRAL -> {
                setBackgroundResource(R.drawable.pill_neutral)
                setTextColor(Ui.color("#9AA3B2"))
            }
        }
    }
}
