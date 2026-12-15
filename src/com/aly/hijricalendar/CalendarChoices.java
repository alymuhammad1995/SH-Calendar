package com.aly.hijricalendar;

import java.util.ArrayList;
import java.util.List;

/**
 * Which calendars the app may read, which it may write to, and which one an event should go
 * into when the user has not chosen. Pure logic so it can be tested without a phone.
 *
 * The app never writes anywhere on its own initiative: an event goes into the calendar the
 * user picked, and the default is only a suggestion shown before they save.
 */
public final class CalendarChoices {

    /** Access levels, matching Android's CAL_ACCESS_* values. */
    public static final int ACCESS_NONE = 0;
    public static final int ACCESS_READ = 200;
    public static final int ACCESS_CONTRIBUTOR = 500;
    public static final int ACCESS_EDITOR = 600;
    public static final int ACCESS_OWNER = 700;

    public static final class Calendar {
        public final long id;
        public final String name;
        public final String account;
        public final int color;
        public final boolean visible;
        public final int access;
        public final boolean primary;

        public Calendar(long id, String name, String account, int color, boolean visible, int access, boolean primary) {
            this.id = id;
            this.name = name == null ? "" : name;
            this.account = account == null ? "" : account;
            this.color = color;
            this.visible = visible;
            this.access = access;
            this.primary = primary;
        }
    }

    private CalendarChoices() {}

    /** Whether the user's own account lets this app add events to that calendar. */
    public static boolean canWrite(Calendar calendar) {
        return calendar != null && calendar.access >= ACCESS_CONTRIBUTOR;
    }

    public static boolean canRead(Calendar calendar) {
        return calendar != null && calendar.access >= ACCESS_READ;
    }

    /** Only the calendars the user has chosen to show. */
    public static List<Calendar> visible(List<Calendar> calendars, List<Long> hiddenIds) {
        List<Calendar> out = new ArrayList<Calendar>();
        for (Calendar calendar : calendars) {
            if (!canRead(calendar)) continue;
            if (hiddenIds != null && hiddenIds.contains(calendar.id)) continue;
            out.add(calendar);
        }
        return out;
    }

    /**
     * One row per calendar. Two rows with the same name on the same account are the same calendar
     * as far as the user is concerned, and this app has created several copies of its own by
     * accident. The row kept is the one with a canonical id when that id is in the list, otherwise
     * the lowest id, so the same row is kept on every pass and the choice never wanders.
     */
    public static List<Calendar> unique(List<Calendar> calendars, java.util.Set<Long> canonical) {
        List<Calendar> out = new ArrayList<Calendar>();
        if (calendars == null) return out;
        for (Calendar calendar : calendars) {
            int kept = indexOfSame(out, calendar);
            if (kept < 0) {
                out.add(calendar);
                continue;
            }
            if (preferred(calendar, out.get(kept), canonical)) out.set(kept, calendar);
        }
        return out;
    }

    /** Whether the first of two copies of one calendar is the one to keep. */
    private static boolean preferred(Calendar candidate, Calendar kept, java.util.Set<Long> canonical) {
        boolean candidateCanonical = canonical != null && canonical.contains(Long.valueOf(candidate.id));
        boolean keptCanonical = canonical != null && canonical.contains(Long.valueOf(kept.id));
        if (candidateCanonical != keptCanonical) return candidateCanonical;
        return candidate.id < kept.id;
    }

    /** The position of an earlier row that is the same calendar, or -1. */
    private static int indexOfSame(List<Calendar> seen, Calendar calendar) {
        for (int i = 0; i < seen.size(); i++) {
            Calendar other = seen.get(i);
            if (other.name.trim().equals(calendar.name.trim())
                    && other.account.trim().equals(calendar.account.trim())) return i;
        }
        return -1;
    }

    /**
     * Where a new event should go if the user does not change it: the calendar on the account the
     * app is signed in with, its own primary one first; then any writable calendar on that
     * account; then the phone's primary; then the first writable one. -1 when there is nowhere
     * safe to write, and then the app must not offer to create the event at all.
     */
    public static int defaultIndex(List<Calendar> calendars, String preferredAccount) {
        if (calendars == null) return -1;
        String account = preferredAccount == null ? "" : preferredAccount.trim();
        if (account.length() > 0 && !"local".equals(account)) {
            for (int i = 0; i < calendars.size(); i++) {
                Calendar calendar = calendars.get(i);
                if (calendar.primary && canWrite(calendar) && account.equals(calendar.account.trim())) return i;
            }
            for (int i = 0; i < calendars.size(); i++) {
                Calendar calendar = calendars.get(i);
                if (canWrite(calendar) && account.equals(calendar.account.trim())) return i;
            }
        }
        return defaultIndex(calendars);
    }

    /** The same choice with no account to prefer. */
    public static int defaultIndex(List<Calendar> calendars) {
        if (calendars == null) return -1;
        for (int i = 0; i < calendars.size(); i++) {
            Calendar calendar = calendars.get(i);
            if (calendar.primary && canWrite(calendar)) return i;
        }
        for (int i = 0; i < calendars.size(); i++) {
            if (canWrite(calendars.get(i))) return i;
        }
        return -1;
    }

    /** A label the user can recognise afterwards: calendar name, then the account. */
    public static String describe(Calendar calendar) {
        if (calendar == null) return "";
        String name = calendar.name.trim();
        String account = calendar.account.trim();
        if (name.length() == 0) return account;
        if (account.length() == 0) return name;
        return name + " · " + account;
    }

    /** The colour to draw a calendar's events with, falling back to a neutral ink. */
    public static int colorOf(Calendar calendar) {
        if (calendar == null || calendar.color == 0) return 0xFF6E6764;
        return calendar.color | 0xFF000000;
    }
}
