package com.aly.hijricalendar;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;

/** Wide 4x1 strip widget: today's Hijri date on one line. */
public class WidgetStrip extends AppWidgetProvider {
    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        try {
            WidgetSupport.refresh(context);
        } catch (Throwable ignored) { }
    }
}
