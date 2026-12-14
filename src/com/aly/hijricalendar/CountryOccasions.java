package com.aly.hijricalendar;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Occasions that belong to a country rather than to the Hijri calendar: national days,
 * independence days, revolution days and the like. Every one of them is a fixed Gregorian
 * date, so none of them depends on moon sighting or on the Hijri table.
 *
 * No Android dependency, so it can be tested on a plain JVM.
 */
public final class CountryOccasions {

    /**
     * code, month, day, Arabic name, English name, type. Dates follow each country's official
     * list. Type 0 is a national occasion; type 1 is a religious one that falls on a fixed
     * Gregorian date, so it cannot come from the Hijri table.
     */
    private static final Object[][] DAYS = {
            // Egypt
            {"EG", 1, 7, "عيد الميلاد المجيد", "Coptic Christmas", 1},
            {"EG", 1, 25, "عيد الشرطة وثورة 25 يناير", "Police Day and 25 January Revolution", 0},
            {"EG", 4, 25, "عيد تحرير سيناء", "Sinai Liberation Day", 0},
            {"EG", 6, 30, "ثورة 30 يونيو", "30 June Revolution", 0},
            {"EG", 7, 23, "ثورة 23 يوليو", "23 July Revolution", 0},
            {"EG", 10, 6, "عيد القوات المسلحة", "Armed Forces Day", 0},
            // Saudi Arabia
            {"SA", 2, 22, "يوم التأسيس", "Founding Day", 0},
            {"SA", 9, 23, "اليوم الوطني السعودي", "Saudi National Day", 0},
            // United Arab Emirates
            {"AE", 12, 2, "اليوم الوطني الإماراتي", "UAE National Day", 0},
            // Kuwait
            {"KW", 2, 25, "اليوم الوطني الكويتي", "Kuwait National Day", 0},
            {"KW", 2, 26, "عيد التحرير", "Liberation Day", 0},
            // Qatar
            {"QA", 12, 18, "اليوم الوطني القطري", "Qatar National Day", 0},
            // Bahrain
            {"BH", 12, 16, "اليوم الوطني البحريني", "Bahrain National Day", 0},
            // Oman
            {"OM", 11, 20, "اليوم الوطني العماني", "Oman National Day", 0},
            // Yemen
            {"YE", 5, 22, "العيد الوطني اليمني", "Yemeni Unity Day", 0},
            {"YE", 9, 26, "ثورة 26 سبتمبر", "26 September Revolution", 0},
            {"YE", 10, 14, "ثورة 14 أكتوبر", "14 October Revolution", 0},
            {"YE", 11, 30, "عيد الجلاء", "Evacuation Day", 0},
            // Jordan
            {"JO", 5, 25, "عيد الاستقلال الأردني", "Jordan Independence Day", 0},
            // Palestine
            {"PS", 11, 15, "عيد الاستقلال الفلسطيني", "Palestine Independence Day", 0},
            // Lebanon
            {"LB", 11, 22, "عيد الاستقلال اللبناني", "Lebanon Independence Day", 0},
            // Syria
            {"SY", 3, 18, "عيد الثورة السورية", "Syrian Revolution Day", 0},
            {"SY", 4, 17, "عيد الجلاء السوري", "Syrian Independence Day", 0},
            {"SY", 12, 8, "يوم التحرير السوري", "Syrian Liberation Day", 0},
            // Iraq
            {"IQ", 1, 6, "عيد الجيش العراقي", "Iraqi Army Day", 0},
            {"IQ", 10, 3, "اليوم الوطني العراقي", "Iraq National Day", 0},
            {"IQ", 12, 10, "يوم النصر", "Victory Day", 0},
            // Libya
            {"LY", 2, 17, "ثورة 17 فبراير", "17 February Revolution", 0},
            {"LY", 10, 23, "يوم التحرير الليبي", "Libya Liberation Day", 0},
            {"LY", 12, 24, "عيد الاستقلال الليبي", "Libya Independence Day", 0},
            // Tunisia
            {"TN", 3, 20, "عيد الاستقلال التونسي", "Tunisia Independence Day", 0},
            {"TN", 7, 25, "عيد الجمهورية", "Republic Day", 0},
            {"TN", 10, 15, "عيد الجلاء التونسي", "Evacuation Day", 0},
            // Algeria
            {"DZ", 7, 5, "عيد الاستقلال الجزائري", "Algeria Independence Day", 0},
            {"DZ", 11, 1, "عيد الثورة الجزائرية", "Revolution Day", 0},
            // Morocco
            {"MA", 1, 11, "ذكرى تقديم وثيقة الاستقلال", "Proclamation of Independence Day", 0},
            {"MA", 1, 14, "رأس السنة الأمازيغية", "Amazigh New Year", 0},
            {"MA", 7, 30, "عيد العرش", "Throne Day", 0},
            {"MA", 11, 6, "ذكرى المسيرة الخضراء", "Green March Day", 0},
            {"MA", 11, 18, "عيد الاستقلال المغربي", "Morocco Independence Day", 0},
            // Mauritania
            {"MR", 11, 28, "عيد الاستقلال الموريتاني", "Mauritania Independence Day", 0},
            // Sudan
            {"SD", 1, 1, "عيد الاستقلال السوداني", "Sudan Independence Day", 0},
            // Somalia
            {"SO", 6, 26, "عيد استقلال الصومال", "Somalia Independence Day", 0},
            {"SO", 7, 1, "عيد الجمهورية الصومالية", "Somali Republic Day", 0},
            // Djibouti
            {"DJ", 6, 27, "عيد الاستقلال الجيبوتي", "Djibouti Independence Day", 0},
            // Comoros
            {"KM", 7, 6, "العيد الوطني لجزر القمر", "Comoros National Day", 0},
            {"KM", 11, 12, "يوم ماهوري", "Maore Day", 0},
    };

