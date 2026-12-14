package com.aly.hijricalendar;

import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.CalendarContract;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Keeps the user's occasions in a calendar of the app's own, named "مناسباتي", so they
 * follow the phone's Google account and come back after a reinstall. The phone copy stays
 * the working copy; this class only reconciles it with the calendar.
 *
 * Rows are matched by the id carried in their marker, never by name or date, so the same
 * occasion cannot be written twice. Nothing outside this calendar, and nothing without the
 * marker, is ever read, updated or deleted.
 *
 * A repeating occasion is kept on its next date rather than its original one, and a
 * Gregorian repeat also carries a yearly rule, so the calendar copy never sits in the past.
 * A Hijri repeat deliberately gets no rule: a Hijri anniversary moves about eleven days
 * earlier every Gregorian year, so a yearly rule would put it on the wrong day.
 */
public final class OccasionSync {

    public static final String CALENDAR_NAME = "مناسباتي";
    private static final long DAY_MS = 86400000L;

    public static final class Result {
        public int pulled;
        public int pushed;
        public int removed;
        public boolean google;
        public boolean ok;
        /** One of the SyncTruth states, decided by reading the calendar back. */
        public int truth = SyncTruth.NOT_TRIED;
        public String failure;
    }

    private static final class Remote {
        final PersonalEntries.Entry entry;
        final long startMillis;

        Remote(PersonalEntries.Entry entry, long startMillis) {
            this.entry = entry;
            this.startMillis = startMillis;
        }
    }

    private OccasionSync() {}

    public static boolean onGoogleAccount(Context context) {
        return HijriCalendarSync.onGoogleAccount(context);
    }

    /**
     * The app's own occasions calendar.
     *
     * It is created as a local calendar, because an ordinary app cannot create a calendar on a
     * Google account: the provider refuses it, or accepts a row that Google never uploads. Asking
     * for one under the account is what left the user with nothing at all, so the working version
     * of this feature keeps the calendar on the phone where it can actually be seen, and the file
     * backup is what survives a lost phone.
     *
     * An existing calendar with the app's name wins, whatever account it sits on: it may already
     * hold the user's occasions from an earlier version.
     */
    public static long ownCalendarId(Context context, boolean create) {
        return HijriCalendarSync.calendarIdNamed(context, CALENDAR_NAME, "local", create);
    }

    /** The date the entry's stored date falls on, or -1 when it is not a real date. */
    private static int realDayOf(PersonalEntries.Entry entry, int adjust) {
        if (entry.hijri) {
            if (!HijriCal.inRange(entry.year)) return -1;
            if (entry.day > HijriCal.monthLength(entry.year, entry.month)) return -1;
            int day = HijriCal.toDayNumber(entry.year, entry.month, entry.day);
            return day < 0 ? -1 : day - adjust;
        }
        int day = HijriCal.gregToDayNumber(entry.year, entry.month, entry.day);
        int[] back = HijriCal.dayNumberToGreg(day);
        if (back[0] != entry.year || back[1] != entry.month || back[2] != entry.day) return -1;
        return day;
    }

    /**
     * The day the calendar row should sit on. A repeating occasion goes on its next date, so
     * the calendar copy stays useful instead of sitting on the year it was created in.
     */
    static int eventDay(PersonalEntries.Entry entry, int adjust, int todayReal) {
        if (entry.repeat) {
            int next = PersonalEntries.nextOccurrence(entry, todayReal, adjust);
            if (next >= 0) return next;
        }
        return realDayOf(entry, adjust);
    }

