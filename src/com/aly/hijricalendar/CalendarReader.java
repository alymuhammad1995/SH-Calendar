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
        public final boolean allDay;
        public final long calendarId;
        public final int color;
        Event(String title, long startMillis, boolean allDay, long calendarId, int color) {
            this.title = title;
            this.startMillis = startMillis;
            this.allDay = allDay;
            this.calendarId = calendarId;
            this.color = color;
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

    private CalendarReader() {}

    /** Events in a window, excluding the calendar this app writes to. */
    public static List<Event> between(Context context, long startMillis, long endMillis) {
        List<Event> events = new ArrayList<Event>();
        Cursor cursor = null;
        try {
            long own = HijriCalendarSync.ownCalendarId(context, false);
            cursor = CalendarContract.Instances.query(context.getContentResolver(),
                    new String[]{CalendarContract.Instances.TITLE, CalendarContract.Instances.BEGIN,
                            CalendarContract.Instances.ALL_DAY, CalendarContract.Instances.CALENDAR_ID,
                            CalendarContract.Instances.CALENDAR_COLOR},
                    startMillis, endMillis);
            java.util.List<Long> hidden = Settings.hiddenCalendars(context);
            if (cursor != null) {
                while (cursor.moveToNext()) {
                    long calendarId = cursor.getLong(3);
                    if (own >= 0 && calendarId == own) continue;
                    if (hidden.contains(Long.valueOf(calendarId))) continue;
                    String title = cursor.getString(0);
                    if (title == null || title.length() == 0) continue;
                    events.add(new Event(title, cursor.getLong(1), cursor.getInt(2) == 1, calendarId,
                            cursor.getInt(4)));
                }
            }
        } catch (Throwable ignored) {
            // no permission or no calendars: the app simply shows no events
        } finally {
            if (cursor != null) cursor.close();
        }
        return events;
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
