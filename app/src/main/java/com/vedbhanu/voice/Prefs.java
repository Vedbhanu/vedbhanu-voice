package com.vedbhanu.voice;

import android.content.Context;
import android.content.SharedPreferences;

final class Prefs {
    private final SharedPreferences p;
    Prefs(Context c) { p = c.getSharedPreferences("settings", Context.MODE_PRIVATE); }

    String words() { return p.getString("words", ""); }
    void setWords(String w) { p.edit().putString("words", w).apply(); }

    boolean askedMic() { return p.getBoolean("askedMic", false); }
    void setAskedMic() { p.edit().putBoolean("askedMic", true).apply(); }

    /** Bubble place: distance from the left edge, and height above the keyboard, in pixels. -1 = not moved yet. */
    int x() { return p.getInt("x", -1); }
    int lift() { return p.getInt("lift", -1); }
    void setPlace(int x, int lift) { p.edit().putInt("x", x).putInt("lift", lift).apply(); }
}
