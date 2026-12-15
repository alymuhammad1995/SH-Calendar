package com.aly.hijricalendar;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.widget.RemoteViews;

import java.util.Calendar;

/** Builds and refreshes every widget from the built-in Umm al-Qura table. */
public final class WidgetSupport {

    public static final String ACTION_REFRESH = "com.aly.hijricalendar.REFRESH";

    /** Row containers of widget_month.xml. */
    private static final int[] ROW_IDS = {R.id.row0, R.id.row1, R.id.row2, R.id.row3, R.id.row4, R.id.row5};

    /** Cell ids of widget_month.xml in reading order, row by row. */
    private static final int[] CELL_IDS = {
            R.id.c0, R.id.c1, R.id.c2, R.id.c3, R.id.c4, R.id.c5, R.id.c6,
            R.id.c7, R.id.c8, R.id.c9, R.id.c10, R.id.c11, R.id.c12, R.id.c13,
            R.id.c14, R.id.c15, R.id.c16, R.id.c17, R.id.c18, R.id.c19, R.id.c20,
            R.id.c21, R.id.c22, R.id.c23, R.id.c24, R.id.c25, R.id.c26, R.id.c27,
            R.id.c28, R.id.c29, R.id.c30, R.id.c31, R.id.c32, R.id.c33, R.id.c34,
            R.id.c35, R.id.c36, R.id.c37, R.id.c38, R.id.c39, R.id.c40, R.id.c41
    };

    /** Weekday labels of widget_month.xml, Sunday first. */
    private static final int[] HEADER_IDS = {
            R.id.wd0, R.id.wd1, R.id.wd2, R.id.wd3, R.id.wd4, R.id.wd5, R.id.wd6
    };

    // Widget palette, the same values the app screens use, so a widget and the screen next to it
    // agree. Every widget gets both a light and a dark treatment; nothing here is light-only.
    private static final int W_INK_L = 0xFF17120F;
    private static final int W_INK_D = 0xFFFCFAF9;
    private static final int W_INK2_L = 0xFF4A4441;
    private static final int W_INK2_D = 0xFFCFC7C3;
    private static final int W_INK3_L = 0xFF635C59;
    private static final int W_INK3_D = 0xFFB0A7A3;
    private static final int W_TEAL_L = 0xFF2A6F60;
    private static final int W_TEAL_D = 0xFF9FD3C4;
    private static final int W_ON_TEAL_L = 0xFFFFFFFF;
    private static final int W_ON_TEAL_D = 0xFF0E1A16;

    private WidgetSupport() {}

    /**
     * The card a widget is drawn on: white, the dark card, or black for the pure black theme.
     *
     * A widget cannot follow the app's own screen colours by itself, so the three surfaces exist
     * as drawables and the theme picks one. The black one is a step away from the black page it
     * sits on, the same way the screens' cards are.
     */
    static int backgroundFor(Context context) {
        if (WidgetTheme.isPure(context)) return R.drawable.widget_bg_black;
        return WidgetTheme.isDark(context) ? R.drawable.widget_bg_dark : R.drawable.widget_bg;
    }

    /**
     * Layout ids indexed [face][style]: face 0 Plex, 1 Noto, 2 Almarai; style 0 clear, 1 light,
     * 2 naskh. Only the two sans styles carry a bundled font, so naskh has one layout.
     */
    private static final int[][] MONTH_LAYOUTS = {
            {R.layout.widget_month_s0, R.layout.widget_month_s1, R.layout.widget_month_s2},
            {R.layout.widget_month_s0_n, R.layout.widget_month_s1_n, R.layout.widget_month_s2},
            {R.layout.widget_month_s0_a, R.layout.widget_month_s1_a, R.layout.widget_month_s2},
    };
    private static final int[][] STRIP_LAYOUTS = {
            {R.layout.widget_strip_s0, R.layout.widget_strip_s1, R.layout.widget_strip_s2},
            {R.layout.widget_strip_s0_n, R.layout.widget_strip_s1_n, R.layout.widget_strip_s2},
            {R.layout.widget_strip_s0_a, R.layout.widget_strip_s1_a, R.layout.widget_strip_s2},
    };
    private static final int[][] SQUARE_LAYOUTS = {
            {R.layout.widget_square_s0, R.layout.widget_square_s1, R.layout.widget_square_s2},
            {R.layout.widget_square_s0_n, R.layout.widget_square_s1_n, R.layout.widget_square_s2},
            {R.layout.widget_square_s0_a, R.layout.widget_square_s1_a, R.layout.widget_square_s2},
    };

