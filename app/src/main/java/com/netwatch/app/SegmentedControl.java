package com.netwatch.app;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * SegmentedControl / RangeChips — Spec §5.
 * Track #0EFFFFFF, thumb #16FFFFFF + inner highlight.
 * Thumb animates with ValueAnimator + OvershootInterpolator(1.1f), 220ms.
 */
public class SegmentedControl extends FrameLayout {

    public interface OnRangeSelected { void onSelected(String range); }

    private OnRangeSelected listener;
    private LinearLayout row;
    private View thumb;
    private final String[] items = {"Today", "Week", "Month"};
    private int selected = 0;

    public SegmentedControl(Context c) { super(c); init(); }
    public SegmentedControl(Context c, AttributeSet a) { super(c, a); init(); }

    private void init() {
        row = new LinearLayout(getContext());
        thumb = new View(getContext());
        setBackgroundResource(R.drawable.seg_track);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        addView(row, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        GradientDrawable g = new GradientDrawable();
        g.setColor(0x16FFFFFF);
        g.setCornerRadius(Ui.dp(getContext(), 999));
        thumb.setBackground(g);
        addView(thumb, new LayoutParams(0, Ui.dp(getContext(), 36), Gravity.CENTER_VERTICAL));

        for (int i = 0; i < items.length; i++) {
            final int idx = i;
            TextView tv = new TextView(getContext());
            tv.setText(items[idx]);
            tv.setGravity(Gravity.CENTER);
            tv.setTextSize(12.5f);
            tv.setTextColor(idx == 0 ? Ui.color(getContext(), R.color.nw_ink)
                    : Ui.color(getContext(), R.color.nw_ink_2));
            tv.setMinimumHeight(Ui.dp(getContext(), 48));
            tv.setClickable(true);
            tv.setFocusable(true);
            Ui.pressFeedback(tv);
            tv.setOnClickListener(v -> select(idx));
            row.addView(tv, new LinearLayout.LayoutParams(0, LayoutParams.MATCH_PARENT, 1f));
        }
        post(this::layoutThumb);
    }

    public void setOnRangeSelected(OnRangeSelected l) { this.listener = l; }

    private void select(int idx) {
        selected = idx;
        for (int i = 0; i < row.getChildCount(); i++) {
            ((TextView) row.getChildAt(i)).setTextColor(
                    i == idx ? Ui.color(getContext(), R.color.nw_ink)
                            : Ui.color(getContext(), R.color.nw_ink_2));
        }
        layoutThumb();
        if (listener != null) listener.onSelected(items[idx]);
    }

    private void layoutThumb() {
        if (row.getChildCount() == 0) return;
        View child = row.getChildAt(selected);
        int x = child.getLeft(), w = child.getWidth();
        if (w == 0) { post(this::layoutThumb); return; }
        thumb.animate().translationX(x + Ui.dp(getContext(), 4))
                .setDuration(220).setInterpolator(new OvershootInterpolator(1.1f)).start();
        LayoutParams lp = (LayoutParams) thumb.getLayoutParams();
        lp.width = w - Ui.dp(getContext(), 8);
        lp.height = Ui.dp(getContext(), 36);
        thumb.setLayoutParams(lp);
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        post(this::layoutThumb);
    }
}
