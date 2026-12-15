package com.aly.hijricalendar;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.PowerManager;

/**
 * Whether the phone is allowed to close the app in the background.
 *
 * A reminder here is a local alarm, not a message from a server, so nothing wakes the app back up
 * if the system has closed it. Android's battery optimisation is allowed to do exactly that, and
 * several manufacturers go further and close apps the moment the screen goes off. Asking for the
 * exemption is the difference between a reminder that arrives and one that does not.
 */
public final class Battery {

    private Battery() {}

    /** True when the app is exempt from battery optimisation, or the phone is too old to have it. */
    public static boolean exempt(Context context) {
        if (Build.VERSION.SDK_INT < 23) return true;
        try {
            PowerManager power = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
            return power != null && power.isIgnoringBatteryOptimizations(context.getPackageName());
        } catch (Throwable error) {
            Diag.record(context, "asking about battery optimisation", error);
            return false;
        }
    }

    /** The system's own ask, pointed at this app. */
    public static Intent request(Context context) {
        Intent ask = new Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS);
        ask.setData(Uri.parse("package:" + context.getPackageName()));
        return ask;
    }

    /** The list of apps, for a phone that will not show the direct ask. */
    public static Intent list() {
        return new Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS);
    }
}
