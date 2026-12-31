package com.vedbhanu.voice;

import android.Manifest;
import android.accessibilityservice.AccessibilityService;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Shows the bubble while a keyboard is open and types what was said into the focused field.
 * Screen content is used only to find that field and the keyboard's position; nothing is stored or sent.
 */
public final class BubbleService extends AccessibilityService implements Dictation.Listener {
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable refresh = this::refresh;
    private final Runnable hidePanel = this::hidePanel;
    private WindowManager wm;
    private Prefs prefs;
    private Dictation dictation;
    private TextInserter inserter;
    private BubbleView bubble;
    private LinearLayout panel;
    private TextView live, cancel;
    private WindowManager.LayoutParams bubbleAt, panelAt;
    private boolean bubbleShown, panelShown;
    private int size, keyboardTop;

    @Override protected void onServiceConnected() {
        tearDown(); // Android can reconnect the same service object after dropping its windows
        wm = getSystemService(WindowManager.class);
        prefs = new Prefs(this);
        dictation = new Dictation(this);
        inserter = new TextInserter(this);
        size = dp(64);
        bubble = new BubbleView(this, this::moved);
        bubble.setOnClickListener(v -> toggle());
        bubbleAt = overlay(size, size);
        buildPanel();
        refresh();
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent e) {
        main.removeCallbacks(refresh);
        main.postDelayed(refresh, 80);
    }

    @Override public void onInterrupt() { }

    @Override public boolean onUnbind(Intent i) {
        tearDown();
        return super.onUnbind(i);
    }

    private void tearDown() {
        main.removeCallbacks(refresh);
        main.removeCallbacks(hidePanel);
        if (dictation != null) dictation.shutdown();
        dictation = null;
        hide(bubble, bubbleShown);
        hide(panel, panelShown);
        bubbleShown = panelShown = false;
    }

    // ---- When and where the bubble shows

    private void refresh() {
        if (dictation == null) return;
        Rect keyboard = keyboard();
        if (keyboard != null) keyboardTop = keyboard.top;
        boolean wanted = dictation.busy() || (keyboard != null && !inPasswordField());
        if (!wanted) {
            hide(bubble, bubbleShown);
            bubbleShown = false;
            return;
        }
        if (keyboardTop == 0) keyboardTop = screen().heightPixels;
        place();
        if (!bubbleShown) {
            wm.addView(bubble, bubbleAt);
            bubbleShown = true;
        }
    }

    private Rect keyboard() {
        for (AccessibilityWindowInfo w : getWindows()) {
            if (w.getType() != AccessibilityWindowInfo.TYPE_INPUT_METHOD) continue;
            Rect r = new Rect();
            w.getBoundsInScreen(r);
            if (r.height() > dp(80)) return r;
        }
        return null;
    }

    private boolean inPasswordField() {
        AccessibilityNodeInfo f = findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
        return f != null && f.isPassword();
    }

    private void place() {
        DisplayMetrics d = screen();
        int x = prefs.x() < 0 ? d.widthPixels - size - dp(8) : prefs.x();
        int lift = prefs.lift() < 0 ? size + dp(64) : prefs.lift();
        moveTo(x, keyboardTop - lift);
    }

    private void moveTo(int x, int y) {
        DisplayMetrics d = screen();
        x = Math.max(0, Math.min(x, d.widthPixels - size));
        y = Math.max(dp(32), Math.min(y, d.heightPixels - size));
        if (x == bubbleAt.x && y == bubbleAt.y) return;
        bubbleAt.x = x;
        bubbleAt.y = y;
        if (bubbleShown) wm.updateViewLayout(bubble, bubbleAt);
        placePanel();
    }

    private void moved(int dx, int dy, boolean finished) {
        moveTo(bubbleAt.x + dx, bubbleAt.y + dy);
        if (finished) prefs.setPlace(bubbleAt.x, Math.max(0, keyboardTop - bubbleAt.y));
    }

    // ---- Talking

    private void toggle() {
        bubble.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
        if (dictation.busy()) {
            bubble.setState(BubbleView.State.WORKING);
            dictation.stop();
            return;
        }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            say(getString(R.string.need_mic));
            startActivity(new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            return;
        }
        bubble.setState(BubbleView.State.LISTENING);
        showPanel(getString(R.string.listening), true);
        dictation.start("en", new WordList(prefs.words()), this);
    }

