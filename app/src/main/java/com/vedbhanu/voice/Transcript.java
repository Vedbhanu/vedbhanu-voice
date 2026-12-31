package com.vedbhanu.voice;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Turns the engine's events into text: finished words, plus words that may still change. */
final class Transcript {
    private final StringBuilder committed = new StringBuilder();
    private String partial = "";

    void apply(String json) throws JSONException {
        JSONArray events = new JSONArray(json);
        for (int i = 0; i < events.length(); i++) {
            JSONObject e = events.getJSONObject(i);
            switch (e.getString("type")) {
                case "commit":
                    append(committed, e.getJSONArray("words"));
                    partial = "";
                    break;
                case "replace":
                    committed.setLength(0);
                    append(committed, e.getJSONArray("words"));
                    partial = "";
                    break;
                case "partial":
                    StringBuilder all = new StringBuilder(committed);
                    append(all, e.getJSONArray("open"));
                    append(all, e.getJSONArray("tail"));
                    partial = all.substring(committed.length());
                    break;
                default: // pause markers and anything newer carry no text
            }
        }
    }

    /** Everything heard so far, for the live preview. */
    String live() { return (committed + partial).trim(); }

    /** The text to type. The engine marks a sentence cut off by Stop with "...", which nobody said. */
    String result() {
        String s = live();
        while (s.endsWith("...") || s.endsWith("…")) s = s.substring(0, s.length() - (s.endsWith("…") ? 1 : 3)).trim();
        return s;
    }

    private static void append(StringBuilder out, JSONArray words) throws JSONException {
        for (int i = 0; i < words.length(); i++) {
            JSONObject w = words.getJSONObject(i);
            if (out.length() > 0 && !w.optBoolean("join")) out.append(' ');
            out.append(w.getString("text"));
        }
    }
}
