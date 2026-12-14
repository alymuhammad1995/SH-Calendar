package com.aly.hijricalendar;

import android.content.Context;
import android.graphics.Typeface;
import android.os.Build;

/**
 * The app's own typeface, bundled rather than downloaded.
 *
 * Apple's calendar is set in SF Pro, which cannot be shipped in an Android app, so the closest open
 * equivalents stand in: Inter for Latin, and IBM Plex Sans Arabic for Arabic, which is the closest
 * open match to SF Arabic and carries Latin too, so an Arabic screen with an English name in it
 * keeps one voice. Both are under the SIL Open Font License, and both texts travel in the app.
 *
 * The font he can choose in settings still decides the shape: light, regular, or the phone's serif.
 * Everything else about a line - his weight setting, a bold heading - is resolved here, so a screen
 * never has to know which file a weight lives in.
 */
public final class Fonts {

    private static Typeface interRegular, interMedium, interBold, interLight;
    private static Typeface plexRegular, plexMedium, plexBold;

    private Fonts() {}

    /** True when the bundled fonts can be read at all, which Android 8 and later always can. */
    private static boolean available() {
        return Build.VERSION.SDK_INT >= 26;
    }

    private static Typeface load(Context context, int id) {
        try {
            return context.getResources().getFont(id);
        } catch (Throwable error) {
            return null;
        }
    }

    private static Typeface inter(Context context, int which) {
        if (which == 1) {
            if (interMedium == null) interMedium = load(context, R.font.inter_medium);
            return interMedium;
        }
        if (which == 2) {
            if (interBold == null) interBold = load(context, R.font.inter_bold);
            return interBold;
        }
        if (which == 3) {
            if (interLight == null) interLight = load(context, R.font.inter_light);
            return interLight;
        }
        if (interRegular == null) interRegular = load(context, R.font.inter_regular);
        return interRegular;
    }

    private static Typeface plex(Context context, int which) {
        if (which == 1) {
            if (plexMedium == null) plexMedium = load(context, R.font.plex_ar_medium);
            return plexMedium;
        }
        if (which == 2) {
            if (plexBold == null) plexBold = load(context, R.font.plex_ar_bold);
            return plexBold;
        }
        if (plexRegular == null) plexRegular = load(context, R.font.plex_ar_regular);
        return plexRegular;
    }

    /**
     * The typeface for a line: his font style first (serif stays the phone's own), then the bold
     * flag and his weight setting, then the language, which picks the family.
     */
    public static Typeface of(Context context, boolean bold, int weight, int style) {
        boolean heavy = bold || weight == 2;
        if (style == 2) {
            return Typeface.create(Typeface.SERIF, heavy ? Typeface.BOLD : Typeface.NORMAL);
        }
        if (!available()) {
            Typeface base = style == 1 ? Typeface.create("sans-serif-light", Typeface.NORMAL)
                    : Typeface.SANS_SERIF;
            if (weight == 1) base = Typeface.create("sans-serif-medium", Typeface.NORMAL);
            return Typeface.create(base, heavy ? Typeface.BOLD : Typeface.NORMAL);
        }
        int which = heavy ? 2 : (weight == 1 ? 1 : (style == 1 ? 3 : 0));
        Typeface picked = Settings.isArabic(context)
                ? plex(context, which)
                // Arabic has no light weight bundled, so a light choice reads as regular there
                : inter(context, which);
        if (picked == null) return Typeface.DEFAULT;
        return picked;
    }
}
