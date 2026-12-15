package com.aly.hijricalendar;

import android.Manifest;
import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.provider.CalendarContract;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TimeZone;

/**
 * Writes Hijri dates into a calendar the app owns, and only ever touches rows it created itself.
 *
 * The write is split in two on purpose. {@link #prepare} creates or finds the calendar, proves
 * from a read-back what kind of calendar it actually is, and works out exactly what it would
 * insert, without writing a single event. The caller shows that number to the user and asks.
 * Only then does {@link #apply} write anything.
 *
 * Every calendar and every event it creates is recorded in {@link Owned}, by id, so
 * {@link #removeEverything} can take it all back later without guessing a name.
 *
 * Nothing here claims success it has not read back: {@link SyncTruth} decides what the app is
 * allowed to say, and a failure is stored with the provider's own words and copied into
 * diagnostics.
 */
public final class HijriCalendarSync {

    public static final String CALENDAR_NAME = "التقويم الهجري";
    private static final long DAY_MS = 86400000L;

    /** The provider's reason for the last failure in this class, or "" when there was none. */
    private static volatile String lastError = "";

    /** What a sync would do, worked out without writing anything. */
    public static final class Prepare {
        public final String account;
        public final long calendarId;
        public final SyncPlan.Plan plan;
        public final int days;
        public final int truth;
        public final String failure;

        Prepare(String account, long calendarId, SyncPlan.Plan plan, int days, int truth, String failure) {
            this.account = account;
            this.calendarId = calendarId;
            this.plan = plan;
            this.days = days;
            this.truth = truth;
            this.failure = failure;
        }

        public boolean usable() {
            return failure == null && plan != null && calendarId >= 0;
        }

        /** How many events would be created by applying this plan. */
        public int wouldInsert() {
            return plan == null ? 0 : plan.insert.size();
        }
    }

    /** What applying a plan actually did. */
    public static final class Applied {
        public final int inserted;
        public final int updated;
        public final int removed;
        public final int truth;
        public final String failure;

        Applied(int inserted, int updated, int removed, int truth, String failure) {
            this.inserted = inserted;
            this.updated = updated;
            this.removed = removed;
            this.truth = truth;
            this.failure = failure;
        }

        public boolean ok() {
            return failure == null;
        }
    }

    /** What a removal took back. */
    public static final class Cleanup {
        public int calendars;
        public int events;
        public int leftInPlace;
        public String failure;

        public boolean ok() {
            return failure == null;
        }

        public int total() {
            return calendars + events;
        }
    }

    private HijriCalendarSync() {}

    public static String lastError() {
        return lastError == null ? "" : lastError;
    }

    public static boolean hasRead(Context context) {
        try {
            if (Build.VERSION.SDK_INT < 23) return true;
            return context.checkSelfPermission(Manifest.permission.READ_CALENDAR)
                    == PackageManager.PERMISSION_GRANTED;
        } catch (Throwable error) {
            return false;
        }
    }

    public static boolean hasWrite(Context context) {
        try {
            if (Build.VERSION.SDK_INT < 23) return true;
            return context.checkSelfPermission(Manifest.permission.WRITE_CALENDAR)
                    == PackageManager.PERMISSION_GRANTED;
        } catch (Throwable error) {
            return false;
        }
    }

    /**
     * The app's own calendar id, creating the calendar when missing and recording it as ours.
     * -1 when it cannot be had, which includes the case where the account question is not
     * settled: the app never creates a calendar on an account the user has not chosen.
     */
    public static long ownCalendarId(Context context, boolean create) {
        return calendarIdNamed(context, CALENDAR_NAME, accountName(context), create);
    }

    /** Whether a calendar with this display name is one of the app's own. */
    public static boolean isAppCalendarName(String name) {
        if (name == null) return false;
        String trimmed = name.trim();
        return CALENDAR_NAME.equals(trimmed) || OccasionSync.CALENDAR_NAME.equals(trimmed);
    }

