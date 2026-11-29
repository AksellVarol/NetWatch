package com.netwatch.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.widget.LinearLayout;

/**
 * GlassCard — Spec §5. FrameLayout + rounded gradient drawable + 1dp stroke.
 * Depth recipe (§4): fill #14FFFFFF, border 1dp #16FFFFFF,
 * top edge inset +1dp #24FFFFFF (specular), shadow y+14dp 30dp blur 22% black.
 * All cards are this one view with different padding.
 */
public class GlassCard extends LinearLayout {

    private final Paint topHighlight = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float radiusPx;

    public GlassCard(Context c) { super(c); radiusPx = Ui.dp(c, 28); init(); }
    public GlassCard(Context c, AttributeSet a) { super(c, a); radiusPx = Ui.dp(c, 28); init(); }

    private void init() {
        setOrientation(VERTICAL);
        setBackgroundResource(R.drawable.card_glass);
        int pad = Ui.dp(getContext(), 18);
        setPadding(pad, pad, pad, pad);
        // Soft shadow (API 21+ elevation)
        setElevation(Ui.dp(getContext(), 6));
        topHighlight.setColor(0x24FFFFFF);
        topHighlight.setStrokeWidth(Ui.dp(getContext(), 1));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        // Specular top edge: inset 0 +1dp
        RectF r = new RectF(1, 1, getWidth() - 1, getHeight() - 1);
        canvas.drawRoundRect(r, radiusPx, radiusPx, topHighlight);
    }
}
