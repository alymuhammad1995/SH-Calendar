package com.aly.hijricalendar;

import android.content.Context;
import android.content.res.Configuration;

/** Which palette the widgets should draw with: the theme setting, following the phone on auto. */
public final class WidgetTheme {

    private WidgetTheme() {}

    public static boolean isDark(Context context) {
        int theme = Settings.theme(context);
        if (theme == 1) return true;
        if (theme == 0) return false;
        try {
            int mode = context.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
            return mode == Configuration.UI_MODE_NIGHT_YES;
        } catch (Throwable error) {
            return false;
        }
    }
}
