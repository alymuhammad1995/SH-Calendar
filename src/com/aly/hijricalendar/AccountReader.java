package com.aly.hijricalendar;

import android.content.Context;
import android.database.Cursor;
import android.provider.CalendarContract;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Reads the Google accounts that have calendars on this phone, straight from the calendar
 * provider: every distinct ACCOUNT_NAME on a row whose ACCOUNT_TYPE is "com.google".
 *
 * That is the whole account list the app needs, it uses READ_CALENDAR which the app already
 * holds, and it deliberately does not use GET_ACCOUNTS. No account is ever added, removed or
 * authenticated here.
 */
public final class AccountReader {

    private AccountReader() {}

    /** The Google accounts with calendars on this phone. Best effort: never throws, may be empty. */
    public static List<AccountChoice.Candidate> candidates(Context context) {
        List<String> names = accountNames(context);
        Set<String> primary = primaryOwners(context);
        Map<String, AccountChoice.Candidate> found = new LinkedHashMap<String, AccountChoice.Candidate>();
        for (String name : names) {
            AccountChoice.Candidate existing = found.get(name);
            boolean isPrimary = primary.contains(name) || (existing != null && existing.primary);
            int count = existing == null ? 1 : existing.calendars + 1;
            found.put(name, new AccountChoice.Candidate(name, isPrimary, count));
        }
        return new ArrayList<AccountChoice.Candidate>(found.values());
    }

    private static List<String> accountNames(Context context) {
        List<String> names = new ArrayList<String>();
        Cursor cursor = null;
        try {
            cursor = context.getContentResolver().query(CalendarContract.Calendars.CONTENT_URI,
                    new String[]{CalendarContract.Calendars.ACCOUNT_NAME},
                    CalendarContract.Calendars.ACCOUNT_TYPE + "=?", new String[]{"com.google"}, null);
            while (cursor != null && cursor.moveToNext()) {
                String name = cursor.getString(0);
                if (name == null) continue;
                name = name.trim();
                if (name.length() == 0 || names.contains(name)) continue;
                names.add(name);
            }
        } catch (Throwable ignored) {
            // no readable calendars: the app stays local rather than guessing
        } finally {
            if (cursor != null) cursor.close();
        }
        return names;
    }

    /**
     * Accounts that own a primary calendar, in a query of its own so that a provider without
     * that column still lists the accounts instead of failing the whole read.
     */
    private static Set<String> primaryOwners(Context context) {
        Set<String> owners = new LinkedHashSet<String>();
        Cursor cursor = null;
        try {
            cursor = context.getContentResolver().query(CalendarContract.Calendars.CONTENT_URI,
                    new String[]{CalendarContract.Calendars.ACCOUNT_NAME, CalendarContract.Calendars.IS_PRIMARY},
                    CalendarContract.Calendars.ACCOUNT_TYPE + "=?", new String[]{"com.google"}, null);
            while (cursor != null && cursor.moveToNext()) {
                if (cursor.isNull(1) || cursor.getInt(1) != 1) continue;
                String name = cursor.getString(0);
                if (name != null && name.trim().length() > 0) owners.add(name.trim());
            }
        } catch (Throwable ignored) {
            // the column is missing on some providers; the first account stays the suggestion
        } finally {
            if (cursor != null) cursor.close();
        }
        return owners;
    }
}
