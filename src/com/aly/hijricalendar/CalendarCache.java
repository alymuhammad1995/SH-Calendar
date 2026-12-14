package com.aly.hijricalendar;

import android.content.Context;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The phone's calendars and the events in a window, read once in the background and then drawn
 * from memory.
 *
 * The screen used to ask the calendar provider while it was building itself, three separate
 * times per rebuild. That is the one read that can block long enough to be felt, and it is why
 * this class exists: the screen draws whatever the last load found, and rebuilds once when a new
 * load lands.
 *
 * Day attribution is decided here and nowhere else: an all-day row is anchored to UTC midnight
 * by the provider's own contract, so it is placed by that; a timed row is a moment in time, so
 * it is placed by the phone's own day.
 */
public final class CalendarCache {

    private static final long DAY_MS = 86400000L;
    private static final long FRESH_MS = 120000L;

    private static volatile List<CalendarChoices.Calendar> calendars = new ArrayList<CalendarChoices.Calendar>();
    private static volatile List<CalendarReader.Event> events = new ArrayList<CalendarReader.Event>();
    private static volatile int fromDay;
    private static volatile int toDay;
    private static volatile long at;
    private static volatile int version;
    private static volatile boolean loaded;

    private CalendarCache() {}

    public static int version() {
        return version;
    }

    public static boolean loaded() {
        return loaded;
    }

    public static List<CalendarChoices.Calendar> calendars() {
        return calendars;
    }

    /** Forget the snapshot so the next screen asks the provider again, after a write. */
    public static void invalidate() {
        loaded = false;
        at = 0;
    }

    /** The day a real event belongs to, in the rule described above. */
    public static int dayOf(CalendarReader.Event event) {
        if (event == null) return -1;
        if (event.allDay) return (int) Math.floor(event.startMillis / (double) DAY_MS);
        Calendar moment = Calendar.getInstance();
        moment.setTimeInMillis(event.startMillis);
        return HijriCal.gregToDayNumber(moment.get(Calendar.YEAR), moment.get(Calendar.MONTH) + 1,
                moment.get(Calendar.DAY_OF_MONTH));
    }

    /** Every event the snapshot holds that falls on one real day, earliest first. */
    public static List<CalendarReader.Event> onDay(int realDay) {
        List<CalendarReader.Event> out = new ArrayList<CalendarReader.Event>();
        for (CalendarReader.Event event : events) {
            if (dayOf(event) == realDay) out.add(event);
        }
        return out;
    }

    /** Whether the loaded snapshot already covers this range of days. */
    public static boolean covers(int wantFrom, int wantTo) {
        return loaded && fromDay <= wantFrom && toDay >= wantTo;
    }

    /** The days inside a range that have at least one event. */
    public static Set<Integer> daysIn(int from, int to) {
        Set<Integer> out = new HashSet<Integer>();
        for (CalendarReader.Event event : events) {
            int day = dayOf(event);
            if (day >= from && day < to) out.add(Integer.valueOf(day));
        }
        return out;
    }

    /** The days in the loaded window that have at least one event. */
    public static Set<Integer> days() {
        Set<Integer> out = new HashSet<Integer>();
        for (CalendarReader.Event event : events) {
            int day = dayOf(event);
            if (day > 0) out.add(Integer.valueOf(day));
        }
        return out;
    }

    /** Loads calendars and the events in [wantFrom, wantTo) in the background, then runs ready. */
    public static void ensure(final Context context, final int wantFrom, final int wantTo, final Runnable ready) {
        if (loaded && fromDay <= wantFrom && toDay >= wantTo && System.currentTimeMillis() - at < FRESH_MS) {
            Work.post(ready);
            return;
        }
        Work.submit("calendar-cache", new Work.Job() {
            public void run() {
                List<CalendarChoices.Calendar> found = CalendarReader.calendars(context);
                List<CalendarReader.Event> foundEvents = new ArrayList<CalendarReader.Event>();
                if (Settings.showEvents(context) && HijriCalendarSync.hasRead(context)) {
                    foundEvents = CalendarReader.between(context, startOfDay(wantFrom), startOfDay(wantTo));
                }
                calendars = found;
                events = foundEvents;
                fromDay = wantFrom;
                toDay = wantTo;
                at = System.currentTimeMillis();
                loaded = true;
                Work.post(new Work.Job() {
                    public void run() {
                        version++;
                        if (ready != null) ready.run();
                    }
                });
            }
        }, null);
    }

    /** The moment local midnight starts a given real day, in the phone's own zone. */
    private static long startOfDay(int realDay) {
        int[] gregorian = HijriCal.dayNumberToGreg(realDay);
        if (gregorian == null) return realDay * DAY_MS;
        Calendar moment = Calendar.getInstance();
        moment.set(gregorian[0], gregorian[1] - 1, gregorian[2], 0, 0, 0);
        moment.set(Calendar.MILLISECOND, 0);
        return moment.getTimeInMillis();
    }
}
