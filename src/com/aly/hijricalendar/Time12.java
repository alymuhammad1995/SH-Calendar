package com.aly.hijricalendar;

/**
 * The hour, said the way the phone says it.
 *
 * A time field is the one place where a number is ambiguous on its own: 7 is either morning or
 * evening, and the app used to decide that for the user by only ever showing a 24-hour clock. These
 * rules live here, apart from any screen, so the field, the card and a notification all read the
 * same clock the same way.
 */
public final class Time12 {

    private Time12() {}

    /** Whether a 24-hour value is in the afternoon. */
    public static boolean isPm(int hour24) {
        return hour24 >= 12;
    }

    /** The hour a 12-hour clock shows for a 24-hour value: 0 becomes 12, 13 becomes 1. */
    public static int displayHour(int hour24) {
        int hour = hour24 % 12;
        return hour == 0 ? 12 : hour;
    }

    /** The 24-hour value behind a 12-hour field and its meridiem. */
    public static int to24(int displayHour, boolean pm) {
        int hour = displayHour % 12;
        if (hour < 0) hour += 12;
        return pm ? hour + 12 : hour;
    }

    /** AM or PM, in the language the app is in. */
    public static String meridiem(boolean pm, boolean arabic) {
        if (arabic) return pm ? "م" : "ص";
        return pm ? "PM" : "AM";
    }

    /**
     * A clock reading: 19:13 on a 24-hour phone, 7:13 PM on a 12-hour one. The digits follow the
     * app's own numeral style, so this reads like every other number in the app.
     */
    public static String clock(int hour24, int minute, boolean arabic, boolean twentyFour) {
        String mm = minute < 10 ? "0" + minute : String.valueOf(minute);
        if (twentyFour) {
            String hh = hour24 < 10 ? "0" + hour24 : String.valueOf(hour24);
            return Numerals.apply(hh + ":" + mm);
        }
        return Numerals.apply(displayHour(hour24) + ":" + mm) + " " + meridiem(isPm(hour24), arabic);
    }
}
