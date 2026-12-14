package com.aly.hijricalendar;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** The daily write, and the re-arm after a reboot or an update. */
public class BackupReceiver extends BroadcastReceiver {

    static final String ACTION = "com.aly.hijricalendar.BACKUP";

    @Override
    public void onReceive(final Context context, Intent intent) {
        Backup.schedule(context);
        final PendingResult pending = goAsync();
        new Thread(new Runnable() {
            public void run() {
                try {
                    Backup.writeNow(context);
                } finally {
                    pending.finish();
                }
            }
        }).start();
    }
}
