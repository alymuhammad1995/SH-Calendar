package com.aly.hijricalendar;

/**
 * The numeral style for everything the app draws: Western digits (123) or Arabic-Indic (١٢٣).
 * Display goes through {@link #apply}; input goes through {@link #parse}, which accepts either
 * style however the user types it.
 */
public final class Numerals {

    private static final char[] ARABIC_INDIC = {'٠', '١', '٢', '٣', '٤', '٥', '٦', '٧', '٨', '٩'};
    private static boolean arabicIndic;

    private Numerals() {}

    public static void setArabicIndic(boolean on) {
        arabicIndic = on;
    }

    public static boolean isArabicIndic() {
        return arabicIndic;
    }

    /** The text with its digits in the chosen style. Everything else is untouched. */
    public static String apply(String text) {
        return apply(text, arabicIndic);
    }

    public static String apply(String text, boolean toArabicIndic) {
        if (text == null || !toArabicIndic) return text;
        StringBuilder out = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            out.append(c >= '0' && c <= '9' ? ARABIC_INDIC[c - '0'] : c);
        }
        return out.toString();
    }

    public static String apply(int value) {
        return apply(String.valueOf(value));
    }

    public static String apply(int value, boolean toArabicIndic) {
        return apply(String.valueOf(value), toArabicIndic);
    }

    /** Reads a number typed in either style. Returns fallback when there is no number in it. */
    public static int parse(String text, int fallback) {
        if (text == null) return fallback;
        StringBuilder ascii = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c >= '0' && c <= '9') {
                ascii.append(c);
            } else if (c >= 0x0660 && c <= 0x0669) {
                ascii.append((char) ('0' + (c - 0x0660)));
            } else if (c >= 0x06F0 && c <= 0x06F9) {
                ascii.append((char) ('0' + (c - 0x06F0)));
            }
        }
        if (ascii.length() == 0) return fallback;
        try {
            return Integer.parseInt(ascii.toString());
        } catch (Throwable error) {
            return fallback;
        }
    }
}
