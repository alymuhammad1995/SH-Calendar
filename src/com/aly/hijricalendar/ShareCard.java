package com.aly.hijricalendar;

import java.util.ArrayList;
import java.util.List;

/**
 * The picture the app shares: one occasion, its name, and its date in both calendars.
 *
 * The layout is pure arithmetic over a tiny painter interface, so the same code that draws on the
 * phone can be run on a plain JVM and rendered to a file. That is the only way to look at the card
 * before it exists on a device: the shapes, the sizes, the gaps and the wrapping are all decided
 * here, and the painter only turns them into pixels.
 *
 * Nothing here touches the calendar provider, the account, or the network. A card is drawn from
 * what is already on the phone.
 */
public final class ShareCard {

    /** A square card, for a chat. */
    public static final int SQUARE = 0;
    /** A wide card, for a post or a story. */
    public static final int WIDE = 1;

    /** The app's teal, the default. */
    public static final int TEAL = 0;
    /** White, with the same type in ink. */
    public static final int WHITE = 1;

    /** Both dates on the card, the leading one chosen separately. */
    public static final int BOTH = 0;
    /** Only the Gregorian date. */
    public static final int GREGORIAN_ONLY = 1;
    /** Only the Hijri date, which is the card that carries the crescent. */
    public static final int HIJRI_ONLY = 2;

    public static final int LEFT = 0;
    public static final int CENTER = 1;
    public static final int RIGHT = 2;

    private ShareCard() {}

    /** Everything the card draws, already in words, from the app's own engine. */
    public static final class Content {
        public final String name;
        public final String weekday;
        /** The date in the calendar the occasion was saved in: it leads. */
        public final String primary;
        /** The same date in the other calendar, which follows it. */
        public final String secondary;
        public final String appName;
        /** Whether the Hijri date is the one leading, which is what turns the watermark on. */
        public final boolean hijriLeads;
        /** {@link #BOTH}, {@link #GREGORIAN_ONLY} or {@link #HIJRI_ONLY}. */
        public final int mode;

        public Content(String name, String weekday, String primary, String secondary, String appName,
                       boolean hijriLeads) {
            this(name, weekday, primary, secondary, appName, hijriLeads, BOTH);
        }

        public Content(String name, String weekday, String primary, String secondary, String appName,
                       boolean hijriLeads, int mode) {
            this.name = name == null ? "" : name;
            this.weekday = weekday == null ? "" : weekday;
            this.primary = primary == null ? "" : primary;
            this.secondary = secondary == null ? "" : secondary;
            this.appName = appName == null ? "" : appName;
            this.hijriLeads = hijriLeads;
            this.mode = mode;
        }
    }

    /** The painter the card draws through: a Canvas on the phone, Java2D in the render harness. */
    public interface Painter {
        /** The width of the text in pixels at that size. */
        float measure(String text, float sizePx, boolean bold);

        /** The height of a capital letter, which is what the vertical spacing is built on. */
        float capHeight(float sizePx, boolean bold);

        void text(String text, float x, float baseline, float sizePx, boolean bold, int colour, int align);

        void rect(float left, float top, float right, float bottom, int colour);

        /**
         * The app's own crescent, from its first icon, centred at that point at that width, in
         * that colour. It is a mask: the painter tints it, so the same shape serves the teal card
         * and the white one at their own tones.
         */
        void crescent(float centreX, float centreY, float width, int colour);
    }

    /** One line of the card: the words, the size, and where it sits. */
    public static final class Line {
        public final String text;
        public final float size;
        public final boolean bold;
        public final int colour;
        public final float baseline;
        public final float x;
        public final int align;

        Line(String text, float size, boolean bold, int colour, float baseline, float x, int align) {
            this.text = text;
            this.size = size;
            this.bold = bold;
            this.colour = colour;
            this.baseline = baseline;
            this.x = x;
            this.align = align;
        }
    }

