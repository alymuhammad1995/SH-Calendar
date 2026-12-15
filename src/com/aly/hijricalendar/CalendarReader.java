package com.aly.hijricalendar;

import android.content.Context;
import android.database.Cursor;
import android.provider.CalendarContract;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/** Read-only view of the phone's calendars, used to show the user's own events. */
public final class CalendarReader {

    public static final class Event {
        public final String title;
        public final long startMillis;
        public final long endMillis;
        public final boolean allDay;
        public final long calendarId;
        public final int color;
        /** The row this came from: what an edit or a delete is addressed to. */
        public final long eventId;
        Event(String title, long startMillis, long endMillis, boolean allDay, long calendarId,
              int color, long eventId) {
            this.title = title;
            this.startMillis = startMillis;
            this.endMillis = endMillis;
            this.allDay = allDay;
            this.calendarId = calendarId;
            this.color = color;
            this.eventId = eventId;
        }
    }

    /** Every calendar on the phone the app is allowed to see, with its colour and access. */
    public static List<CalendarChoices.Calendar> calendars(Context context) {
        List<CalendarChoices.Calendar> found = new ArrayList<CalendarChoices.Calendar>();
        Cursor cursor = null;
        try {
            cursor = context.getContentResolver().query(CalendarContract.Calendars.CONTENT_URI,
                    new String[]{CalendarContract.Calendars._ID,
                            CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
                            CalendarContract.Calendars.ACCOUNT_NAME,
                            CalendarContract.Calendars.CALENDAR_COLOR,
                            CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL,
                            CalendarContract.Calendars.IS_PRIMARY},
                    null, null, null);
            if (cursor != null) {
                while (cursor.moveToNext()) {
                    found.add(new CalendarChoices.Calendar(
                            cursor.getLong(0), cursor.getString(1), cursor.getString(2),
                            cursor.getInt(3), true, cursor.getInt(4),
                            !cursor.isNull(5) && cursor.getInt(5) == 1));
                }
            }
        } catch (Throwable ignored) {
            // no permission, or no calendars
        } finally {
            if (cursor != null) cursor.close();
        }
        return found;
    }

    private static volatile java.util.Set<Long> appIds;
    private static volatile long appIdsAt;

    /**
     * Every calendar of the app's own, by id, read from the phone and kept for a minute.
     *
     * It is a set rather than one id because the app has more than one calendar and, on this
     * phone, more than one copy of each: skipping only the id the app happens to resolve would
     * leave the copies' events on the screen. Matched by name, which is what a copy shares.
     */
    public static java.util.Set<Long> appCalendarIds(Context context) {
        java.util.Set<Long> cached = appIds;
        if (cached != null && System.currentTimeMillis() - appIdsAt < 60000L) return cached;
        java.util.Set<Long> found = new java.util.HashSet<Long>();
        Cursor cursor = null;
        try {
            cursor = context.getContentResolver().query(CalendarContract.Calendars.CONTENT_URI,
                    new String[]{CalendarContract.Calendars._ID,
                            CalendarContract.Calendars.CALENDAR_DISPLAY_NAME},
                    null, null, null);
            while (cursor != null && cursor.moveToNext()) {
                if (HijriCalendarSync.isAppCalendarName(cursor.getString(1))) {
                    found.add(Long.valueOf(cursor.getLong(0)));
                }
            }
        } catch (Throwable ignored) {
            // no permission or no calendars: nothing is known to be the app's
        } finally {
            if (cursor != null) cursor.close();
        }
        appIds = found;
        appIdsAt = System.currentTimeMillis();
        return found;
    }

    /** Forget the set above, so a calendar the app creates is skipped on the next read. */
    public static void forgetAppCalendars() {
        appIds = null;
        appIdsAt = 0;
    }

    private CalendarReader() {}

    /** Events in a window, excluding the calendar this app writes to. */
    public static List<Event> between(Context context, long startMillis, long endMillis) {
        List<Event> events = new ArrayList<Event>();
        Cursor cursor = null;
        try {
            java.util.Set<Long> ours = appCalendarIds(context);
            cursor = CalendarContract.Instances.query(context.getContentResolver(),
                    new String[]{CalendarContract.Instances.TITLE, CalendarContract.Instances.BEGIN,
                            CalendarContract.Instances.ALL_DAY, CalendarContract.Instances.CALENDAR_ID,
                            CalendarContract.Instances.CALENDAR_COLOR, CalendarContract.Instances.EVENT_ID,
                            CalendarContract.Instances.END},
                    startMillis, endMillis);
            java.util.List<Long> hidden = Settings.hiddenCalendars(context);
            if (cursor != null) {
                while (cursor.moveToNext()) {
                    long calendarId = cursor.getLong(3);
                    if (ours.contains(Long.valueOf(calendarId))) continue;
                    if (hidden.contains(Long.valueOf(calendarId))) continue;
                    String title = cursor.getString(0);
                    if (title == null || title.length() == 0) continue;
                    events.add(new Event(title, cursor.getLong(1), cursor.getLong(6), cursor.getInt(2) == 1,
                            calendarId, cursor.getInt(4), cursor.getLong(5)));
                }
            }
        } catch (Throwable ignored) {
            // no permission or no calendars: the app simply shows no events
        } finally {
            if (cursor != null) cursor.close();
        }
        return events;
    }

