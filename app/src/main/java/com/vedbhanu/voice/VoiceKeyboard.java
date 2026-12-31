package com.vedbhanu.voice;

import android.Manifest;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.inputmethodservice.InputMethodService;
import android.os.Build;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;
import android.view.inputmethod.InputMethodSubtype;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** A small keyboard with one big microphone button. Speak, and the words are typed into the box you are in. */
public final class VoiceKeyboard extends InputMethodService implements Dictation.Listener {
    private static final int BACK = 0xFF15171A, KEY = 0xFF2B2F36, WHITE = 0xFFFFFFFF, GREY = 0xFFB4BAC4, AMBER = 0xFFFFB81C;

    private Prefs prefs;
    private Dictation dictation;
    private boolean stopping;       // recording has ended and the last words are being worked out
    private String status;          // what the line above the microphone says
    private TextView line, cancel;
    private MicView mic;

    @Override public void onCreate() {
        super.onCreate();
        prefs = new Prefs(this);
        dictation = new Dictation(this);
        status = getString(R.string.ready);
    }

    @Override public void onDestroy() {
        dictation.shutdown();
        super.onDestroy();
    }

    /** Sideways, stay a strip at the bottom instead of covering the whole app. */
    @Override public boolean onEvaluateFullscreenMode() { return false; }

    @Override public void onStartInputView(EditorInfo info, boolean restarting) {
        super.onStartInputView(info, restarting);
        if (!dictation.busy() && !restarting) status = getString(inPassword() ? R.string.password : R.string.ready);
        show();
    }

    /** Closing the keyboard ends the recording. The words are copied, since there is no box to type them in. */
    @Override public void onWindowHidden() {
        super.onWindowHidden();
        stop();
    }

    // ---- Talking

    private void tapMic() {
        if (stopping) return;
        if (dictation.busy()) {
            stop();
            return;
        }
        if (inPassword()) {
            say(getString(R.string.password));
            return;
        }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            say(getString(R.string.need_mic));
            startActivity(new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            return;
        }
        dictation.start("en", new WordList(prefs.words()), this);
        say(getString(R.string.listening));
    }

    private void stop() {
        if (!dictation.busy()) return;
        stopping = true;
        dictation.stop();
        show();
    }

    private void cancel() {
        dictation.cancel();
        stopping = false;
        say(getString(R.string.ready));
    }

    @Override public void onLive(String text) { if (!text.isEmpty()) say(text); }
    @Override public void onLevel(float level) { if (mic != null) mic.setLevel(level); }

    @Override public void onLimit() {
        stopping = true;
        say(getString(R.string.limit));
    }

    @Override public void onDone(String text, String error) {
        stopping = false;
        if (text.isEmpty()) say(error != null ? error : getString(R.string.heard_nothing));
        else if (type(text)) say(getString(R.string.ready));
        else {
            getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Dictation", text));
            say(getString(R.string.copied));
        }
    }