    /** Everything to draw, worked out before a single pixel is touched. */
    public static final class Layout {
        public int width;
        public int height;
        public int background;
        public final List<Line> lines = new ArrayList<Line>();
        public float ruleLeft;
        public float ruleTop;
        public float ruleRight;
        public float ruleBottom;
        public int ruleColour;
        /** The small crescent that sits beside the app's name in the top row. */
        public float sigCrescentX;
        public float sigCrescentY;
        public float sigCrescentWidth;
        public int sigCrescentColour;
        /** The watermark behind the type, drawn only when the Hijri date is the one leading. */
        public float crescentX;
        public float crescentY;
        public float crescentWidth;
        public int crescentColour;
    }

    public static int width(int shape) {
        return shape == WIDE ? 1200 : 1080;
    }

    public static int height(int shape) {
        return shape == WIDE ? 630 : 1080;
    }

    // ---------- the colours

    private static int background(int colour) {
        return colour == WHITE ? 0xFFFFFFFF : 0xFF2F7D6C;
    }

    private static int ink(int colour) {
        return colour == WHITE ? 0xFF17120F : 0xFFFFFFFF;
    }

    private static int muted(int colour) {
        return colour == WHITE ? 0xFF635C59 : 0xE0FFFFFF;
    }

    /**
     * What a cut headline ends with. Three full stops rather than the single ellipsis character,
     * because the Arabic faces the app falls back to do not all carry U+2026, and a missing glyph
     * in the middle of a greeting is worse than a slightly wider mark.
     */
    private static final String ELLIPSIS = "...";

    /** The crescent mask's own proportions, so the watermark is never squashed. */
    private static final float CRESCENT_RATIO = 416f / 384f;

    private static int rule(int colour) {
        return colour == WHITE ? 0x552A6F60 : 0x66FFFFFF;
    }

    /**
     * The watermark's tone. One recipe cannot serve both cards: on the teal the step is a little
     * white, and on white a little white would be invisible, so the white card takes a wash of the
     * app's own teal instead. Both stay low enough that type over them stays legible.
     */
    private static int watermark(int colour) {
        return colour == WHITE ? 0x1C2A6F60 : 0x1CFFFFFF;
    }

    // ---------- the words

    /**
     * The card for one occasion, in the app's own words: the name as it is stored, the weekday and
     * the two dates from the same engine every other screen uses.
     *
     * @param hijriLeads which calendar leads, which is the choice he makes in the preview sheet.
     *                   It starts on the one the kind implies: Gregorian for a personal or
     *                   national occasion, Hijri for a religious one.
     */
    public static Content content(PersonalEntries.Entry entry, int todayReal, int adjust, boolean arabic,
                                  boolean hijriLeads) {
        return content(entry, todayReal, adjust, arabic, hijriLeads, BOTH);
    }

    /**
     * The card for an occasion the calendar carries: the greeting for that occasion, never its
     * stored label, and the two dates.
     */
    public static Content content(Occasions.Event event, String countryName, int realDay, int adjust,
                                  boolean arabic, boolean hijriLeads, int mode) {
        return build(Greetings.builtIn(event, countryName, arabic), realDay, adjust, arabic, hijriLeads, mode);
    }

    /**
     * The same, with the date choice he made in the sheet.
     *
     * His own occasions are greeting cards, so the headline is the greeting its kind asks for, and
     * nothing else of the name goes on the card. A kind with no greeting keeps the name as the
     * headline exactly as before.
     */
    public static Content content(PersonalEntries.Entry entry, int todayReal, int adjust, boolean arabic,
                                  boolean hijriLeads, int mode) {
        int real = PersonalEntries.nextOccurrence(entry, todayReal, adjust);
        if (real < 0) real = todayReal;
        String kind = OccasionKind.resolve(entry.kind, entry.name);
        // the card carries a greeting and the dates, nothing else: neither the stored name nor his
        // own typed words are printed on it
        return build(Greetings.own(kind, arabic), real, adjust, arabic, hijriLeads, mode);
    }

    /**
     * The card for any occasion, his own or a built-in one, from its name and its day.
     *
     * Both dates are always on the card; {@code hijriLeads} decides which of them leads, and that
     * is his choice in the preview sheet, not something the app decides for him.
     */
    public static Content content(String name, int realDay, int adjust, boolean arabic, boolean hijriLeads) {
        return content(name, realDay, adjust, arabic, hijriLeads, BOTH);
    }