    /**
     * Events in a window, each with the earliest reminder the phone holds for it.
     *
     * This is what makes an app-created event remind him at its own offset: the reminder row the
     * write path puts next to the event is read back here, not assumed. The app's own Hijri
     * calendar and any calendar he hid are skipped, exactly as the events card does.
     */
    public static List<EventAlarms.Item> withReminders(Context context, long startMillis, long endMillis) {
        List<EventAlarms.Item> out = new ArrayList<EventAlarms.Item>();
        java.util.Map<Long, Integer> minutes = new java.util.LinkedHashMap<Long, Integer>();
        List<Object[]> found = new ArrayList<Object[]>();
        Cursor cursor = null;
        try {
            java.util.Set<Long> ours = appCalendarIds(context);
            java.util.List<Long> hidden = Settings.hiddenCalendars(context);
            cursor = context.getContentResolver().query(CalendarContract.Events.CONTENT_URI,
                    new String[]{CalendarContract.Events._ID, CalendarContract.Events.TITLE,
                            CalendarContract.Events.DTSTART, CalendarContract.Events.ALL_DAY,
                            CalendarContract.Events.CALENDAR_ID},
                    CalendarContract.Events.DTSTART + ">=? AND " + CalendarContract.Events.DTSTART + "<? AND "
                            + CalendarContract.Events.DELETED + "=0",
                    new String[]{String.valueOf(startMillis), String.valueOf(endMillis)}, null);
            while (cursor != null && cursor.moveToNext()) {
                long calendarId = cursor.getLong(4);
                if (ours.contains(Long.valueOf(calendarId))) continue;
                if (hidden.contains(Long.valueOf(calendarId))) continue;
                String title = cursor.getString(1);
                if (title == null || title.trim().length() == 0) continue;
                long id = cursor.getLong(0);
                found.add(new Object[]{Long.valueOf(id), Long.valueOf(cursor.getLong(2)),
                        Boolean.valueOf(cursor.getInt(3) == 1), title.trim()});
            }
        } catch (Throwable ignored) {
            // no permission or no events: there is nothing to remind about
        } finally {
            if (cursor != null) cursor.close();
        }
        if (found.isEmpty()) return out;

        // one query for the reminders of just these events, taking the earliest reminder each
        StringBuilder ids = new StringBuilder();
        String[] args = new String[found.size()];
        for (int i = 0; i < found.size(); i++) {
            if (i > 0) ids.append(',');
            ids.append('?');
            args[i] = String.valueOf(found.get(i)[0]);
        }
        cursor = null;
        try {
            cursor = context.getContentResolver().query(CalendarContract.Reminders.CONTENT_URI,
                    new String[]{CalendarContract.Reminders.EVENT_ID, CalendarContract.Reminders.MINUTES},
                    CalendarContract.Reminders.EVENT_ID + " IN (" + ids + ")", args, null);
            while (cursor != null && cursor.moveToNext()) {
                long eventId = cursor.getLong(0);
                int before = cursor.getInt(1);
                if (before < 0) continue;
                Integer existing = minutes.get(Long.valueOf(eventId));
                if (existing == null || before < existing.intValue()) minutes.put(Long.valueOf(eventId), before);
            }
        } catch (Throwable ignored) {
            // no reminders readable: the app simply does not schedule any
        } finally {
            if (cursor != null) cursor.close();
        }

        for (Object[] row : found) {
            Long eventId = (Long) row[0];
            Integer before = minutes.get(eventId);
            if (before == null) continue;
            out.add(new EventAlarms.Item(eventId.longValue(), (String) row[3], ((Long) row[1]).longValue(),
                    ((Boolean) row[2]).booleanValue(), before.intValue()));
        }
        return out;
    }

    public static long startOfToday() {
        Calendar calendar = Calendar.getInstance();
        calendar.set(Calendar.HOUR_OF_DAY, 0);
        calendar.set(Calendar.MINUTE, 0);
        calendar.set(Calendar.SECOND, 0);
        calendar.set(Calendar.MILLISECOND, 0);
        return calendar.getTimeInMillis();
    }
}
