package com.aly.hijricalendar;

import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Handler;
import android.os.Looper;

/**
 * Keeps the launcher icon on the alias that matches today's Hijri day, in the numeral style he
 * chose: Day07 for 123, Day07A for ١٢٣. Only one alias is ever enabled.
 *
 * The app is launched through one of those aliases, so disabling the alias a running task came
 * from makes the system finish that task: the app drops to the launcher with no error and no
 * relaunch. The alias is therefore only ever changed while none of our screens is started. A
 * change asked for from inside the app is recorded and applied once he has left it, or at the
 * next day-change tick, whichever comes first.
 */
public final class IconSwitcher {

    private static final String PREFS = "hijri_settings";
    private static final String KEY_LAST = "last_icon_alias";
    private static final String KEY_WANTED = "wanted_icon_alias";

    /** How many of our screens are started. The launcher alias is never touched while this is not zero. */
    private static int started;
    private static final Handler UI = new Handler(Looper.getMainLooper());

    private IconSwitcher() {}

    /** A screen came to the front. */
    public static void screenStarted() {
        started++;
    }

    /** A screen went away. When the last one has, a waiting icon change is applied. */
    public static void screenStopped(Context context) {
        if (started > 0) started--;
        final Context app = context.getApplicationContext() == null
                ? context : context.getApplicationContext();
        // the switch waits until the screen is really gone, not merely stopping behind another one
        UI.postDelayed(new Runnable() {
            public void run() {
                if (started == 0) apply(app);
            }
        }, 1200);
    }

    /** Records the alias the icon should be on, without touching any component yet. */
    public static void request(Context context) {
        String target = wanted(context);
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String last = prefs.getString(KEY_LAST, "");
        if (target.equals(last) && enabled(context.getPackageManager(), context, target)) {
            prefs.edit().remove(KEY_WANTED).apply();
            return;
        }
        prefs.edit().putString(KEY_WANTED, target).apply();
    }

    /** Records the change, and applies it now only when nothing of ours is on screen. */
    public static void sync(Context context) {
        request(context);
        if (started == 0) apply(context);
    }

    /** The alias today's icon belongs on: the day, and the digits his numeral setting asks for. */
    private static String wanted(Context context) {
        int[] h = HijriCal.fromDayNumber(Settings.todayReal() + Settings.adjust(context));
        int day = h == null ? 1 : h[2];
        if (day < 1) day = 1;
        if (day > 30) day = 30;
        // The digits on the icon follow the numeral setting, never the language: Western numerals
        // mean a Western day number whatever language the app is in. Following the language here
        // made a language change rewrite the launcher component and end the running task.
        return name(day, Settings.arabicIndic(context));
    }

    /** Performs a recorded change. Only ever called with none of our screens started. */
    private static void apply(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String target = prefs.getString(KEY_WANTED, "");
        if (target.length() == 0) return;
        PackageManager pm = context.getPackageManager();
        String last = prefs.getString(KEY_LAST, "");
        if (target.equals(last) && enabled(pm, context, target)) {
            prefs.edit().remove(KEY_WANTED).apply();
            return;
        }
        try {
            enable(pm, context, target, true);
            if (last.length() > 0 && !last.equals(target)) enable(pm, context, last, false);
            // the day-one aliases double as the fallback, so only the matching one stays on
            for (String fallback : new String[]{"Day01", "Day01A"}) {
                if (!fallback.equals(target)) enable(pm, context, fallback, false);
            }
            prefs.edit().putString(KEY_LAST, target).remove(KEY_WANTED).apply();
        } catch (Exception error) {
            try {
                enable(pm, context, "Day01", true);
            } catch (Exception ignored) {
                // nothing else to do; the app stays reachable from Settings > Apps
            }
        }
    }

    private static boolean enabled(PackageManager pm, Context context, String alias) {
        try {
            return pm.getComponentEnabledSetting(new ComponentName(context.getPackageName(),
                            "com.aly.hijricalendar." + alias))
                    != PackageManager.COMPONENT_ENABLED_STATE_DISABLED;
        } catch (Throwable error) {
            return false;
        }
    }

    private static String name(int day, boolean indic) {
        return String.format("Day%02d", day) + (indic ? "A" : "");
    }

    private static void enable(PackageManager pm, Context context, String alias, boolean on)
            throws Exception {
        pm.setComponentEnabledSetting(new ComponentName(context.getPackageName(),
                        "com.aly.hijricalendar." + alias),
                on ? PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                        : PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP);
    }
}
