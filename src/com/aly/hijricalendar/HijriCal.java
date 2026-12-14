package com.aly.hijricalendar;

/**
 * Umm al-Qura (calculated) Hijri calendar for 1400-1500 AH.
 * Day numbers are days since 1970-01-01 (Unix epoch days), computed arithmetically
 * so the app needs no java.time and no network.
 */
public final class HijriCal {

    public static final int START_YEAR = 1400;
    public static final int END_YEAR = 1500;
    /** 1 Muharram 1400 AH = 1979-11-21 */
    public static final int EPOCH_DAY = 3611;

    /** 12 chars per year: '1' = 30 days, '0' = 29 days. Source: Umm al-Qura table. */
    private static final String[] MONTHS = {
        "101001010101",
        "110100100101",
        "111010010010",
        "111011001001",
        "011011010100",
        "101011101001",
        "100101101011",
        "010010101011",
        "101010010011",
        "110101001001",
        "110110100100",
        "110110110010",
        "101010111001",
        "010010111010",
        "101001011011",
        "010100101011",
        "101010010101",
        "101100101010",
        "101101010101",
        "010101011100",
        "010010111101",
        "001000111101",
        "100100011101",
        "101010010101",
        "101101001010",
        "101101011010",
        "010101101101",
        "001010110110",
        "100100111011",
        "010010011011",
        "011001010101",
        "011010101001",
        "011101010100",
        "101101101010",
        "010101101100",
        "101010101101",
        "010101010101",
        "101100101001",
        "101110010010",
        "101110101001",
        "010111010100",
        "101011011010",
        "010101011010",
        "101010101011",
        "010110010101",
        "011101001001",
        "011101100100",
        "101110101010",
        "010110110101",
        "001010110110",
        "101001010110",
        "111001001101",
        "101100100101",
        "101101010010",
        "101101101010",
        "010110101101",
        "001010101110",
        "100100101111",
        "010010010111",
        "011001001011",
        "011010100101",
        "011010101100",
        "101011010110",
        "010101011101",
        "010010011101",
        "101001001101",
        "110100010110",
        "110110010101",
        "010110101010",
        "010110110101",
        "001011011010",
        "100101011011",
        "010010101101",
        "010110010101",
        "011011001010",
        "011011100100",
        "101011101010",
        "010011110101",
        "001010110110",
        "100101010110",
        "101010101010",
        "101101010100",
        "101111010010",
        "010111011001",
        "001011101010",
        "100101101101",
        "010010101101",
        "101010010101",
        "101101001010",
        "101110100101",
        "010110110010",
        "100110110101",
        "010011010110",
        "101010010111",
        "010101000111",
        "011010010011",
        "011101001001",
        "101101010101",
        "010101101010",
        "101001101011",
        "010100101011",
    };

    private static final int[] YEAR_START = new int[MONTHS.length + 1];

    static {
        int day = EPOCH_DAY;
        for (int i = 0; i < MONTHS.length; i++) {
            YEAR_START[i] = day;
            String s = MONTHS[i];
            for (int m = 0; m < 12; m++) day += s.charAt(m) == '1' ? 30 : 29;
        }
        YEAR_START[MONTHS.length] = day;
    }

    public static final String[] HIJRI_MONTHS = {
            "محرم", "صفر", "ربيع الأول", "ربيع الآخر", "جمادى الأولى", "جمادى الآخرة",
            "رجب", "شعبان", "رمضان", "شوال", "ذو القعدة", "ذو الحجة"
    };

    public static final String[] HIJRI_MONTHS_EN = {
            "Muharram", "Safar", "Rabi al-Awwal", "Rabi al-Thani", "Jumada al-Ula", "Jumada al-Akhirah",
            "Rajab", "Shaaban", "Ramadan", "Shawwal", "Dhu al-Qidah", "Dhu al-Hijjah"
    };

    public static final String[] GREG_MONTHS = {
            "يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
            "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر"
    };

    /** Short forms used where space is tight, such as the month widget. */
    public static final String[] HIJRI_MONTHS_EN_SHORT = {
            "Muharram", "Safar", "Rabi I", "Rabi II", "Jumada I", "Jumada II",
            "Rajab", "Shaaban", "Ramadan", "Shawwal", "Dhu al-Qidah", "Dhu al-Hijjah"
    };

