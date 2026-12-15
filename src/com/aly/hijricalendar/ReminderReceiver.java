package com.aly.hijricalendar;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Wakes on the reminder alarm, posts that day's reminders, and arms the next one. */
public class ReminderReceiver extends BroadcastReceiver {

    static final String ACTION = "com.aly.hijricalendar.REMIND";

    @Override
    public void onReceive(Context context, Intent intent) {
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
}
