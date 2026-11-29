package com.netwatch.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RenderEffect;
import android.graphics.Shader;
import android.os.Build;
import android.util.AttributeSet;
import android.view.View;

/**
 * Aurora background — Spec §4.
 * 3 radial blobs, blur 52dp, alpha .42/.34/.22 behind content.
 * API 31+: real blur via RenderEffect on this layer only (never on cards).
 * API 21–30: soft radial gradients, no RenderScript dependency.
 */
public class AuroraBackgroundView extends View {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint blurPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public AuroraBackgroundView(Context c) { super(c); init(); }
    public AuroraBackgroundView(Context c, AttributeSet a) { super(c, a); init(); }

    private void init() {
        setFocusable(false);
        setClickable(false);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // Blur the background layer only — blurring cards costs a full offscreen pass/frame.
            setRenderEffect(RenderEffect.createBlurEffect(26f, 26f, Shader.TileMode.CLAMP));
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth(), h = getHeight();
        if (w == 0 || h == 0) return;

        // Canvas base
        canvas.drawColor(Ui.color(getContext(), R.color.nw_canvas));

        // Blob 1 — mint/cyan top-left, alpha .42
        drawBlob(canvas, w * 0.22f, h * 0.16f, Math.min(w, h) * 0.62f,
                Color.argb((int) (0.42f * 255), 0x0F, 0xD6, 0xA0));
        // Blob 2 — azure/violet mid-right, alpha .34
        drawBlob(canvas, w * 0.82f, h * 0.38f, Math.min(w, h) * 0.58f,
                Color.argb((int) (0.34f * 255), 0x5B, 0x8C, 0xFF));
        // Blob 3 — cyan bottom, alpha .22
        drawBlob(canvas, w * 0.50f, h * 0.88f, Math.min(w, h) * 0.66f,
                Color.argb((int) (0.22f * 255), 0x22, 0xD3, 0xEE));
    }

    private void drawBlob(Canvas canvas, float cx, float cy, float r, int color) {
        int transparent = Color.TRANSPARENT;
        RadialGradient g = new RadialGradient(cx, cy, r, color, transparent,
                Shader.TileMode.CLAMP);
        paint.setShader(g);
        canvas.drawCircle(cx, cy, r, paint);
        paint.setShader(null);
    }
}