    /** Layout for a widget in the chosen font style and the chosen pairing's Arabic face. */
    static int layoutFor(Class<?> provider, int style, int face) {
        int s = Math.max(0, Math.min(2, style));
        int f = Math.max(0, Math.min(2, face));
        if (provider == WidgetMonth.class || provider == WidgetMonthGreg.class) {
            return MONTH_LAYOUTS[f][s];
        }
        if (provider == WidgetStrip.class || provider == WidgetStripGreg.class) {
            return STRIP_LAYOUTS[f][s];
        }
        return SQUARE_LAYOUTS[f][s];
    }

    static void refresh(Context context) {
        Numerals.setArabicIndic(Settings.arabicIndic(context));
        try {
            IconSwitcher.sync(context);
        } catch (Throwable ignored) { }
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        Class<?>[] providers = {WidgetSquare.class, WidgetSquareGreg.class, WidgetStrip.class,
                WidgetStripGreg.class, WidgetMonth.class, WidgetMonthGreg.class};
        for (Class<?> provider : providers) {
            try {
                int[] ids = manager.getAppWidgetIds(new ComponentName(context, provider));
                for (int id : ids) {
                    manager.updateAppWidget(id, build(context, provider, id));
                }
            } catch (Throwable ignored) { }
        }
        try {
            scheduleNext(context);
        } catch (Throwable ignored) { }
    }

    /**
     * The weekday-header size for this widget: 10sp whenever the cell can hold the widest
     * header letter, shrinking (to no less than 7sp) when the widget is narrower than that.
     * Measured from the same face the layout uses, so the letters never clip or widen the grid.
     */
    private static float headerSize(Context context, int widgetId, boolean ar, int first) {
        final float MAX = 10f, MIN = 7f;
        if (widgetId <= 0) return MAX;
        try {
            android.os.Bundle o = android.appwidget.AppWidgetManager.getInstance(context)
                    .getAppWidgetOptions(widgetId);
            if (o == null) return MAX;
            int wdp = o.getInt(android.appwidget.AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0);
            if (wdp <= 0) {
                wdp = o.getInt(android.appwidget.AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 0);
            }
            if (wdp <= 0) return MAX;
            // 7dp padding either side, seven equal columns
            float cellDp = (wdp - 14f) / 7f;
            if (cellDp <= 0f) return MIN;
            android.text.TextPaint paint = new android.text.TextPaint();
            android.graphics.Typeface face = Fonts.arabic(context,
                    Fonts.face(Settings.fontPair(context)), false);
            paint.setTypeface(android.graphics.Typeface.create(face,
                    android.graphics.Typeface.BOLD));
            paint.setSubpixelText(true);
            float scaled = context.getResources().getDisplayMetrics().scaledDensity;
            float density = context.getResources().getDisplayMetrics().density;
            paint.setTextSize(MAX * scaled);
            float widestDp = 0f;
            for (int i = 0; i < 7; i++) {
                String letter = HijriCal.weekdayInitial(Week.weekdayAt(first, i), ar);
                if (letter == null) continue;
                widestDp = Math.max(widestDp, paint.measureText(letter) / density);
            }
            if (widestDp <= cellDp || widestDp <= 0f) return MAX;
            float size = MAX * (cellDp / widestDp);
            size = Math.max(MIN, Math.min(MAX, Math.round(size * 2f) / 2f));
            return size;
        } catch (Throwable ignored) {
            return MAX;
        }
    }