    /**
     * The calendar the app should use with this name, without creating anything.
     *
     * It reads every calendar and matches here rather than handing the name to the provider as a
     * selection: a name in Arabic is exactly the kind of value a provider can fail to match, and a
     * miss here is what made the app create a second calendar on every pass. When several copies
     * already exist the lowest id wins, which is the oldest and the one earlier builds wrote into,
     * and it is the same answer on every pass. A calendar the app recorded earlier is the fallback,
     * for a row it renamed.
     */
    static long existingNamed(Context context, String name, String account) {
        if (name == null || name.length() == 0) return -1;
        long best = -1;
        long bestAny = -1;
        Cursor cursor = null;
        try {
            cursor = context.getContentResolver().query(CalendarContract.Calendars.CONTENT_URI,
                    new String[]{CalendarContract.Calendars._ID,
                            CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
                            CalendarContract.Calendars.NAME,
                            CalendarContract.Calendars.ACCOUNT_NAME},
                    null, null, CalendarContract.Calendars._ID + " ASC");
            while (cursor != null && cursor.moveToNext()) {
                long id = cursor.getLong(0);
                String display = cursor.getString(1);
                String rowName = cursor.getString(2);
                String rowAccount = cursor.getString(3);
                boolean named = name.equals(trimmed(display)) || name.equals(trimmed(rowName));
                if (!named) continue;
                if (bestAny < 0 || id < bestAny) bestAny = id;
                if (account != null && account.length() > 0 && account.equals(trimmed(rowAccount))) {
                    if (best < 0 || id < best) best = id;
                }
            }
        } catch (Throwable error) {
            lastError = describe(error);
            Diag.record(context, "reading the phone's calendars", error);
        } finally {
            if (cursor != null) cursor.close();
        }
        if (best >= 0) return best;
        if (bestAny >= 0) return bestAny;
        // nothing on the phone matches the name any more: the row the app made earlier may have
        // been renamed, so the id it recorded is the next best answer
        long recorded = -1;
        try {
            for (OwnedLog.Record record : Owned.calendars(context)) {
                if (!name.equals(trimmed(record.name))) continue;
                if (record.calendarId < 0) continue;
                if (recorded < 0 || record.calendarId < recorded) recorded = record.calendarId;
            }
        } catch (Throwable ignored) {
            // no record to fall back on
        }
        if (recorded >= 0 && exists(context, recorded)) return recorded;
        return -1;
    }

    private static String trimmed(String value) {
        return value == null ? "" : value.trim();
    }

    /**
     * Finds or creates a calendar with this exact display name, and records it as ours.
     *
     * Creation is guarded three ways, because a calendar that is created twice shows up as a
     * second row in every calendar app on the phone: the lookup runs before and again inside the
     * lock, and a copy the app has just made is removed again if the phone turns out to have had
     * one all along.
     */
    static long calendarIdNamed(Context context, String name, String account, boolean create) {
        lastError = "";
        if (name == null || name.length() == 0) return -1;
        long existing = existingNamed(context, name, account);
        if (existing >= 0) return existing;
        if (!create) return -1;
        if (account == null) {
            lastError = "الحساب لسه مش متحدد";
            return -1;
        }
        synchronized (CREATE_LOCK) {
            existing = existingNamed(context, name, account);
            if (existing >= 0) return existing;
            return createNamed(context, name, account);
        }
    }

    /** The one thread at a time that may create a calendar. */
    private static final Object CREATE_LOCK = new Object();

