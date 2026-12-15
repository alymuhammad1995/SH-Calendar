package com.aly.hijricalendar;

import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Handler;
import android.os.Looper;

/**
 * Keeps the launcher icon on the alias that matches today's date: the short day name and the
 * Gregorian day of the month, the way the iPhone's calendar icon reads. An alias exists for every
 * pair of the seven day names and the thirty-one days, because an icon cannot be redrawn at
 * runtime: the launcher reads the enabled alias, so the pair has to exist ahead of time. Only one
 * alias is ever enabled.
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

    /**
     * The alias today's icon belongs on: the Gregorian day of the month, and the day name it falls
     * on. The Hijri date is deliberately not on the icon, and neither is the numeral setting: the
     * pair is the whole of what the icon says, and a second numeral style would double the aliases
     * for a difference the launcher draws a few millimetres wide.
     */
    private static String wanted(Context context) {
        int today = Settings.todayReal();
        int[] g = HijriCal.dayNumberToGreg(today);
        if (g == null) return name(0, 1);
        return name(HijriCal.weekday(today), g[2]);
    }

    /**
     * The alias the launcher is showing right now: the app's icon on his home screen.
     *
     * The icon is not one drawable but 217 date cards, and the launcher reads whichever alias is
     * enabled. The screen that wants to show the app's icon has to ask for that same alias, or it
     * shows a picture the launcher never draws.
     */
    public static String shownAlias(Context context) {
        PackageManager pm = context.getPackageManager();
        String last = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString(KEY_LAST, "");
        if (last != null && last.length() > 0 && explicitlyEnabled(pm, context, last)) return last;
        for (String alias : ALL) {
            if (explicitlyEnabled(pm, context, alias)) return alias;
        }
        if (last != null && last.length() > 0) return last;
        return wanted(context);
    }

    private static boolean explicitlyEnabled(PackageManager pm, Context context, String alias) {
        try {
            return pm.getComponentEnabledSetting(new ComponentName(context.getPackageName(),
                    "com.aly.hijricalendar." + alias))
                    == PackageManager.COMPONENT_ENABLED_STATE_ENABLED;
        } catch (Throwable error) {
            return false;
        }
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
            // Every alias but this one goes off. Two enabled launcher aliases are two icons on his
            // home screen, and one of them would be showing yesterday.
            for (String other : ALL) {
                if (!other.equals(target) && enabled(pm, context, other)) enable(pm, context, other, false);
            }
            prefs.edit().putString(KEY_LAST, target).remove(KEY_WANTED).apply();
        } catch (Exception error) {
            try {
                enable(pm, context, "Ic0_01", true);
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

    /** The alias for a weekday and a day of the month: Ic0_01 is Sunday the first. */
    private static String name(int weekday, int day) {
        int d = Math.max(0, Math.min(6, weekday));
        int n = Math.max(1, Math.min(31, day));
        return "Ic" + d + "_" + (n < 10 ? "0" + n : String.valueOf(n));
    }

    /** Every alias the package declares, so a switch can leave exactly one of them on. */
    private static final String[] ALL = buildAll();

    private static String[] buildAll() {
        String[] names = new String[7 * 31];
        int i = 0;
        for (int d = 0; d < 7; d++) {
            for (int n = 1; n <= 31; n++) names[i++] = name(d, n);
        }
        return names;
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
