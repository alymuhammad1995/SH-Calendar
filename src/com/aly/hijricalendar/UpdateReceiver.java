package com.aly.hijricalendar;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** After an update, re-point the launcher icon and redraw the widgets. */
public class UpdateReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        WidgetSupport.refresh(context);
    }
}
