import com.aly.hijricalendar.HijriCal;
import com.aly.hijricalendar.Numerals;
import com.aly.hijricalendar.OccasionKind;
import com.aly.hijricalendar.PersonalEntries;
import com.aly.hijricalendar.ShareCard;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.font.FontRenderContext;
import java.awt.font.TextLayout;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/**
 * Renders the share card through the app's own layout code, on a plain JVM.
 *
 * The layout, the wrapping, the sizes and the gaps all come from ShareCard; this class only
 * supplies a painter that draws with Java2D instead of a Canvas, and it prints the words from the
 * app's own date engine. What it cannot reproduce is the phone's own typeface and rasteriser.
 */
public final class ShareCardRender {

    static java.awt.image.BufferedImage crescentMask;
    static Font regular;
    static Font bold;
    static final FontRenderContext FRC = new FontRenderContext(null, true, true);

    /** A Java2D painter for the card. */
    static final class Java2DPainter implements ShareCard.Painter {
        final Graphics2D g;

        Java2DPainter(Graphics2D g) {
            this.g = g;
        }

        public float measure(String text, float sizePx, boolean isBold) {
            Font f = (isBold ? bold : regular).deriveFont(sizePx);
            if (text == null || text.length() == 0) return 0f;
            return (float) new TextLayout(text, f, FRC).getAdvance();
        }

        public float capHeight(float sizePx, boolean isBold) {
            Font f = (isBold ? bold : regular).deriveFont(sizePx);
            return f.getLineMetrics("Hg", FRC).getAscent() * 0.72f;
        }

        public void text(String text, float x, float baseline, float sizePx, boolean isBold,
                         int colour, int align) {
            if (text == null || text.length() == 0) return;
            Font f = (isBold ? bold : regular).deriveFont(sizePx);
            TextLayout layout = new TextLayout(text, f, FRC);
            float w = (float) layout.getAdvance();
            float left = x - (align == ShareCard.CENTER ? w / 2f : (align == ShareCard.RIGHT ? w : 0f));
            g.setColor(new Color(colour, true));
            layout.draw(g, left, baseline);
        }

        public void rect(float left, float top, float right, float bottom, int colour) {
            g.setColor(new Color(colour, true));
            g.fillRect(Math.round(left), Math.round(top),
                    Math.round(right - left), Math.round(bottom - top));
        }

        public void crescent(float centreX, float centreY, float width, int colour) {
            try {
                if (crescentMask == null) {
                    crescentMask = ImageIO.read(new java.io.File(
                            "/downloads/android-app/res/drawable-nodpi/card_crescent.png"));
                }
                int w = Math.round(width);
                int h = Math.round(width * crescentMask.getHeight() / (float) crescentMask.getWidth());
                int x = Math.round(centreX - w / 2f);
                int y = Math.round(centreY - h / 2f);
                java.awt.image.BufferedImage tinted = new java.awt.image.BufferedImage(
                        w, h, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                java.awt.Graphics2D tg = tinted.createGraphics();
                tg.drawImage(crescentMask.getScaledInstance(w, h, java.awt.Image.SCALE_SMOOTH), 0, 0, null);
                tg.setComposite(java.awt.AlphaComposite.SrcIn);
                tg.setColor(new Color(colour, true));
                tg.fillRect(0, 0, w, h);
                tg.dispose();
                g.drawImage(tinted, x, y, null);
            } catch (Throwable ignored) {
                // a missing mask must not stop the card rendering
            }
        }
    }