    /**
     * The card for any occasion, with the date choice he made in the sheet.
     *
     * One date or two. A card with one date keeps the room the second date would have used, so the
     * composition is the same whichever he picks instead of the type sliding into the gap.
     */
    public static Content content(String name, int realDay, int adjust, boolean arabic, boolean hijriLeads,
                                  int mode) {
        return build(name, realDay, adjust, arabic, hijriLeads, mode);
    }

    /** Builds one card's words from a headline and the two dates. */
    private static Content build(String name, int realDay, int adjust, boolean arabic,
                                 boolean hijriLeads, int mode) {
        int[] h = HijriCal.fromDayNumber(realDay + adjust);
        int[] g = HijriCal.dayNumberToGreg(realDay);
        String hijri = HijriCal.formatHijri(h, arabic);
        String greg = HijriCal.formatGreg(g, arabic);
        String primary;
        String secondary;
        boolean leads;
        if (mode == GREGORIAN_ONLY) {
            primary = greg;
            secondary = "";
            leads = false;
        } else if (mode == HIJRI_ONLY) {
            primary = hijri;
            secondary = "";
            leads = true;
        } else {
            primary = hijriLeads ? hijri : greg;
            secondary = hijriLeads ? greg : hijri;
            leads = hijriLeads;
        }
        return new Content(
                name,
                HijriCal.weekdayName(realDay, arabic),
                primary,
                secondary,
                arabic ? "التقويم الهجري" : "Hijri Calendar",
                leads,
                mode);
    }

    // ---------- the layout

    /**
     * The square card: a poster. The weekday, the name, a short rule and the two dates are one
     * stack, centred as a whole, with the app's name at the foot.
     */
    private static void square(Painter p, Content c, boolean arabic, int colour, Layout out,
                               boolean hijriLeads) {
        float maxWidth = out.width - 200;
        float[] ladder = {116, 106, 96, 86, 76, 66};
        float nameSize = sizeFor(p, c.name, ladder, maxWidth, 3);
        List<String> lines = fitLines(p, c.name, ladder, maxWidth, 3);

        float weekdaySize = 33;
        float dateSize = 50;
        float secondSize = 42;
        float nameLine = nameSize * (arabic ? 1.34f : 1.18f);
        float centreX = out.width / 2f;

        float gapWeekday = 30;
        float gapRule = nameSize * 0.42f + 30;
        float gapDate = 46;
        float ruleThickness = 4;
        // the second date sits one full line below the first, in the first date's own leading,
        // so the pair reads as two lines instead of one cramped block; the pair still counts as
        // one unit when the stack is centred
        float dateLine = dateSize * (arabic ? 1.42f : 1.22f);

        // the second date's line is always part of the stack, whether or not it is drawn: a card
        // with one date keeps the room the other would have taken, so nothing slides into a gap
        float stack = (c.weekday.length() > 0 ? p.capHeight(weekdaySize, false) + gapWeekday : 0)
                + nameLine * lines.size()
                + gapRule + ruleThickness + gapDate
                + dateLine + p.capHeight(secondSize, false);
        float top = out.height * 0.50f - stack / 2f;
        float baseline = top;

        if (c.weekday.length() > 0) {
            baseline += p.capHeight(weekdaySize, false);
            out.lines.add(new Line(c.weekday, weekdaySize, false, muted(colour), baseline, centreX, CENTER));
            baseline += gapWeekday;
        }

        baseline += p.capHeight(nameSize, true);
        for (int i = 0; i < lines.size(); i++) {
            out.lines.add(new Line(lines.get(i), nameSize, true, ink(colour), baseline, centreX, CENTER));
            baseline += nameLine;
        }
        float lastBaseline = baseline - nameLine;

        float ruleTop = lastBaseline + gapRule;
        float ruleWidth = 132;
        out.ruleLeft = centreX - ruleWidth / 2f;
        out.ruleRight = centreX + ruleWidth / 2f;
        out.ruleTop = ruleTop;
        out.ruleBottom = ruleTop + ruleThickness;
        out.ruleColour = rule(colour);

        baseline = ruleTop + ruleThickness + gapDate + p.capHeight(dateSize, false);
        out.lines.add(new Line(c.primary, dateSize, false, ink(colour), baseline, centreX, CENTER));
        baseline += dateLine;
        if (c.secondary.length() > 0) {
            out.lines.add(new Line(c.secondary, secondSize, false, muted(colour), baseline, centreX, CENTER));
        }

        // the app's name and its little crescent are the card's masthead: one row at the top, on
        // the side the reader starts from, so the foot of the card belongs to the date alone
        float appSize = 30;
        float markWidth = 34;
        float markGap = 12;
        float appBaseline = 100 + p.capHeight(appSize, false);
        out.lines.add(new Line(c.appName, appSize, false, muted(colour), appBaseline,
                arabic ? out.width - 100 - markWidth - markGap : 100 + markWidth + markGap,
                arabic ? RIGHT : LEFT));
        out.sigCrescentWidth = markWidth;
        out.sigCrescentX = arabic ? out.width - 100 - markWidth / 2f : 100 + markWidth / 2f;
        out.sigCrescentY = appBaseline - p.capHeight(appSize, false) / 2f;
        out.sigCrescentColour = muted(colour);

        // The watermark sits in the bottom corner and runs off the bottom edge, and it is sized so
        // its top stops below the dates: the type block keeps its own air, and the moon reads as a
        // shape coming up from the edge rather than a smudge on it.
        if (hijriLeads) {
            float crescentWidth = out.width * 0.44f;
            float crescentHeight = crescentWidth * CRESCENT_RATIO;
            out.crescentWidth = crescentWidth;
            out.crescentX = arabic ? out.width * 0.10f : out.width * 0.90f;
            out.crescentY = out.height - crescentHeight * 0.30f;
            out.crescentColour = watermark(colour);
        }
    }