    public static final String[] GREG_MONTHS_EN = {
            "January", "February", "March", "April", "May", "June",
            "July", "August", "September", "October", "November", "December"
    };

    /** index 0 = Sunday */
    public static final String[] WEEKDAYS = {
            "الأحد", "الإثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت"
    };

    public static final String[] WEEKDAYS_EN = {
            "Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday"
    };

    /** Short weekday labels, index 0 = Sunday. */
    public static final String[] WEEKDAYS_SHORT = {
            "أحد", "إثنين", "ثلاثاء", "أربعاء", "خميس", "جمعة", "سبت"
    };

    public static final String[] WEEKDAYS_SHORT_EN = {
            "Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"
    };

    private HijriCal() {}

    public static boolean inRange(int hy) {
        return hy >= START_YEAR && hy <= END_YEAR;
    }

    public static int monthLength(int hy, int hm) {
        if (!inRange(hy) || hm < 1 || hm > 12) return 0;
        String s = MONTHS[hy - START_YEAR];
        return s.charAt(hm - 1) == '1' ? 30 : 29;
    }

    /** Hijri date to epoch day number, or -1 when out of range or invalid. */
    public static int toDayNumber(int hy, int hm, int hd) {
        if (!inRange(hy) || hm < 1 || hm > 12 || hd < 1 || hd > monthLength(hy, hm)) return -1;
        String s = MONTHS[hy - START_YEAR];
        int day = YEAR_START[hy - START_YEAR];
        for (int m = 0; m < hm - 1; m++) day += s.charAt(m) == '1' ? 30 : 29;
        return day + hd - 1;
    }

    /** Epoch day number to {year, month, day} in the Hijri calendar, or null when out of range. */
    public static int[] fromDayNumber(int day) {
        if (day < YEAR_START[0] || day >= YEAR_START[MONTHS.length]) return null;
        int lo = 0, hi = MONTHS.length - 1, y = 0;
        while (lo <= hi) {
            int mid = (lo + hi) >>> 1;
            if (YEAR_START[mid] <= day) { y = mid; lo = mid + 1; } else { hi = mid - 1; }
        }
        String s = MONTHS[y];
        int rest = day - YEAR_START[y];
        int m = 1;
        while (m <= 12) {
            int len = s.charAt(m - 1) == '1' ? 30 : 29;
            if (rest < len) break;
            rest -= len;
            m++;
        }
        return new int[]{y + START_YEAR, m, rest + 1};
    }

    /** Gregorian y/m/d to epoch day number (proleptic Gregorian, no timezone involved). */
    public static int gregToDayNumber(int y, int m, int d) {
        int yy = y - (m <= 2 ? 1 : 0);
        int era = (yy >= 0 ? yy : yy - 399) / 400;
        int yoe = yy - era * 400;
        int doy = (153 * (m + (m > 2 ? -3 : 9)) + 2) / 5 + d - 1;
        int doe = yoe * 365 + yoe / 4 - yoe / 100 + doy;
        return era * 146097 + doe - 719468;
    }

    /** Epoch day number to Gregorian {year, month, day}. */
    public static int[] dayNumberToGreg(int day) {
        int z = day + 719468;
        int era = (z >= 0 ? z : z - 146096) / 146097;
        int doe = z - era * 146097;
        int yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365;
        int y = yoe + era * 400;
        int doy = doe - (365 * yoe + yoe / 4 - yoe / 100);
        int mp = (5 * doy + 2) / 153;
        int d = doy - (153 * mp + 2) / 5 + 1;
        int m = mp + (mp < 10 ? 3 : -9);
        return new int[]{y + (m <= 2 ? 1 : 0), m, d};
    }

    /** 0 = Sunday. Written without Math.floorMod, which only exists from Android 7 (API 24). */
    public static int weekday(int day) {
        int r = (day + 4) % 7;
        return r < 0 ? r + 7 : r;
    }

    /** How many days a Gregorian month has, leap years included. */
    public static int gregMonthLength(int gy, int gm) {
        int nextYear = gm == 12 ? gy + 1 : gy;
        int nextMonth = gm == 12 ? 1 : gm + 1;
        return gregToDayNumber(nextYear, nextMonth, 1) - gregToDayNumber(gy, gm, 1);
    }

