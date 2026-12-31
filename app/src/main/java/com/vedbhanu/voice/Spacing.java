package com.vedbhanu.voice;

final class Spacing {
    private Spacing() {}

    /** The text to type after `before`: a space goes in front unless the cursor already follows one. */
    static String join(String before, String text) {
        if (before.isEmpty()) return text;
        char last = before.charAt(before.length() - 1);
        return Character.isWhitespace(last) || "([{\"'“‘/@#".indexOf(last) >= 0 ? text : " " + text;
    }
}