    /** Reads the occasions that are in the app's own calendar, with the day each sits on. */
    private static List<Remote> pullRemote(Context context, long calendarId) {
        List<Remote> found = new ArrayList<Remote>();
        Cursor cursor = null;
        try {
            cursor = context.getContentResolver().query(CalendarContract.Events.CONTENT_URI,
                    new String[]{CalendarContract.Events.DESCRIPTION, CalendarContract.Events.TITLE,
                            CalendarContract.Events.DTSTART},
                    CalendarContract.Events.CALENDAR_ID + "=? AND " + CalendarContract.Events.DESCRIPTION + " LIKE ?",
                    new String[]{String.valueOf(calendarId), OccasionMarker.PREFIX + "%"}, null);
            if (cursor != null) {
                while (cursor.moveToNext()) {
                    PersonalEntries.Entry parsed = OccasionMarker.parse(cursor.getString(0));
                    if (parsed == null) continue;
                    String title = cursor.getString(1);
                    if (title == null || title.trim().length() == 0) continue;
                    long start = cursor.isNull(2) ? -1 : cursor.getLong(2);
                    found.add(new Remote(new PersonalEntries.Entry(parsed.id, title.trim(), parsed.hijri,
                            parsed.year, parsed.month, parsed.day, parsed.repeat, parsed.updatedAt), start));
                }
            }
        } catch (Throwable ignored) {
            // treat as nothing remote
        } finally {
            if (cursor != null) cursor.close();
        }
        return found;
    }

    /** Reads the occasions that are in the app's own calendar. */
    public static List<PersonalEntries.Entry> pull(Context context, long calendarId) {
        List<PersonalEntries.Entry> entries = new ArrayList<PersonalEntries.Entry>();
        for (Remote remote : pullRemote(context, calendarId)) entries.add(remote.entry);
        return entries;
    }