    public static String hijriMonthName(int hm) {
        return (hm >= 1 && hm <= 12) ? HIJRI_MONTHS[hm - 1] : "";
    }

    public static String gregMonthName(int gm) {
        return (gm >= 1 && gm <= 12) ? GREG_MONTHS[gm - 1] : "";
    }

    public static String weekdayName(int day) {
        return WEEKDAYS[weekday(day)];
    }

    /** "4 رجب 1448 هـ" */
    public static String formatHijri(int[] h) {
        if (h == null) return "";
        return Numerals.apply(h[2] + " " + hijriMonthName(h[1]) + " " + h[0] + " هـ");
    }

    /** "13 ديسمبر 2026" */
    public static String formatGreg(int[] g) {
        if (g == null) return "";
        return Numerals.apply(g[2] + " " + gregMonthName(g[1]) + " " + g[0]);
    }

    public static String hijriMonthName(int hm, boolean arabic, boolean shortForm) {
        if (!arabic && shortForm && hm >= 1 && hm <= 12) return HIJRI_MONTHS_EN_SHORT[hm - 1];
        return hijriMonthName(hm, arabic);
    }

    public static String hijriMonthName(int hm, boolean arabic) {
        if (hm < 1 || hm > 12) return "";
        return arabic ? HIJRI_MONTHS[hm - 1] : HIJRI_MONTHS_EN[hm - 1];
    }

    public static String gregMonthName(int gm, boolean arabic) {
        if (gm < 1 || gm > 12) return "";
        return arabic ? GREG_MONTHS[gm - 1] : GREG_MONTHS_EN[gm - 1];
    }

    public static String weekdayName(int day, boolean arabic) {
        return arabic ? WEEKDAYS[weekday(day)] : WEEKDAYS_EN[weekday(day)];
    }

    /**
     * Two-letter weekday labels, for the month widget at two cells wide.
     *
     * The full names do not fit a sixteen-dp column: أربعاء alone needs about twenty-seven dp.
     * The app's list still uses the full short form, because it has the width for it.
     */
    public static final String[] WEEKDAYS_NARROW = {
            "أح", "إث", "ثل", "أر", "خم", "جم", "سب"
    };

    public static final String[] WEEKDAYS_NARROW_EN = {
            "Su", "Mo", "Tu", "We", "Th", "Fr", "Sa"
    };

    /**
     * The single letter a month grid puts over each column, the way Apple's month widget does:
     * S M T W T F S in English, and one letter of each Arabic name.
     */
    public static final String[] WEEKDAY_INITIALS_AR = {"ح", "ن", "ث", "ر", "خ", "ج", "س"};
    public static final String[] WEEKDAY_INITIALS_EN = {"S", "M", "T", "W", "T", "F", "S"};

    public static String weekdayInitial(int index, boolean arabic) {
        int i = Math.max(0, Math.min(6, index));
        return arabic ? WEEKDAY_INITIALS_AR[i] : WEEKDAY_INITIALS_EN[i];
    }

    public static String weekdayNarrow(int index, boolean arabic) {
        int i = Math.max(0, Math.min(6, index));
        return arabic ? WEEKDAYS_NARROW[i] : WEEKDAYS_NARROW_EN[i];
    }

    /** The full name of a weekday by its index, Sunday being 0. */
    public static String weekdayLabel(int index, boolean arabic) {
        int i = Math.max(0, Math.min(6, index));
        return arabic ? WEEKDAYS[i] : WEEKDAYS_EN[i];
    }

    public static String weekdayShort(int index, boolean arabic) {
        return arabic ? WEEKDAYS_SHORT[index] : WEEKDAYS_SHORT_EN[index];
    }

    /** "4 رجب 1448 هـ" or "4 Rajab 1448 AH" */
    public static String formatHijri(int[] h, boolean arabic) {
        if (h == null) return "";
        return arabic
                ? Numerals.apply(h[2] + " " + hijriMonthName(h[1], true) + " " + h[0] + " هـ")
                : Numerals.apply(h[2] + " " + hijriMonthName(h[1], false) + " " + h[0] + " AH");
    }

    /** "13 ديسمبر 2026" or "13 December 2026" */
    public static String formatGreg(int[] g, boolean arabic) {
        if (g == null) return "";
        return Numerals.apply(g[2] + " " + gregMonthName(g[1], arabic) + " " + g[0]);
    }
}
