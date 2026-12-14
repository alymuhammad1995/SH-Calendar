package com.aly.hijricalendar;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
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

    /** Layout for a widget in the chosen font style. */
    static int layoutFor(Class<?> provider, int style) {
        int s = Math.max(0, Math.min(2, style));
        if (provider == WidgetMonth.class || provider == WidgetMonthGreg.class) {
            return s == 1 ? R.layout.widget_month_s1 : s == 2 ? R.layout.widget_month_s2 : R.layout.widget_month_s0;
        }
        if (provider == WidgetOccasion.class) {
            return s == 1 ? R.layout.widget_occasion_s1 : s == 2 ? R.layout.widget_occasion_s2 : R.layout.widget_occasion_s0;
        }
        if (provider == WidgetStrip.class) {
            return s == 1 ? R.layout.widget_strip_s1 : s == 2 ? R.layout.widget_strip_s2 : R.layout.widget_strip_s0;
        }
        return s == 1 ? R.layout.widget_square_s1 : s == 2 ? R.layout.widget_square_s2 : R.layout.widget_square_s0;
    }

    static void refresh(Context context) {
        Numerals.setArabicIndic(Settings.arabicIndic(context));
        try {
            IconSwitcher.sync(context);
        } catch (Throwable ignored) { }
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        Class<?>[] providers = {WidgetSquare.class, WidgetOccasion.class, WidgetMonth.class,
                WidgetMonthGreg.class, WidgetStrip.class};
        for (Class<?> provider : providers) {
            try {
                int[] ids = manager.getAppWidgetIds(new ComponentName(context, provider));
                for (int id : ids) {
                    manager.updateAppWidget(id, build(context, provider));
                }
            } catch (Throwable ignored) { }
        }
        try {
            scheduleNext(context);
        } catch (Throwable ignored) { }
    }

    /** Never let a bad widget take the launcher down: fall back to a plain label. */
    static RemoteViews build(Context context, Class<?> provider) {
        try {
            return buildWidget(context, provider);
        } catch (Throwable error) {
            RemoteViews fallback = new RemoteViews(context.getPackageName(), R.layout.widget_strip_s0);
            fallback.setTextViewText(R.id.w_line, "التقويم الهجري");
            return fallback;
        }
    }

    static RemoteViews buildWidget(Context context, Class<?> provider) {
        boolean ar = Settings.isArabic(context);
        int adjust = Settings.adjust(context);
        int layout = layoutFor(provider, Settings.style(context));
        int today = Settings.todayReal();
        int[] h = HijriCal.fromDayNumber(today + adjust);

        Intent open = new Intent(context, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent tap = PendingIntent.getActivity(context, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        if (h == null) {
            RemoteViews empty = new RemoteViews(context.getPackageName(), layout);
            empty.setTextViewText(R.id.w_line, ar ? "التقويم الهجري" : "Hijri Calendar");
            empty.setOnClickPendingIntent(R.id.w_root, tap);
            return empty;
        }

        String weekday = HijriCal.weekdayName(today, ar);
        String yearSuffix = ar ? " هـ" : " AH";

        if (provider == WidgetMonth.class || provider == WidgetMonthGreg.class) {
            RemoteViews month = new RemoteViews(context.getPackageName(), layout);
            int monthStartReal;
            int length;
            String title;
            if (provider == WidgetMonth.class) {
                monthStartReal = HijriCal.toDayNumber(h[0], h[1], 1) - adjust;
                length = HijriCal.monthLength(h[0], h[1]);
                title = HijriCal.hijriMonthName(h[1], ar, true) + " " + h[0] + yearSuffix;
            } else {
                int[] g = HijriCal.dayNumberToGreg(today);
                monthStartReal = HijriCal.gregToDayNumber(g[0], g[1], 1);
                int nextYear = g[1] == 12 ? g[0] + 1 : g[0];
                int nextMonth = g[1] == 12 ? 1 : g[1] + 1;
                length = HijriCal.gregToDayNumber(nextYear, nextMonth, 1) - monthStartReal;
                title = HijriCal.gregMonthName(g[1], ar) + " " + g[0];
            }
            int offset = HijriCal.weekday(monthStartReal);
            boolean dark = WidgetTheme.isDark(context);
            int titleColor = dark ? W_INK_D : W_INK_L;
            int headerColor = dark ? W_INK3_D : W_INK3_L;
            int cellColor = dark ? W_INK_D : W_INK_L;
            month.setInt(R.id.w_root, "setBackgroundResource",
                    dark ? R.drawable.widget_bg_dark : R.drawable.widget_bg);
            month.setTextViewText(R.id.w_title, Numerals.apply(title));
            month.setTextColor(R.id.w_title, titleColor);
            for (int i = 0; i < HEADER_IDS.length; i++) {
                // two letters, because the month widget is two cells wide by default and a
                // sixteen-dp column cannot hold a full weekday name
                month.setTextViewText(HEADER_IDS[i], HijriCal.weekdayNarrow(i, ar));
                month.setTextColor(HEADER_IDS[i], headerColor);
            }
            int rowsNeeded = (offset + length + 6) / 7;
            for (int r = 0; r < ROW_IDS.length; r++) {
                month.setViewVisibility(ROW_IDS[r], r < rowsNeeded ? View.VISIBLE : View.GONE);
            }
            for (int i = 0; i < CELL_IDS.length; i++) {
                int id = CELL_IDS[i];
                int index = i - offset;
                if (index < 0 || index >= length) {
                    month.setTextViewText(id, "");
                    month.setInt(id, "setBackgroundResource", 0);
                    continue;
                }
                int dayNumber = monthStartReal + index;
                int shown = provider == WidgetMonth.class ? index + 1 : HijriCal.dayNumberToGreg(dayNumber)[2];
                month.setTextViewText(id, Numerals.apply(String.valueOf(shown)));
                if (dayNumber == today) {
                    month.setTextColor(id, dark ? W_ON_TEAL_D : W_ON_TEAL_L);
                    month.setInt(id, "setBackgroundResource",
                            dark ? R.drawable.widget_today_dark : R.drawable.widget_today);
                } else {
                    month.setTextColor(id, cellColor);
                    month.setInt(id, "setBackgroundResource", 0);
                }
            }
            month.setOnClickPendingIntent(R.id.w_root, tap);
            return month;
        }

        boolean dark = WidgetTheme.isDark(context);
        int background = dark ? R.drawable.widget_bg_dark : R.drawable.widget_bg;

        if (provider == WidgetStrip.class) {
            RemoteViews strip = new RemoteViews(context.getPackageName(), layout);
            strip.setInt(R.id.w_root, "setBackgroundResource", background);
            strip.setTextViewText(R.id.w_line, weekday + Phrases.mid(ar) + HijriCal.formatHijri(h, ar));
            strip.setTextColor(R.id.w_line, dark ? W_INK_D : W_INK_L);
            strip.setOnClickPendingIntent(R.id.w_root, tap);
            return strip;
        }

        if (provider == WidgetOccasion.class) {
            RemoteViews occasion = new RemoteViews(context.getPackageName(), layout);
            occasion.setInt(R.id.w_root, "setBackgroundResource", background);
            occasion.setTextViewText(R.id.w_week, weekday);
            occasion.setTextColor(R.id.w_week, dark ? W_INK3_D : W_INK3_L);
            occasion.setTextViewText(R.id.w_date, HijriCal.formatHijri(h, ar));
            occasion.setTextColor(R.id.w_date, dark ? W_INK_D : W_INK_L);
            occasion.setTextViewText(R.id.w_occasion, Numerals.apply(Occasions.nextLine(today, adjust, ar, Settings.country(context))));
            occasion.setTextColor(R.id.w_occasion, dark ? W_TEAL_D : W_TEAL_L);
            occasion.setInt(R.id.w_occasion, "setBackgroundResource",
                    dark ? R.drawable.widget_pill_dark : R.drawable.widget_pill);
            occasion.setOnClickPendingIntent(R.id.w_root, tap);
            return occasion;
        }

        RemoteViews square = new RemoteViews(context.getPackageName(), layout);
        square.setInt(R.id.w_root, "setBackgroundResource", background);
        square.setTextViewText(R.id.w_week, weekday);
        square.setTextColor(R.id.w_week, dark ? W_INK3_D : W_INK3_L);
        square.setTextViewText(R.id.w_day, Numerals.apply(String.valueOf(h[2])));
        square.setTextColor(R.id.w_day, dark ? W_INK_D : W_INK_L);
        square.setTextViewText(R.id.w_month, Numerals.apply(HijriCal.hijriMonthName(h[1], ar) + " " + h[0] + yearSuffix));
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
