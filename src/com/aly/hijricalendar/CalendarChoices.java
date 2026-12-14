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
     * Where a new event should go if the user does not change it: the account's own primary
     * calendar when it is writable, otherwise the first writable calendar. -1 when there is
     * nowhere safe to write, and then the app must not offer to create the event at all.
     */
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