    /** Creates the calendar. Only ever called while holding {@link #CREATE_LOCK}. */
    private static long createNamed(Context context, String name, String account) {
        ContentResolver resolver = context.getContentResolver();
        try {
            String type = accountType(account);
            ContentValues values = new ContentValues();
            values.put(CalendarContract.Calendars.ACCOUNT_NAME, account);
            values.put(CalendarContract.Calendars.ACCOUNT_TYPE, type);
            values.put(CalendarContract.Calendars.NAME, name);
            values.put(CalendarContract.Calendars.CALENDAR_DISPLAY_NAME, name);
            values.put(CalendarContract.Calendars.CALENDAR_COLOR, 0xFF73A89A);
            values.put(CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL, CalendarContract.Calendars.CAL_ACCESS_OWNER);
            values.put(CalendarContract.Calendars.OWNER_ACCOUNT, account);
            values.put(CalendarContract.Calendars.VISIBLE, 1);
            values.put(CalendarContract.Calendars.SYNC_EVENTS, 1);
            Uri uri = CalendarContract.Calendars.CONTENT_URI.buildUpon()
                    .appendQueryParameter(CalendarContract.CALLER_IS_SYNCADAPTER, "true")
                    .appendQueryParameter(CalendarContract.Calendars.ACCOUNT_NAME, account)
                    .appendQueryParameter(CalendarContract.Calendars.ACCOUNT_TYPE, type)
                    .build();
            Uri created = resolver.insert(uri, values);
            if (created == null) {
                lastError = "التليفون رفض إنشاء تقويم باسم " + name;
                Diag.note(context, "creating the app's calendar", lastError);
                return -1;
            }
            long id = ContentUris.parseId(created);
            // The phone may have had a calendar with this name after all, one the lookup could not
            // match. Keeping both is what leaves the user with a wall of identical rows, so the
            // copy just made goes and the one that was already there stays.
            long clash = existingNamed(context, name, account);
            if (clash >= 0 && clash != id) {
                Diag.note(context, "keeping one calendar named " + name,
                        "the phone already had calendar " + clash + ", so the new copy " + id + " was removed");
                deleteCalendar(context, account, id);
                return clash;
            }
            Owned.addCalendar(context, account, id, name);
            CalendarReader.forgetAppCalendars();
            // A row that was just written can take a moment to appear in a query. Read it back
            // before claiming it is there, so a race is not reported to the user as a failure.
            for (int attempt = 0; attempt < 4 && !exists(context, id); attempt++) {
                try {
                    Thread.sleep(120L);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
            if (!exists(context, id)) {
                lastError = "the calendar was created as id " + id
                        + " but a read-back could not find it (account " + account + ", type " + type + ")";
                Diag.note(context, "reading back the calendar it just created", lastError);
            }
            return id;
        } catch (Throwable error) {
            lastError = describe(error);
            Diag.record(context, "creating the app's calendar", error);
            return -1;
        }
    }

    /** Removes a calendar row the app has just created, through the sync adapter it wrote with. */
    private static void deleteCalendar(Context context, String account, long calendarId) {
        if (calendarId < 0) return;
        try {
            String type = accountType(account);
            Uri uri = CalendarContract.Calendars.CONTENT_URI.buildUpon()
                    .appendQueryParameter(CalendarContract.CALLER_IS_SYNCADAPTER, "true")
                    .appendQueryParameter(CalendarContract.Calendars.ACCOUNT_NAME, account)
                    .appendQueryParameter(CalendarContract.Calendars.ACCOUNT_TYPE, type)
                    .build();
            int gone = context.getContentResolver().delete(uri,
                    CalendarContract.Calendars._ID + "=?", new String[]{String.valueOf(calendarId)});
            if (gone <= 0) {
                Diag.note(context, "removing a duplicate calendar",
                        "the phone removed nothing for calendar " + calendarId);
            }
        } catch (Throwable error) {
            Diag.record(context, "removing a duplicate calendar", error);
        }
    }

    /** Whether a calendar row with this id can be read at all. */
    static boolean exists(Context context, long calendarId) {
        if (calendarId < 0) return false;
        Cursor cursor = null;
        try {
            cursor = context.getContentResolver().query(CalendarContract.Calendars.CONTENT_URI,
                    new String[]{CalendarContract.Calendars._ID},
                    CalendarContract.Calendars._ID + "=?", new String[]{String.valueOf(calendarId)}, null);
            return cursor != null && cursor.moveToFirst();
        } catch (Throwable error) {
            return false;
        } finally {
            if (cursor != null) cursor.close();
        }
    }

    /** The provider's message, made readable, never empty. */
    static String describe(Throwable error) {
        if (error == null) return "حصل خطأ مش معروف";
        String message = error.getMessage();
        if (message == null || message.trim().length() == 0) message = error.getClass().getSimpleName();
        String kind = error.getClass().getSimpleName();
        return kind + ": " + message.trim();
    }

    /**
     * The account the app's calendars live under. A Google account the user picked, or the only
     * one on the phone; "local" when the phone has no Google account at all; and null when there
     * is more than one and the question is still open.
     */
    static String accountName(Context context) {
        List<AccountChoice.Candidate> candidates = AccountReader.candidates(context);
        String chosen = Settings.account(context);
        String state = AccountChoice.state(chosen, candidates);
        if (AccountChoice.STATE_NONE.equals(state)) return "local";
        return AccountChoice.nameFor(state, chosen, candidates);
    }

    static String accountType(String account) {
        return account == null || "local".equals(account)
                ? CalendarContract.ACCOUNT_TYPE_LOCAL : "com.google";
    }

    /** The account a calendar actually sits under, or "" when it cannot be read. */
    static String accountOf(Context context, long calendarId) {
        if (calendarId < 0) return "";
        Cursor cursor = null;
        try {
            cursor = context.getContentResolver().query(CalendarContract.Calendars.CONTENT_URI,
                    new String[]{CalendarContract.Calendars.ACCOUNT_NAME},
                    CalendarContract.Calendars._ID + "=?", new String[]{String.valueOf(calendarId)}, null);
            if (cursor != null && cursor.moveToFirst()) {
                String name = cursor.getString(0);
                return name == null ? "" : name.trim();
            }
        } catch (Throwable ignored) {
            // unreadable account reads as unknown
        } finally {
            if (cursor != null) cursor.close();
        }
        return "";
    }

    /** What the app should do about the account: one of the AccountChoice.STATE_* values. */
    public static String accountState(Context context) {
        return AccountChoice.state(Settings.account(context), AccountReader.candidates(context));
    }

    /** The accounts the user can choose between. */
    public static List<AccountChoice.Candidate> accountCandidates(Context context) {
        return AccountReader.candidates(context);
    }

    /** Whether the app is on a Google account at all, as opposed to a local-only calendar. */
    public static boolean onGoogleAccount(Context context) {
        String account = accountName(context);
        return account != null && !"local".equals(account);
    }

    /** Whether Google's own calendar sync is switched on for the given account. */
    public static boolean syncEnabled(Context context, String account) {
        if (account == null || "local".equals(account)) return false;
        try {
            if (!ContentResolver.getMasterSyncAutomatically()) return false;
            android.accounts.Account handle = new android.accounts.Account(account, "com.google");
            ContentResolver resolver = context.getContentResolver();
            return resolver.getIsSyncable(handle, CalendarContract.AUTHORITY) >= 1
                    && resolver.getSyncAutomatically(handle, CalendarContract.AUTHORITY);
        } catch (Throwable error) {
            return false;
        }
    }

    public static boolean syncEnabled(Context context) {
        return syncEnabled(context, accountName(context));
    }

    /**
     * Reads a calendar back and decides what the app may say about it. This is the only place
     * that answer comes from, and it comes from the provider, not from the fact that the app
     * asked for a calendar to be created.
     */
    public static int verify(Context context, long calendarId, String account) {
        lastError = "";
        if (calendarId < 0) {
            lastError = "no calendar id to read back";
            return SyncTruth.FAILED;
        }
        Cursor cursor = null;
        try {
            cursor = context.getContentResolver().query(CalendarContract.Calendars.CONTENT_URI,
                    new String[]{CalendarContract.Calendars.ACCOUNT_NAME,
                            CalendarContract.Calendars.ACCOUNT_TYPE,
                            CalendarContract.Calendars.SYNC_EVENTS},
                    CalendarContract.Calendars._ID + "=?", new String[]{String.valueOf(calendarId)}, null);
            if (cursor == null || !cursor.moveToFirst()) {
                lastError = "the calendar could not be read back by id " + calendarId
                        + " (the app asked for account " + account + ")";
                return SyncTruth.FAILED;
            }
            String name = cursor.getString(0);
            String type = cursor.getString(1);
            boolean syncEvents = !cursor.isNull(2) && cursor.getInt(2) == 1;
            boolean sameAccount = name != null && account != null && name.equalsIgnoreCase(account.trim());
            boolean googleType = "com.google".equals(type);
            boolean syncable = false;
            boolean syncOn = false;
            if (googleType && name != null) {
                try {
                    android.accounts.Account handle = new android.accounts.Account(name, "com.google");
                    ContentResolver resolver = context.getContentResolver();
                    syncable = resolver.getIsSyncable(handle, CalendarContract.AUTHORITY) >= 1;
                    syncOn = resolver.getSyncAutomatically(handle, CalendarContract.AUTHORITY)
                            && ContentResolver.getMasterSyncAutomatically();
                } catch (Throwable ignored) {
                    // unreadable sync state is reported as not syncing, which is the safe answer
                }
            }
            return SyncTruth.afterWrite(true, sameAccount, googleType, syncEvents, syncable, syncOn);
        } catch (Throwable error) {
            lastError = "reading the calendar back failed: " + describe(error);
            Diag.record(context, "reading the calendar back", error);
            return SyncTruth.FAILED;
        } finally {
            if (cursor != null) cursor.close();
        }
    }

    /** Works out what a sync would do. Creates or finds the calendar, and writes no events. */
    public static Prepare prepare(Context context) {
        try {
            if (!hasWrite(context)) {
                return new Prepare(null, -1, null, 0, SyncTruth.NOT_TRIED,
                        "محتاج إذن التقويم الأول");
            }
            String account = accountName(context);
            if (account == null) {
                return new Prepare(null, -1, null, 0, SyncTruth.NOT_TRIED,
                        "فيه أكتر من حساب جوجل، ولسه ما اخترتش واحد");
            }
            long calendarId = ownCalendarId(context, true);
            if (calendarId < 0) {
                String reason = lastError.length() > 0 ? lastError : "التليفون رفض إنشاء التقويم";
                Settings.setSyncState(context, SyncTruth.FAILED);
                Settings.setSyncReason(context, reason);
                Diag.note(context, "preparing the Hijri dates calendar", reason);
                return new Prepare(account, -1, null, 0, SyncTruth.FAILED, reason);
            }
            int truth = verify(context, calendarId, account);
            if (truth == SyncTruth.FAILED) {
                // the calendar exists as an id but cannot be read back: that is a failure with a
                // reason, and the reason is what the row shows
                String reason = lastError.length() > 0 ? lastError : "the calendar could not be read back";
                Settings.setSyncState(context, SyncTruth.FAILED);
                Settings.setSyncReason(context, reason);
                Diag.note(context, "reading back the Hijri dates calendar", reason);
            }

            int adjust = Settings.adjust(context);
            boolean ar = Settings.isArabic(context);
            int todayReal = Settings.todayReal();
            int[] today = HijriCal.fromDayNumber(todayReal + adjust);
            if (today == null) {
                return new Prepare(account, calendarId, null, 0, truth, "التاريخ الحالي مش مقروء");
            }
            List<SyncPlan.Item> desired = new ArrayList<SyncPlan.Item>();
            int year = today[0];
            int startReal = HijriCal.toDayNumber(year, 1, 1) - adjust;
            int endReal = HijriCal.toDayNumber(year + 1, 1, 1) - adjust;
            for (int day = startReal; day < endReal; day++) {
                int[] h = HijriCal.fromDayNumber(day + adjust);
                if (h == null) continue;
                String key = h[0] + "-" + h[1] + "-" + h[2];
                desired.add(new SyncPlan.Item(key, HijriCal.formatHijri(h, ar), day * DAY_MS));
            }

            List<SyncPlan.Existing> ours = new ArrayList<SyncPlan.Existing>();
            Cursor cursor = null;
            try {
                cursor = context.getContentResolver().query(CalendarContract.Events.CONTENT_URI,
                        new String[]{CalendarContract.Events._ID, CalendarContract.Events.DESCRIPTION,
                                CalendarContract.Events.TITLE, CalendarContract.Events.DTSTART},
                        CalendarContract.Events.CALENDAR_ID + "=? AND " + CalendarContract.Events.DESCRIPTION + " LIKE ?",
                        new String[]{String.valueOf(calendarId), SyncPlan.MARKER + "%"}, null);
                if (cursor != null) {
                    while (cursor.moveToNext()) {
                        String key = SyncPlan.parseKey(cursor.getString(1));
                        if (key == null) continue;
                        ours.add(new SyncPlan.Existing(cursor.getLong(0), key, cursor.getString(2), cursor.getLong(3)));
                    }
                }
            } finally {
                if (cursor != null) cursor.close();
            }
            SyncPlan.Plan plan = SyncPlan.plan(desired, ours);
            return new Prepare(account, calendarId, plan, desired.size(), truth, null);
        } catch (Throwable error) {
            String reason = describe(error);
            Settings.setSyncState(context, SyncTruth.FAILED);
            Settings.setSyncReason(context, reason);
            Diag.record(context, "preparing the Hijri dates calendar", error);
            return new Prepare(null, -1, null, 0, SyncTruth.FAILED, reason);
        }
    }

    /** Writes the plan that {@link #prepare} worked out, recording every row it creates. */
    public static Applied apply(Context context, Prepare prepare) {
        if (prepare == null || !prepare.usable()) {
            String reason = prepare == null ? "مفيش خطة" : prepare.failure;
            return new Applied(0, 0, 0, SyncTruth.FAILED, reason);
        }
        int inserted = 0;
        int updated = 0;
        int removed = 0;
        try {
            ContentResolver resolver = context.getContentResolver();
            for (SyncPlan.Item item : prepare.plan.insert) {
                ContentValues values = new ContentValues();
                values.put(CalendarContract.Events.CALENDAR_ID, prepare.calendarId);
                values.put(CalendarContract.Events.TITLE, item.title);
                values.put(CalendarContract.Events.DESCRIPTION, SyncPlan.description(item.key));
                values.put(CalendarContract.Events.DTSTART, item.startUtcMillis);
                values.put(CalendarContract.Events.DTEND, item.startUtcMillis + DAY_MS);
                values.put(CalendarContract.Events.ALL_DAY, 1);
                values.put(CalendarContract.Events.EVENT_TIMEZONE, "UTC");
                Uri created = resolver.insert(CalendarContract.Events.CONTENT_URI, values);
                if (created == null) {
                    throw new IllegalStateException("التليفون رفض إضافة يوم من أيام السنة الهجرية");
                }
                long id = ContentUris.parseId(created);
                Owned.addEvent(context, prepare.account, prepare.calendarId, id);
                inserted++;
            }
            for (SyncPlan.Existing existing : prepare.plan.update) {
                ContentValues values = new ContentValues();
                for (SyncPlan.Item item : prepare.plan.insert) {
                    if (item.key.equals(existing.key)) {
                        values.put(CalendarContract.Events.TITLE, item.title);
                        values.put(CalendarContract.Events.DTSTART, item.startUtcMillis);
                        values.put(CalendarContract.Events.DTEND, item.startUtcMillis + DAY_MS);
                        break;
                    }
                }
                resolver.update(ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, existing.eventId),
                        values, null, null);
                updated++;
            }
            for (SyncPlan.Existing existing : prepare.plan.delete) {
                resolver.delete(ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, existing.eventId),
                        null, null);
                Owned.forgetEvent(context, prepare.calendarId, existing.eventId);
                removed++;
            }

            int truth = verify(context, prepare.calendarId, prepare.account);
            Settings.setSyncState(context, truth);
            // A failed read-back used to be stored with an empty reason, which the screen could
            // only report as "the phone did not give a reason". It now carries what was seen.
            Settings.setSyncReason(context, truth == SyncTruth.FAILED
                    ? (lastError.length() > 0 ? lastError
                            : "the events were written but the calendar could not be read back")
                    : "");
            Settings.setLastSyncAt(context, System.currentTimeMillis());
            CalendarCache.invalidate();
            SyncStatus.invalidate();
            return new Applied(inserted, updated, removed, truth, null);
        } catch (Throwable error) {
            String reason = describe(error);
            Settings.setSyncState(context, SyncTruth.FAILED);
            Settings.setSyncReason(context, reason);
            Diag.record(context, "writing the Hijri dates calendar", error);
            CalendarCache.invalidate();
            SyncStatus.invalidate();
            return new Applied(inserted, updated, removed, SyncTruth.FAILED, reason);
        }
    }

