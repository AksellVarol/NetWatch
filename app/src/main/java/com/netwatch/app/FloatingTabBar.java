package com.netwatch.app;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;

/**
 * FloatingTabBar — Spec §5. Height 64dp, radius 26dp, inset 14dp, #16FFFFFF.
 * Active: rounded 18dp highlight + full-opacity icon; inactive 38% opacity.
 * One animated indicator that slides (translateX), not four backgrounds.
 */
public class FloatingTabBar extends FrameLayout {

    public interface OnTabSelected { void onSelected(int index); }

    private OnTabSelected listener;
    private LinearLayout row;
    private View indicator;
    private int selected = 0;
    private final int[] icons = {R.drawable.ic_overview, R.drawable.ic_speed,
            R.drawable.ic_diagnostics, R.drawable.ic_history, R.drawable.ic_insights};
    private final String[] labels = {"Overview", "Speed", "Diagnostics", "History", "Insights"};

    public FloatingTabBar(Context c) { super(c); init(); }
    public FloatingTabBar(Context c, AttributeSet a) { super(c, a); init(); }

    private void init() {
        row = new LinearLayout(getContext());
        indicator = new View(getContext());
        setBackgroundResource(R.drawable.tab_bar_bg);
        setElevation(Ui.dp(getContext(), 8));
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        addView(row, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        indicator.setBackgroundResource(R.drawable.tab_active_bg);
        addView(indicator, new LayoutParams(0, Ui.dp(getContext(), 44), Gravity.CENTER_VERTICAL));

        for (int i = 0; i < icons.length; i++) {
            final int idx = i;
            ImageView iv = new ImageView(getContext());
            iv.setImageResource(icons[idx]);
            iv.setContentDescription(labels[idx]);
            iv.setPadding(Ui.dp(getContext(), 12), Ui.dp(getContext(), 12),
                    Ui.dp(getContext(), 12), Ui.dp(getContext(), 12));
            iv.setAlpha(idx == 0 ? 1f : 0.38f);
            iv.setClickable(true);
            iv.setFocusable(true);
            iv.setMinimumHeight(Ui.dp(getContext(), 48));
            iv.setMinimumWidth(Ui.dp(getContext(), 48));
            Ui.pressFeedback(iv);
            iv.setOnClickListener(v -> select(idx));
            row.addView(iv, new LinearLayout.LayoutParams(0, LayoutParams.MATCH_PARENT, 1f));
        }
        post(this::layoutIndicator);
    }

    public void setOnTabSelected(OnTabSelected l) { this.listener = l; }

    public void select(int idx) {
        if (idx == selected && indicator.getWidth() > 0) return;
        selected = idx;
        for (int i = 0; i < row.getChildCount(); i++) {
            row.getChildAt(i).setAlpha(i == idx ? 1f : 0.38f);
        }
        layoutIndicator();
        if (listener != null) listener.onSelected(idx);
    }

    private void layoutIndicator() {
        if (row.getChildCount() == 0) return;
        View child = row.getChildAt(selected);
        int x = child.getLeft();
        int w = child.getWidth();
        if (w == 0) { post(this::layoutIndicator); return; }
        indicator.animate().translationX(x + Ui.dp(getContext(), 4))
                .setDuration(220).start();
        LayoutParams lp = (LayoutParams) indicator.getLayoutParams();
        lp.width = w - Ui.dp(getContext(), 8);
        lp.height = Ui.dp(getContext(), 44);
        lp.leftMargin = 0;
        indicator.setLayoutParams(lp);
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        post(this::layoutIndicator);
    }
}
