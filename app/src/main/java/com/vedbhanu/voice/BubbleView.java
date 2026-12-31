package com.vedbhanu.voice;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;

/** The round button. Tap to talk, tap again to stop, drag to move. */
@SuppressLint("ViewConstructor")
final class BubbleView extends View {
    enum State { IDLE, LISTENING, WORKING }
    interface Drag { void moved(int dx, int dy, boolean finished); }

    private static final int DARK = 0xFF15171A, AMBER = 0xFFFFB81C;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Drag drag;
    private final int slop;
    private State state = State.IDLE;
    private float level, downX, downY, lastX, lastY;
    private boolean dragging;

    BubbleView(Context c, Drag d) {
        super(c);
        drag = d;
        slop = ViewConfiguration.get(c).getScaledTouchSlop();
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        setClickable(true);
        setState(State.IDLE);
    }

    void setState(State s) {
        state = s;
        level = 0;
        setContentDescription(getContext().getString(s == State.IDLE ? R.string.bubble_start
                : s == State.LISTENING ? R.string.bubble_stop : R.string.bubble_working));
        invalidate();
    }

    void setLevel(float l) {
        level = Math.max(l, level * 0.7f);
        invalidate();
    }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), m = w / 2f, r = w * 0.38f;
        boolean on = state == State.LISTENING;
        if (on) {
            fill.setColor(0x55FFB81C);
            c.drawCircle(m, m, r + (m - r) * Math.min(1f, 0.25f + level), fill);
        }
        fill.setColor(on ? AMBER : DARK);
        c.drawCircle(m, m, r, fill);
        line.setColor(AMBER);
        line.setStrokeWidth(w * 0.025f);
        if (!on) c.drawCircle(m, m, r, line);
        if (on) {
            fill.setColor(DARK);
            float q = r * 0.36f;
            c.drawRoundRect(m - q, m - q, m + q, m + q, q * 0.3f, q * 0.3f, fill);
        } else if (state == State.WORKING) {
            fill.setColor(AMBER);
            for (int i = -1; i <= 1; i++) c.drawCircle(m + i * r * 0.42f, m, r * 0.12f, fill);
        } else {
            fill.setColor(AMBER);
            float u = r * 0.2f;
            c.drawRoundRect(m - u, m - r * 0.56f, m + u, m + r * 0.12f, u, u, fill);
            line.setStrokeWidth(r * 0.11f);
            c.drawArc(m - r * 0.38f, m - r * 0.42f, m + r * 0.38f, m + r * 0.32f, 10, 160, false, line);
            c.drawLine(m, m + r * 0.34f, m, m + r * 0.54f, line);
        }
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = lastX = e.getRawX();
                downY = lastY = e.getRawY();
                dragging = false;
                return true;
            case MotionEvent.ACTION_MOVE:
                if (!dragging && Math.hypot(e.getRawX() - downX, e.getRawY() - downY) > slop) dragging = true;
                if (dragging) {
                    drag.moved(Math.round(e.getRawX() - lastX), Math.round(e.getRawY() - lastY), false);
                    lastX = e.getRawX();
                    lastY = e.getRawY();
                }
                return true;
            case MotionEvent.ACTION_UP:
                if (dragging) drag.moved(0, 0, true); else performClick();
                return true;
            case MotionEvent.ACTION_CANCEL:
                if (dragging) drag.moved(0, 0, true);
                return true;
            default:
                return super.onTouchEvent(e);
        }
    }

    @Override public boolean performClick() { return super.performClick(); }
}