    private boolean type(String text) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null || !isInputViewShown() || inPassword()) return false;
        CharSequence before = ic.getTextBeforeCursor(1, 0);
        return ic.commitText(Spacing.join(before == null ? "" : before.toString(), text), 1);
    }

    private boolean inPassword() {
        EditorInfo e = getCurrentInputEditorInfo();
        if (e == null) return false;
        int kind = e.inputType & InputType.TYPE_MASK_CLASS, variation = e.inputType & InputType.TYPE_MASK_VARIATION;
        if (kind == InputType.TYPE_CLASS_NUMBER) return variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD;
        return kind == InputType.TYPE_CLASS_TEXT && (variation == InputType.TYPE_TEXT_VARIATION_PASSWORD
                || variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                || variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD);
    }

    // ---- The few keys that are here

    private void commit(String s) {
        InputConnection ic = getCurrentInputConnection();
        if (ic != null) ic.commitText(s, 1);
    }

    /** Send, Search or Next where the app asks for it, otherwise a new line. */
    private void enter() { if (!sendDefaultEditorAction(true)) commit("\n"); }

    private void normalKeyboard() {
        if (Build.VERSION.SDK_INT >= 28 && switchToPreviousInputMethod()) {
            // Android can say yes and stay here, so look again
            mic.postDelayed(() -> { if (isInputViewShown()) otherKeyboard(); }, 400);
        } else {
            otherKeyboard();
        }
    }

    private void otherKeyboard() {
        InputMethodManager all = getSystemService(InputMethodManager.class);
        for (InputMethodInfo other : all.getEnabledInputMethodList()) {
            if (other.getPackageName().equals(getPackageName())) continue;
            for (InputMethodSubtype kind : all.getEnabledInputMethodSubtypeList(other, true)) {
                if (!"keyboard".equals(kind.getMode())) continue;
                switchInputMethod(other.getId());
                return;
            }
        }
        pickKeyboard();
    }

    private void pickKeyboard() { getSystemService(InputMethodManager.class).showInputMethodPicker(); }

    // ---- Looks

    private void say(String s) {
        status = s;
        show();
    }

    private void show() {
        if (mic == null) return;
        boolean busy = dictation.busy();
        line.setText(status);
        line.setTextColor(busy ? WHITE : GREY);
        mic.setState(!busy ? MicView.State.IDLE : stopping ? MicView.State.WORKING : MicView.State.LISTENING);
        cancel.setVisibility(busy ? View.VISIBLE : View.INVISIBLE);
    }

    @Override public View onCreateInputView() {
        LinearLayout all = new LinearLayout(this);
        all.setOrientation(LinearLayout.VERTICAL);
        all.setBackgroundColor(BACK);
        all.setPadding(dp(8), dp(8), dp(8), dp(8));
        if (Build.VERSION.SDK_INT >= 30) {
            all.setOnApplyWindowInsetsListener((v, in) -> {
                android.graphics.Insets i = in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                v.setPadding(dp(8) + i.left, dp(8), dp(8) + i.right, dp(8) + i.bottom);
                v.post(v::requestLayout); // the margins can arrive after the keyboard was measured
                return in;
            });
        }

        line = new TextView(this);
        line.setTextSize(16);
        line.setGravity(Gravity.CENTER);
        line.setLines(2);
        line.setEllipsize(TextUtils.TruncateAt.START);
        line.setPadding(dp(8), 0, dp(8), 0);
        all.addView(line, new LinearLayout.LayoutParams(-1, -2));

        FrameLayout middle = new FrameLayout(this);
        mic = new MicView(this);
        mic.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
            tapMic();
        });
        middle.addView(mic, new FrameLayout.LayoutParams(dp(96), dp(96), Gravity.CENTER));
        cancel = key(getString(R.string.cancel), R.string.cancel, this::cancel);
        cancel.setTextColor(AMBER);
        cancel.setBackground(null);
        middle.addView(cancel, new FrameLayout.LayoutParams(dp(88), dp(48), Gravity.CENTER_VERTICAL | Gravity.RIGHT));
        all.addView(middle, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout keys = new LinearLayout(this);
        TextView abc = key("ABC", R.string.key_abc, this::normalKeyboard);
        abc.setOnLongClickListener(v -> { pickKeyboard(); return true; });
        addKey(keys, abc, 1.4f);
        addKey(keys, key(getString(R.string.key_space), R.string.key_space, () -> commit(" ")), 3f);
        TextView delete = key("⌫", R.string.key_delete, () -> sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL));
        repeatWhileHeld(delete);
        addKey(keys, delete, 1.2f);
        TextView enter = key("↵", R.string.key_enter, this::enter);
        enter.setTextSize(28);
        addKey(keys, enter, 1.2f);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(52));
        p.topMargin = dp(4);
        all.addView(keys, p);
        show();
        return all;
    }

    private TextView key(String label, int spoken, Runnable r) {
        TextView t = new TextView(this);
        t.setText(label);
        t.setContentDescription(getString(spoken));
        t.setTextColor(WHITE);
        t.setTextSize(17);
        t.setGravity(Gravity.CENTER);
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(KEY);
        shape.setCornerRadius(dp(8));
        t.setBackground(new RippleDrawable(ColorStateList.valueOf(0x44FFFFFF), shape, null));
        t.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
            r.run();
        });
        return t;
    }

    private void addKey(LinearLayout row, View key, float weight) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -1, weight);
        p.setMargins(dp(3), 0, dp(3), 0);
        row.addView(key, p);
    }

    private static void repeatWhileHeld(View key) {
        Runnable again = new Runnable() {
            @Override public void run() {
                if (!key.isPressed()) return;
                key.performClick();
                key.postDelayed(this, 60);
            }
        };
        key.setOnLongClickListener(v -> { again.run(); return true; });
        key.setOnTouchListener((v, e) -> {
            if (e.getActionMasked() == MotionEvent.ACTION_UP || e.getActionMasked() == MotionEvent.ACTION_CANCEL) {
                v.removeCallbacks(again);
            }
            return false;
        });
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
}
