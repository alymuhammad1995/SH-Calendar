package com.aly.hijricalendar;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;

/** Keeps the user's occasions on the phone, in the app's own private storage. */
public final class PersonalStore {

    private static final String PREFS = "hijri_personal";
    private static final String KEY_DATA = "entries";
    private static final String KEY_TOMB = "pending_deletes";
    private static final String KEY_VERSION = "version";

    private PersonalStore() {}

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static List<PersonalEntries.Entry> all(Context context) {
        return PersonalEntries.parse(prefs(context).getString(KEY_DATA, ""));
    }

    public static String raw(Context context) {
        return prefs(context).getString(KEY_DATA, "");
    }

    public static void save(Context context, List<PersonalEntries.Entry> entries) {
        prefs(context).edit()
                .putString(KEY_DATA, PersonalEntries.serialize(entries))
                .putInt(KEY_VERSION, version(context) + 1)
                .apply();
    }

    /**
     * A counter that changes on every save.
     *
     * A sync or a restore reads the store, then does slow work, then writes. Without this the
     * write replaces whatever happened in between with the snapshot it started from, which is how
     * an occasion added during a sync disappears. A caller that reads, works, and writes checks
     * this before saving and merges again if it moved.
     */
    public static int version(Context context) {
        return prefs(context).getInt(KEY_VERSION, 0);
    }

    public static void add(Context context, PersonalEntries.Entry entry) {
        List<PersonalEntries.Entry> entries = all(context);
        entries.add(entry);
        save(context, entries);
    }

    /** Replaces the entry with the same id in place, keeping its position in the list. */
    public static void replace(Context context, PersonalEntries.Entry entry) {
        if (entry == null) return;
        List<PersonalEntries.Entry> entries = all(context);
        boolean found = false;
        for (int i = 0; i < entries.size(); i++) {
            if (entries.get(i).id.equals(entry.id)) {
                entries.set(i, entry);
                found = true;
                break;
            }
        }
        if (!found) entries.add(entry);
        save(context, entries);
    }

    /**
     * Writes the words he put on one occasion's card. The occasion itself does not change, so
     * nothing about it moves in the calendar; only this phone's copy of the greeting does.
     */
    public static void setGreeting(Context context, String id, String greeting) {
        List<PersonalEntries.Entry> entries = all(context);
        List<PersonalEntries.Entry> updated = new ArrayList<PersonalEntries.Entry>();
        boolean changed = false;
        for (PersonalEntries.Entry entry : entries) {
            if (entry.id.equals(id)) {
                PersonalEntries.Entry withWords = entry.withGreeting(greeting);
                if (!withWords.greeting.equals(entry.greeting)) changed = true;
                updated.add(withWords);
            } else {
                updated.add(entry);
            }
        }
        if (changed) save(context, updated);
    }

    public static void remove(Context context, String id) {
        List<PersonalEntries.Entry> entries = all(context);
        for (int i = entries.size() - 1; i >= 0; i--) {
            if (entries.get(i).id.equals(id)) entries.remove(i);
        }
        save(context, entries);
    }

    /**
     * The ids the user deleted here, with when they were deleted.
     *
     * The time is what a restore needs: without it a deletion cannot be told from an occasion
     * that was edited afterwards, and restoring on a second phone would bring back what he
     * deliberately removed. Stored as id@millis; an id written by an older build has no time and
     * reads as 0.
     */
    public static java.util.Map<String, Long> pendingDeleteTimes(Context context) {
        java.util.Map<String, Long> found = new java.util.LinkedHashMap<String, Long>();
        String raw = prefs(context).getString(KEY_TOMB, "");
        if (raw == null) return found;
        for (String part : raw.split(",")) {
            String piece = part.trim();
            if (piece.length() == 0) continue;
            int at = piece.indexOf('@');
            if (at < 0) {
                found.put(piece, Long.valueOf(0L));
                continue;
            }
            String id = piece.substring(0, at).trim();
            if (id.length() == 0) continue;
            long when = 0L;
            try {
                when = Long.parseLong(piece.substring(at + 1).trim());
            } catch (Throwable ignored) {
                when = 0L;
            }
            Long known = found.get(id);
            if (known == null || when > known.longValue()) found.put(id, Long.valueOf(when));
        }
        return found;
    }

    /** Ids the user deleted here but that may still exist in the synced calendar. */
    public static java.util.Set<String> pendingDeletes(Context context) {
        return new java.util.LinkedHashSet<String>(pendingDeleteTimes(context).keySet());
    }

    public static void addPendingDelete(Context context, String id) {
        addPendingDelete(context, id, System.currentTimeMillis());
    }

    public static void addPendingDelete(Context context, String id, long when) {
        if (id == null || id.length() == 0) return;
        java.util.Map<String, Long> times = pendingDeleteTimes(context);
        times.put(id, Long.valueOf(when));
        savePendingDeletes(context, times);
    }

    public static void clearPendingDelete(Context context, String id) {
        java.util.Map<String, Long> times = pendingDeleteTimes(context);
        if (times.remove(id) != null) savePendingDeletes(context, times);
    }

    private static void savePendingDeletes(Context context, java.util.Map<String, Long> times) {
        StringBuilder out = new StringBuilder();
        for (java.util.Map.Entry<String, Long> entry : times.entrySet()) {
            if (out.length() > 0) out.append(',');
            out.append(entry.getKey()).append('@').append(entry.getValue().longValue());
        }
        prefs(context).edit().putString(KEY_TOMB, out.toString()).apply();
    }

    /** Adds every entry that is not already there. Returns how many were added. */
    public static int merge(Context context, List<PersonalEntries.Entry> incoming) {
        List<PersonalEntries.Entry> entries = all(context);
        int added = 0;
        for (PersonalEntries.Entry candidate : incoming) {
            boolean present = false;
            for (PersonalEntries.Entry existing : entries) {
                if (existing.id.equals(candidate.id)) { present = true; break; }
            }
            if (!present) { entries.add(candidate); added++; }
        }
        save(context, entries);
        return added;
    }
}