    /**
     * Writes one occasion. Looks for its own marker first and updates that row, so a retry
     * or a second device can never create a duplicate.
     */
    public static boolean push(Context context, PersonalEntries.Entry entry, int adjust) {
        if (!Settings.calendarWrite(context)) return false;
        try {
            long calendarId = ownCalendarId(context, true);
            if (calendarId < 0) return false;
            int realDay = eventDay(entry, adjust, Settings.todayReal());
            if (realDay < 0) return false;
            String marker = OccasionMarker.description(entry);
            ContentValues values = new ContentValues();
            values.put(CalendarContract.Events.TITLE, entry.name);
            values.put(CalendarContract.Events.DESCRIPTION, marker);
            values.put(CalendarContract.Events.DTSTART, realDay * DAY_MS);
            values.put(CalendarContract.Events.DTEND, realDay * DAY_MS + DAY_MS);
            values.put(CalendarContract.Events.ALL_DAY, 1);
            values.put(CalendarContract.Events.EVENT_TIMEZONE, "UTC");
            String rule = PersonalEntries.recurrenceRule(entry);
            if (rule == null) values.putNull(CalendarContract.Events.RRULE);
            else values.put(CalendarContract.Events.RRULE, rule);

            long existing = -1;
            Cursor cursor = null;
            try {
                cursor = context.getContentResolver().query(CalendarContract.Events.CONTENT_URI,
                        new String[]{CalendarContract.Events._ID},
                        CalendarContract.Events.CALENDAR_ID + "=? AND " + CalendarContract.Events.DESCRIPTION + "=?",
                        new String[]{String.valueOf(calendarId), marker}, null);
                if (cursor != null && cursor.moveToFirst()) existing = cursor.getLong(0);
            } finally {
                if (cursor != null) cursor.close();
            }
            if (existing >= 0) {
                context.getContentResolver().update(
                        ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, existing), values, null, null);
            } else {
                values.put(CalendarContract.Events.CALENDAR_ID, calendarId);
                Uri created = context.getContentResolver().insert(CalendarContract.Events.CONTENT_URI, values);
                if (created == null) {
                    Diag.note(context, "writing one of your occasions to the calendar",
                            "التليفون رفض إضافة المناسبة: " + entry.name);
                    return false;
                }
                Owned.addEvent(context, HijriCalendarSync.accountOf(context, calendarId), calendarId,
                        ContentUris.parseId(created));
            }
            return true;
        } catch (Throwable error) {
            Diag.record(context, "writing one of your occasions to the calendar", error);
            return false;
        }
    }

    /** Deletes the calendar row for one occasion. Only rows carrying that id's marker. */
    public static boolean removeRemote(Context context, String id) {
        if (!Settings.calendarWrite(context)) return false;
        try {
            long calendarId = ownCalendarId(context, false);
            if (calendarId < 0) return true;
            String prefix = OccasionMarker.PREFIX + id + "|";
            int deleted = context.getContentResolver().delete(CalendarContract.Events.CONTENT_URI,
                    CalendarContract.Events.CALENDAR_ID + "=? AND " + CalendarContract.Events.DESCRIPTION + " LIKE ?",
                    new String[]{String.valueOf(calendarId), prefix + "%"});
            return deleted >= 0;
        } catch (Throwable error) {
            return false;
        }
    }

    private static boolean same(PersonalEntries.Entry a, PersonalEntries.Entry b) {
        return a.hijri == b.hijri && a.year == b.year && a.month == b.month && a.day == b.day
                && a.repeat == b.repeat && a.name.equals(b.name);
    }

    /** Reconciles the phone copy with the calendar. Safe to call as often as you like. */
    public static Result sync(Context context) {
        Result result = new Result();
        result.google = false;
        // Writing to a calendar is opt-in. While it is off this does nothing at all: no write,
        // no read-back, and no failure to report.
        if (!Settings.calendarWrite(context)) return result;
        try {
            if (!HijriCalendarSync.hasWrite(context)) return result;
            long calendarId = ownCalendarId(context, true);
            if (calendarId < 0) {
                String reason = HijriCalendarSync.lastError();
                if (reason.length() == 0) reason = "التليفون رفض إنشاء تقويم مناسباتي";
                result.failure = reason;
                result.truth = SyncTruth.FAILED;
                Settings.setSyncState(context, SyncTruth.FAILED);
                Settings.setSyncReason(context, reason);
                Diag.note(context, "opening the occasions calendar", reason);
                return result;
            }
            int adjust = Settings.adjust(context);
            int todayReal = Settings.todayReal();

            Set<String> pending = PersonalStore.pendingDeletes(context);
            for (String id : new ArrayList<String>(pending)) {
                if (removeRemote(context, id)) {
                    PersonalStore.clearPendingDelete(context, id);
                    result.removed++;
                }
            }

            Map<String, Remote> remote = new LinkedHashMap<String, Remote>();
            for (Remote found : pullRemote(context, calendarId)) {
                if (!remote.containsKey(found.entry.id)) remote.put(found.entry.id, found);
            }
            Map<String, PersonalEntries.Entry> local = new LinkedHashMap<String, PersonalEntries.Entry>();
            for (PersonalEntries.Entry entry : PersonalStore.all(context)) {
                if (!local.containsKey(entry.id)) local.put(entry.id, entry);
            }

            for (PersonalEntries.Entry entry : local.values()) {
                Remote other = remote.get(entry.id);
                if (other == null) {
                    if (push(context, entry, adjust)) result.pushed++;
                } else {
                    int wanted = eventDay(entry, adjust, todayReal);
                    boolean moved = wanted >= 0 && other.startMillis / DAY_MS != wanted;
                    if (moved || !same(other.entry, entry)) {
                        if (push(context, entry, adjust)) result.pushed++;
                    }
                }
            }
            // Only the remote-only occasions are written back, merged into whatever is stored
            // right now rather than into the snapshot this sync started from. The local entries
            // are already there; re-saving them would overwrite anything he changed while the
            // pushes were running, and the first Hijri-year write takes long enough for that.
            List<PersonalEntries.Entry> pulled = new ArrayList<PersonalEntries.Entry>();
            for (Remote found : remote.values()) {
                if (!local.containsKey(found.entry.id)) pulled.add(found.entry);
            }
            result.pulled = PersonalStore.merge(context, pulled);
            result.truth = HijriCalendarSync.verify(context, calendarId, HijriCalendarSync.accountOf(context, calendarId));
            result.google = SyncTruth.claimsGoogle(result.truth);
            result.ok = true;
            Settings.setSyncState(context, result.truth);
            Settings.setSyncReason(context, "");
            Settings.setLastSyncAt(context, System.currentTimeMillis());
            SyncStatus.invalidate();
        } catch (Throwable error) {
            result.ok = false;
            result.truth = SyncTruth.FAILED;
            result.failure = HijriCalendarSync.describe(error);
            Settings.setSyncState(context, SyncTruth.FAILED);
            Settings.setSyncReason(context, result.failure);
            Diag.record(context, "syncing your occasions with the calendar", error);
            SyncStatus.invalidate();
        }
        return result;
    }
}
