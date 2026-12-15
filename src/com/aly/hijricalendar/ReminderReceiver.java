package com.aly.hijricalendar;

import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * Wakes on the reminder alarm, posts that day's reminders, and arms the next one.
 *
 * It also carries the two answers an event reminder offers: asking to delete the event, and saying
 * yes to that question. Both run here rather than in an activity, so answering a notification never
 * has to open the app; the provider work happens on a thread the broadcast keeps alive.
 */
public class ReminderReceiver extends BroadcastReceiver {

    static final String ACTION = "com.aly.hijricalendar.REMIND";
    static final String ACTION_DELETE_ASK = "com.aly.hijricalendar.EVENT_DELETE_ASK";
    static final String ACTION_DELETE_YES = "com.aly.hijricalendar.EVENT_DELETE_YES";
    static final String ACTION_LEAVE = "com.aly.hijricalendar.EVENT_LEAVE";

    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent == null ? null : intent.getAction();
        if (ACTION_LEAVE.equals(action)) {
            leave(context, intent);
            return;
        }
        if (ACTION_DELETE_ASK.equals(action)) {
            askDelete(context, intent);
            return;
        }
        if (ACTION_DELETE_YES.equals(action)) {
            confirmDelete(context, intent);
            return;
        }
        if (intent != null && intent.hasExtra("eventAt")) {
            // an event's own reminder time: a minute, not a day, so it has its own alarm
            ReminderScheduler.fireEventReminders(context);
            return;
        }
        int day = intent == null ? 0 : intent.getIntExtra("remindDay", 0);
        if (day > 0) ReminderScheduler.fireDay(context, day);
        ReminderScheduler.rescheduleNow(context);
        ReminderScheduler.scheduleEventReminders(context);
    }

    /** The action that asks about deleting this event. */
    static android.app.Notification.Action deleteAsk(Context context, long eventId, int notificationId,
                                                     CharSequence label) {
        return action(context, label, broadcast(context, ACTION_DELETE_ASK, eventId, notificationId, 1));
    }

    /** The action that says yes to that question. */
    static android.app.Notification.Action deleteYes(Context context, long eventId, int notificationId,
                                                     CharSequence label) {
        return action(context, label, broadcast(context, ACTION_DELETE_YES, eventId, notificationId, 2));
    }

    /** The action that only takes the notification away. */
    static android.app.Notification.Action leave(Context context, int notificationId, CharSequence label) {
        return action(context, label, broadcast(context, ACTION_LEAVE, -1, notificationId, 3));
    }

    private static android.app.Notification.Action action(Context context, CharSequence label,
                                                          android.app.PendingIntent intent) {
        return new android.app.Notification.Action.Builder(
                android.graphics.drawable.Icon.createWithResource(context, R.drawable.ic_stat_sh),
                label, intent).build();
    }

    private static android.app.PendingIntent broadcast(Context context, String action, long eventId,
                                                       int notificationId, int kind) {
        Intent intent = new Intent(context, ReminderReceiver.class);
        intent.setAction(action);
        intent.putExtra("eventId", eventId);
        intent.putExtra("notificationId", notificationId);
        // one request code per event and per answer, so two events never share an answer
        int request = kind * 100000 + (int) (Math.abs(eventId) % 100000);
        return android.app.PendingIntent.getBroadcast(context, request, intent,
                android.app.PendingIntent.FLAG_UPDATE_CURRENT | android.app.PendingIntent.FLAG_IMMUTABLE);
    }

    /** "Leave it": the notification goes, and nothing in the calendar is touched. */
    private void leave(Context context, Intent intent) {
        try {
            NotificationManager manager =
                    (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (manager != null) manager.cancel(intent.getIntExtra("notificationId", 0));
        } catch (Throwable ignored) {
            // nothing to dismiss
        }
    }

    /**
     * The first tap on Delete asks. It reads the event back first, so a calendar this app may not
     * write to is said out loud instead of the question being asked and then refused.
     */
    private void askDelete(Context context, final Intent intent) {
        final PendingResult pending = goAsync();
        final Context app = context.getApplicationContext();
        new Thread(new Runnable() {
            public void run() {
                try {
                    long eventId = intent.getLongExtra("eventId", -1);
                    int notificationId = intent.getIntExtra("notificationId", 0);
                    EventEdit.Record record = EventEdit.read(app, eventId);
                    if (record.failure != null) {
                        Notifications.showEventProblem(app, record.title,
                                Notifications.PROBLEM_UNREADABLE, "");
                    } else if (!record.writable) {
                        Notifications.showEventProblem(app, record.title,
                                Notifications.PROBLEM_READ_ONLY, "");
                    } else {
                        Notifications.showEventConfirm(app, record, notificationId);
                    }
                } catch (Throwable error) {
                    Diag.record(app, "asking about an event from its notification", error);
                } finally {
                    pending.finish();
                }
            }
        }, "event-delete-ask").start();
    }

    /**
     * "Yes, delete": the event goes from the calendar it lives in, and so does its reminder.
     *
     * Every answer ends in the slot the question was asked in. The question used to stay on screen
     * when the calendar refused, with the reason posted somewhere else, so a tap that was refused
     * and a tap that did nothing looked the same from the shade.
     */
    private void confirmDelete(Context context, final Intent intent) {
        final PendingResult pending = goAsync();
        final Context app = context.getApplicationContext();
        new Thread(new Runnable() {
            public void run() {
                int notificationId = intent.getIntExtra("notificationId", 0);
                String title = "";
                try {
                    long eventId = intent.getLongExtra("eventId", -1);
                    if (eventId < 0) {
                        answer(app, notificationId, title, Notifications.PROBLEM_UNREADABLE,
                                "the answer carried no event id");
                        return;
                    }
                    EventEdit.Record record = EventEdit.read(app, eventId);
                    title = record.title;
                    if (record.failure != null) {
                        answer(app, notificationId, title, Notifications.PROBLEM_UNREADABLE,
                                record.failure);
                        return;
                    }
                    String failure = EventEdit.delete(app, record);
                    if (failure == null && EventEdit.exists(app, eventId)) {
                        // the provider said it deleted rows and the row is still there: say that,
                        // rather than telling him it went
                        failure = "the event is still in the calendar after the delete";
                    }
                    if (failure != null) {
                        answer(app, notificationId, title, Notifications.PROBLEM_REFUSED,
                                failure + calendar(app, record));
                        return;
                    }
                    NotificationManager manager =
                            (NotificationManager) app.getSystemService(Context.NOTIFICATION_SERVICE);
                    if (manager != null) manager.cancel(notificationId);
                    // the event is gone, so nothing is armed for it again, and its reminder rows
                    // went with the row
                    ReminderScheduler.scheduleEventRemindersAsync(app);
                    // the screen, if it is open, is watching the calendar and redraws itself
                    CalendarCache.invalidate();
                } catch (Throwable error) {
                    Diag.record(app, "deleting an event from its notification", error);
                    answer(app, notificationId, title, Notifications.PROBLEM_REFUSED,
                            String.valueOf(error.getMessage()));
                } finally {
                    pending.finish();
                }
            }
        }, "event-delete").start();
    }

    /** Which calendar the event sits in, so a refusal names the calendar and not just a code. */
    private static String calendar(Context app, EventEdit.Record record) {
        if (record == null || record.calendarName == null || record.calendarName.length() == 0) return "";
        return " (in \"" + record.calendarName + "\")";
    }

    /** Puts the answer where the question was, so a tap never looks like it did nothing. */
    private static void answer(Context app, int notificationId, String title, int problem, String reason) {
        Notifications.showEventProblem(app, notificationId, title, problem, reason);
    }
}
