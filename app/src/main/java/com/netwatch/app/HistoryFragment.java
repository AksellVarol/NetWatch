package com.netwatch.app;

import android.app.Fragment;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;

/**
 * History — Spec §6. Range chips → latency chart with spike/outage markers →
 * 3 KPI tiles → reliability heat grid (6 days × 12h) → recent tests.
 */
public class HistoryFragment extends Fragment {

    @Override
    public View onCreateView(LayoutInflater inf, ViewGroup parent, Bundle b) {
        return inf.inflate(R.layout.fragment_history, parent, false);
    }

    @Override
    public void onViewCreated(View v, Bundle b) {
        super.onViewCreated(v, b);

        ((MetricTileView) v.findViewById(R.id.kpi_avg)).bindGood("AVG", "42", "ms", "24h");
        ((MetricTileView) v.findViewById(R.id.kpi_p95)).bindWarn("P95", "118", "ms", "peak");
        ((MetricTileView) v.findViewById(R.id.kpi_uptime)).bindGood("UPTIME", "99.2", "%", "7d");

        // Heat grid: 6 rows × 12 cols, mint→amber→rose by value (demo data)
        LinearLayout grid = v.findViewById(R.id.heat_grid);
        for (int r = 0; r < 6; r++) {
            LinearLayout row = new LinearLayout(getActivity());
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            for (int c = 0; c < 12; c++) {
                View cell = new View(getActivity());
                int v2 = (r * 7 + c * 13) % 10;
                int tint = v2 < 6 ? 0x243EE6A8 : v2 < 8 ? 0x24FFB84D : 0x24FF6B81;
                android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
                g.setColor(tint);
                g.setCornerRadius(Ui.dp(getActivity(), 4));
                cell.setBackground(g);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(getActivity(), 18), 1f);
                lp.setMargins(Ui.dp(getActivity(), 2), Ui.dp(getActivity(), 2),
                        Ui.dp(getActivity(), 2), Ui.dp(getActivity(), 2));
                cell.setLayoutParams(lp);
                row.addView(cell);
            }
            grid.addView(row, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        }

        LinearLayout recent = v.findViewById(R.id.recent_list);
        String[] t = {"09:41", "08:12", "Yesterday 21:03"};
        String[] s = {"482 Mbps", "461 Mbps", "398 Mbps"};
        for (int i = 0; i < t.length; i++) {
            ProbeRowView row = new ProbeRowView(getActivity());
            row.bindGood("Tehran · AS1136", t[i], "TCP", s[i]);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.topMargin = Ui.dp(getActivity(), 8);
            row.setLayoutParams(lp);
            recent.addView(row);
        }
    }
}
