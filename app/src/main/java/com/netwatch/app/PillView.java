package com.netwatch.app;

import android.content.Context;
import android.util.AttributeSet;
import android.widget.TextView;

/**
 * Pill — Spec §5. g healthy · a warning · r danger · w neutral.
 * 14% tint fill, 24% tint border, 9sp/700.
 */
public class PillView extends TextView {

    public enum State { HEALTHY, WARNING, DANGER, NEUTRAL }

    public PillView(Context c) { super(c); init(); }
    public PillView(Context c, AttributeSet a) { super(c, a); init(); }

    private void init() {
        setTextSize(9f);
        setTypeface(Ui.inter(getContext(), 700));
        int padH = Ui.dp(getContext(), 10), padV = Ui.dp(getContext(), 6);
        setPadding(padH, padV, padH, padV);
        setState(State.NEUTRAL);
    }

    public void setState(State s) {
        switch (s) {
            case HEALTHY:
                setBackgroundResource(R.drawable.pill_healthy);
                setTextColor(Ui.color(getContext(), R.color.nw_mint_text));
                break;
            case WARNING:
                setBackgroundResource(R.drawable.pill_warning);
                setTextColor(Ui.color(getContext(), R.color.nw_amber_text));
                break;
            case DANGER:
                setBackgroundResource(R.drawable.pill_danger);
                setTextColor(Ui.color(getContext(), R.color.nw_rose_text));
                break;
            default:
                setBackgroundResource(R.drawable.pill_neutral);
                setTextColor(Ui.color(getContext(), R.color.nw_ink_2));
                break;
        }
    }
}
