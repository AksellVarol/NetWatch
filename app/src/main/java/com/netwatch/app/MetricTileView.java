package com.netwatch.app;

import android.content.Context;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * MetricTile — Spec §5. include layout, 4 params: label · value · unit · footnote.
 * States: default, good, warn, danger → only value colour + label icon change.
 */
public class MetricTileView extends LinearLayout {

    private TextView label, value, unit, footnote;

    public MetricTileView(Context c) { super(c); init(); }
    public MetricTileView(Context c, AttributeSet a) { super(c, a); init(); }

    private void init() {
        LayoutInflater.from(getContext()).inflate(R.layout.item_metric_tile, this, true);
        label = findViewById(R.id.tile_label);
        value = findViewById(R.id.tile_value);
        unit = findViewById(R.id.tile_unit);
        footnote = findViewById(R.id.tile_footnote);
        Ui.applyInter(value, 800);
        Ui.applyInter(label, 700);
    }

    public void bind(String l, String v, String u, String f, int valueColorRes) {
        label.setText(l);
        value.setText(v);
        unit.setText(u);
        footnote.setText(f);
        value.setTextColor(Ui.color(getContext(), valueColorRes));
        // Survive fontScale 1.3: single line + ellipsize guard (see layout)
        value.setMaxLines(1);
    }

    public void bindGood(String l, String v, String u, String f) {
        bind(l, v, u, f, R.color.nw_mint_text);
    }
    public void bindWarn(String l, String v, String u, String f) {
        bind(l, v, u, f, R.color.nw_amber_text);
    }
    public void bindDanger(String l, String v, String u, String f) {
        bind(l, v, u, f, R.color.nw_rose_text);
    }
    public void bindDefault(String l, String v, String u, String f) {
        bind(l, v, u, f, R.color.nw_ink);
    }
}
