package com.aly.hijricalendar;

/**
 * Which single date a compact place shows.
 *
 * The rule: his own occasions and the national ones show the Gregorian date, the religious ones
 * show the Hijri date. Places with room for both, the day view, the edit form and the share card,
 * still show both; this class is only for the places that carry one.
 *
 * Pure logic, so the rule can be tested on a plain JVM.
 */
public final class DisplayDate {

    /**
     * Whether one of his own occasions shows the Hijri date where only one date fits.
     *
     * Never, and not because of how it was saved: a personal occasion is personal whether it was
     * entered in Hijri or Gregorian. He settled this himself, at the moment it matters, by asking
     * for a calendar choice on the share card, so nothing here looks at the stored calendar.
     */
    public static boolean showsHijri(PersonalEntries.Entry entry) {
        return false;
    }

    /** Whether a built-in occasion shows the Hijri date: the religious ones, and only those. */
    public static boolean showsHijri(Occasions.Event event) {
        return event != null && event.isReligious();
    }

    /** The single date for one of his own occasions, in the app's own words. */
    public static String one(PersonalEntries.Entry entry, int realDay, int adjust, boolean arabic) {
        if (realDay < 0) return "";
        if (showsHijri(entry)) return HijriCal.formatHijri(HijriCal.fromDayNumber(realDay + adjust), arabic);
        return HijriCal.formatGreg(HijriCal.dayNumberToGreg(realDay), arabic);
    }

    /** The single date for a built-in occasion. */
    public static String one(Occasions.Event event, int realDay, int adjust, boolean arabic) {
        if (realDay < 0) return "";
        if (showsHijri(event)) return HijriCal.formatHijri(HijriCal.fromDayNumber(realDay + adjust), arabic);
        return HijriCal.formatGreg(HijriCal.dayNumberToGreg(realDay), arabic);
    }
}
