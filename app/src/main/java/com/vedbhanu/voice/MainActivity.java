package com.vedbhanu.voice;

import android.Manifest;
import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.WindowInsets;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;

/** Setup in two steps, a box to try it in, and the user's own words. */
public final class MainActivity extends Activity {
    private Prefs prefs;
    private LinearLayout page, saved;
    private Button mic, access;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = new Prefs(this);
        page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(24), dp(24), dp(24), dp(32));
        ScrollView scroll = new ScrollView(this);
        scroll.addView(page);
        FrameLayout frame = new FrameLayout(this); // takes the padding, so the scroll area ends at the keyboard
        frame.addView(scroll);
        if (Build.VERSION.SDK_INT >= 30) {
            frame.setOnApplyWindowInsetsListener((v, in) -> {
                android.graphics.Insets i = in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.ime()
                        | WindowInsets.Type.displayCutout());
                v.setPadding(i.left, i.top, i.right, i.bottom);
                reveal();
                return WindowInsets.CONSUMED;
            });
        }
        setContentView(frame);

        text(R.string.app_name, 28, true, 0);
        text(R.string.intro, 16, false, 4);

        text(R.string.step_mic, 18, true, 28);
        mic = button(R.string.allow_mic, () -> {
            if (shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO) || !prefs.askedMic()) {
                prefs.setAskedMic();
                requestPermissions(new String[] {Manifest.permission.RECORD_AUDIO}, 1);
            } else {
                openAppInfo(); // Android stops asking after two refusals
            }
        });

        text(R.string.step_access, 18, true, 28);
        text(R.string.access_why, 15, false, 4);
        access = button(R.string.open_access, () -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        text(R.string.restricted, 15, false, 12);
        button(R.string.open_info, this::openAppInfo);

        text(R.string.step_try, 18, true, 28);
        text(R.string.try_how, 15, false, 4);
        input(R.string.try_hint, 3);

        text(R.string.words_title, 18, true, 28);
        text(R.string.words_how, 15, false, 4);
        EditText word = input(R.string.word_hint, 1);
        EditText heard = input(R.string.heard_hint, 1);
        Button addWord = button(R.string.add_word, () -> {
            String w = clean(word), h = clean(heard);
            if (w.isEmpty()) {
                word.setError(getString(R.string.word_missing));
                return;
            }
            String row = h.isEmpty() ? w : w + " = " + h;
            prefs.setWords((prefs.words() + "\n" + row).trim());
            word.setText("");
            heard.setText("");
            word.requestFocus();
            showWords();
        });
        word.setImeOptions(EditorInfo.IME_ACTION_NEXT);
        heard.setImeOptions(EditorInfo.IME_ACTION_DONE);
        heard.setOnEditorActionListener((v, action, key) -> action == EditorInfo.IME_ACTION_DONE && addWord.performClick());
        saved = new LinearLayout(this);
        saved.setOrientation(LinearLayout.VERTICAL);
        add(saved, -1, 8);
        showWords();

        text(R.string.privacy_title, 18, true, 28);
        text(R.string.privacy, 15, false, 4);
    }

    /** Keeps the box being typed in, and the button under it, above the keyboard once the layout has settled. */
    private void reveal() {
        page.postDelayed(() -> {
            android.view.View f = page.findFocus();
            if (f != null) f.requestRectangleOnScreen(new android.graphics.Rect(0, 0, f.getWidth(), f.getHeight() + dp(130)));
        }, 250);
    }

    private static String clean(EditText e) {
        return e.getText().toString().replace('\n', ' ').replace('=', ' ').trim();
    }

    /** One row per saved word, newest first, each with its own Remove button. */
    private void showWords() {
        saved.removeAllViews();
        List<String> rows = new ArrayList<>();
        for (String r : prefs.words().split("\n")) if (!r.trim().isEmpty()) rows.add(r);
        for (int i = rows.size() - 1; i >= 0; i--) {
            int at = i;
            String[] parts = rows.get(i).split(" = ", 2);
            LinearLayout line = new LinearLayout(this);
            line.setGravity(Gravity.CENTER_VERTICAL);
            TextView t = new TextView(this);
            t.setTextSize(16);
            t.setText(parts.length == 1 ? parts[0] : getString(R.string.word_row, parts[0], parts[1]));
            line.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
            Button remove = new Button(this, null, android.R.attr.borderlessButtonStyle);
            remove.setText(R.string.remove);
            remove.setAllCaps(false);
            remove.setContentDescription(getString(R.string.remove_word, parts[0]));
            remove.setOnClickListener(v -> {
                rows.remove(at);
                prefs.setWords(String.join("\n", rows));
                showWords();
            });
            line.addView(remove);
            saved.addView(line);
        }
    }

    @Override protected void onResume() {
        super.onResume();
        status(mic, checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED,
                R.string.allow_mic, R.string.mic_done);
        String on = Settings.Secure.getString(getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        ComponentName me = new ComponentName(this, BubbleService.class);
        boolean enabled = false;
        if (on != null) for (String s : on.split(":")) enabled |= me.equals(ComponentName.unflattenFromString(s));
        access.setText(enabled ? R.string.access_done : R.string.open_access);
    }

    @Override public void onRequestPermissionsResult(int code, String[] p, int[] r) { onResume(); }

    private void status(Button b, boolean done, int todo, int ok) {
        b.setText(done ? ok : todo);
        b.setEnabled(!done);
    }

    private void openAppInfo() {
        startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", getPackageName(), null)));
    }

    private void text(int id, int sp, boolean bold, int top) {
        TextView t = new TextView(this);
        t.setText(id);
        t.setTextSize(sp);
        if (bold) {
            t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            if (Build.VERSION.SDK_INT >= 28) t.setAccessibilityHeading(true);
        }
        android.util.TypedValue v = new android.util.TypedValue();
        getTheme().resolveAttribute(bold ? android.R.attr.textColorPrimary : android.R.attr.textColorSecondary, v, true);
        t.setTextColor(getColorStateList(v.resourceId));
        add(t, -1, top);
    }

    private Button button(int id, Runnable r) {
        Button b = new Button(this);
        b.setText(id);
        b.setAllCaps(false);
        b.setOnClickListener(v -> r.run());
        add(b, -2, 8);
        return b;
    }

    private EditText input(int hint, int lines) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setOnFocusChangeListener((v, focused) -> { if (focused) reveal(); });
        if (lines == 1) {
            e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        } else {
            e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
            e.setMinLines(lines);
        }
        add(e, -1, 8);
        return e;
    }

    private void add(android.view.View v, int width, int top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(width, -2);
        p.topMargin = dp(top);
        page.addView(v, p);
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
}
