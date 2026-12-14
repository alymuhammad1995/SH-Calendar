package com.aly.hijricalendar;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;

/** Full-month widget: the whole Hijri month as a grid of day numbers, today marked. */
public class WidgetMonth extends AppWidgetProvider {
    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        try {
            WidgetSupport.refresh(context);
        } catch (Throwable ignored) { }
    }
}
