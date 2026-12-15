package com.aly.hijricalendar;

/**
 * The black theme's colours, in one place.
 *
 * Pure black is not the dark palette with a black page. On an OLED screen every lit pixel costs
 * battery, so the page here is truly #000000 and the cards sit on it as a barely-there step
 * instead of the warm charcoal the dark theme uses. The text, the accents and the hairlines keep
 * the same weight of contrast as in the dark theme, which is what Palette.contrast measures.
 *
 * Pure logic, so the contrast can be checked on a plain JVM.
 */
public final class Skin {

    private Skin() {}

    /** The page: black, so a dark room shows the cards and not the screen. */
    public static final int BG = 0xFF000000;

    /** A card on that page: a step away from black, not a second black. */
    public static final int CARD = 0xFF0E0E10;

    public static final int INK = 0xFFFCFAF9;
    public static final int INK2 = 0xFFCFC7C3;
    public static final int INK3 = 0xFFB0A7A3;

    /** The line between two rows, visible against a card that is almost black. */
    public static final int HAIR = 0xFF232326;

    public static final int TEAL = 0xFF7FC0AE;
    public static final int TEAL_WASH = 0xFF12211D;
    public static final int TEAL_TEXT = 0xFF7FC0AE;
    public static final int RED = 0xFFE06A5E;

    /** Text fields and the chips that are not the chosen one. */
    public static final int FIELD = 0xFF17171A;
}
