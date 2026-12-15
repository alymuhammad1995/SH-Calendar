package com.aly.hijricalendar;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * Re-arms the reminders after anything that clears or shifts them: a reboot, a clock change, a
 * time-zone change, or the date rolling over. A reminder that stops firing after a reboot is
 * worse than no reminder at all.
 *
 * The work reads the calendar provider, and a boot is exactly when that read is slow: the provider
 * may still be starting, the phone is busy, and the process is cold. So it runs through
 * {@link #goAsync()} on the app's own worker thread rather than on the broadcast thread, which
 * would be cut off at the ten second mark with nothing armed and no way to tell.
 */
public class ReminderBootReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        final PendingResult pending = goAsync();
        final Context app = context.getApplicationContext();
        boolean queued = Work.submit("boot-reminders", new Work.Job() {
            public void run() {
                // what passed while the phone was off, then the next one that has not
                ReminderScheduler.catchUpNow(app);
                ReminderScheduler.rescheduleNow(app);
                ReminderScheduler.fireEventReminders(app);
            }
        }, new Runnable() {
            public void run() {
                pending.finish();
            }
        });
        if (!queued) {
            // the same work is already running; it will do this too, so nothing is owed here
            pending.finish();
        }
    }
}
