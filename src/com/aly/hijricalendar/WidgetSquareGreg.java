package com.aly.hijricalendar;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;

/**
 * Square 2x2 widget: today's Gregorian date, in the same shape as the Hijri one so the pair can sit
 * side by side. It shares the refresh path, so it follows the app's language and numeral setting
 * the moment either changes.
 */
public class WidgetSquareGreg extends AppWidgetProvider {
    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        try {
            WidgetSupport.refresh(context);
        } catch (Throwable ignored) { }
    }
}
