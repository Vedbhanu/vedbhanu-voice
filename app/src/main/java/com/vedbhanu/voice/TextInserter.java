package com.vedbhanu.voice;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.InputMethod;
import android.annotation.TargetApi;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.os.Build;
import android.os.Bundle;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.inputmethod.SurroundingText;

/** Types text at the cursor of whichever app is in front. */
final class TextInserter {
    enum Result { TYPED, COPIED }

    private final AccessibilityService service;
    TextInserter(AccessibilityService s) { service = s; }

    Result insert(String text) {
        AccessibilityNodeInfo field = service.findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
        boolean secret = field != null && field.isPassword();
        if (!secret) {
            if (Build.VERSION.SDK_INT >= 33 && Direct.type(service, text)) return Result.TYPED;
            if (field != null && field.isEditable() && setText(field, text)) return Result.TYPED;
        }
        copy(text);
        if (!secret && field != null && field.performAction(AccessibilityNodeInfo.ACTION_PASTE)) return Result.TYPED;
        return Result.COPIED;
    }

    /** Android 13+: the same channel a keyboard uses. */
    @TargetApi(33)
    private static final class Direct {
        static boolean type(AccessibilityService s, String text) {
            InputMethod im = s.getInputMethod();
            if (im == null || !im.getCurrentInputStarted()) return false;
            InputMethod.AccessibilityInputConnection ic = im.getCurrentInputConnection();
            if (ic == null) return false;
            SurroundingText around = ic.getSurroundingText(1, 0, 0);
            String before = "";
            if (around != null) {
                int cursor = Math.min(around.getSelectionStart(), around.getSelectionEnd());
                CharSequence t = around.getText();
                if (cursor > 0 && cursor <= t.length()) before = t.subSequence(0, cursor).toString();
            }
            ic.commitText(Spacing.join(before, text), 1, null);
            return true;
        }
    }

    private static boolean setText(AccessibilityNodeInfo field, String text) {
        CharSequence now = field.isShowingHintText() || field.getText() == null ? "" : field.getText();
        int a = field.getTextSelectionStart(), b = field.getTextSelectionEnd();
        if (a < 0 || b < 0 || a > now.length() || b > now.length()) a = b = now.length();
        String before = now.subSequence(0, Math.min(a, b)).toString();
        String typed = Spacing.join(before, text);
        Bundle args = new Bundle();
        args.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
                before + typed + now.subSequence(Math.max(a, b), now.length()));
        if (!field.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)) return false;
        int end = before.length() + typed.length();
        Bundle sel = new Bundle();
        sel.putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT, end);
        sel.putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT, end);
        field.performAction(AccessibilityNodeInfo.ACTION_SET_SELECTION, sel);
        return true;
    }

    private void copy(String text) {
        service.getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Dictation", text));
    }
}
