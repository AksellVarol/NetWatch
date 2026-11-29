package com.netwatch.app;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * ProbeRow — Spec §5. Dot-square (30dp, 11dp radius, 14% tint) · title+subtitle ·
 * method chip · value. Value colour = state colour; chip always neutral.
 */
public class ProbeRowView extends LinearLayout {

    private TextView title, subtitle, value;
    private PillView chip;
    private android.view.View dot;

    public ProbeRowView(Context c) { super(c); init(); }
    public ProbeRowView(Context c, AttributeSet a) { super(c, a); init(); }

    private void init() {
        LayoutInflater.from(getContext()).inflate(R.layout.item_probe_row, this, true);
        title = findViewById(R.id.row_title);
        subtitle = findViewById(R.id.row_subtitle);
        value = findViewById(R.id.row_value);
        chip = findViewById(R.id.row_chip);
        dot = findViewById(R.id.row_dot);
        Ui.applyInter(value, 700);
    }

    public void bind(String t, String s, String method, String v, int stateColorRes, int dotTint) {
        title.setText(t);
        subtitle.setText(s);
        chip.setText(method);
        chip.setState(PillView.State.NEUTRAL); // never competes with value
        value.setText(v);
        value.setTextColor(Ui.color(getContext(), stateColorRes));

        GradientDrawable g = new GradientDrawable();
        g.setColor(dotTint);
        g.setCornerRadius(Ui.dp(getContext(), 11));
        dot.setBackground(g);
    }

    public void bindGood(String t, String s, String m, String v) {
        bind(t, s, m, v, R.color.nw_mint_text, 0x243EE6A8);
    }
    public void bindWarn(String t, String s, String m, String v) {
        bind(t, s, m, v, R.color.nw_amber_text, 0x24FFB84D);
    }
    public void bindDanger(String t, String s, String m, String v) {
        bind(t, s, m, v, R.color.nw_rose_text, 0x24FF6B81);
    }
}
