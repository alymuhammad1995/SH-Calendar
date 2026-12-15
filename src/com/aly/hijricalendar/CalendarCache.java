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
    /** Bumped by every invalidate(), so a read that started before a write cannot pass for fresh. */
    private static volatile int generation;
    private static volatile boolean loading;
    /** The callers waiting for the read that is running now, in the order they asked. */
    private static final List<Runnable> waiting = new ArrayList<Runnable>();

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

    /**
     * Forget the snapshot so the next screen asks the provider again, after a write.
     *
     * The generation goes up with it. A read that was already running when the write landed read the
     * calendar from before that write, so it must not be stored as the fresh truth: it is thrown away
     * and the read is made again.
     */
    public static void invalidate() {
        synchronized (waiting) {
            generation++;
            loaded = false;
            at = 0;
        }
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

    /**
     * Loads calendars and the events in [wantFrom, wantTo) in the background, then runs ready.
     *
     * Two things here are what make a redraw after a write actually show the write. A caller that
     * asks while a read is already running is queued rather than dropped, because a dropped caller
     * is a screen that never hears that new data arrived. And a read that overlapped an
     * invalidate() is discarded and made again, because it read the calendar from before the write.
     */
    public static void ensure(final Context context, final int wantFrom, final int wantTo, final Runnable ready) {
        List<Runnable> runNow;
        synchronized (waiting) {
            if (ready != null) waiting.add(ready);
            if (loading) return;                 // the read that is running answers these callers
            if (loaded && fromDay <= wantFrom && toDay >= wantTo
                    && System.currentTimeMillis() - at < FRESH_MS) {
                runNow = drain();
            } else {
                loading = true;
                runNow = null;
            }
        }
        if (runNow != null) {
            postAll(runNow);
            return;
        }
        final int mine = generation;
        final Loaded into = new Loaded();
        final Context app = context == null ? null : context.getApplicationContext();
        final Context reader = app == null ? context : app;
        boolean started = Work.submit("calendar-cache", new Work.Job() {
            public void run() {
                into.calendars = CalendarReader.calendars(reader);
                List<CalendarReader.Event> found = new ArrayList<CalendarReader.Event>();
                if (Settings.showEvents(reader) && HijriCalendarSync.hasRead(reader)) {
                    found = CalendarReader.between(reader, startOfDay(wantFrom), startOfDay(wantTo));
                }
                into.events = found;
            }
        }, new Work.Job() {
            public void run() {
                finish(context, into, wantFrom, wantTo, mine);
            }
        });
        if (!started) {
            // a read under this key is already in flight: keep the callers and try again shortly
            synchronized (waiting) {
                loading = false;
            }
            Work.delay(150L, new Runnable() {
                public void run() {
                    ensure(context, wantFrom, wantTo, null);
                }
            });
        }
    }

    /** What one read found, carried from the background thread to the screen. */
    private static final class Loaded {
        List<CalendarChoices.Calendar> calendars;
        List<CalendarReader.Event> events;
    }

    /** Stores one read, or throws it away when a write landed while it was running. */
    private static void finish(Context context, Loaded into, int wantFrom, int wantTo, int mine) {
        List<Runnable> runNow;
        boolean stale;
        synchronized (waiting) {
            loading = false;
            stale = mine != generation;
            if (!stale) {
                calendars = into == null || into.calendars == null
                        ? new ArrayList<CalendarChoices.Calendar>() : into.calendars;
                events = into == null || into.events == null
                        ? new ArrayList<CalendarReader.Event>() : into.events;
                fromDay = wantFrom;
                toDay = wantTo;
                at = System.currentTimeMillis();
                loaded = true;
            }
            runNow = stale ? null : drain();
        }
        if (stale) {
            // the read overlapped a write: ask again, and answer the callers with that answer
            ensure(context, wantFrom, wantTo, null);
            return;
        }
        version++;
        postAll(runNow);
    }

    /** Takes the waiting callers out of the queue. Called with the lock held. */
    private static List<Runnable> drain() {
        List<Runnable> out = new ArrayList<Runnable>(waiting);
        waiting.clear();
        return out;
    }

    private static void postAll(List<Runnable> ready) {
        if (ready == null) return;
        for (final Runnable one : ready) {
            Work.post(one);
        }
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
