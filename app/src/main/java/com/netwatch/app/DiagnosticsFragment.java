package com.netwatch.app;

import android.app.Fragment;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;

/**
 * Diagnostics — Spec §6. Score card with two warning chips → three group rows
 * (International / Domestic / Messengers) → last run's probe rows, problem row amber.
 * Group rows are the only navigable rows; probes expand in place.
 */
public class DiagnosticsFragment extends Fragment {

    @Override
    public View onCreateView(LayoutInflater inf, ViewGroup parent, Bundle b) {
        return inf.inflate(R.layout.fragment_diagnostics, parent, false);
    }

    @Override
    public void onViewCreated(View v, Bundle b) {
        super.onViewCreated(v, b);

        LinearLayout groups = v.findViewById(R.id.group_list);
        addGroup(groups, "International", "12 probes · 2 warnings", false);
        addGroup(groups, "Domestic", "18 probes · all healthy", true);
        addGroup(groups, "Messengers", "12 probes · 1 warning", false);

        LinearLayout probes = v.findViewById(R.id.probe_list);
        addProbe(probes, "Cloudflare 1.1.1.1", "Frankfurt", "ICMP", "18 ms", true);
        addProbe(probes, "Google 8.8.8.8", "Frankfurt", "ICMP", "21 ms", true);
        addProbe(probes, "Telegram DC", "EU · 149.154.167.50", "TCP", "118 ms", false);
        addProbe(probes, "WhatsApp", "EU edge", "TCP", "34 ms", true);
    }

    private void addGroup(LinearLayout parent, String t, String s, boolean healthy) {
        ProbeRowView row = new ProbeRowView(getActivity());
        if (healthy) row.bindGood(t, s, "GROUP", "● Healthy");
        else row.bindWarn(t, s, "GROUP", "▲ Degraded");
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(getActivity(), 8);
        row.setLayoutParams(lp);
        parent.addView(row);
    }

    private void addProbe(LinearLayout parent, String t, String s, String m, String val, boolean good) {
        ProbeRowView row = new ProbeRowView(getActivity());
        if (good) row.bindGood(t, s, m, val); else row.bindWarn(t, s, m, val);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(getActivity(), 8);
        row.setLayoutParams(lp);
        parent.addView(row);
    }
}
