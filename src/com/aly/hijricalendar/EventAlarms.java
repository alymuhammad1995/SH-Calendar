package com.aly.hijricalendar;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/**
 * When an event's own reminder is due.
 *
 * The occasion engine is day-granular on purpose: every occasion reminder on a day goes at one
 * hour the user picks. An event is not like that. He sets "10 minutes before" on the event, and
 * that is the moment it has to fire, to the minute. So event reminders are their own little
 * schedule, and this is the arithmetic behind it, kept pure so it can be tested on a plain JVM.
 */
public final class EventAlarms {

    /** One event's reminder, already worked out. */
    public static final class Item {
        public final long eventId;
        public final String title;
        public final long startMillis;
        public final boolean allDay;
        public final int minutesBefore;
        /** The moment the reminder is due. */
        public final long at;

        public Item(long eventId, String title, long startMillis, boolean allDay, int minutesBefore) {
            this.eventId = eventId;
            this.title = title == null ? "" : title;
            this.startMillis = startMillis;
            this.allDay = allDay;
            this.minutesBefore = minutesBefore;
            this.at = startMillis - minutesBefore * 60000L;
        }
    }

    private EventAlarms() {}

    /** The soonest reminder still to come, or null when there is none. */
    public static Item next(List<Item> items, long nowMillis) {
        Item best = null;
        if (items == null) return null;
        for (Item item : items) {
            if (item.at <= nowMillis) continue;
            if (best == null || item.at < best.at) best = item;
        }
        return best;
    }

    /**
     * The reminders whose moment has arrived and is no older than {@code sinceMillis}: the alarm
     * fired, or the phone woke up after it should have. Earliest first, so the oldest missed one is
     * said first when several are.
     */
    public static List<Item> due(List<Item> items, long nowMillis, long sinceMillis) {
        List<Item> out = new ArrayList<Item>();
        if (items == null) return out;
        for (Item item : items) {
            if (item.at > nowMillis || item.at < sinceMillis) continue;
            out.add(item);
        }
        java.util.Collections.sort(out, new java.util.Comparator<Item>() {
            public int compare(Item a, Item b) {
                return a.at == b.at ? 0 : (a.at < b.at ? -1 : 1);
            }
        });
        return out;
    }

    /** The stable name of one delivered event reminder, so it is said once and never replayed. */
    public static String token(Item item) {
        return "evt-" + item.eventId + "@" + dayOf(item.at);
    }

    /** The real day number a wall-clock millisecond falls on, in the phone's own zone. */
    public static int dayOf(long millis) {
        Calendar moment = Calendar.getInstance();
        moment.setTimeInMillis(millis);
        return HijriCal.gregToDayNumber(moment.get(Calendar.YEAR), moment.get(Calendar.MONTH) + 1,
                moment.get(Calendar.DAY_OF_MONTH));
    }

    /** How the reminder reads in the notification: the event's own time, marked late when it is. */
    public static String when(long startMillis, long nowMillis, boolean arabic) {
        Calendar start = Calendar.getInstance();
        start.setTimeInMillis(startMillis);
        String clock = String.format("%02d:%02d", start.get(Calendar.HOUR_OF_DAY), start.get(Calendar.MINUTE));
        boolean late = nowMillis > startMillis + 60000L;
        if (arabic) return late ? "فات — كان " + Numerals.apply(clock) : "بيبدأ " + Numerals.apply(clock);
        return late ? "Missed — it was at " + clock : "Starts at " + clock;
    }
}