    public static void render(ShareCard.Content content, int shape, int colour, boolean arabic, String path)
            throws Exception {
        BufferedImage image = new BufferedImage(ShareCard.width(shape), ShareCard.height(shape),
                BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS,
                RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        ShareCard.draw(new Java2DPainter(g), shape, colour, content, arabic);
        g.dispose();
        ImageIO.write(image, "png", new File(path));
        System.out.println("wrote " + path + "  " + image.getWidth() + "x" + image.getHeight());
    }

    /**
     * The Arabic preview uses Noto Sans Arabic UI, which is what Android falls back to for Arabic.
     * The Latin preview uses DejaVu, because the Arabic UI face carries no Latin letters at all;
     * on the phone the Latin lines are set in the system face, so the Latin preview is the looser
     * of the two.
     */
    public static void useFonts(boolean arabic) throws Exception {
        String regularPath = arabic
                ? "/usr/share/fonts/truetype/noto/NotoSansArabicUI-Regular.ttf"
                : "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf";
        String boldPath = arabic
                ? "/usr/share/fonts/truetype/noto/NotoSansArabicUI-Bold.ttf"
                : "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf";
        regular = Font.createFont(Font.TRUETYPE_FONT, new File(regularPath));
        bold = Font.createFont(Font.TRUETYPE_FONT, new File(boldPath));
    }

    public static void main(String[] args) throws Exception {
        useFonts(true);

        String out = args.length > 0 ? args[0] : "/downloads/share-cards";
        new File(out).mkdirs();

        int today = HijriCal.gregToDayNumber(2026, 12, 14);

        // the occasion from his own screenshot: 23 Rajab 1448 is 1 January 2027
        PersonalEntries.Entry arabicEntry =
                new PersonalEntries.Entry("e1", "ذكرى جوازنا", true, 1448, 7, 23, true, 0L);
        PersonalEntries.Entry englishEntry =
                new PersonalEntries.Entry("e2", "Mama's birthday", false, 2027, 1, 1, true, 0L);
        PersonalEntries.Entry longEntry = new PersonalEntries.Entry("e3",
                "ذكرى جوازنا في الإسكندرية مع العيلة والصحاب", true, 1448, 7, 23, true, 0L);

        // The digits follow a setting on the phone, so every Arabic card is rendered twice: once
        // with the Arabic-Indic digits and once with the Western ones. A render that picks one on
        // his behalf can disagree with the screen he is looking at, and these images are forwarded
        // to him as what he will see.
        for (int pass = 0; pass < 2; pass++) {
            boolean indic = pass == 0;
            String tag = indic ? "-indic" : "-western";
            Numerals.setArabicIndic(indic);

            ShareCard.Content ar = ShareCard.content(arabicEntry, today, 0, true, true);
            ShareCard.Content longName = ShareCard.content(longEntry, today, 0, true, true);
            ShareCard.Content both = ShareCard.content(arabicEntry, today, 0, true, true, ShareCard.BOTH);
            ShareCard.Content gregOnly = ShareCard.content(arabicEntry, today, 0, true, true, ShareCard.GREGORIAN_ONLY);
            ShareCard.Content hijriOnly = ShareCard.content(arabicEntry, today, 0, true, true, ShareCard.HIJRI_ONLY);

            System.out.println("[" + tag + "] card words: [" + ar.weekday + "] [" + ar.name + "] ["
                    + ar.primary + "] [" + ar.secondary + "]");

            render(ar, ShareCard.SQUARE, ShareCard.TEAL, true, out + "/square-teal-ar" + tag + ".png");
            render(ar, ShareCard.SQUARE, ShareCard.WHITE, true, out + "/square-white-ar" + tag + ".png");
            render(ar, ShareCard.WIDE, ShareCard.TEAL, true, out + "/wide-teal-ar" + tag + ".png");
            render(ar, ShareCard.WIDE, ShareCard.WHITE, true, out + "/wide-white-ar" + tag + ".png");
            render(longName, ShareCard.SQUARE, ShareCard.TEAL, true, out + "/square-teal-ar-long" + tag + ".png");
            render(both, ShareCard.SQUARE, ShareCard.TEAL, true, out + "/dates-both" + tag + ".png");
            render(gregOnly, ShareCard.SQUARE, ShareCard.TEAL, true, out + "/dates-gregorian" + tag + ".png");
            render(hijriOnly, ShareCard.SQUARE, ShareCard.TEAL, true, out + "/dates-hijri" + tag + ".png");
            render(hijriOnly, ShareCard.SQUARE, ShareCard.WHITE, true, out + "/dates-hijri-white" + tag + ".png");
        }

        // The greeting: his own occasions are greeting cards now, so the headline comes from the
        // kind and the part of the name that is not the greeting sits above it.
        Numerals.setArabicIndic(false);
        useFonts(true);
        PersonalEntries.Entry withName = new PersonalEntries.Entry("e4", "Reham Birthday",
                OccasionKind.OTHER, false, 2027, 1, 1, true, 0L);
        PersonalEntries.Entry onlyWord = new PersonalEntries.Entry("e5", "عيد ميلادي",
                OccasionKind.OTHER, true, 1448, 7, 23, true, 0L);
        PersonalEntries.Entry exam = new PersonalEntries.Entry("e6", "امتحان العربي",
                OccasionKind.OTHER, false, 2027, 2, 3, true, 0L);
        PersonalEntries.Entry typed = new PersonalEntries.Entry("e7", "Hamada",
                OccasionKind.BIRTHDAY, false, 2027, 1, 16, true, 0L);
        render(ShareCard.content(withName, today, 0, true, false, ShareCard.BOTH),
                ShareCard.SQUARE, ShareCard.TEAL, true, out + "/greeting-birthday-western.png");
        render(ShareCard.content(onlyWord, today, 0, true, true, ShareCard.BOTH),
                ShareCard.SQUARE, ShareCard.TEAL, true, out + "/greeting-birthday-only-western.png");
        render(ShareCard.content(exam, today, 0, true, false, ShareCard.BOTH),
                ShareCard.SQUARE, ShareCard.TEAL, true, out + "/greeting-other-western.png");
        render(ShareCard.content(typed, today, 0, true, false, ShareCard.BOTH),
                ShareCard.SQUARE, ShareCard.WHITE, true, out + "/greeting-typed-kind-western.png");

        // The preview set he asked to look at, all in Western numerals because that is what his
        // phone draws.
        Numerals.setArabicIndic(false);
        useFonts(true);
        int wednesday = HijriCal.gregToDayNumber(2027, 1, 6);
        PersonalEntries.Entry rehamBirthday = new PersonalEntries.Entry("p1", "Reham Birthday",
                OccasionKind.OTHER, false, 2027, 1, 6, true, 0L);
        PersonalEntries.Entry longOther = new PersonalEntries.Entry("p2",
                "امتحان العربي الشفوي في الكلية مع الدكتور", OccasionKind.OTHER, false, 2027, 1, 6, true, 0L);
        render(ShareCard.content(rehamBirthday, wednesday, 0, true, true, ShareCard.BOTH),
                ShareCard.SQUARE, ShareCard.TEAL, true, out + "/birthday-ar-both-western.png");
        render(ShareCard.content(rehamBirthday, wednesday, 0, true, true, ShareCard.BOTH),
                ShareCard.SQUARE, ShareCard.WHITE, true, out + "/birthday-ar-white-western.png");
        render(ShareCard.content(longOther, wednesday, 0, true, false, ShareCard.BOTH),
                ShareCard.SQUARE, ShareCard.TEAL, true, out + "/long-headline-ar-western.png");
        render(ShareCard.content("الإسراء والمعراج", wednesday, 0, true, true, ShareCard.BOTH),
                ShareCard.SQUARE, ShareCard.TEAL, true, out + "/public-isra-western.png");

        // English is Latin either way, and the phone draws Latin digits for it.
        Numerals.setArabicIndic(false);
        useFonts(false);
        ShareCard.Content enWestern = ShareCard.content(englishEntry, today, 0, false, false);
        render(enWestern, ShareCard.SQUARE, ShareCard.TEAL, false, out + "/square-teal-en.png");
        render(enWestern, ShareCard.SQUARE, ShareCard.TEAL, false, out + "/greeting-en.png");
        PersonalEntries.Entry enBirthday = new PersonalEntries.Entry("p3", "Reham Birthday",
                OccasionKind.OTHER, false, 2027, 1, 6, true, 0L);
        render(ShareCard.content(enBirthday, wednesday, 0, false, false, ShareCard.BOTH),
                ShareCard.SQUARE, ShareCard.TEAL, false, out + "/birthday-en-western.png");
        render(enWestern, ShareCard.WIDE, ShareCard.WHITE, false, out + "/wide-white-en.png");
    }
}
