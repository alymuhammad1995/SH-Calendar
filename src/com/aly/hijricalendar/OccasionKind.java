package com.aly.hijricalendar;

import java.util.Locale;

/**
 * What kind of occasion one of his own is, and the greeting that goes on its card.
 *
 * The card is a greeting card, not a database row: "Reham Birthday" should read "عيد ميلاد سعيد"
 * with "Reham" above it, not print the stored name as the headline. The kind is a field he can set
 * in the form; when it was never set, it is inferred from the name, so the occasions he already
 * saved get the right card without him touching them.
 *
 * Pure logic, so it can be tested on a plain JVM.
 */
public final class OccasionKind {

    public static final String BIRTHDAY = "birthday";
    public static final String ANNIVERSARY = "anniversary";
    public static final String GRADUATION = "graduation";
    /** No greeting: the name stays the headline. */
    public static final String OTHER = "other";

    private OccasionKind() {}

    /**
     * The kind to use for an occasion: what he chose, or what the name implies when he chose
     * "other" or never chose anything.
     */
    public static String resolve(String stored, String name) {
        String value = stored == null ? "" : stored.trim();
        if (BIRTHDAY.equals(value) || ANNIVERSARY.equals(value) || GRADUATION.equals(value)) return value;
        String inferred = infer(name);
        if (inferred.length() > 0) return inferred;
        return value.length() == 0 ? OTHER : value;
    }

    /** The kind a name implies, or "" when the name says nothing about one. */
    public static String infer(String name) {
        String text = name == null ? "" : name.toLowerCase(Locale.US);
        if (text.length() == 0) return "";
        if (has(text, "birthday", "bday", "birth day", "عيد ميلاد", "عيد الميلاد", "ميلاد")) return BIRTHDAY;
        if (has(text, "anniversary", "wedding", "ذكرى زواج", "زواج", "جواز")) return ANNIVERSARY;
        if (has(text, "graduation", "graduated", "تخرج")) return GRADUATION;
        return "";
    }

    /** The greeting on the card for a kind, in the card's own language. Empty for "other". */
    public static String greeting(String kind, boolean arabic) {
        if (BIRTHDAY.equals(kind)) return arabic ? "عيد ميلاد سعيد" : "Happy Birthday";
        if (ANNIVERSARY.equals(kind)) return arabic ? "ذكرى زواج سعيدة" : "Happy Anniversary";
        if (GRADUATION.equals(kind)) return arabic ? "مبروك التخرج" : "Happy Graduation";
        return "";
    }

    private static boolean has(String text, String... needles) {
        for (String needle : needles) {
            if (text.contains(needle)) return true;
        }
        return false;
    }

    /** Removes one word from anywhere in the text, case-insensitively for Latin. */
    private static String cut(String text, String word) {
        if (word.length() == 0) return text;
        String lowerText = text.toLowerCase(Locale.US);
        String lowerWord = word.toLowerCase(Locale.US);
        int at = lowerText.indexOf(lowerWord);
        if (at < 0) return text;
        return text.substring(0, at) + " " + text.substring(at + word.length());
    }
}