    /** The Arab countries offered in the country picker: code, Arabic name, English name. */
    private static final Object[][] ARAB = {
            {"EG", "مصر", "Egypt"},
            {"SA", "السعودية", "Saudi Arabia"},
            {"AE", "الإمارات", "United Arab Emirates"},
            {"KW", "الكويت", "Kuwait"},
            {"QA", "قطر", "Qatar"},
            {"BH", "البحرين", "Bahrain"},
            {"OM", "عمان", "Oman"},
            {"YE", "اليمن", "Yemen"},
            {"JO", "الأردن", "Jordan"},
            {"PS", "فلسطين", "Palestine"},
            {"LB", "لبنان", "Lebanon"},
            {"SY", "سوريا", "Syria"},
            {"IQ", "العراق", "Iraq"},
            {"LY", "ليبيا", "Libya"},
            {"TN", "تونس", "Tunisia"},
            {"DZ", "الجزائر", "Algeria"},
            {"MA", "المغرب", "Morocco"},
            {"MR", "موريتانيا", "Mauritania"},
            {"SD", "السودان", "Sudan"},
            {"SO", "الصومال", "Somalia"},
            {"DJ", "جيبوتي", "Djibouti"},
            {"KM", "جزر القمر", "Comoros"},
    };

    /** One dated country occasion, ready to be merged with the religious list. */
    public static final class Dated {
        public final String code;
        public final int dayNumber;
        public final String ar;
        public final String en;
        /** True when the occasion is religious but sits on a fixed Gregorian date. */
        public final boolean religious;

        Dated(String code, int dayNumber, String ar, String en, boolean religious) {
            this.code = code;
            this.dayNumber = dayNumber;
            this.ar = ar;
            this.en = en;
            this.religious = religious;
        }
    }

    private CountryOccasions() {}

    /** How many Arab countries the picker offers. */
    public static int arabCount() {
        return ARAB.length;
    }

    public static String[] arabCodes() {
        String[] out = new String[ARAB.length];
        for (int i = 0; i < ARAB.length; i++) out[i] = (String) ARAB[i][0];
        return out;
    }

    /** The country's name from the Arab list, or "" when it is not one of them. */
    public static String arabName(String code, boolean arabic) {
        for (Object[] row : ARAB) {
            if (row[0].equals(code)) return (String) (arabic ? row[1] : row[2]);
        }
        return "";
    }

    public static boolean isArab(String code) {
        return arabName(code, true).length() > 0;
    }

    /** How many country occasions the table holds in total. */
    public static int total() {
        return DAYS.length;
    }

    /** How many occasions the table holds for one country. */
    public static int countFor(String code) {
        int n = 0;
        for (Object[] row : DAYS) if (row[0].equals(code)) n++;
        return n;
    }

    /**
     * The country's occasions on or after fromDay, nearest first, up to count.
     * An unknown or empty code returns an empty list.
     */
    public static List<Dated> upcoming(String code, int fromDay, int count) {
        List<Dated> out = new ArrayList<Dated>();
        if (code == null || code.length() == 0 || count <= 0) return out;
        int[] g = HijriCal.dayNumberToGreg(fromDay);
        if (g == null) return out;
        int year = g[0];
        for (Object[] row : DAYS) {
            if (!row[0].equals(code)) continue;
            int month = (Integer) row[1];
            int day = (Integer) row[2];
            int dayNumber = HijriCal.gregToDayNumber(year, month, day);
            if (dayNumber < fromDay) dayNumber = HijriCal.gregToDayNumber(year + 1, month, day);
            if (dayNumber < fromDay) continue;
            out.add(new Dated(code, dayNumber, (String) row[3], (String) row[4], (Integer) row[5] == 1));
        }
        Collections.sort(out, new Comparator<Dated>() {
            public int compare(Dated a, Dated b) { return a.dayNumber - b.dayNumber; }
        });
        while (out.size() > count) out.remove(out.size() - 1);
        return out;
    }

    /** The occasions that fall exactly on that day. */
    public static List<Dated> on(String code, int day) {
        List<Dated> out = new ArrayList<Dated>();
        if (code == null || code.length() == 0) return out;
        int[] g = HijriCal.dayNumberToGreg(day);
        if (g == null) return out;
        for (Object[] row : DAYS) {
            if (!row[0].equals(code)) continue;
            if ((Integer) row[1] != g[1] || (Integer) row[2] != g[2]) continue;
            out.add(new Dated(code, day, (String) row[3], (String) row[4], (Integer) row[5] == 1));
        }
        return out;
    }
}
