package com.netwatch.app;

import android.app.Activity;
import android.app.Fragment;
import android.app.FragmentManager;
import android.os.Bundle;
import android.view.Window;

/**
 * NetWatch 2026 — MainActivity.
 * Native, zero-dependency (android.app.Activity, no AndroidX).
 * Floating chrome: content scrolls under aurora + floating tab bar.
 * Screen enter motion: translationY +12dp → 0, alpha 0→1, 320ms FastOutSlowIn.
 */
public class MainActivity extends Activity {

    private FloatingTabBar tabBar;
    private final Fragment[] fragments = {
            new OverviewFragment(), new SpeedTestFragment(), new DiagnosticsFragment(),
            new HistoryFragment(), new InsightsFragment()
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // Edge-to-edge feel: transparent status/nav over aurora
        Window w = getWindow();
        w.setStatusBarColor(0x00000000);
        w.setNavigationBarColor(0x00000000);
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            w.setStatusBarContrastEnforced(false);
            w.setNavigationBarContrastEnforced(false);
        }
        setContentView(R.layout.activity_main);

        tabBar = findViewById(R.id.tab_bar);
        tabBar.setOnTabSelected(this::show);

        FragmentManager fm = getFragmentManager();
        if (savedInstanceState == null) {
            fm.beginTransaction().add(R.id.container, fragments[0], "f0").commit();
        }
        tabBar.select(0);
    }

    private void show(int index) {
        FragmentManager fm = getFragmentManager();
        for (int i = 0; i < fragments.length; i++) {
            Fragment f = fragments[i];
            if (i == index) {
                if (!f.isAdded()) {
                    fm.beginTransaction().add(R.id.container, f, "f" + i).commit();
                } else {
                    fm.beginTransaction().show(f).commit();
                }
                // Screen enter: +12dp → 0, alpha, 320ms
                if (f.getView() != null && !Ui.reducedMotion(this)) {
                    f.getView().setTranslationY(Ui.dp(this, 12));
                    f.getView().setAlpha(0f);
                    f.getView().animate().translationY(0f).alpha(1f).setDuration(320).start();
                }
            } else if (f.isAdded()) {
                fm.beginTransaction().hide(f).commit();
            }
        }
    }
}