    /**
     * The wide card: a banner. The same stack hangs off one edge, right for Arabic and left for
     * English, centred as a whole, and the app's name sits in the opposite column on the same
     * centre line, so the width is used instead of leaving half the card empty.
     */
    private static void wide(Painter p, Content c, boolean arabic, int colour, Layout out,
                             boolean hijriLeads) {
        float pad = 84;
        float maxWidth = out.width - pad * 2 - 150;
        float[] ladder = {84, 76, 68, 60, 52};

        float weekdaySize = 28;
        float dateSize = 46;
        float secondSize = 38;
        float ruleThickness = 3;
        float gapWeekday = 26;
        float gapDate = 34;

        float appSize = 26;
        float markWidth = 30;
        // the gap is measured to the crescent's own box, and Arabic ink runs a little past the
        // advance the measure reports, so a gap that looks right on paper reads as a collision
        float markGap = 24;
        float appBaseline = pad + p.capHeight(appSize, false);

        // The stack owns the band under the masthead and never reaches into it. A two-line
        // greeting at the largest size is taller than this card, so the size is chosen by whether
        // the whole stack fits the band, not by the width alone: otherwise the weekday climbs into
        // the app's name and the crescent.
        float bandTop = appBaseline + 30;
        float bandBottom = out.height - 34;

        float nameSize = ladder[ladder.length - 1];
        List<String> lines = null;
        for (float candidate : ladder) {
            List<String> wrapped = wrap(p, c.name, candidate, maxWidth, 2);
            if (wrapped == null) continue;
            if (stackHeight(p, c, arabic, candidate, wrapped.size(), weekdaySize, dateSize, secondSize,
                    gapWeekday, gapDate, ruleThickness) <= bandBottom - bandTop) {
                nameSize = candidate;
                lines = wrapped;
                break;
            }
        }
        if (lines == null) {
            nameSize = ladder[ladder.length - 1];
            lines = fitLines(p, c.name, ladder, maxWidth, 2);
        }

        float edge = arabic ? out.width - pad : pad;
        int align = arabic ? RIGHT : LEFT;
        float nameLine = nameSize * (arabic ? 1.34f : 1.18f);
        float gapRule = nameSize * 0.42f + 24;
        float dateLine = dateSize * (arabic ? 1.42f : 1.22f);

        float stack = stackHeight(p, c, arabic, nameSize, lines.size(), weekdaySize, dateSize,
                secondSize, gapWeekday, gapDate, ruleThickness);
        float top = bandTop + (bandBottom - bandTop - stack) / 2f;
        float baseline = top;

        if (c.weekday.length() > 0) {
            baseline += p.capHeight(weekdaySize, false);
            out.lines.add(new Line(c.weekday, weekdaySize, false, muted(colour), baseline, edge, align));
            baseline += gapWeekday;
        }

        baseline += p.capHeight(nameSize, true);
        for (int i = 0; i < lines.size(); i++) {
            out.lines.add(new Line(lines.get(i), nameSize, true, ink(colour), baseline, edge, align));
            baseline += nameLine;
        }
        float lastBaseline = baseline - nameLine;

        float ruleTop = lastBaseline + gapRule;
        float ruleWidth = 120;
        out.ruleLeft = arabic ? edge - ruleWidth : edge;
        out.ruleRight = arabic ? edge : edge + ruleWidth;
        out.ruleTop = ruleTop;
        out.ruleBottom = ruleTop + ruleThickness;
        out.ruleColour = rule(colour);

        baseline = ruleTop + ruleThickness + gapDate + p.capHeight(dateSize, false);
        out.lines.add(new Line(c.primary, dateSize, false, ink(colour), baseline, edge, align));
        baseline += dateLine;
        if (c.secondary.length() > 0) {
            out.lines.add(new Line(c.secondary, secondSize, false, muted(colour), baseline, edge, align));
        }

        // the masthead: the app's name and its crescent, at the top on the content's own edge,
        // above the stack, where nothing can reach it however long the name is
        out.lines.add(new Line(c.appName, appSize, false, muted(colour), appBaseline,
                arabic ? edge - markWidth - markGap : edge + markWidth + markGap,
                arabic ? RIGHT : LEFT));
        out.sigCrescentWidth = markWidth;
        out.sigCrescentX = arabic ? edge - markWidth / 2f : edge + markWidth / 2f;
        out.sigCrescentY = appBaseline - p.capHeight(appSize, false) / 2f;
        out.sigCrescentColour = muted(colour);

        // the wide card has an empty column on the side the content is not on: the watermark goes
        // there and runs off the bottom of it, clear of every line
        if (hijriLeads) {
            float crescentWidth = out.width * 0.27f;
            float crescentHeight = crescentWidth * CRESCENT_RATIO;
            out.crescentWidth = crescentWidth;
            out.crescentX = arabic ? out.width * 0.12f : out.width * 0.88f;
            out.crescentY = out.height - crescentHeight * 0.30f;
            out.crescentColour = watermark(colour);
        }
    }

