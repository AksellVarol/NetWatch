package com.netwatch.app;

import android.app.Fragment;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;

/**
 * Speed Test — Spec §6. Server card → dial → ping/jitter/loss strip →
 * last-6 tests → primary CTA. No settings here; gear lives in tab bar.
 */
public class SpeedTestFragment extends Fragment {

    @Override
    public View onCreateView(LayoutInflater inf, ViewGroup parent, Bundle b) {
        return inf.inflate(R.layout.fragment_speed, parent, false);
    }

    @Override
    public void onViewCreated(View v, Bundle b) {
        super.onViewCreated(v, b);

        SpeedDialView dial = v.findViewById(R.id.dial);
        dial.setValue(482f);

        ((MetricTileView) v.findViewById(R.id.strip_ping)).bindGood("PING", "24", "ms", "Tehran");
        ((MetricTileView) v.findViewById(R.id.strip_jitter)).bindGood("JITTER", "3", "ms", "low");
        ((MetricTileView) v.findViewById(R.id.strip_loss)).bindGood("LOSS", "0", "%", "none");

        ((PillView) v.findViewById(R.id.server_pill)).setState(PillView.State.HEALTHY);

        LinearLayout last = v.findViewById(R.id.last_tests);
        String[] times = {"09:41", "08:12", "Yesterday 21:03", "Yesterday 18:44", "Yesterday 12:20", "Mon 19:02"};
        String[] speeds = {"482", "461", "398", "512", "440", "375"};
        for (int i = 0; i < times.length; i++) {
            ProbeRowView row = new ProbeRowView(getActivity());
            row.bindGood("Tehran · AS1136", times[i], "TCP", speeds[i] + " Mbps");
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.topMargin = Ui.dp(getActivity(), 8);
            row.setLayoutParams(lp);
            last.addView(row);
        }

        Button btn = v.findViewById(R.id.start_btn);
        Ui.pressFeedback(btn);
        btn.setOnClickListener(x -> {
            btn.setText(getString(R.string.testing));
            dial.setValue(0f);
            // Demo: animate to a new value (real test would run sockets here)
            dial.postDelayed(() -> {
                dial.setValue(496f);
                btn.setText(getString(R.string.start_test));
            }, 900);
        });
    }
}
