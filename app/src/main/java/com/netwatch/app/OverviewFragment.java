package com.netwatch.app;

import android.app.Fragment;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;

/**
 * Overview — Spec §6. Hero (ring + verdict + 3 stats) → segmented →
 * 2 download/upload tiles → live-probe list (top 3, "See all 42" footer).
 * One question: is my internet fine right now?
 * List rows: 60ms stagger, 240ms each.
 */
public class OverviewFragment extends Fragment {

    @Override
    public View onCreateView(LayoutInflater inf, ViewGroup parent, Bundle b) {
        return inf.inflate(R.layout.fragment_overview, parent, false);
    }

    @Override
    public void onViewCreated(View v, Bundle b) {
        super.onViewCreated(v, b);

        GaugeView ring = v.findViewById(R.id.hero_ring);
        ring.setProgress(0.94f);

        ((MetricTileView) v.findViewById(R.id.tile_ping)).bindGood("PING", "24", "ms", "stable");
        ((MetricTileView) v.findViewById(R.id.tile_jitter)).bindGood("JITTER", "3", "ms", "low");
        ((MetricTileView) v.findViewById(R.id.tile_loss)).bindGood("LOSS", "0", "%", "none");

        ((MetricTileView) v.findViewById(R.id.tile_download)).bindGood("DOWNLOAD", "482", "Mbps", "Tehran");
        ((MetricTileView) v.findViewById(R.id.tile_upload)).bindDefault("UPLOAD", "96", "Mbps", "Tehran");

        LinearLayout list = v.findViewById(R.id.probe_list);
        addProbe(list, "Cloudflare", "1.1.1.1 · Frankfurt", "ICMP", "18 ms", true, 0);
        addProbe(list, "Google DNS", "8.8.8.8 · Frankfurt", "ICMP", "21 ms", true, 1);
        addProbe(list, "Telegram", "149.154.167.50 · EU", "TCP", "34 ms", true, 2);

        SegmentedControl seg = v.findViewById(R.id.range_seg);
        seg.setOnRangeSelected(r -> { /* TODO: reload range */ });
    }

    private void addProbe(LinearLayout parent, String t, String s, String m, String val,
                          boolean good, int idx) {
        ProbeRowView row = new ProbeRowView(getActivity());
        if (good) row.bindGood(t, s, m, val); else row.bindWarn(t, s, m, val);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(getActivity(), 8);
        row.setLayoutParams(lp);
        parent.addView(row);
        // 60ms stagger, 240ms each
        if (!Ui.reducedMotion(getActivity())) {
            row.setTranslationY(Ui.dp(getActivity(), 12));
            row.setAlpha(0f);
            row.animate().translationY(0f).alpha(1f).setDuration(240)
                    .setStartDelay(idx * 60L).start();
        }
    }
}