    /** How tall the whole stack of words is at one headline size. */
    private static float stackHeight(Painter p, Content c, boolean arabic, float nameSize,
                                     int lineCount, float weekdaySize, float dateSize,
                                     float secondSize, float gapWeekday, float gapDate,
                                     float ruleThickness) {
        float nameLine = nameSize * (arabic ? 1.34f : 1.18f);
        float gapRule = nameSize * 0.42f + 24;
        float dateLine = dateSize * (arabic ? 1.42f : 1.22f);
        return (c.weekday.length() > 0 ? p.capHeight(weekdaySize, false) + gapWeekday : 0)
                + nameLine * lineCount
                + gapRule + ruleThickness + gapDate
                + dateLine + p.capHeight(secondSize, false);
    }

    /** The name wrapped at the largest size that fits, or at the smallest when nothing fits. */
    private static List<String> fitLines(Painter p, String name, float[] ladder, float maxWidth, int maxLines) {
        for (float candidate : ladder) {
            List<String> wrapped = wrap(p, name, candidate, maxWidth, maxLines);
            if (wrapped != null) return wrapped;
        }
        // nothing on the ladder holds it, which happens with one long unbroken word: the words are
        // cut at the smallest size and closed with an ellipsis, so the card can never be made to
        // overflow by what is typed into it
        return truncate(p, name, ladder[ladder.length - 1], maxWidth, maxLines);
    }

