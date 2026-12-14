package com.aly.hijricalendar;

/**
 * The one place that knows a screen is wide.
 *
 * Every number here returns exactly what the app used before on a phone: the phone column is not a
 * new design, it is the design, and this class only says what changes when there is more room. That
 * is why the phone branch is written as the old constant rather than as a computed value: the
 * phone cannot drift by arithmetic, only by someone editing the constant, and the tests pin those
 * constants down.
 *
 * Pure logic, so the phone numbers can be asserted on a plain JVM.
 */
public final class Layouts {

    private Layouts() {}

    /** From here up, a screen counts as wide: a small tablet or a phone in landscape. */
    public static final int WIDE_MIN_DP = 600;

    public static boolean wide(int widthDp) {
        return widthDp >= WIDE_MIN_DP;
    }

    /** The home screen's side padding. */
    public static int gutterDp(int widthDp) {
        return wide(widthDp) ? 24 : 18;
    }

    /** The settings screen's side padding. */
    public static int settingsGutterDp(int widthDp) {
        return wide(widthDp) ? 24 : 16;
    }

    /** How wide the content column is allowed to grow; 0 means the screen's own width. */
    public static int contentMaxDp(int widthDp) {
        return wide(widthDp) ? 720 : 0;
    }

    /** Type keeps its proportion to the screen instead of shrinking against it. */
    public static float typeScale(int widthDp) {
        return wide(widthDp) ? 1.15f : 1f;
    }

    /** One type size in sp, at this screen's scale. A phone multiplies by one and changes nothing. */
    public static int scaled(int sizeSp, int widthDp) {
        return Math.round(sizeSp * typeScale(widthDp));
    }

    /** The month grid's day cells: taller where there is room, so the numbers are not lost. */
    public static int monthCellHeightDp(int widthDp) {
        return wide(widthDp) ? 76 : 56;
    }

    /** The weekday header above the grid. */
    public static int weekdayHeaderHeightDp(int widthDp) {
        return wide(widthDp) ? 26 : 18;
    }

    /** How many columns the settings cards are laid out in. */
    public static int columns(int widthDp) {
        return wide(widthDp) ? 2 : 1;
    }

    /** The share card's preview width; 0 means fill the sheet, which is what a phone does. */
    public static int sharePreviewMaxDp(int widthDp) {
        return wide(widthDp) ? 460 : 0;
    }
}
