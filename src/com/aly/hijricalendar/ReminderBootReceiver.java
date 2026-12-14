package com.aly.hijricalendar;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * Re-arms the reminders after anything that clears or shifts them: a reboot, a clock change, a
 * time-zone change, or the date rolling over. A reminder that stops firing after a reboot is
 * worse than no reminder at all.
 */
public class ReminderBootReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        ReminderScheduler.rescheduleNow(context);
    }
}
