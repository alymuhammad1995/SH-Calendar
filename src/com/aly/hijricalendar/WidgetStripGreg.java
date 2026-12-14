package com.aly.hijricalendar;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;

/** One-line widget: today's Gregorian date, the pair of the Hijri strip. */
public class WidgetStripGreg extends AppWidgetProvider {
    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        try {
            WidgetSupport.refresh(context);
        } catch (Throwable ignored) { }
    }
}
