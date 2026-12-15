package com.aly.hijricalendar;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/**
 * Keeps one exact alarm set for the next day that has a reminder on it, and re-arms after it
 * fires. One alarm per reminder day is enough because every reminder on a day goes at the same
 * hour, and the receiver posts all of that day's reminders when it wakes.
 *
 * Called whenever anything that could change the answer changes: an occasion added, edited or
 * deleted, the lead time or the hour changed, a sync pulled something in, the app opened, or the
 * phone rebooted, changed time zone or changed its date.
 */
public final class ReminderScheduler {

    static final int REQUEST = 7100;
    /** A second alarm, for an event's own reminder time, which is not day-granular. */
    static final int EVENT_REQUEST = 7200;
    private static final int HORIZON_DAYS = 40;
    /**
     * How far back a reminder can be caught up. Three days covers a weekend with the phone off
     * and a long flight, and stops a reminder from months ago from arriving as if it were news.
     */
    static final int CATCH_UP_DAYS = 3;
    private static final long DAY_MS = 86400000L;

    private ReminderScheduler() {}

    /** Everything worth reminding about, as real day numbers. */
    public static List<Reminders.Target> targets(Context context, int todayReal) {
        List<Reminders.Target> out = new ArrayList<Reminders.Target>();
        int adjust = Settings.adjust(context);
        try {
            for (Occasions.Event event : Occasions.upcoming(todayReal, adjust, Settings.country(context), 40)) {
                if (event.dayNumber < todayReal) continue;
                // the same rule as the row: only the religious occasions read Hijri
                out.add(new Reminders.Target("occ-" + event.kind + "-" + event.dayNumber, event.dayNumber,
                        event.name(true), event.name(false), -1, DisplayDate.showsHijri(event)));
            }
        } catch (Throwable error) {
            Diag.record(context, "reading the occasion list", error);
        }
        try {
            for (PersonalEntries.Entry entry : PersonalStore.all(context)) {
                int real = PersonalEntries.nextOccurrence(entry, todayReal, adjust);
                if (real < 0) continue;
                // his own occasions read Gregorian, whatever calendar they were saved in
                out.add(new Reminders.Target("mine-" + entry.id, real, entry.name, entry.name,
                        Settings.occasionLead(context, entry.id), DisplayDate.showsHijri(entry)));
            }
        } catch (Throwable error) {
            Diag.record(context, "reading your occasions", error);
        }
        try {
            if (Settings.showEvents(context) && HijriCalendarSync.hasRead(context)) {
                long now = System.currentTimeMillis();
                long[] ours = {HijriCalendarSync.ownCalendarId(context, false), OccasionSync.ownCalendarId(context, false)};
                int added = 0;
                for (CalendarReader.Event event : CalendarReader.between(context, now, now + HORIZON_DAYS * DAY_MS)) {
                    if (added >= 60) break;
                    boolean mine = false;
                    for (long id : ours) if (id >= 0 && id == event.calendarId) mine = true;
                    if (mine) continue;
                    int real = localDay(event.startMillis);
                    if (real < todayReal) continue;
                    String title = event.title == null ? "" : event.title.trim();
                    if (title.length() == 0) continue;
                    // an event in his calendar is a wall-clock date, so Gregorian leads
                    out.add(new Reminders.Target("ev-" + event.startMillis + "-" + title.hashCode(), real,
                            title, title, -1, false));
                    added++;
                }
            }
        } catch (Throwable error) {
            Diag.record(context, "reading your calendar events", error);
        }
        return out;
    }

    /** The real day number a wall-clock millisecond falls on, in the phone's own zone. */
    static int localDay(long millis) {
        Calendar moment = Calendar.getInstance();
        moment.setTimeInMillis(millis);
        return HijriCal.gregToDayNumber(moment.get(Calendar.YEAR), moment.get(Calendar.MONTH) + 1,
                moment.get(Calendar.DAY_OF_MONTH));
    }

    /** The wall-clock millisecond of a given hour on a given real day, in the phone's own zone. */
    static long atLocal(int realDay, int hour, int minute) {
        return Reminders.moment(realDay, hour, minute);
    }

