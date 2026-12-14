package com.aly.hijricalendar;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.Intent;

/** Square 2x2 widget: today's Hijri date. Also the receiver for the daily and system time signals. */
public class WidgetSquare extends AppWidgetProvider {

    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        try {
            WidgetSupport.refresh(context);
        } catch (Throwable ignored) { }
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        try {
        String action = intent.getAction();
        if (WidgetSupport.ACTION_REFRESH.equals(action)
                || Intent.ACTION_DATE_CHANGED.equals(action)
                || Intent.ACTION_TIME_CHANGED.equals(action)
                || Intent.ACTION_TIMEZONE_CHANGED.equals(action)
                || Intent.ACTION_CONFIGURATION_CHANGED.equals(action)) {
            WidgetSupport.refresh(context);
        }
        } catch (Throwable ignored) {
            // a broadcast must never crash the launcher
        }
    }
}
