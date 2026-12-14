package com.aly.hijricalendar;

/**
 * The occasion deleted a moment ago, kept in memory so it can be put back.
 *
 * In memory and not on disk on purpose: an undo that outlives the process would let a stale
 * delete be replayed days later, which is worse than no undo. Sixty seconds is long enough to
 * notice the mistake and short enough that nobody wonders whether it is still there.
 */
public final class Undo {

    private static final long WINDOW_MS = 60000L;

    private static PersonalEntries.Entry last;
    private static long at;

    private Undo() {}

    public static void set(PersonalEntries.Entry entry) {
        last = entry;
        at = System.currentTimeMillis();
    }

    /** The occasion that can still be put back, or null once the window has passed. */
    public static PersonalEntries.Entry peek() {
        if (last == null) return null;
        if (System.currentTimeMillis() - at > WINDOW_MS) {
            clear();
            return null;
        }
        return last;
    }

    public static void clear() {
        last = null;
        at = 0;
    }
}
