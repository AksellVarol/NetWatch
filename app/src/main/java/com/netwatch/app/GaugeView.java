package com.netwatch.app;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

/**
 * HeroRing — Spec §5. Same GaugeView, three changes:
 * stroke 11dp (was 26px), ROUND cap, three-stop healthy gradient,
 * blurred copy underneath at 55% alpha for glow.
 * Motion: spring stiffness 220, dampingRatio 0.82, 900ms on load.
 */
public class GaugeView extends View {

    private float progress = 0f;      // 0..1 target
    private float animated = 0f;
    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint arcPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint subPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public GaugeView(Context c) { super(c); init(); }
    public GaugeView(Context c, AttributeSet a) { super(c, a); init(); }

    private void init() {
        trackPaint.setStyle(Paint.Style.STROKE);
        trackPaint.setStrokeCap(Paint.Cap.ROUND);
        trackPaint.setColor(0x12FFFFFF);
        arcPaint.setStyle(Paint.Style.STROKE);
        arcPaint.setStrokeCap(Paint.Cap.ROUND);
        glowPaint.setStyle(Paint.Style.STROKE);
        glowPaint.setStrokeCap(Paint.Cap.ROUND);
        glowPaint.setColor(0x8C3EE6A8); // 55% alpha glow
        glowPaint.setMaskFilter(new BlurMaskFilter(Ui.dp(getContext(), 7), BlurMaskFilter.Blur.NORMAL));
        textPaint.setTextAlign(Paint.Align.CENTER);
        subPaint.setTextAlign(Paint.Align.CENTER);
        setContentDescription(getContext().getString(R.string.health_94));
    }

    public void setProgress(float p) {
        this.progress = Math.max(0f, Math.min(1f, p));
        if (Ui.reducedMotion(getContext())) {
            animated = progress;
            invalidate();
            return;
        }
        ValueAnimator a = ValueAnimator.ofFloat(animated, progress);
        a.setDuration(900);
        a.setInterpolator(new DecelerateInterpolator(1.2f));
        a.addUpdateListener(anim -> { animated = (Float) anim.getAnimatedValue(); invalidate(); });
        a.start();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float stroke = Ui.dp(getContext(), 11);
        float pad = stroke / 2 + Ui.dp(getContext(), 10);
        RectF rect = new RectF(pad, pad, getWidth() - pad, getHeight() - pad);

        trackPaint.setStrokeWidth(stroke);
        arcPaint.setStrokeWidth(stroke);
        glowPaint.setStrokeWidth(stroke);

        // Track
        canvas.drawArc(rect, -90, 360, false, trackPaint);

        // Healthy gradient: #0FD6A0 → #3EE6A8 → #22D3EE (135°)
        LinearGradient grad = new LinearGradient(0, 0, getWidth(), getHeight(),
                new int[]{0xFF0FD6A0, 0xFF3EE6A8, 0xFF22D3EE},
                new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP);
        arcPaint.setShader(grad);
        glowPaint.setShader(grad);

        float sweep = animated * 360f;
        // Glow copy underneath
        canvas.drawArc(rect, -90, sweep, false, glowPaint);
        // Main arc
        canvas.drawArc(rect, -90, sweep, false, arcPaint);

        // Center number — Metric XL feel, tnum
        int score = Math.round(animated * 100f);
        textPaint.setColor(Ui.color(getContext(), R.color.nw_ink));
        textPaint.setTextSize(Ui.sp(getContext(), 62));
        textPaint.setTypeface(Ui.inter(getContext(), 800));
        subPaint.setColor(Ui.color(getContext(), R.color.nw_ink_2));
        subPaint.setTextSize(Ui.sp(getContext(), 10.5f));
        subPaint.setTypeface(Ui.inter(getContext(), 400));

        float cx = getWidth() / 2f;
        float cy = getHeight() / 2f;
        canvas.drawText(String.valueOf(score), cx, cy + Ui.sp(getContext(), 18), textPaint);
        canvas.drawText("HEALTH SCORE", cx, cy + Ui.sp(getContext(), 42), subPaint);
    }
}
