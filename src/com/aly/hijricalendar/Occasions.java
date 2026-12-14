package com.aly.hijricalendar;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * The occasions the app knows by itself: the religious ones, which are Hijri and come from
 * the built-in Umm al-Qura table, the Gregorian new year, and the national occasions of the
 * country the user picked. Everything is expressed as a day number, so the three sources can
 * be merged into one list sorted by date.
 */
public final class Occasions {

    public static final int RAMADAN = 1;
    public static final int EID_FITR = 2;
    public static final int EID_ADHA = 3;
    public static final int NEW_YEAR = 4;
    public static final int ASHURA = 5;
    public static final int MAWLID = 6;
    public static final int ISRA = 7;
    public static final int QADR = 8;
    public static final int ARAFAH = 9;
    /** Gregorian 1 January, for every country. */
    public static final int GREG_NEW_YEAR = 10;
    /** An occasion that belongs to a country; its labels come from CountryOccasions. */
    public static final int COUNTRY = 20;
    /** A religious occasion a country fixes on a Gregorian date, such as Coptic Christmas. */
    public static final int COUNTRY_RELIGIOUS = 21;

    public static final class Event {
        public final int kind;
        public final int hijriYear;
        public final int dayNumber;
        private final String labelAr;
        private final String labelEn;

        Event(int kind, int hijriYear, int dayNumber) {
            this.kind = kind;
            this.hijriYear = hijriYear;
            this.dayNumber = dayNumber;
            this.labelAr = null;
            this.labelEn = null;
        }

        Event(int kind, int dayNumber, String labelAr, String labelEn) {
            this.kind = kind;
            this.hijriYear = 0;
            this.dayNumber = dayNumber;
            this.labelAr = labelAr;
            this.labelEn = labelEn;
        }

        /** True for an occasion that belongs to a country rather than to the calendar. */
        public boolean isCountry() {
            return kind == COUNTRY || kind == COUNTRY_RELIGIOUS;
        }

        /** True for a country occasion that is religious but on a fixed Gregorian date. */
        public boolean isCountryReligious() {
            return kind == COUNTRY_RELIGIOUS;
        }

        /** True for a religious occasion, which is what the Hijri table computes. */
        public boolean isReligious() {
            return kind >= RAMADAN && kind <= ARAFAH;
        }

        public String name(boolean arabic) {
            if (labelAr != null) {
                // Country and Gregorian labels carry no digits, but keep them on the same path.
                return Numerals.apply(arabic ? labelAr : (labelEn == null ? labelAr : labelEn));
            }
            // The year is a number like any other, so it follows the numeral setting.
            switch (kind) {
                case ASHURA: return Numerals.apply(arabic ? "عاشوراء " + hijriYear : "Ashura " + hijriYear);
                case MAWLID: return Numerals.apply(arabic ? "المولد النبوي " + hijriYear : "The Prophet's birthday " + hijriYear);
                case ISRA: return Numerals.apply(arabic ? "الإسراء والمعراج " + hijriYear : "Isra and Mi'raj " + hijriYear);
                case RAMADAN: return Numerals.apply(arabic ? "رمضان " + hijriYear : "Ramadan " + hijriYear);
                case QADR: return Numerals.apply(arabic ? "ليلة القدر " + hijriYear : "Laylat al-Qadr " + hijriYear);
                case EID_FITR: return Numerals.apply(arabic ? "عيد الفطر " + hijriYear : "Eid al-Fitr " + hijriYear);
                case ARAFAH: return Numerals.apply(arabic ? "يوم عرفة " + hijriYear : "Day of Arafah " + hijriYear);
                case EID_ADHA: return Numerals.apply(arabic ? "عيد الأضحى " + hijriYear : "Eid al-Adha " + hijriYear);
                case GREG_NEW_YEAR: return Numerals.apply(arabic ? "رأس السنة الميلادية" : "New Year's Day");
                default: return Numerals.apply(arabic ? "رأس السنة الهجرية " + hijriYear : "Hijri New Year " + hijriYear);
            }
        }
    }

    private Occasions() {}