    /**
     * Re-arms the single next reminder. Safe to call as often as you like, from any thread: the
     * work is queued because it reads the calendar provider, and a keyed job means a burst of
     * calls only re-arms once.
     */
    public static void reschedule(final Context context) {
        Work.submit("reminders", new Work.Job() {
            public void run() {
                rescheduleNow(context);
            }
        }, null);
    }

    /**
     * The same work, run where it stands. Receivers call this: they are already off the UI
     * thread, and a broadcast that returns before its work is done can have its process taken
     * away underneath it, which is exactly how a reminder stops firing.
     */
    static void rescheduleNow(Context context) {
        try {
            AlarmManager alarms = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
            if (alarms == null) return;
            PendingIntent pending = pending(context);
            alarms.cancel(pending);

            if (!Settings.remindersOn(context)) return;
            Notifications.ensureChannel(context);

            int today = Settings.todayReal();
            List<Reminders.Item> due = Reminders.due(targets(context, today), Settings.reminderLead(context),
                    today, today + HORIZON_DAYS);
            long now = System.currentTimeMillis();
            int chosenDay = Integer.MIN_VALUE;
            for (Reminders.Item item : due) {
                long moment = atLocal(item.remindDay, Settings.reminderHour(context), Settings.reminderMinute(context));
                if (moment > now) {
                    chosenDay = item.remindDay;
                    break;
                }
            }
            if (chosenDay == Integer.MIN_VALUE) return;
            long moment = atLocal(chosenDay, Settings.reminderHour(context), Settings.reminderMinute(context));
            if (moment <= 0) return;

            Intent intent = new Intent(context, ReminderReceiver.class);
            intent.setAction(ReminderReceiver.ACTION);
            intent.putExtra("remindDay", chosenDay);
            PendingIntent fire = PendingIntent.getBroadcast(context, REQUEST, intent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            boolean canBeExact = Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms();
            if (Build.VERSION.SDK_INT >= 23 && canBeExact) {
                alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, moment, fire);
            } else {
                alarms.set(AlarmManager.RTC_WAKEUP, moment, fire);
            }
        } catch (Throwable error) {
            Diag.record(context, "setting the next reminder", error);
        }
    }

    /** Every event reminder the phone holds for the next few days, worked out as moments. */
    static List<EventAlarms.Item> eventItems(Context context, long now) {
        return CalendarReader.withReminders(context, now - DAY_MS, now + 3 * DAY_MS);
    }

    /**
     * Arms one exact alarm for the next event reminder, at the event's own offset.
     *
     * The occasion engine cannot do this: it fires once a day at one hour, so a "10 minutes
     * before" reminder on a 19:13 event has no moment it could ever match. This alarm is the
     * event's own minute, and it is re-armed from the same places the day alarm is.
     */
    static void scheduleEventReminders(Context context) {
        try {
            AlarmManager alarms = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
            if (alarms == null) return;
            alarms.cancel(eventPending(context));
            if (!Settings.remindersOn(context)) return;
            Notifications.ensureChannel(context);
            long now = System.currentTimeMillis();
            EventAlarms.Item next = EventAlarms.next(eventItems(context, now), now);
            if (next == null) return;
            Intent intent = new Intent(context, ReminderReceiver.class);
            intent.setAction(ReminderReceiver.ACTION);
            intent.putExtra("eventAt", next.at);
            PendingIntent fire = PendingIntent.getBroadcast(context, EVENT_REQUEST, intent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            boolean canBeExact = Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms();
            if (Build.VERSION.SDK_INT >= 23 && canBeExact) {
                alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.at, fire);
            } else {
                alarms.set(AlarmManager.RTC_WAKEUP, next.at, fire);
            }
        } catch (Throwable error) {
            Diag.record(context, "setting the next event reminder", error);
        }
    }

