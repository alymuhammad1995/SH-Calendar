package com.aly.hijricalendar;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationManager;

/**
 * Reads the phone's coarse location so the app can name the user's country.
 * All the geography lives in CountryTable; nothing here needs the network.
 */
public final class LocationHelper {

    private LocationHelper() {}

    public static boolean hasPermission(Context context) {
        try {
            return context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)
                    == PackageManager.PERMISSION_GRANTED;
        } catch (Throwable error) {
            return false;
        }
    }

    /** Best last known fix, or null when the phone has nothing cached. */
    public static Location lastKnown(Context context) {
        try {
            LocationManager manager = (LocationManager) context.getSystemService(Context.LOCATION_SERVICE);
            if (manager == null) return null;
            Location best = null;
            String[] providers = {LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER,
                    LocationManager.PASSIVE_PROVIDER};
            for (String provider : providers) {
                Location location = null;
                try {
                    location = manager.getLastKnownLocation(provider);
                } catch (Throwable ignored) {
                    // provider missing or disabled
                }
                if (location == null) continue;
                if (best == null || location.getTime() > best.getTime()) best = location;
            }
            return best;
        } catch (Throwable error) {
            return null;
        }
    }

    public static String countryCode(double latitude, double longitude) {
        return CountryTable.codeFor(latitude, longitude);
    }

    public static String countryName(String code, boolean arabic) {
        return CountryTable.name(code, arabic);
    }
}
