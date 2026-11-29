package com.netwatch.app;

import android.app.Fragment;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

/**
 * Insights — Spec §6. One hero finding (never three), one supporting chart,
 * one inline assistant bubble, one compact secondary finding,
 * three suggestion chips, ask bar pinned at bottom.
 * Content rule: every finding names cause class + measurement + action.
 */
public class InsightsFragment extends Fragment {

    @Override
    public View onCreateView(LayoutInflater inf, ViewGroup parent, Bundle b) {
        return inf.inflate(R.layout.fragment_insights, parent, false);
    }
}
