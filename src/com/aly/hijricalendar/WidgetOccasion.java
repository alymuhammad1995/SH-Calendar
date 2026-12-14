package com.aly.hijricalendar;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;

/** Square 2x2 widget: today's Hijri date plus the next occasion and how many days away. */
public class WidgetOccasion extends AppWidgetProvider {
    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        try {
            WidgetSupport.refresh(context);
        } catch (Throwable ignored) { }
    }
}
