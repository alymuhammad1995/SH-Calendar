package com.aly.hijricalendar;

/**
 * The checks a new event must pass before the app writes anything. The write path is the one
 * place where a mistake lands in the user's real calendar, so every rule lives here and is
 * tested, rather than being scattered through the screen code.
 */
public final class EventDraft {

    public static final int OK = 0;
    public static final int NO_TITLE = 1;
    public static final int BAD_TIME = 2;
    public static final int NO_CALENDAR = 3;
    public static final int READ_ONLY_CALENDAR = 4;
    public static final int BAD_REMINDER = 5;

    /** Reminder choices in minutes before the event; NO_REMINDER means none. */
    public static final int NO_REMINDER = -1;
    public static final int[] REMINDER_CHOICES = {NO_REMINDER, 0, 5, 10, 15, 30, 60, 1440};

    public final String title;
    public final long startMillis;
    public final long endMillis;
    public final boolean allDay;
    public final long calendarId;
    public final int reminderMinutes;

    public EventDraft(String title, long startMillis, long endMillis, boolean allDay, long calendarId,
                      int reminderMinutes) {
        this.title = title == null ? "" : title.trim();
        this.startMillis = startMillis;
        this.endMillis = endMillis;
        this.allDay = allDay;
        this.calendarId = calendarId;
        this.reminderMinutes = reminderMinutes;
    }

    /** The first thing wrong with this draft, or OK. */
    public int check(CalendarChoices.Calendar target) {
        if (title.length() == 0) return NO_TITLE;
        if (endMillis <= startMillis) return BAD_TIME;
        if (calendarId <= 0 || target == null || target.id != calendarId) return NO_CALENDAR;
        if (!CalendarChoices.canWrite(target)) return READ_ONLY_CALENDAR;
        if (!isAllowedReminder(reminderMinutes)) return BAD_REMINDER;
        return OK;
    }

    public static boolean isAllowedReminder(int minutes) {
        for (int choice : REMINDER_CHOICES) {
            if (choice == minutes) return true;
        }
        return false;
    }

    /** Where the reminder should fire, or -1 when there is none. */
    public long reminderAt() {
        if (reminderMinutes == NO_REMINDER) return -1;
        return startMillis - reminderMinutes * 60000L;
    }

    public static String reminderLabel(int minutes, boolean arabic) {
        if (minutes == NO_REMINDER) return arabic ? "من غير تنبيه" : "No reminder";
        if (minutes == 0) return arabic ? "في نفس الوقت" : "At the time";
        if (minutes == 1440) return arabic ? "قبل يوم" : "1 day before";
        if (minutes == 60) return arabic ? "قبل ساعة" : "1 hour before";
        return arabic ? Numerals.apply("قبل " + minutes + " دقيقة") : minutes + " minutes before";
    }
}