    /**
     * The same, queued: it reads the calendar provider, so it never runs on the UI thread. It
     * catches up first, because an event added after its own reminder moment has no alarm left to
     * fire, and then arms the next one.
     */
    public static void scheduleEventRemindersAsync(final Context context) {
        Work.submit("event-reminders", new Work.Job() {
            public void run() {
                fireEventReminders(context);
            }
        }, null);
    }

    /** Posts every event reminder whose moment has come, once each, then arms the next. */
    static void fireEventReminders(Context context) {
        try {
            if (!Settings.remindersOn(context)) return;
            if (!Notifications.allowed(context)) return;
            long now = System.currentTimeMillis();
            String ledger = Settings.remindersFired(context);
            int today = Settings.todayReal();
            for (EventAlarms.Item item : EventAlarms.due(eventItems(context, now), now, now - CATCH_UP_DAYS * DAY_MS)) {
                String token = EventAlarms.token(item);
                if (ReminderLedger.has(ledger, token)) continue;
                if (Notifications.showEvent(context, item, now)) {
                    ledger = ReminderLedger.mark(ledger, token, today);
                }
            }
            Settings.setRemindersFired(context, ledger);
        } catch (Throwable error) {
            Diag.record(context, "showing an event reminder", error);
        }
        scheduleEventReminders(context);
    }

    private static PendingIntent eventPending(Context context) {
        Intent intent = new Intent(context, ReminderReceiver.class);
        intent.setAction(ReminderReceiver.ACTION);
        intent.putExtra("eventAt", 0L);
        return PendingIntent.getBroadcast(context, EVENT_REQUEST, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static PendingIntent pending(Context context) {
        Intent intent = new Intent(context, ReminderReceiver.class);
        intent.setAction(ReminderReceiver.ACTION);
        return PendingIntent.getBroadcast(context, REQUEST, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    /**
     * Posts every reminder that belongs to one day. Called from the receiver, and records each one
     * as delivered so the catch-up below never repeats it.
     */
    static void fireDay(Context context, int remindDay) {
        try {
            int today = Settings.todayReal();
            String ledger = Settings.remindersFired(context);
            for (Reminders.Item item : Reminders.due(targets(context, today), Settings.reminderLead(context),
                    remindDay, remindDay + 1)) {
                if (Notifications.show(context, item)) {
                    ledger = ReminderLedger.mark(ledger, ReminderLedger.token(item), today);
                }
            }
            Settings.setRemindersFired(context, ledger);
        } catch (Throwable error) {
            Diag.record(context, "showing a reminder", error);
        }
    }

    /**
     * Reminders whose moment passed while the app was not running. Nothing fires them: the alarm
     * for that day is gone, so without this they are simply lost. One notification, marked late,
     * and everything it names is recorded as delivered.
     */
    static void catchUpNow(Context context) {
        try {
            if (!Settings.remindersOn(context)) return;
            if (!Notifications.allowed(context)) return;
            int today = Settings.todayReal();
            long now = System.currentTimeMillis();
            // never reach back past the moment reminders were switched on: before that nothing
            // was armed, so nothing was missed
            long earliest = Math.max(now - CATCH_UP_DAYS * DAY_MS, Settings.remindersOnAt(context));
            List<Reminders.Item> late = Reminders.late(
                    Reminders.missed(targets(context, today), Settings.reminderLead(context),
                            today - CATCH_UP_DAYS, today + 1, Settings.remindersFired(context)),
                    now, earliest, Settings.reminderHour(context), Settings.reminderMinute(context));
            if (late.isEmpty()) return;
            if (!Notifications.showMissed(context, late)) return;
            String ledger = Settings.remindersFired(context);
            for (Reminders.Item item : late) {
                ledger = ReminderLedger.mark(ledger, ReminderLedger.token(item), today);
            }
            Settings.setRemindersFired(context, ledger);
        } catch (Throwable error) {
            Diag.record(context, "catching up on missed reminders", error);
        }
    }

    /** The catch-up, queued off the thread that called it. Safe to call on every app open. */
    public static void catchUp(final Context context) {
        Work.submit("reminder-catchup", new Work.Job() {
            public void run() {
                catchUpNow(context);
            }
        }, null);
    }
}