    /** Sizes of the fixed-size today circle; each has its own centred bitmap drawable. */
    private static final int[] TODAY_SIZES = {13, 16, 18, 21, 24, 28, 32};
    private static final int[] TODAY_DRAWABLES = {
            R.drawable.widget_today_round_13, R.drawable.widget_today_round_16,
            R.drawable.widget_today_round_18, R.drawable.widget_today_round_21,
            R.drawable.widget_today_round_24, R.drawable.widget_today_round_28,
            R.drawable.widget_today_round_32
    };
    /** Middle of the ladder, used when the launcher has not told us the widget's size. */
    private static final int TODAY_DEFAULT = R.drawable.widget_today_round_18;

    /**
     * The today circle for this widget: the largest fixed size that still fits the cell it sits
     * in, so the marker stays a circle at every widget size and every row height. Each size is a
     * bitmap drawn at its own size and centred in the cell, which works on every Android version
     * the app supports, Android 5 included.
     */
    private static int todayMarker(Context context, int widgetId, int rows) {
        if (widgetId <= 0) return TODAY_DEFAULT;
        try {
            android.os.Bundle o = android.appwidget.AppWidgetManager.getInstance(context)
                    .getAppWidgetOptions(widgetId);
            if (o == null) return TODAY_DEFAULT;
            int wdp = o.getInt(android.appwidget.AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0);
            int hdp = o.getInt(android.appwidget.AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0);
            if (wdp <= 0) return TODAY_DEFAULT;
            // 7dp padding either side, seven columns; the header and title take about 54dp
            float cellW = (wdp - 14f) / 7f;
            float cellH = hdp > 0 ? (hdp - 54f) / Math.max(1, rows) : cellW;
            float fits = Math.min(cellW, cellH);
            int best = 0;
            for (int i = 0; i < TODAY_SIZES.length; i++) {
                if (TODAY_SIZES[i] <= fits + 0.5f) best = i;
            }
            return TODAY_DRAWABLES[best];
        } catch (Throwable ignored) {
            return TODAY_DEFAULT;
        }
    }

    /** Never let a bad widget take the launcher down: fall back to a plain label. */
    static RemoteViews build(Context context, Class<?> provider, int widgetId) {
        try {
            return buildWidget(context, provider, widgetId);
        } catch (Throwable error) {
            RemoteViews fallback = new RemoteViews(context.getPackageName(), R.layout.widget_strip_s0);
            fallback.setTextViewText(R.id.w_line, "SH-Calendar");
            return fallback;
        }
    }

