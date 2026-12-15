package com.aly.hijricalendar;

import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.CalendarContract;

import java.util.TimeZone;

/**
 * One event, read back from the calendar it actually lives in, and written back to it.
 *
 * The card used to be read only: a row was something to look at, not something to open. This is
 * the other half - the record behind a row, and the two writes it allows, an update and a delete -
 * always addressed by the event's own id, so the row that is changed is the row that was tapped and
 * never a guess from its title or its time.
 *
 * Nothing here decides whether the user meant it: the screen asks, and this class only says what
 * the calendar did, in words the user can read.
 */
public final class EventEdit {

    /** What the calendar holds for one event, as the form needs it. */
    public static final class Record {
        public String title = "";
        public long eventId = -1;
        public long startMillis;
        public long endMillis;
        public boolean allDay;
        public long calendarId = -1;
        /** The calendar's own name, so a refusal can say which calendar refused. */
        public String calendarName = "";
        public int reminderMinutes = EventDraft.NO_REMINDER;
        public boolean recurring;
        public boolean writable;
        /** The calendar's own words when the read failed, null when it worked. */
        public String failure;
    }

    private EventEdit() {}

    /** The real day number the record sits on, the same rule the card uses. */
    public static int dayOf(Record record) {
        if (record == null) return -1;
        if (record.allDay) return (int) Math.floor(record.startMillis / (double) 86400000L);
        java.util.Calendar moment = java.util.Calendar.getInstance();
        moment.setTimeInMillis(record.startMillis);
        return HijriCal.gregToDayNumber(moment.get(java.util.Calendar.YEAR),
                moment.get(java.util.Calendar.MONTH) + 1, moment.get(java.util.Calendar.DAY_OF_MONTH));
    }

    /** Reads one event by id, with its reminder and whether this app may write to its calendar. */
    public static Record read(Context context, long eventId) {
        Record record = new Record();
        record.eventId = eventId;
        ContentResolver resolver = context.getContentResolver();
        Cursor cursor = null;
        try {
            cursor = resolver.query(CalendarContract.Events.CONTENT_URI,
                    new String[]{CalendarContract.Events.TITLE, CalendarContract.Events.DTSTART,
                            CalendarContract.Events.DTEND, CalendarContract.Events.ALL_DAY,
                            CalendarContract.Events.CALENDAR_ID, CalendarContract.Events.RRULE,
                            CalendarContract.Events.DELETED},
                    CalendarContract.Events._ID + "=?", new String[]{String.valueOf(eventId)}, null);
            if (cursor == null || !cursor.moveToFirst()) {
                record.failure = "the event is not in the calendar any more";
                return record;
            }
            record.title = cursor.getString(0) == null ? "" : cursor.getString(0);
            record.startMillis = cursor.isNull(1) ? 0 : cursor.getLong(1);
            record.endMillis = cursor.isNull(2) ? record.startMillis + 3600000L : cursor.getLong(2);
            record.allDay = !cursor.isNull(3) && cursor.getInt(3) == 1;
            record.calendarId = cursor.getLong(4);
            record.recurring = !cursor.isNull(5) && cursor.getString(5) != null
                    && cursor.getString(5).length() > 0;
        } catch (Throwable error) {
            record.failure = String.valueOf(error.getMessage());
            return record;
        } finally {
            if (cursor != null) cursor.close();
        }
        record.reminderMinutes = reminderOf(context, eventId);
        record.writable = writable(context, record.calendarId);
        record.calendarName = nameOf(context, record.calendarId);
        return record;
    }

    /** The earliest reminder the calendar holds for this event, or NO_REMINDER. */
    static int reminderOf(Context context, long eventId) {
        Cursor cursor = null;
        int best = EventDraft.NO_REMINDER;
        try {
            cursor = context.getContentResolver().query(CalendarContract.Reminders.CONTENT_URI,
                    new String[]{CalendarContract.Reminders.MINUTES},
                    CalendarContract.Reminders.EVENT_ID + "=?", new String[]{String.valueOf(eventId)}, null);
            while (cursor != null && cursor.moveToNext()) {
                int minutes = cursor.getInt(0);
                if (minutes < 0) continue;
                if (best == EventDraft.NO_REMINDER || minutes < best) best = minutes;
            }
        } catch (Throwable ignored) {
            // no reminders readable reads as none, which the form shows as "no reminder"
        } finally {
            if (cursor != null) cursor.close();
        }
        return best;
    }