    /** Whether the app has ever recorded creating anything. */
    public static boolean hasAnything(Context context) {
        return Owned.calendarCount(context) > 0 || Owned.eventCount(context) > 0;
    }

    /**
     * Takes back everything the app ever wrote: every event it recorded, every event still
     * carrying one of its markers inside its own calendars, and the calendars themselves when
     * nothing but the app's rows is left in them.
     *
     * It works from recorded ids first, so a renamed calendar is still found; it also looks up
     * the app's calendar names, so rows written by a version that did not record ids are still
     * found. A calendar that holds anything the app did not write is left in place and counted,
     * because deleting the user's own events to tidy up would be a worse failure than leaving a
     * calendar behind.
     */
    public static Cleanup removeEverything(Context context) {
        return removeEverything(context, true);
    }

    /**
     * The same removal, limited to the Hijri dates calendar when {@code includeOccasions} is
     * false, so switching that one feature off cannot take the user's occasions with it.
     */
    public static Cleanup removeEverything(Context context, boolean includeOccasions) {
        Cleanup result = new Cleanup();
        try {
            if (!hasWrite(context)) {
                result.failure = "محتاج إذن التقويم الأول";
                return result;
            }
            ContentResolver resolver = context.getContentResolver();
            String[] names = includeOccasions
                    ? new String[]{CALENDAR_NAME, OccasionSync.CALENDAR_NAME}
                    : new String[]{CALENDAR_NAME};
            Set<Long> ids = new LinkedHashSet<Long>();
            for (OwnedLog.Record record : Owned.calendars(context)) {
                if (record.calendarId < 0) continue;
                boolean keep = includeOccasions || CALENDAR_NAME.equals(record.name);
                if (keep) ids.add(Long.valueOf(record.calendarId));
            }
            for (String name : names) {
                Cursor cursor = null;
                try {
                    cursor = resolver.query(CalendarContract.Calendars.CONTENT_URI,
                            new String[]{CalendarContract.Calendars._ID},
                            CalendarContract.Calendars.CALENDAR_DISPLAY_NAME + "=?", new String[]{name}, null);
                    while (cursor != null && cursor.moveToNext()) ids.add(Long.valueOf(cursor.getLong(0)));
                } finally {
                    if (cursor != null) cursor.close();
                }
            }

            for (Long boxed : ids) {
                long calendarId = boxed.longValue();
                // 1. the events it recorded by id
                for (OwnedLog.Record event : Owned.events(context)) {
                    if (event.calendarId != calendarId) continue;
                    try {
                        int gone = resolver.delete(CalendarContract.Events.CONTENT_URI,
                                CalendarContract.Events._ID + "=? AND " + CalendarContract.Events.CALENDAR_ID + "=?",
                                new String[]{String.valueOf(event.eventId), String.valueOf(calendarId)});
                        if (gone > 0) result.events += gone;
                    } catch (Throwable error) {
                        Diag.record(context, "removing an event the app wrote", error);
                    }
                    Owned.forgetEvent(context, calendarId, event.eventId);
                }
                // 2. anything left in that calendar that still carries our marker
                for (String marker : new String[]{SyncPlan.MARKER, OccasionMarker.PREFIX}) {
                    try {
                        int gone = resolver.delete(CalendarContract.Events.CONTENT_URI,
                                CalendarContract.Events.CALENDAR_ID + "=? AND " + CalendarContract.Events.DESCRIPTION + " LIKE ?",
                                new String[]{String.valueOf(calendarId), marker + "%"});
                        if (gone > 0) result.events += gone;
                    } catch (Throwable error) {
                        Diag.record(context, "removing the app's remaining events", error);
                    }
                }
                // 3. the calendar itself, only when nothing else lives in it
                int left = 0;
                Cursor cursor = null;
                try {
                    cursor = resolver.query(CalendarContract.Events.CONTENT_URI,
                            new String[]{CalendarContract.Events._ID},
                            CalendarContract.Events.CALENDAR_ID + "=? AND " + CalendarContract.Events.DELETED + "=0",
                            new String[]{String.valueOf(calendarId)}, null);
                    left = cursor == null ? 0 : cursor.getCount();
                } catch (Throwable error) {
                    left = 1;
                } finally {
                    if (cursor != null) cursor.close();
                }
                if (left > 0) {
                    result.leftInPlace++;
                    continue;
                }
                try {
                    int gone = resolver.delete(CalendarContract.Calendars.CONTENT_URI,
                            CalendarContract.Calendars._ID + "=?", new String[]{String.valueOf(calendarId)});
                    if (gone > 0) result.calendars += gone;
                } catch (Throwable error) {
                    Diag.record(context, "removing the app's calendar", error);
                }
                Owned.forgetCalendar(context, calendarId);
            }

            if (includeOccasions) Owned.clear(context);
            Settings.setSyncState(context, SyncTruth.NOT_TRIED);
            Settings.setSyncReason(context, "");
            Settings.setLastSyncAt(context, 0L);
            CalendarCache.invalidate();
            SyncStatus.invalidate();
            return result;
        } catch (Throwable error) {
            result.failure = describe(error);
            Diag.record(context, "removing what the app wrote", error);
            return result;
        }
    }
}
