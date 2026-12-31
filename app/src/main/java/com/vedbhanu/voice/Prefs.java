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
}