    /** Whether the app is allowed to write to the calendar this event sits in. */
    static boolean writable(Context context, long calendarId) {
        for (CalendarChoices.Calendar calendar : CalendarReader.calendars(context)) {
            if (calendar.id == calendarId) return CalendarChoices.canWrite(calendar);
        }
        return false;
    }

    /** The calendar's own name, or an empty string when it cannot be read. */
    static String nameOf(Context context, long calendarId) {
        for (CalendarChoices.Calendar calendar : CalendarReader.calendars(context)) {
            if (calendar.id == calendarId) {
                return calendar.name == null ? "" : calendar.name;
            }
        }
        return "";
    }

    /** Writes the form's answers back to the event's own row. Null on success. */
    public static String update(Context context, Record record, EventDraft draft) {
        if (record == null || record.eventId < 0) return "the event is not known";
        ContentResolver resolver = context.getContentResolver();
        try {
            ContentValues values = new ContentValues();
            values.put(CalendarContract.Events.TITLE, draft.title);
            values.put(CalendarContract.Events.DTSTART, draft.startMillis);
            values.put(CalendarContract.Events.DTEND, draft.endMillis);
            values.put(CalendarContract.Events.ALL_DAY, draft.allDay ? 1 : 0);
            values.put(CalendarContract.Events.EVENT_TIMEZONE, TimeZone.getDefault().getID());
            if (draft.calendarId != record.calendarId) {
                values.put(CalendarContract.Events.CALENDAR_ID, draft.calendarId);
            }
            Uri target = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, record.eventId);
            int rows = resolver.update(target, values, null, null);
            if (rows <= 0) return "the calendar did not change the event";
            String reminder = setReminder(context, record.eventId, draft.reminderMinutes);
            if (reminder != null) return reminder;
            return null;
        } catch (Throwable error) {
            return String.valueOf(error.getMessage());
        }
    }

    /**
     * Removes the event, and with it every reminder the calendar holds for it.
     *
     * Two ways of asking, because a provider that answers zero to an id-addressed delete still
     * deletes by selection, and one of the two is what a calendar actually honours. A delete that
     * returns rows is then checked against the calendar itself: the caller is told the event is
     * gone only when it is gone.
     */
    public static String delete(Context context, Record record) {
        if (record == null || record.eventId < 0) return "the event is not known";
        try {
            Uri target = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, record.eventId);
            int rows = context.getContentResolver().delete(target, null, null);
            if (rows <= 0) {
                rows = context.getContentResolver().delete(CalendarContract.Events.CONTENT_URI,
                        CalendarContract.Events._ID + "=?", new String[]{String.valueOf(record.eventId)});
            }
            if (rows <= 0) return "the calendar removed nothing";
            return null;
        } catch (Throwable error) {
            return String.valueOf(error.getMessage());
        }
    }

    /** Whether the event's row is still in the calendar: the check that a delete really happened. */
    public static boolean exists(Context context, long eventId) {
        Cursor cursor = null;
        try {
            cursor = context.getContentResolver().query(CalendarContract.Events.CONTENT_URI,
                    new String[]{CalendarContract.Events._ID},
                    CalendarContract.Events._ID + "=?", new String[]{String.valueOf(eventId)}, null);
            return cursor != null && cursor.moveToFirst();
        } catch (Throwable ignored) {
            // a row that cannot be read back is not evidence that it is still there
            return false;
        } finally {
            if (cursor != null) cursor.close();
        }
    }

    /** One reminder for this event, exactly what the form asked for, and nothing left over. */
    private static String setReminder(Context context, long eventId, int minutes) {
        ContentResolver resolver = context.getContentResolver();
        try {
            resolver.delete(CalendarContract.Reminders.CONTENT_URI,
                    CalendarContract.Reminders.EVENT_ID + "=?", new String[]{String.valueOf(eventId)});
            if (minutes == EventDraft.NO_REMINDER) return null;
            ContentValues values = new ContentValues();
            values.put(CalendarContract.Reminders.EVENT_ID, eventId);
            values.put(CalendarContract.Reminders.MINUTES, minutes);
            values.put(CalendarContract.Reminders.METHOD, CalendarContract.Reminders.METHOD_ALERT);
            resolver.insert(CalendarContract.Reminders.CONTENT_URI, values);
            return null;
        } catch (Throwable error) {
            return String.valueOf(error.getMessage());
        }
    }
}
