package com.aly.hijricalendar;

/**
 * Where the week starts, and what that does to a month grid.
 *
 * A weekday is an index with Sunday at 0, which is what {@link HijriCal#weekday(int)} returns. The
 * first day of the week is one of those seven, Saturday by default, and the two questions a grid
 * asks are which column a given weekday falls in, and which weekday a given column shows. Both are
 * plain arithmetic on the circle of seven, so they can be tested without a screen.
 *
 * Pure logic, so it can be tested on a plain JVM.
 */
public final class Week {

    private Week() {}

    /** Saturday, which is what the app has always shown and what the region expects. */
    public static final int DEFAULT_FIRST = 6;

    /** Keeps an index inside the seven days, whichever way it was nudged. */
    public static int normalise(int weekday) {
        return ((weekday % 7) + 7) % 7;
    }

    /** The column a weekday sits in, counting from the first day of the week. */
    public static int columnOf(int weekday, int first) {
        return normalise(weekday - first);
    }

    /** The weekday a column shows, counting from the first day of the week. */
    public static int weekdayAt(int first, int column) {
        return normalise(first + column);
    }

    /** How many blank cells the month's first row starts with. */
    public static int offset(int monthStartWeekday, int first) {
        return columnOf(monthStartWeekday, first);
    }

    /** How many rows the month needs, which is the whole weeks it touches. */
    public static int rows(int offset, int length) {
        return (offset + length + 6) / 7;
    }

    /** The first day of the week that contains this day, as a day number. */
    public static int startOfWeek(int day, int first) {
        return day - columnOf(HijriCal.weekday(day), first);
    }

    /**
     * Where a logical column lands on screen.
     *
     * The app's own screens set their direction from his language, but a widget is laid out by the
     * launcher, whose direction follows the phone's locale. When those two disagree the row has to
     * be flipped here, or an Arabic widget on an English phone reads backwards.
     */
    public static int visualColumn(int column, boolean mirrored) {
        return mirrored ? 6 - column : column;
    }
}
