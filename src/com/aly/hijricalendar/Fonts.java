package com.aly.hijricalendar;

import android.content.Context;
import android.graphics.Typeface;
import android.os.Build;

/**
 * The app's own typefaces, bundled rather than downloaded.
 *
 * Apple's calendar is set in SF Pro and SF Arabic, and neither can be shipped in an Android app,
 * so open equivalents stand in. There are four pairings, and he picks one in settings:
 *
 *   0  Inter + IBM Plex Sans Arabic   the narrow, technical Arabic
 *   1  Inter + Noto Sans Arabic       the closest to SF Arabic, and the default
 *   2  Inter + Almarai                the more geometric Arabic
 *   3  Public Sans + Almarai          a Latin face that leaves Inter behind
 *
 * Every family is under the SIL Open Font License, and every licence text travels in the app.
 * Two of the Arabic families ship without a medium weight, so there the regular stands in; a
 * pairing never quietly falls back to the phone's own face.
 *
 * His font style setting still decides the shape - light, regular, or the phone's serif - and his
 * weight setting still decides the heft. Everything else about a line is resolved here, so a
 * screen never has to know which file a weight lives in.
 */
public final class Fonts {

    public static final int PAIRS = 4;
    public static final int PAIR_PLEX = 0, PAIR_NOTO = 1, PAIR_ALMARAI = 2, PAIR_PUBLIC = 3;

    /** The bundled Arabic families, in the order the widget layouts index them. */
    public static final int FACE_PLEX = 0, FACE_NOTO = 1, FACE_ALMARAI = 2;

    private static Typeface interRegular, interMedium, interBold, interLight;
    private static Typeface plexRegular, plexMedium, plexBold;
    private static Typeface notoRegular, notoBold;
    private static Typeface almaraiRegular, almaraiBold;
    private static Typeface publicRegular, publicBold;

    private Fonts() {}

    public static int clampPair(int pair) {
        return Math.max(0, Math.min(PAIRS - 1, pair));
    }

    /** Which bundled Arabic family a pairing draws its Arabic in. */
    public static int face(int pair) {
        switch (clampPair(pair)) {
            case PAIR_PLEX: return FACE_PLEX;
            case PAIR_ALMARAI:
            case PAIR_PUBLIC: return FACE_ALMARAI;
            default: return FACE_NOTO;
        }
    }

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

    // which: 0 regular, 1 medium, 2 bold, 3 light.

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

    /** Noto Sans Arabic ships regular and bold only, so medium and light read as regular. */
    private static Typeface noto(Context context, int which) {
        if (which == 2) {
            if (notoBold == null) notoBold = load(context, R.font.noto_ar_bold);
            return notoBold;
        }
        if (notoRegular == null) notoRegular = load(context, R.font.noto_ar_regular);
        return notoRegular;
    }

    /** Almarai ships regular and bold only, so medium and light read as regular. */
    private static Typeface almarai(Context context, int which) {
        if (which == 2) {
            if (almaraiBold == null) almaraiBold = load(context, R.font.almarai_bold);
            return almaraiBold;
        }
        if (almaraiRegular == null) almaraiRegular = load(context, R.font.almarai_regular);
        return almaraiRegular;
    }

    /** Public Sans is bundled regular and bold only, so medium and light read as regular. */
    private static Typeface publicSans(Context context, int which) {
        if (which == 2) {
            if (publicBold == null) publicBold = load(context, R.font.publicsans_bold);
            return publicBold;
        }
        if (publicRegular == null) publicRegular = load(context, R.font.publicsans_regular);
        return publicRegular;
    }

    /** The Arabic face of a pairing, for a screen that has to show a face other than the chosen one. */
    public static Typeface arabic(Context context, int pair, int which) {
        switch (face(pair)) {
            case FACE_PLEX: return plex(context, which);
            case FACE_ALMARAI: return almarai(context, which);
            default: return noto(context, which);
        }
    }

    /** The Latin face of a pairing. */
    public static Typeface latin(Context context, int pair, int which) {
        return clampPair(pair) == PAIR_PUBLIC ? publicSans(context, which) : inter(context, which);
    }

    /** The Arabic face of a pairing, plain or bold, for the settings list. */
    public static Typeface arabic(Context context, int pair, boolean bold) {
        return arabic(context, pair, bold ? 2 : 0);
    }

    /** The Latin face of a pairing, plain or bold, for the settings list. */
    public static Typeface latin(Context context, int pair, boolean bold) {
        return latin(context, pair, bold ? 2 : 0);
    }

    /** True when the text has Arabic letters in it, and so needs the Arabic face. */
    public static boolean hasArabic(String text) {
        if (text == null) return true;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if ((c >= 0x0600 && c <= 0x06FF) || (c >= 0x0750 && c <= 0x077F)
                    || (c >= 0xFB50 && c <= 0xFEFF)) {
                return true;
            }
        }
        return false;
    }

    /**
     * The typeface for a line of text.
     *
     * The Arabic families carry no Latin letters - Noto Sans Arabic has none at all - so a Latin
     * line on an Arabic screen would fall back to the phone's own font and read as a different
     * voice. A line with no Arabic in it is drawn in the pairing's Latin face instead.
     */
    public static Typeface ofText(Context context, String text, boolean bold, int weight, int style) {
        if (style != 2 && available()) {
            int pair = Settings.fontPair(context);
            int which = (bold || weight == 2) ? 2 : (weight == 1 ? 1 : (style == 1 ? 3 : 0));
            // The face follows the line, not the app's language. An Arabic event title on an
            // English screen still has to be drawn in the Arabic family, or it has no glyphs at
            // all and reads as bars; a Latin line on an Arabic screen still has to be drawn in the
            // pairing's Latin face, because the Arabic families carry no Latin letters.
            Typeface picked = hasArabic(text) ? arabic(context, pair, which) : latin(context, pair, which);
            if (picked != null) return picked;
        }
        return of(context, bold, weight, style);
    }

    /**
     * The typeface for a line: his font style first (serif stays the phone's own), then the bold
     * flag and his weight setting, then the pairing he picked, which decides both families.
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
        int pair = Settings.fontPair(context);
        int which = heavy ? 2 : (weight == 1 ? 1 : (style == 1 ? 3 : 0));
        Typeface picked = Settings.isArabic(context)
                ? arabic(context, pair, which)
                // Arabic has no light weight bundled, so a light choice reads as regular there
                : latin(context, pair, which);
        if (picked == null) return Typeface.DEFAULT;
        return picked;
    }
}