    static RemoteViews buildWidget(Context context, Class<?> provider, int widgetId) {
        boolean ar = Settings.isArabic(context);
        int adjust = Settings.adjust(context);
        int layout = layoutFor(provider, Settings.style(context),
                Fonts.face(Settings.fontPair(context)));
        int today = Settings.todayReal();
        int[] h = HijriCal.fromDayNumber(today + adjust);

        Intent open = new Intent(context, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent tap = PendingIntent.getActivity(context, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        if (h == null) {
            RemoteViews empty = new RemoteViews(context.getPackageName(), layout);
            empty.setTextViewText(R.id.w_line, "SH-Calendar");
            empty.setOnClickPendingIntent(R.id.w_root, tap);
            return empty;
        }

        String weekday = HijriCal.weekdayName(today, ar);
        // the isolated heh, not heh+tatweel: Plex draws the tatweel as a long tail that runs
        // into the year at widget size, and the two never read as one clean mark
        String yearSuffix = ar ? " ه" : " AH";
        int[] greg = HijriCal.dayNumberToGreg(today);

        if (provider == WidgetMonth.class || provider == WidgetMonthGreg.class) {
            RemoteViews month = new RemoteViews(context.getPackageName(), layout);
            boolean gregorian = provider == WidgetMonthGreg.class;
            int monthStartReal;
            int length;
            String title;
            if (!gregorian) {
                monthStartReal = HijriCal.toDayNumber(h[0], h[1], 1) - adjust;
                length = HijriCal.monthLength(h[0], h[1]);
                title = HijriCal.hijriMonthName(h[1], ar, true) + " " + h[0] + yearSuffix;
            } else {
                int[] g = HijriCal.dayNumberToGreg(today);
                monthStartReal = HijriCal.gregToDayNumber(g[0], g[1], 1);
                length = HijriCal.gregMonthLength(g[0], g[1]);
                // Apple's month widget prints the month in capitals; Arabic has no capitals, so it
                // simply stays as written
                title = HijriCal.gregMonthName(g[1], ar) + " " + g[0];
                if (!ar) title = title.toUpperCase();
            }
            int first = Settings.firstDay(context);
            int offset = Week.offset(HijriCal.weekday(monthStartReal), first);
            boolean dark = WidgetTheme.isDark(context);
            int titleColor = dark ? Palette.MONTH_RED_DARK : Palette.MONTH_RED_LIGHT;
            // the weekday letters are set in the same ink as the day numbers, so the header
            // reads as strongly as the grid instead of fading behind it
            int headerColor = dark ? W_INK_D : W_INK_L;
            int cellColor = dark ? W_INK_D : W_INK_L;
            month.setInt(R.id.w_root, "setBackgroundResource", backgroundFor(context));
            month.setTextViewText(R.id.w_title, Numerals.apply(title));
            month.setTextColor(R.id.w_title, titleColor);
            // the month name sits at the leading edge of the card, as it does on the phone.
            // TextView.setGravity only became callable from RemoteViews in Android 12: on an
            // older launcher the action throws and the whole widget shows "Problem loading
            // widget", so there the title keeps the centered gravity of the layout.
            if (android.os.Build.VERSION.SDK_INT >= 31) {
                month.setInt(R.id.w_title, "setGravity",
                        (ar ? Gravity.RIGHT : Gravity.LEFT) | Gravity.CENTER_VERTICAL);
            }
            // The labels come from his language setting, never from the phone: the widget has to
            // read like the rest of the app. The launcher lays the row out in the phone's own
            // direction, so when the two disagree the columns are flipped here.
            // the host is the launcher, which lays the row out in the phone's own direction, not
            // the app's: the app's own config says RTL whenever the app is in Arabic, which would
            // make the comparison always agree and leave the grid running the wrong way round on
            // a phone set to another language
            boolean hostRightToLeft = android.content.res.Resources.getSystem()
                    .getConfiguration().getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
            boolean mirrored = hostRightToLeft != ar;
            // At the 110dp minimum a cell is about 13.7dp wide and an Arabic two-letter
            // header does not fit at 10sp, so the letters shrink to fit the cell they own.
            float headerSp = headerSize(context, widgetId, ar, first);
            for (int i = 0; i < HEADER_IDS.length; i++) {
                // one letter per column, the way Apple's month widget does it
                int slot = Week.visualColumn(i, mirrored);
                month.setTextViewText(HEADER_IDS[slot],
                        HijriCal.weekdayInitial(Week.weekdayAt(first, i), ar));
                month.setTextColor(HEADER_IDS[slot], headerColor);
                month.setTextViewTextSize(HEADER_IDS[slot],
                        android.util.TypedValue.COMPLEX_UNIT_SP, headerSp);
            }
            int rowsNeeded = (offset + length + 6) / 7;
            for (int r = 0; r < ROW_IDS.length; r++) {
                month.setViewVisibility(ROW_IDS[r], r < rowsNeeded ? View.VISIBLE : View.GONE);
            }
            for (int id : CELL_IDS) {
                month.setTextViewText(id, "");
                month.setInt(id, "setBackgroundResource", 0);
            }
            for (int index = 0; index < length; index++) {
                int cell = index + offset;
                int row = cell / 7;
                int column = Week.visualColumn(cell % 7, mirrored);
                int id = CELL_IDS[row * 7 + column];
                int dayNumber = monthStartReal + index;
                int shown = gregorian ? HijriCal.dayNumberToGreg(dayNumber)[2] : index + 1;
                month.setTextViewText(id, Numerals.apply(String.valueOf(shown)));
                if (dayNumber == today) {
                    // today is a filled red circle with white in it, as on the phone. The circle
                    // is a fixed square, so a tall row cannot stretch it into an oval.
                    month.setTextColor(id, Palette.ON_TODAY_RED);
                    month.setInt(id, "setBackgroundResource",
                            todayMarker(context, widgetId, rowsNeeded));
                } else {
                    month.setTextColor(id, cellColor);
                    month.setInt(id, "setBackgroundResource", 0);
                }
            }
            month.setOnClickPendingIntent(R.id.w_root, tap);
            return month;
        }

        boolean dark = WidgetTheme.isDark(context);
        int background = backgroundFor(context);

        if (provider == WidgetStrip.class || provider == WidgetStripGreg.class) {
            RemoteViews strip = new RemoteViews(context.getPackageName(), layout);
            strip.setInt(R.id.w_root, "setBackgroundResource", background);
            strip.setTextViewText(R.id.w_line, weekday + Phrases.mid(ar)
                    + (provider == WidgetStripGreg.class
                            ? HijriCal.formatGreg(greg, ar) : HijriCal.formatHijri(h, ar)));
            strip.setTextColor(R.id.w_line, dark ? W_INK_D : W_INK_L);
            strip.setOnClickPendingIntent(R.id.w_root, tap);
            return strip;
        }

        RemoteViews square = new RemoteViews(context.getPackageName(), layout);
        square.setInt(R.id.w_root, "setBackgroundResource", background);
        square.setTextViewText(R.id.w_week, weekday);
        square.setTextColor(R.id.w_week, dark ? W_INK3_D : W_INK3_L);
        boolean gregorian = provider == WidgetSquareGreg.class;
        square.setTextViewText(R.id.w_day, Numerals.apply(String.valueOf(gregorian ? greg[2] : h[2])));
        square.setTextColor(R.id.w_day, dark ? W_INK_D : W_INK_L);
        square.setTextViewText(R.id.w_month, Numerals.apply(gregorian
                ? HijriCal.gregMonthName(greg[1], ar) + " " + greg[0]
                : HijriCal.hijriMonthName(h[1], ar) + " " + h[0] + yearSuffix));
        square.setTextColor(R.id.w_month, dark ? W_INK2_D : W_INK2_L);
        square.setOnClickPendingIntent(R.id.w_root, tap);
        return square;
    }

    /** One inexact alarm just after midnight, re-armed on every refresh. No permission needed. */
    static void scheduleNext(Context context) {
        AlarmManager alarms = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarms == null) return;
        Calendar next = Calendar.getInstance();
        next.add(Calendar.DAY_OF_YEAR, 1);
        next.set(Calendar.HOUR_OF_DAY, 0);
        next.set(Calendar.MINUTE, 0);
        next.set(Calendar.SECOND, 5);
        next.set(Calendar.MILLISECOND, 0);
        Intent intent = new Intent(context, WidgetSquare.class);
        intent.setAction(ACTION_REFRESH);
        PendingIntent pending = PendingIntent.getBroadcast(context, 1, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        boolean canBeExact = Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms();
        if (Build.VERSION.SDK_INT >= 23 && canBeExact) {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.getTimeInMillis(), pending);
        } else {
            alarms.set(AlarmManager.RTC_WAKEUP, next.getTimeInMillis(), pending);
        }
    }
}
