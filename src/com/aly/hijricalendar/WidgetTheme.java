package com.aly.hijricalendar;

import android.content.Context;
import android.content.res.Configuration;

/** Which palette the widgets should draw with: the theme setting, following the phone on auto. */
public final class WidgetTheme {

    private WidgetTheme() {}

    public static boolean isDark(Context context) {
        int theme = Settings.theme(context);
        if (theme != AppTheme.AUTO) return AppTheme.dark(theme, false);
        try {
            int mode = context.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
            return mode == Configuration.UI_MODE_NIGHT_YES;
        } catch (Throwable error) {
            return false;
        }
    }

    /**
     * Whether the widgets should be drawn on black rather than on the dark card.
     *
     * Only the black choice asks for it, and it is a choice about the screen, not about the
     * phone's mode, so it is read from the setting alone.
     */
    public static boolean isPure(Context context) {
        return AppTheme.pure(Settings.theme(context));
    }
}
