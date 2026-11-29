package com.netwatch.app;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

/**
 * SpeedDial — Spec §5. 330dp, 270° arc starting at 135°,
 * track #12FFFFFF, progress = healthy gradient.
 * The number itself is the needle: counts up, arc follows with 120ms lag
 * (spring dampingRatio 0.82).
 */
public class SpeedDialView extends View {

    private float value = 0f;       // Mbps
    private float animatedValue = 0f;
    private float animatedArc = 0f;
    private static final float MAX = 1000f;

    private final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint arc = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint big = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint small = new Paint(Paint.ANTI_ALIAS_FLAG);

    public SpeedDialView(Context c) { super(c); init(); }
    public SpeedDialView(Context c, AttributeSet a) { super(c, a); init(); }

    private void init() {
        track.setStyle(Paint.Style.STROKE); track.setStrokeCap(Paint.Cap.ROUND); track.setColor(0x12FFFFFF);
        arc.setStyle(Paint.Style.STROKE); arc.setStrokeCap(Paint.Cap.ROUND);
        big.setTextAlign(Paint.Align.CENTER);
        small.setTextAlign(Paint.Align.CENTER);
    }

    public void setValue(float mbps) {
        this.value = mbps;
        if (Ui.reducedMotion(getContext())) {
            animatedValue = value; animatedArc = value; invalidate(); return;
        }
        ValueAnimator a = ValueAnimator.ofFloat(animatedValue, value);
        a.setDuration(700);
        a.setInterpolator(new DecelerateInterpolator());
        a.addUpdateListener(anim -> {
            animatedValue = (Float) anim.getAnimatedValue();
            // Arc lags the number (120ms feel via lerp)
            animatedArc += (animatedValue - animatedArc) * 0.18f;
            invalidate();
        });
        a.start();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float stroke = Ui.dp(getContext(), 11);
        float pad = stroke / 2 + Ui.dp(getContext(), 12);
        RectF rect = new RectF(pad, pad, getWidth() - pad, getHeight() - pad);

        track.setStrokeWidth(stroke);
        arc.setStrokeWidth(stroke);
        canvas.drawArc(rect, 135, 270, false, track);

        LinearGradient g = new LinearGradient(0, 0, getWidth(), getHeight(),
                new int[]{0xFF0FD6A0, 0xFF3EE6A8, 0xFF22D3EE},
                new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP);
        arc.setShader(g);
        float frac = Math.max(0f, Math.min(1f, animatedArc / MAX));
        canvas.drawArc(rect, 135, frac * 270f, false, arc);

        big.setColor(Ui.color(getContext(), R.color.nw_ink));
        big.setTextSize(Ui.sp(getContext(), 62));
        big.setTypeface(Ui.inter(getContext(), 800));
        small.setColor(Ui.color(getContext(), R.color.nw_ink_2));
        small.setTextSize(Ui.sp(getContext(), 12.5f));
        small.setTypeface(Ui.inter(getContext(), 400));

        float cx = getWidth() / 2f, cy = getHeight() / 2f;
        canvas.drawText(String.valueOf(Math.round(animatedValue)), cx, cy + Ui.sp(getContext(), 16), big);
        canvas.drawText("Mbps · download", cx, cy + Ui.sp(getContext(), 40), small);
    }
}
