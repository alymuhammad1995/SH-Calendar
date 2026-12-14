package com.aly.hijricalendar;

/**
 * The three fields of the occasion form, as one real day number and back.
 *
 * The form has a Hijri/Gregorian switch above the fields, so the same three boxes have to mean
 * either calendar. Converting through a real day number is what lets the switch keep the date the
 * user typed instead of dropping today's date in its place: the fields are read in the calendar
 * they were in, the day number is kept, and the fields are written again in the other calendar.
 *
 * The adjustment is the same one the rest of the app uses: the app's Hijri day number is the real
 * day number plus the offset, applied in exactly one place here.
 *
 * Pure arithmetic, so the round trip can be tested on a plain JVM.
 */
public final class DateFields {

    private DateFields() {}

    /**
     * The real day number the fields spell, or -1 when they do not spell a valid date.
     *
     * @param hijri  which calendar the fields are in
     * @param year   the year as typed
     * @param month  the month, 1 to 12
     * @param day    the day as typed
     * @param adjust the app's Hijri offset in days
     */
    public static int toRealDay(boolean hijri, int year, int month, int day, int adjust) {
        if (month < 1 || month > 12 || day < 1) return -1;
        if (hijri) {
            if (!HijriCal.inRange(year)) return -1;
            int hijriDay = HijriCal.toDayNumber(year, month, day);
            if (hijriDay < 0) return -1;
            return hijriDay - adjust;
        }
        if (year < 1900 || year > 2200 || day > 31) return -1;
        int real = HijriCal.gregToDayNumber(year, month, day);
        int[] back = HijriCal.dayNumberToGreg(real);
        if (back == null || back[0] != year || back[1] != month || back[2] != day) return -1;
        return real;
    }

    /**
     * {year, month, day} for a real day number in the chosen calendar, or null when it has no
     * date there.
     */
    public static int[] fromRealDay(int realDay, boolean hijri, int adjust) {
        if (hijri) return HijriCal.fromDayNumber(realDay + adjust);
        return HijriCal.dayNumberToGreg(realDay);
    }
}