    /**
     * The religious occasions only, nearest first, in the shifted Hijri space: these day numbers
     * are Umm al-Qura days, so a real day is one of them minus the offset. Callers that show or
     * compare real days should use {@link #upcoming(int, int, String, int)} instead.
     */
    public static List<Event> next(int todayDay, int count) {
        int[] h = HijriCal.fromDayNumber(todayDay);
        if (h == null) return new ArrayList<Event>();
        int year = h[0];
        List<Event> all = new ArrayList<Event>();
        for (int y = year; y <= Math.min(year + 2, HijriCal.END_YEAR); y++) {
            add(all, NEW_YEAR, y + 1, y + 1, 1, 1);
            add(all, ASHURA, y, y, 1, 10);
            add(all, MAWLID, y, y, 3, 12);
            add(all, ISRA, y, y, 7, 27);
            add(all, RAMADAN, y, y, 9, 1);
            add(all, QADR, y, y, 9, 27);
            add(all, EID_FITR, y, y, 10, 1);
            add(all, ARAFAH, y, y, 12, 9);
            add(all, EID_ADHA, y, y, 12, 10);
        }
        Collections.sort(all, BY_DAY);
        List<Event> out = new ArrayList<Event>();
        for (Event e : all) {
            if (e.dayNumber >= todayDay) out.add(e);
            if (out.size() >= count) break;
        }
        return out;
    }

    /**
     * Everything the app shows: the religious occasions, the Gregorian new year, and the
     * national occasions of the chosen country, merged and sorted by date.
     *
     * The offset is applied here and nowhere else, so every day number this returns is a real
     * day: a Hijri occasion moves by the offset, and a national occasion, being a fixed
     * Gregorian date, never moves. Callers compare these numbers with the real day directly and
     * must not shift them again.
     */
    public static List<Event> upcoming(int todayReal, int adjust, String countryCode, int count) {
        List<Event> out = new ArrayList<Event>();
        int shownToday = todayReal + adjust;
        for (Event e : next(shownToday, count + 12)) {
            int real = e.dayNumber - adjust;
            if (real < todayReal) continue;
            out.add(new Event(e.kind, e.hijriYear, real));
        }
        int[] g = HijriCal.dayNumberToGreg(todayReal);
        if (g != null) {
            int newYear = HijriCal.gregToDayNumber(g[0], 1, 1);
            if (newYear < todayReal) newYear = HijriCal.gregToDayNumber(g[0] + 1, 1, 1);
            out.add(new Event(GREG_NEW_YEAR, newYear, null, null));
        }
        for (CountryOccasions.Dated d : CountryOccasions.upcoming(countryCode, todayReal, 12)) {
            out.add(new Event(d.religious ? COUNTRY_RELIGIOUS : COUNTRY, d.dayNumber, d.ar, d.en));
        }
        Collections.sort(out, BY_DAY);
        while (out.size() > count) out.remove(out.size() - 1);
        return out;
    }

    private static final Comparator<Event> BY_DAY = new Comparator<Event>() {
        public int compare(Event a, Event b) { return a.dayNumber - b.dayNumber; }
    };

    private static void add(List<Event> list, int kind, int labelYear, int y, int m, int d) {
        if (!HijriCal.inRange(y)) return;
        int dn = HijriCal.toDayNumber(y, m, d);
        if (dn > 0) list.add(new Event(kind, labelYear, dn));
    }

    /** "باقي 57 يوم على رمضان 1448" / "57 days to Ramadan 1448", using real day numbers. */
    public static String nextLine(int todayReal, int adjust, boolean arabic) {
        return nextLine(todayReal, adjust, arabic, "");
    }

    public static String nextLine(int todayReal, int adjust, boolean arabic, String countryCode) {
        List<Event> events = upcoming(todayReal, adjust, countryCode, 1);
        if (events.isEmpty()) return "";
        Event e = events.get(0);
        int days = e.dayNumber - todayReal;
        String name = e.name(arabic);
        if (days == 0) return arabic ? "النهارده " + name : name + " is today";
        if (days == 1) return arabic ? "باقي يوم واحد على " + name : "1 day to " + name;
        return arabic ? "باقي " + days + " يوم على " + name : days + " days to " + name;
    }
}
