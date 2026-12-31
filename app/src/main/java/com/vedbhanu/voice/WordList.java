package com.vedbhanu.voice;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The user's own words. One line each: "Zernio", or "Airtable = air trouble, air table" to also fix what the
 * engine writes by mistake. Plain words are passed to the engine as hints; every spelling is then corrected in the text.
 */
final class WordList {
    private final Set<String> words = new LinkedHashSet<>();
    private final Map<String, String> fixes = new HashMap<>();
    private final Pattern pattern;

    WordList(String text) {
        for (String row : text.split("\n")) {
            int eq = row.indexOf('=');
            if (eq < 0) {
                for (String w : row.split(",")) add(w, "");
            } else {
                add(row.substring(0, eq), row.substring(eq + 1));
            }
        }
        // Longest first, so "air table base" wins over "air table".
        Set<String> keys = new TreeSet<>((a, b) -> a.length() != b.length() ? b.length() - a.length() : a.compareTo(b));
        keys.addAll(fixes.keySet());
        StringBuilder re = new StringBuilder();
        for (String k : keys) {
            StringBuilder one = new StringBuilder();
            for (String part : k.split(" ")) one.append(one.length() == 0 ? "" : "\\s+").append(Pattern.quote(part));
            re.append(re.length() == 0 ? "" : "|").append(one);
        }
        pattern = re.length() == 0 ? null
                : Pattern.compile("(?<![\\p{L}\\p{N}])(?:" + re + ")(?![\\p{L}\\p{N}])",
                        Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    }

    private void add(String word, String heard) {
        word = word.trim();
        if (word.isEmpty()) return;
        words.add(word);
        fixes.put(key(word), word);
        for (String h : heard.split(",")) if (!h.trim().isEmpty()) fixes.put(key(h), word);
    }

    /** For the engine: the words, without the misheard spellings. */
    String hints() { return String.join(", ", words); }

    String fix(String text) {
        if (pattern == null) return text;
        Matcher m = pattern.matcher(text);
        StringBuffer out = new StringBuffer();
        while (m.find()) {
            String to = fixes.get(key(m.group()));
            m.appendReplacement(out, Matcher.quoteReplacement(to == null ? m.group() : to));
        }
        return m.appendTail(out).toString();
    }

    private static String key(String s) { return s.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT); }
}
