package com.aly.hijricalendar;

/**
 * The colours that are a decision rather than a theme value, with the contrast they were chosen for.
 *
 * The developer's name is the only blue in the app, so it is written down here once, with the two
 * values a light card and a dark card need, and a contrast function so the choice can be checked
 * rather than argued about. Both values sit far above the 4.5:1 a small line of text needs, which
 * is what keeps the name legible on the card it sits on in either theme.
 *
 * Pure logic, so the contrast can be tested on a plain JVM.
 */
public final class Palette {

    private Palette() {}

    /** The card the name sits on, light and dark, as the app paints them. */
    public static final int CARD_LIGHT = 0xFFFFFFFF;
    public static final int CARD_DARK = 0xFF1E1918;

    /** The developer's name on a light card: a calm blue with a touch of the app's own teal in it. */
    public static final int NAME_BLUE_LIGHT = 0xFF1A5FB4;

    /** The same name on a dark card: lighter, at the same weight of contrast as the app's teal. */
    public static final int NAME_BLUE_DARK = 0xFF8AB4F8;

    /**
     * The month name on the month widget, in Apple's calendar red, kept legible on the widget's own
     * card in both themes: 4.98:1 on the white card, 7.62:1 on the dark one. The filled circle that
     * marks today uses the light value in both themes, because it is a shape rather than text, and
     * white on it measures 4.98:1.
     */
    public static final int MONTH_RED_LIGHT = 0xFFD32F2F;
    public static final int MONTH_RED_DARK = 0xFFFF8A80;
    public static final int TODAY_RED = 0xFFD32F2F;
    public static final int ON_TODAY_RED = 0xFFFFFFFF;

    /**
     * The Hijri half of today, on the small line under the Gregorian number: a warm sand that sits
     * next to the app's teal without arguing with it, on a pale wash of the same hue. 5.89:1 for the
     * numerals on their wash in the light theme, 8.34:1 in the dark one, so a 10sp line still reads.
     */
    public static final int HIJRI_TODAY_TEXT_LIGHT = 0xFF7A4E12;
    public static final int HIJRI_TODAY_WASH_LIGHT = 0xFFF6E7CE;
    public static final int HIJRI_TODAY_TEXT_DARK = 0xFFE7C08A;
    public static final int HIJRI_TODAY_WASH_DARK = 0xFF33291C;

    /**
     * The ordinary secondary text the name sits inside: the words "developed by" and the rest of
     * that line. Written here as well as in the screen's palette so the pair can be measured.
     */
    public static final int TEXT_LIGHT = 0xFF4A4441;
    public static final int TEXT_DARK = 0xFFCFC7C3;

    /** WCAG contrast ratio between two opaque colours, from 1 (identical) to 21 (black on white). */
    public static double contrast(int a, int b) {
        double la = luminance(a);
        double lb = luminance(b);
        double hi = Math.max(la, lb);
        double lo = Math.min(la, lb);
        return (hi + 0.05) / (lo + 0.05);
    }

    private static double luminance(int colour) {
        return 0.2126 * channel((colour >> 16) & 0xFF)
                + 0.7152 * channel((colour >> 8) & 0xFF)
                + 0.0722 * channel(colour & 0xFF);
    }

    private static double channel(int value) {
        double v = value / 255.0;
        return v <= 0.03928 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4);
    }
}