    /**
     * The longest opening of the text that still fits, closed with an ellipsis. Binary search over
     * the cut point, always at a word boundary where there is one, so a word is not sliced in half
     * to make room for the ellipsis.
     */
    private static List<String> truncate(Painter p, String name, float size, float maxWidth, int maxLines) {
        int low = 0;
        int high = name.length();
        String best = "";
        while (low <= high) {
            int mid = (low + high) / 2;
            String head = headOf(name, mid);
            if (wrap(p, head + ELLIPSIS, size, maxWidth, maxLines) != null) {
                best = head;
                low = mid + 1;
            } else {
                high = mid - 1;
            }
        }
        List<String> wrapped = wrap(p, best + ELLIPSIS, size, maxWidth, maxLines);
        return wrapped == null ? new ArrayList<String>() : wrapped;
    }

    /** The first n characters of the text, backed off to a word boundary when that leaves a word. */
    private static String headOf(String text, int n) {
        if (n >= text.length()) return text;
        if (n <= 0) return "";
        String head = text.substring(0, n);
        int space = head.lastIndexOf(' ');
        return (space > n * 0.6f ? head.substring(0, space) : head).trim();
    }

    /** The size {@link #fitLines} settled on, so the lines and the size cannot disagree. */
    private static float sizeFor(Painter p, String name, float[] ladder, float maxWidth, int maxLines) {
        for (float candidate : ladder) {
            if (wrap(p, name, candidate, maxWidth, maxLines) != null) return candidate;
        }
        return ladder[ladder.length - 1];
    }

    /** Word-wraps to the width, or null when it needs more lines than allowed. */
    private static List<String> wrap(Painter p, String text, float size, float maxWidth, int maxLines) {
        List<String> out = new ArrayList<String>();
        String rest = text == null ? "" : text.trim();
        if (rest.length() == 0) {
            out.add("");
            return out;
        }
        String[] words = rest.split("\\s+");
        StringBuilder line = new StringBuilder();
        for (String word : words) {
            String candidate = line.length() == 0 ? word : line + " " + word;
            if (p.measure(candidate, size, true) <= maxWidth) {
                line.setLength(0);
                line.append(candidate);
                continue;
            }
            if (line.length() > 0) {
                out.add(line.toString());
                if (out.size() > maxLines) return null;
                line.setLength(0);
            }
            if (p.measure(word, size, true) > maxWidth) {
                // a single word wider than the card cannot be broken at a space, so this size is
                // no good: the caller steps down the ladder, and the last step cuts the word and
                // closes it with an ellipsis rather than running off the card
                return null;
            }
            line.append(word);
        }
        if (line.length() > 0) out.add(line.toString());
        if (out.size() > maxLines) return null;
        return out;
    }

    /** Works the whole card out. */
    public static Layout layout(Painter p, int shape, int colour, Content c, boolean arabic) {
        Layout out = new Layout();
        out.width = width(shape);
        out.height = height(shape);
        out.background = background(colour);
        if (shape == WIDE) wide(p, c, arabic, colour, out, c.hijriLeads);
        else square(p, c, arabic, colour, out, c.hijriLeads);
        return out;
    }

    /** Draws it. */
    public static void draw(Painter p, Layout layout) {
        p.rect(0, 0, layout.width, layout.height, layout.background);
        if (layout.sigCrescentWidth > 0) {
            p.crescent(layout.sigCrescentX, layout.sigCrescentY, layout.sigCrescentWidth,
                    layout.sigCrescentColour);
        }
        if (layout.crescentWidth > 0) {
            p.crescent(layout.crescentX, layout.crescentY, layout.crescentWidth, layout.crescentColour);
        }
        p.rect(layout.ruleLeft, layout.ruleTop, layout.ruleRight, layout.ruleBottom, layout.ruleColour);
        for (Line line : layout.lines) {
            if (line.text.length() == 0) continue;
            p.text(line.text, line.x, line.baseline, line.size, line.bold, line.colour, line.align);
        }
    }

    /** The whole card in one call. */
    public static void draw(Painter p, int shape, int colour, Content c, boolean arabic) {
        draw(p, layout(p, shape, colour, c, arabic));
    }
}