    /** A short message in our own card: Android drops toasts from apps without notification permission. */
    private void say(String message) {
        if (dictation.busy()) {
            live.setText(message);
            return;
        }
        showPanel(message, false);
        main.postDelayed(hidePanel, 3500);
    }

    private void showPanel(String text, boolean cancellable) {
        main.removeCallbacks(hidePanel);
        live.setText(text);
        cancel.setVisibility(cancellable ? View.VISIBLE : View.GONE);
        panel.setPadding(dp(16), dp(12), dp(16), dp(cancellable ? 4 : 12));
        placePanel();
        if (panelShown) return;
        wm.addView(panel, panelAt);
        panelShown = true;
    }

    private void hidePanel() {
        main.removeCallbacks(hidePanel);
        hide(panel, panelShown);
        panelShown = false;
    }

    private void cancel() {
        dictation.cancel();
        idle();
    }

    private void idle() {
        bubble.setState(BubbleView.State.IDLE);
        hidePanel();
        refresh();
    }

    @Override public void onLive(String text) { if (!text.isEmpty()) live.setText(text); }
    @Override public void onLevel(float level) { bubble.setLevel(level); }

    @Override public void onLimit() {
        bubble.setState(BubbleView.State.WORKING);
        say(getString(R.string.limit));
    }

    @Override public void onDone(String text, String error) {
        idle();
        if (text.isEmpty()) say(error != null ? error : getString(R.string.heard_nothing));
        else if (inserter.insert(text) == TextInserter.Result.COPIED) say(getString(R.string.copied));
    }

    // ---- Windows

    private void buildPanel() {
        panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(16), dp(12), dp(16), dp(4));
        GradientDrawable card = new GradientDrawable();
        card.setColor(0xF215171A);
        card.setCornerRadius(dp(16));
        panel.setBackground(card);
        live = new TextView(this);
        live.setTextColor(0xFFFFFFFF);
        live.setTextSize(16);
        live.setMaxLines(4);
        live.setEllipsize(TextUtils.TruncateAt.START);
        live.setGravity(Gravity.BOTTOM);
        panel.addView(live, new LinearLayout.LayoutParams(-1, -2));
        cancel = new TextView(this);
        cancel.setText(R.string.cancel);
        cancel.setTextColor(0xFFFFB81C);
        cancel.setTextSize(15);
        cancel.setGravity(Gravity.CENTER_VERTICAL);
        cancel.setMinHeight(dp(48));
        cancel.setMinWidth(dp(64));
        cancel.setOnClickListener(v -> cancel());
        panel.addView(cancel, new LinearLayout.LayoutParams(-2, -2));
        panelAt = overlay(-1, -2);
    }

    /** The live text sits above the bubble, or below it when there is no room above. */
    private void placePanel() {
        DisplayMetrics d = screen();
        boolean above = bubbleAt.y > dp(200);
        panelAt.width = d.widthPixels - dp(24);
        panelAt.x = dp(12);
        panelAt.gravity = Gravity.LEFT | (above ? Gravity.BOTTOM : Gravity.TOP);
        panelAt.y = above ? d.heightPixels - bubbleAt.y + dp(4) : bubbleAt.y + size + dp(4);
        if (panelShown) wm.updateViewLayout(panel, panelAt);
    }

    private WindowManager.LayoutParams overlay(int w, int h) {
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(w, h,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.TOP | Gravity.LEFT;
        if (Build.VERSION.SDK_INT >= 30) p.setFitInsetsTypes(0);
        if (Build.VERSION.SDK_INT >= 28) {
            p.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }
        return p;
    }

    private void hide(View v, boolean shown) {
        if (!shown) return;
        try {
            wm.removeViewImmediate(v);
        } catch (IllegalArgumentException alreadyGone) {
            // Android removed the window when it disconnected the service
        }
    }

    @SuppressWarnings("deprecation") // the replacement needs Android 11
    private DisplayMetrics screen() {
        DisplayMetrics m = new DisplayMetrics();
        wm.getDefaultDisplay().getRealMetrics(m);
        return m;
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
}
