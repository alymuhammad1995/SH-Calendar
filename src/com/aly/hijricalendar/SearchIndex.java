package com.aly.hijricalendar;

/**
 * Text matching for the search box. Arabic is written with optional marks and with letters
 * that people type interchangeably, so both the query and the stored text are folded to a
 * plain form before comparing.
 */
public final class SearchIndex {

    private SearchIndex() {}

    public static String fold(String text) {
        if (text == null) return "";
        StringBuilder out = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c >= 0x064B && c <= 0x0652) continue; // tashkeel
            if (c == 0x0640) continue;                // tatweel
            if (c == 0x0623 || c == 0x0625 || c == 0x0622) c = 0x0627; // alef forms
            if (c == 0x0649) c = 0x064A;              // alef maqsura to ya
            if (c == 0x0629) c = 0x0647;              // ta marbuta to ha
            if (c == 0x0624) c = 0x0648;              // waw with hamza
            if (c == 0x0626) c = 0x064A;              // ya with hamza
            out.append(Character.toLowerCase(c));
        }
        return out.toString().trim();
    }

    /** True when every word of the query appears somewhere in the given fields. */
    public static boolean matches(String query, String... fields) {
        String needle = fold(query);
        if (needle.length() == 0) return true;
        StringBuilder haystack = new StringBuilder();
        for (String field : fields) {
            haystack.append(fold(field)).append(' ');
        }
        String text = haystack.toString();
        for (String word : needle.split("\\s+")) {
            if (word.length() > 0 && text.indexOf(word) < 0) return false;
        }
        return true;
    }
}
