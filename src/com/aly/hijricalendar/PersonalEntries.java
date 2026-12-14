package com.aly.hijricalendar;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

/**
 * The user's own occasions. Stored as one line per entry so the format needs no library
 * and can be tested on a plain JVM:
 *
 *   id|name|calendar|year|month|day|repeat|updatedAt|kind|greeting
 *
 * calendar is "h" for a Hijri date or "g" for a Gregorian one. A Hijri entry keeps its Hijri
 * date and therefore moves with the sighting adjustment; a Gregorian entry never moves.
 *
 * kind is what sort of occasion it is, for the greeting on its card; a line written before it
 * existed has eight fields and reads as "other", which then falls back to the name.
 *
 * updatedAt is when the occasion was last changed, in milliseconds. It exists for one reason:
 * without it a copy from the account and a copy on the phone cannot be compared, and a restore
 * would have to either lose the newer edit or duplicate the occasion. A line written before this
 * field existed reads with 0, which is older than anything edited since, so old data merges
 * correctly rather than being discarded.
 */
public final class PersonalEntries {

    public static final class Entry {
        public final String id;
        public final String name;
        /** {@link OccasionKind}: what kind of occasion this is, or "other" when he never said. */
        public final String kind;
        public final boolean hijri;
        public final int year;
        public final int month;
        public final int day;
        public final boolean repeat;
        /** When this occasion was last changed, or 0 for one written before the field existed. */
        public final long updatedAt;
        /** The words he wrote on this occasion's card, or "" to use the occasion's own greeting. */
        public final String greeting;

        public Entry(String id, String name, boolean hijri, int year, int month, int day, boolean repeat) {
            this(id, name, hijri, year, month, day, repeat, 0L);
        }

        public Entry(String id, String name, boolean hijri, int year, int month, int day, boolean repeat,
                     long updatedAt) {
            this(id, name, OccasionKind.OTHER, hijri, year, month, day, repeat, updatedAt);
        }

        public Entry(String id, String name, String kind, boolean hijri, int year, int month, int day,
                     boolean repeat, long updatedAt) {
            this(id, name, kind, hijri, year, month, day, repeat, updatedAt, "");
        }

        public Entry(String id, String name, String kind, boolean hijri, int year, int month, int day,
                     boolean repeat, long updatedAt, String greeting) {
            this.id = id;
            this.name = name;
            this.kind = kind == null ? OccasionKind.OTHER : kind;
            this.hijri = hijri;
            this.year = year;
            this.month = month;
            this.day = day;
            this.repeat = repeat;
            this.updatedAt = updatedAt;
            this.greeting = greeting == null ? "" : greeting;
        }

        /** The same occasion with a fresh change time, for every path that edits one. */
        public Entry touched(long when) {
            return new Entry(id, name, kind, hijri, year, month, day, repeat, when, greeting);
        }

        /**
         * The same occasion with different words on its card. The change time is left alone on
         * purpose: the greeting is only ever read on this phone, so rewriting it must not make the
         * calendar copy look newer and start a sync over words that are not in it.
         */
        public Entry withGreeting(String words) {
            return new Entry(id, name, kind, hijri, year, month, day, repeat, updatedAt, words);
        }
    }

    private PersonalEntries() {}

    private static String escape(String value) {
        if (value == null) return "";
        return value.replace("\\", "\\\\").replace("|", "\\p").replace("\n", "\\n").replace("\r", "");
    }

