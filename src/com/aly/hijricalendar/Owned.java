package com.aly.hijricalendar;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.List;

/**
 * What the app has created, kept on the phone so a removal can find it later: after a restart,
 * after the user switched accounts, and after they renamed the calendar in their calendar app.
 *
 * Deliberately its own preference file and deliberately not in the backup: the ids are only
 * meaningful on the device that created them, so carrying them to another phone would describe
 * rows that do not exist there.
 */
public final class Owned {

    private static final String PREFS = "hijri_owned";
    private static final String KEY = "log";

    private Owned() {}

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static String raw(Context context) {
        String value = prefs(context).getString(KEY, "");
        return value == null ? "" : value;
    }

    private static void write(Context context, String log) {
        try {
            prefs(context).edit().putString(KEY, log == null ? "" : log).apply();
        } catch (Throwable ignored) {
            // a store that cannot be written leaves the old list in place
        }
    }

    public static void addCalendar(Context context, String account, long calendarId, String name) {
        if (calendarId < 0) return;
        write(context, OwnedLog.add(raw(context), OwnedLog.calendar(account, calendarId, name)));
    }

    public static void addEvent(Context context, String account, long calendarId, long eventId) {
        if (calendarId < 0 || eventId < 0) return;
        write(context, OwnedLog.add(raw(context), OwnedLog.event(account, calendarId, eventId)));
    }

    public static void forgetEvent(Context context, long calendarId, long eventId) {
        write(context, OwnedLog.remove(raw(context), 'E', calendarId, eventId));
    }

    public static void forgetCalendar(Context context, long calendarId) {
        write(context, OwnedLog.removeCalendar(raw(context), calendarId));
    }

    public static List<OwnedLog.Record> calendars(Context context) {
        return OwnedLog.of(raw(context), 'C');
    }

    public static List<OwnedLog.Record> events(Context context) {
        return OwnedLog.of(raw(context), 'E');
    }

    public static List<String> accounts(Context context) {
        return OwnedLog.accounts(raw(context));
    }

    public static int calendarCount(Context context) {
        return OwnedLog.count(raw(context), 'C');
    }

    public static int eventCount(Context context) {
        return OwnedLog.count(raw(context), 'E');
    }

    public static void clear(Context context) {
        write(context, "");
    }
}
