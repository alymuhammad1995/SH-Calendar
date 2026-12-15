package com.aly.hijricalendar;

/**
 * The app's own answer to "is this dark", from its theme setting and the phone's mode.
 *
 * The setting wins: light and dark are his choice, and only the third setting follows the phone.
 * This was written three times before - in the home screen, in the widget theme and, wrongly, in
 * the update notice, which read the phone's mode alone and so came up in the wrong theme whenever
 * the app's choice and the phone's disagreed. One rule, in one place, and the notice asks it like
 * every other screen does.
 *
 * Pure logic, so it can be tested on a plain JVM.
 */
public final class AppTheme {

    private AppTheme() {}

    /** Follow the phone. */
    public static final int AUTO = 2;

    /**
     * Dark with black behind it: the same dark text and accents on a page that is truly black, for
     * an OLED screen where a near-black page still lights pixels up. It is a fourth choice rather
     * than a filter over dark, because the surfaces it paints are a palette of their own.
     */
    public static final int PURE = 3;

    public static boolean dark(int setting, boolean systemDark) {
        if (setting == 1 || setting == PURE) return true;
        if (setting == 0) return false;
        return systemDark;
    }

    /** Whether the choice is the black one, which is dark and black rather than dark and warm. */
    public static boolean pure(int setting) {
        return setting == PURE;
    }
}