    private static String unescape(String value) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '\\' && i + 1 < value.length()) {
                char next = value.charAt(++i);
                if (next == 'p') out.append('|');
                else if (next == 'n') out.append('\n');
                else if (next == '\\') out.append('\\');
                else out.append(next);
            } else {
                out.append(c);
            }
        }
        return out.toString();
    }

    public static String serialize(List<Entry> entries) {
        StringBuilder out = new StringBuilder();
        for (Entry entry : entries) {
            out.append(escape(entry.id)).append('|')
                    .append(escape(entry.name)).append('|')
                    .append(entry.hijri ? 'h' : 'g').append('|')
                    .append(entry.year).append('|')
                    .append(entry.month).append('|')
                    .append(entry.day).append('|')
                    .append(entry.repeat ? '1' : '0').append('|')
                    .append(entry.updatedAt).append('|')
                    .append(escape(entry.kind)).append('|')
                    .append(escape(entry.greeting))
                    .append('\n');
        }
        return out.toString();
    }

    /** Parses what {@link #serialize(List)} wrote. Bad lines are skipped, never fatal. */
    public static List<Entry> parse(String text) {
        List<Entry> entries = new ArrayList<Entry>();
        if (text == null) return entries;
        for (String line : text.split("\n")) {
            if (line.trim().length() == 0) continue;
            String[] parts = split(line);
            if (parts == null) continue;
            try {
                String id = unescape(parts[0]);
                String name = unescape(parts[1]);
                boolean hijri = "h".equals(parts[2]);
                int year = Integer.parseInt(parts[3]);
                int month = Integer.parseInt(parts[4]);
                int day = Integer.parseInt(parts[5]);
                boolean repeat = "1".equals(parts[6]);
                long updatedAt = 0L;
                if (parts.length >= 8) {
                    try {
                        updatedAt = Long.parseLong(parts[7].trim());
                    } catch (Throwable ignored) {
                        updatedAt = 0L;
                    }
                }
                String kind = parts.length >= 9 ? unescape(parts[8]) : OccasionKind.OTHER;
                if (kind.length() == 0) kind = OccasionKind.OTHER;
                String greeting = parts.length >= 10 ? unescape(parts[9]) : "";
                if (id.length() == 0 || name.length() == 0) continue;
                if (month < 1 || month > 12 || day < 1 || day > 31) continue;
                entries.add(new Entry(id, name, kind, hijri, year, month, day, repeat, updatedAt, greeting));
            } catch (Throwable ignored) {
                // skip the damaged line
            }
        }
        return entries;
    }

    private static String[] split(String line) {
        List<String> parts = new ArrayList<String>();
        StringBuilder current = new StringBuilder();
        boolean escaped = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (escaped) {
                current.append('\\').append(c);
                escaped = false;
            } else if (c == '\\') {
                escaped = true;
            } else if (c == '|') {
                parts.add(current.toString());
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        if (escaped) current.append('\\');
        parts.add(current.toString());
        // seven fields is a line written before the change time existed, eight before the kind,
        // nine is current; anything else is not one of ours
        if (parts.size() < 7 || parts.size() > 10) return null;
        return parts.toArray(new String[0]);
    }

    /**
     * The yearly rule the calendar copy should carry, or null when it should carry none.
     * A Gregorian anniversary falls on the same Gregorian day every year, so a yearly rule is
     * exactly right. A Hijri anniversary moves about eleven days earlier every Gregorian year,
     * so a yearly rule would land it on the wrong day; those are kept correct by moving the
     * row to the next occurrence on every sync instead.
     */
    public static String recurrenceRule(Entry entry) {
        if (entry == null || !entry.repeat || entry.hijri) return null;
        return "FREQ=YEARLY";
    }

    /** The next time this entry happens, as a real day number, or -1 when it cannot happen. */
    public static int nextOccurrence(Entry entry, int todayReal, int adjust) {
        if (entry.hijri) {
            if (!HijriCal.inRange(entry.year)) return -1;
            if (!entry.repeat) {
                int day = HijriCal.toDayNumber(entry.year, entry.month, entry.day);
                return day < 0 ? -1 : day - adjust;
            }
            int[] today = HijriCal.fromDayNumber(todayReal + adjust);
            int startYear = today == null ? entry.year : today[0];
            for (int y = Math.max(entry.year, startYear); y <= HijriCal.END_YEAR; y++) {
                if (entry.day > HijriCal.monthLength(y, entry.month)) continue;
                int day = HijriCal.toDayNumber(y, entry.month, entry.day);
                if (day < 0) continue;
                int real = day - adjust;
                if (real >= todayReal) return real;
            }
            return -1;
        }
        int real = HijriCal.gregToDayNumber(entry.year, entry.month, entry.day);
        int[] back = HijriCal.dayNumberToGreg(real);
        if (back[0] != entry.year || back[1] != entry.month || back[2] != entry.day) return -1;
        if (!entry.repeat) return real;
        int year = entry.year;
        int[] today = HijriCal.dayNumberToGreg(todayReal);
        while (year < today[0] + 3) {
            int candidate = HijriCal.gregToDayNumber(year, entry.month, entry.day);
            int[] check = HijriCal.dayNumberToGreg(candidate);
            if (check[0] == year && check[1] == entry.month && check[2] == entry.day && candidate >= todayReal) {
                return candidate;
            }
            year++;
        }
        return -1;
    }

    /** Adds every real day this entry lands on inside [startReal, endReal). */
    public static void collectInRange(Entry entry, int startReal, int endReal, int adjust, Set<Integer> out) {
        if (entry.hijri) {
            int[] first = HijriCal.fromDayNumber(startReal + adjust);
            int[] last = HijriCal.fromDayNumber(endReal + adjust);
            if (first == null || last == null) return;
            int from = Math.max(first[0] - 1, HijriCal.START_YEAR);
            int to = Math.min(last[0] + 1, HijriCal.END_YEAR);
            for (int y = from; y <= to; y++) {
                if (!entry.repeat && y != entry.year) continue;
                if (entry.month < 1 || entry.month > 12) continue;
                if (entry.day > HijriCal.monthLength(y, entry.month)) continue;
                int real = HijriCal.toDayNumber(y, entry.month, entry.day) - adjust;
                if (real >= startReal && real < endReal) out.add(real);
            }
            return;
        }
        int[] first = HijriCal.dayNumberToGreg(startReal);
        int[] last = HijriCal.dayNumberToGreg(endReal);
        for (int y = first[0] - 1; y <= last[0] + 1; y++) {
            if (!entry.repeat && y != entry.year) continue;
            int real = HijriCal.gregToDayNumber(y, entry.month, entry.day);
            int[] back = HijriCal.dayNumberToGreg(real);
            if (back[0] != y || back[1] != entry.month || back[2] != entry.day) continue;
            if (real >= startReal && real < endReal) out.add(real);
        }
    }

    /** Entries ordered by when they next happen. */
    public static List<Entry> upcoming(List<Entry> entries, final int todayReal, final int adjust) {
        List<Entry> sorted = new ArrayList<Entry>(entries);
        Collections.sort(sorted, new Comparator<Entry>() {
            public int compare(Entry a, Entry b) {
                int da = nextOccurrence(a, todayReal, adjust);
                int db = nextOccurrence(b, todayReal, adjust);
                if (da < 0 && db < 0) return a.name.compareTo(b.name);
                if (da < 0) return 1;
                if (db < 0) return -1;
                return da - db;
            }
        });
        return sorted;
    }
}
