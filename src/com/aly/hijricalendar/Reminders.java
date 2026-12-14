package com.aly.hijricalendar;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Which reminders are due, as pure arithmetic over real day numbers, so the whole rule can be
 * tested on a plain JVM.
 *
 * A target is something worth reminding about on a known day: a religious occasion, a national
 * one, or one of the user's own. A reminder falls a chosen number of days before its target, and
 * a target whose reminder day is today still counts, so turning reminders on the morning of an
 * occasion does not miss it.
 */
public final class Reminders {

    /** The lead times offered, in days before the occasion. */
    public static final int[] LEADS = {0, 1, 3, 7};

    /** A lead that means this occasion gets no reminder at all. */
    public static final int NO_REMINDER = -2;

    public static final class Target {
        public final String key;
        public final int realDay;
        public final String nameAr;
        public final String nameEn;
        /** This target's own lead in days, or -1 to follow the global setting. */
        public final int lead;

        /**
         * Which calendar this target belongs to, which is the one that leads when its date is
         * written out. A religious occasion is a Hijri date; a country occasion and a calendar
         * event are Gregorian dates; one of his own follows whichever calendar he saved it in.
         */
        public final boolean hijri;

        public Target(String key, int realDay, String nameAr, String nameEn) {
            this(key, realDay, nameAr, nameEn, -1, true);
        }

        public Target(String key, int realDay, String nameAr, String nameEn, int lead) {
            this(key, realDay, nameAr, nameEn, lead, true);
        }

        public Target(String key, int realDay, String nameAr, String nameEn, int lead, boolean hijri) {
            this.key = key;
            this.realDay = realDay;
            this.nameAr = nameAr;
            this.nameEn = nameEn;
            this.lead = lead;
            this.hijri = hijri;
        }
    }

    public static final class Item {
        public final String key;
        public final int realDay;
        public final int remindDay;
        public final String nameAr;
        public final String nameEn;
        /** The calendar the occasion was saved in, which leads when the date is written out. */
        public final boolean hijri;

        Item(Target target, int remindDay) {
            this.key = target.key;
            this.realDay = target.realDay;
            this.remindDay = remindDay;
            this.nameAr = target.nameAr;
            this.nameEn = target.nameEn;
            this.hijri = target.hijri;
        }
    }

    private Reminders() {}

    /** Clamps a stored lead to one of the offered values, defaulting to one day. */
    public static int saneLead(int lead) {
        if (lead == NO_REMINDER) return NO_REMINDER;
        for (int allowed : LEADS) {
            if (lead == allowed) return lead;
        }
        return 1;
    }

    /** The first reminder at or after {@code fromDay}, or null when there is none before {@code toDay}. */
    public static Item next(List<Target> targets, int leadDays, int fromDay, int toDay) {
        List<Item> due = due(targets, leadDays, fromDay, toDay);
        return due.isEmpty() ? null : due.get(0);
    }

    /** Every reminder whose day falls in [fromDay, toDay), earliest first. */
    public static List<Item> due(List<Target> targets, int leadDays, int fromDay, int toDay) {
        int lead = saneLead(leadDays);
        List<Item> out = new ArrayList<Item>();
        if (targets == null) return out;
        for (Target target : targets) {
            if (target == null || target.realDay < fromDay) continue;
            if (target.lead == NO_REMINDER) continue;
            int remindDay = target.realDay - (target.lead >= 0 ? saneLead(target.lead) : lead);
            if (remindDay < fromDay || remindDay >= toDay) continue;
            out.add(new Item(target, remindDay));
        }
        Collections.sort(out, new Comparator<Item>() {
            public int compare(Item a, Item b) {
                if (a.remindDay != b.remindDay) return a.remindDay - b.remindDay;
                return a.realDay - b.realDay;
            }
        });
        return out;
    }

    /** A stable notification id: the same occasion on the same reminder day never doubles up. */
    public static int notificationId(Item item) {
        return (item.key + "@" + item.remindDay).hashCode();
    }

    /** How the reminder reads in the notification's second line. */
    public static String when(int remindDay, int realDay, boolean arabic) {
        int days = realDay - remindDay;
        if (days <= 0) return arabic ? "النهارده" : "Today";
        if (days == 1) return arabic ? "بكرة" : "Tomorrow";
        if (days == 7) return arabic ? "بعد أسبوع" : "In a week";
        return arabic ? "بعد " + Numerals.apply(days) + " أيام" : "In " + days + " days";
    }
}
