package com.aly.hijricalendar;

/**
 * Wording that more than one screen needs, kept pure so the mockups and the tests can print the
 * exact same sentence the app draws. A mockup that re-types a phrase can drift from the app; one
 * that calls this cannot.
 */
public final class Phrases {

    private Phrases() {}

    /**
     * The separator between two facts on one line. Arabic uses the Arabic comma, because the
     * middle dot sits at the same height and weight as the Arabic-Indic zero: «بكرة · ١ شوال»
     * reads as «١٠ شوال», and «· ١٦» as «٠١٦».
     */
    public static String sep(boolean arabic) {
        return arabic ? "\u060C" : "\u00B7";
    }

    /**
     * What sits between two facts on one line, spacing included. The Arabic comma attaches to
     * the word before it, the middle dot stands alone.
     */
    public static String mid(boolean arabic) {
        return arabic ? "\u060C " : " \u00B7 ";
    }

    /** Joins parts with the separator, skipping empty ones. */
    public static String join(boolean arabic, String... parts) {
        StringBuilder out = new StringBuilder();
        for (String part : parts) {
            if (part == null || part.length() == 0) continue;
            if (out.length() > 0) out.append(mid(arabic));
            out.append(part);
        }
        return out.toString();
    }

    /** Arabic counts the way Arabic counts: one, two, a few, then the plain singular again. */
    static String arabicCount(long count, String one, String two, String few, String many) {
        if (count == 1) return one;
        if (count == 2) return two;
        if (count >= 3 && count <= 10) return Numerals.apply((int) count) + " " + few;
        return Numerals.apply((int) count) + " " + many;
    }

    /**
     * Just how long ago, with no subject attached: "just now", "3 min ago", "yesterday".
     *
     * The subject belongs to the caller, because the same clock is not the same fact: the file
     * copy, the account copy and the calendar sync all have their own time, and printing "Last
     * sync" over the file's time is how two different clocks ended up sharing one sentence.
     */
    public static String duration(long millis, boolean arabic) {
        if (millis <= 0) return arabic ? "لسه" : "not yet";
        long diff = System.currentTimeMillis() - millis;
        if (diff < 0) diff = 0;
        long minutes = diff / 60000L;
        if (minutes < 1) return arabic ? "دلوقتي" : "just now";
        if (minutes < 60) {
            return arabic ? "من " + arabicCount(minutes, "دقيقة", "دقيقتين", "دقايق", "دقيقة")
                    : minutes + " min ago";
        }
        long hours = minutes / 60L;
        if (hours < 24) {
            return arabic ? "من " + arabicCount(hours, "ساعة", "ساعتين", "ساعات", "ساعة")
                    : hours + " h ago";
        }
        long days = hours / 24L;
        if (days == 1) return arabic ? "امبارح" : "yesterday";
        return arabic ? "من " + arabicCount(days, "يوم", "يومين", "أيام", "يوم")
                : days + " days ago";
    }

    /** "آخر مزامنة: من ٣ دقايق" or "Last sync: 3 min ago": the calendar sync's own clock only. */
    public static String ago(long millis, boolean arabic) {
        return (arabic ? "آخر مزامنة: " : "Last sync: ") + duration(millis, arabic);
    }

    /** 9:00 as ٩:٠٠ ص in Arabic and 9:00 AM in English. */
    public static String clock(int hour, int minute, boolean arabic) {
        int shown = hour % 12;
        if (shown == 0) shown = 12;
        String digits = Numerals.apply(shown) + ":"
                + Numerals.apply(minute < 10 ? "0" + minute : String.valueOf(minute));
        if (arabic) return digits + (hour < 12 ? " ص" : " م");
        return digits + (hour < 12 ? " AM" : " PM");
    }
}
