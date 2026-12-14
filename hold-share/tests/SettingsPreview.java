import com.aly.hijricalendar.Numerals;
import java.awt.*;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/**
 * The settings screen as 2.16.14 draws it, with the new «الخط» row and its list of the four
 * pairings open over it. Two pictures, light and dark.
 *
 * A study drawn from the screen's own code - the same palette constants, the same sizes, the same
 * strings - with the bundled font files loaded directly, at 2x, right to left like the Arabic
 * screen. Every row icon is the app's own vector file, rendered through VectorRender at the size the
 * row uses, in the theme's teal. The phone draws the real thing.
 */
public final class SettingsPreview {
    static final int SCALE = 2;
    static final int WIDTH_DP = 412, HEIGHT_DP = 892, GUTTER_DP = 16, PAGE_TOP_DP = 20;
    static final int ROW_H = 44;   // dp, a settings row: 7dp padding, a 30dp chip

    static int BG, CARD, INK, INK2, INK3, HAIR, TEAL, TEAL_WASH, FIELD;
    static boolean dark;

    static final String[] NAMES = {"Inter + Plex", "Inter + Noto", "Inter + Almarai", "Public Sans + Almarai"};
    static final int SELECTED = 1;

    static Font interBold, publicBold;
    static Font[] arabicBold = new Font[3], arabicRegular = new Font[3];

    public static void main(String[] args) throws Exception {
        Numerals.setArabicIndic(true);
        interBold = Font.createFont(Font.TRUETYPE_FONT, new File("res/font/inter_bold.ttf"));
        publicBold = Font.createFont(Font.TRUETYPE_FONT, new File("res/font/publicsans_bold.ttf"));
        arabicBold[0] = Font.createFont(Font.TRUETYPE_FONT, new File("res/font/plex_ar_bold.ttf"));
        arabicRegular[0] = Font.createFont(Font.TRUETYPE_FONT, new File("res/font/plex_ar_regular.ttf"));
        arabicBold[1] = Font.createFont(Font.TRUETYPE_FONT, new File("res/font/noto_ar_bold.ttf"));
        arabicRegular[1] = Font.createFont(Font.TRUETYPE_FONT, new File("res/font/noto_ar_regular.ttf"));
        arabicBold[2] = Font.createFont(Font.TRUETYPE_FONT, new File("res/font/almarai_bold.ttf"));
        arabicRegular[2] = Font.createFont(Font.TRUETYPE_FONT, new File("res/font/almarai_regular.ttf"));
        render("/downloads/settings-icons-21614.png", false);
        render("/downloads/settings-icons-21614-dark.png", true);
    }

    static int px(int dp) { return dp * SCALE; }

    /** The Arabic face of a pairing: 0 Plex, 1 Noto, 2 and 3 Almarai. */
    static int face(int pair) { return pair == 0 ? 0 : pair == 1 ? 1 : 2; }

    static Font latinName(int pair, boolean bold) {
        return (pair == 3 ? publicBold : interBold).deriveFont(bold ? 15f * SCALE : 12f * SCALE);
    }

    static void palette(boolean d) {
        dark = d;
        BG = d ? 0xFF14100F : 0xFFF7F4F2;
        CARD = d ? 0xFF1E1918 : 0xFFFFFFFF;
        INK = d ? 0xFFFCFAF9 : 0xFF17120F;
        INK2 = d ? 0xFFCFC7C3 : 0xFF4A4441;
        INK3 = d ? 0xFFB0A7A3 : 0xFF635C59;
        HAIR = d ? 0xFF2E2826 : 0xFFE7E3E1;
        TEAL = d ? 0xFF7FC0AE : 0xFF2F7D6C;
        TEAL_WASH = d ? 0xFF22302C : 0xFFEAF2EF;
        FIELD = d ? 0xFF261F1D : 0xFFF3F0EE;
    }

    static void render(String out, boolean d) throws Exception {
        palette(d);
        VectorRender.TINT = TEAL;   // the row icons follow the theme, as the app does
        int w = px(WIDTH_DP), h = px(HEIGHT_DP);
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(new Color(BG));
        g.fillRect(0, 0, w, h);

        int left = px(GUTTER_DP), right = w - px(GUTTER_DP), inner = right - left;
        int y = px(PAGE_TOP_DP);

        // ---- header: the gear, the title, and Done at the far edge
        int headerH = px(26);
        gear(g, right - px(13), y + headerH / 2);
        Font title = arabicBold[1].deriveFont(22f * SCALE);
        g.setFont(title);
        FontMetrics fm = g.getFontMetrics();
        g.setColor(new Color(INK));
        right(g, "الإعدادات", right - px(34), y + headerH / 2 + fm.getAscent() / 2 - px(3));

        Font done = arabicBold[1].deriveFont(13f * SCALE);
        g.setFont(done);
        fm = g.getFontMetrics();
        int doneW = px(12) * 2 + fm.stringWidth("تم");
        int doneH = px(8) * 2 + fm.getAscent() + fm.getDescent() - px(3);
        g.setColor(new Color(TEAL_WASH));
        g.fill(new RoundRectangle2D.Float(left, y + (headerH - doneH) / 2f, doneW, doneH, px(10), px(10)));
        g.setColor(new Color(TEAL));
        g.drawString("تم", left + px(12), y + (headerH - doneH) / 2f + px(8) + fm.getAscent() - px(3));
        y += headerH + px(16);

        // ---- the appearance card: a 13sp heading over five rows
        int padX = px(14), padY = px(12);
        Font section = arabicBold[1].deriveFont(13f * SCALE);
        g.setFont(section);
        FontMetrics sfm = g.getFontMetrics();
        int headingH = sfm.getHeight() + px(6);
        int rowH = px(ROW_H);
        int cardH = padY * 2 + headingH + rowH * 5;

        g.setColor(new Color(CARD));
        g.fill(new RoundRectangle2D.Float(left, y, inner, cardH, px(18), px(18)));

        int cardTop = y;
        int cy = y + padY;
        g.setFont(section);
        g.setColor(new Color(TEAL));
        right(g, "المظهر", right - padX - px(2), cy + sfm.getAscent());
        cy += headingH;

        cy = themeRow(g, left + padX, right - padX, cy);
        cy = fontRow(g, left + padX, right - padX, cy);
        cy = chipRow(g, left + padX, right - padX, cy, "شكل الخط", new String[]{"نسخ", "رفيع", "واضح"}, 2, 1);
        cy = chipRow(g, left + padX, right - padX, cy, "سمك الخط", new String[]{"عريض", "متوسط", "عادي"}, 1, 2);
        cy = chipRow(g, left + padX, right - padX, cy, "أول يوم في الأسبوع", new String[]{"السبت"}, 0, 3);
        y += cardH + px(12);

        // ---- the next card, cut off by the fold, so the page reads as a page
        g.setColor(new Color(CARD));
        g.fill(new RoundRectangle2D.Float(left, y, inner, px(96), px(18), px(18)));
        g.setFont(section);
        g.setColor(new Color(TEAL));
        right(g, "الأرقام", right - padX - px(2), y + padY + sfm.getAscent());

        // ---- the scrim, then the list of pairings over it
        g.setColor(new Color(0x00, 0x00, 0x00, 0x99));
        g.fillRect(0, 0, w, h);
        dialog(g, w, h, cardTop + cardH + px(14));
        g.dispose();
        ImageIO.write(img, "png", new File(out));
        System.out.println("wrote " + out);
    }

    static void right(Graphics2D g, String text, int rightEdge, int baseline) {
        g.drawString(text, rightEdge - g.getFontMetrics().stringWidth(text), baseline);
    }

    static int themeRow(Graphics2D g, int left, int right, int y) {
        int rowH = px(ROW_H);
        int mid = y + rowH / 2;
        g.setFont(arabicRegular[1].deriveFont(14f * SCALE));
        FontMetrics fm = g.getFontMetrics();
        g.setColor(new Color(INK));
        right(g, "مظهر التطبيق", right - px(30), mid + fm.getAscent() / 2 - px(3));
        icon(g, "ic_set_theme", right - px(10), mid);
        chips(g, left, mid, new String[]{"تلقائي", "داكن", "فاتح"}, dark ? 1 : 2);
        return y + rowH;
    }

    static int fontRow(Graphics2D g, int left, int right, int y) {
        int rowH = px(ROW_H);
        int mid = y + rowH / 2;
        g.setFont(arabicRegular[1].deriveFont(14f * SCALE));
        FontMetrics fm = g.getFontMetrics();
        g.setColor(new Color(INK));
        right(g, "الخط", right - px(30), mid + fm.getAscent() / 2 - px(3));
        icon(g, "ic_set_font", right - px(10), mid);

        Font chipFont = latinName(SELECTED, false);
        g.setFont(chipFont);
        fm = g.getFontMetrics();
        String value = NAMES[SELECTED];
        int chipW = px(10) * 2 + fm.stringWidth(value);
        int chipH = px(6) * 2 + fm.getAscent() + fm.getDescent() - px(3);
        g.setColor(new Color(FIELD));
        g.fill(new RoundRectangle2D.Float(left, mid - chipH / 2f, chipW, chipH, px(9), px(9)));
        g.setColor(new Color(INK2));
        g.drawString(value, left + px(10), mid - chipH / 2f + px(6) + fm.getAscent() - px(3));
        return y + rowH;
    }

    static int chipRow(Graphics2D g, int left, int right, int y, String label, String[] values,
                       int selected, int icon) {
        int rowH = px(ROW_H);
        int mid = y + rowH / 2;
        g.setFont(arabicRegular[1].deriveFont(14f * SCALE));
        FontMetrics fm = g.getFontMetrics();
        g.setColor(new Color(INK));
        right(g, label, right - px(30), mid + fm.getAscent() / 2 - px(3));
        icon(g, iconName(icon), right - px(10), mid);
        chips(g, left, mid, values, selected);
        return y + rowH;
    }

    /** The chips of one row, laid left to right from the far edge of the row. */
    static void chips(Graphics2D g, int left, int centerY, String[] values, int selected) {
        g.setFont(arabicBold[1].deriveFont(12f * SCALE));
        FontMetrics fm = g.getFontMetrics();
        int chipH = px(6) * 2 + fm.getAscent() + fm.getDescent() - px(3);
        int x = left;
        for (int i = 0; i < values.length; i++) {
            int chipW = px(10) * 2 + fm.stringWidth(values[i]);
            g.setColor(new Color(i == selected ? TEAL : FIELD));
            g.fill(new RoundRectangle2D.Float(x, centerY - chipH / 2f, chipW, chipH, px(9), px(9)));
            g.setColor(new Color(i == selected ? (dark ? 0xFF0E1A16 : 0xFFFFFFFF) : INK2));
            g.drawString(values[i], x + px(10), centerY - chipH / 2f + px(6) + fm.getAscent() - px(3));
            x += chipW + px(4);
        }
    }

    static String iconName(int which) {
        return which == 1 ? "ic_set_font" : which == 2 ? "ic_set_weight" : "ic_set_calendar";
    }

    /** A row icon, drawn from the vector file the app ships. */
    static void icon(Graphics2D g, String name, int cx, int cy) {
        VectorRender.draw(g, "res/drawable/" + name + ".xml", cx, cy, px(20));
    }

    /** A row icon, drawn as a plain mark: the app uses its own vector icons here. */
    static void mark(Graphics2D g, int cx, int cy, int which) {
        g.setColor(new Color(which == 1 ? TEAL : INK3));
        g.setStroke(new BasicStroke(1.5f * SCALE));
        int r = px(8);
        if (which == 0) {
            g.draw(new Ellipse2D.Float(cx - r, cy - r, r * 2, r * 2));
            g.fill(new java.awt.geom.Arc2D.Float(cx - r, cy - r, r * 2, r * 2, 90, 180, java.awt.geom.Arc2D.PIE));
        } else if (which == 1) {
            g.setFont(interBold.deriveFont(15f * SCALE));
            FontMetrics fm = g.getFontMetrics();
            g.drawString("A", cx - fm.stringWidth("A") / 2, cy + fm.getAscent() / 2 - px(3));
        } else if (which == 2) {
            g.draw(new Line2D.Float(cx - r, cy - px(4), cx + r, cy - px(4)));
            g.draw(new Line2D.Float(cx - r, cy + px(4), cx + r, cy + px(4)));
        } else {
            g.draw(new RoundRectangle2D.Float(cx - r, cy - r, r * 2, r * 2, px(4), px(4)));
            g.draw(new Line2D.Float(cx - r + px(3), cy - px(2), cx + r - px(3), cy - px(2)));
        }
    }

    static void gear(Graphics2D g, int cx, int cy) {
        VectorRender.draw(g, "res/drawable/ic_set_gear.xml", cx, cy, px(26));
    }

    /** A tick drawn as two strokes, because U+2713 is in none of the bundled faces. */
    static void tick(Graphics2D g, int cx, int cy) {
        g.setColor(new Color(TEAL));
        g.setStroke(new BasicStroke(2f * SCALE, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Line2D.Float(cx - px(5), cy, cx - px(1), cy + px(4)));
        g.draw(new Line2D.Float(cx - px(1), cy + px(4), cx + px(6), cy - px(5)));
    }

    static void dialog(Graphics2D g, int w, int h, int top) {
        int dialogW = px(320);
        int x = (w - dialogW) / 2;
        int padX = px(20);

        Font titleFont = arabicBold[1].deriveFont(20f * SCALE);
        Font nameFont = interBold.deriveFont(15f * SCALE);
        Font sampleFont = arabicRegular[1].deriveFont(13f * SCALE);
        Font buttonFont = arabicBold[1].deriveFont(14f * SCALE);

        FontMetrics tfm = g.getFontMetrics(titleFont);
        FontMetrics nfm = g.getFontMetrics(nameFont);
        FontMetrics sfm = g.getFontMetrics(sampleFont);
        FontMetrics bfm = g.getFontMetrics(buttonFont);

        int titleH = px(20) + tfm.getAscent() + tfm.getDescent() + px(16);
        int rowPadY = px(10);
        int rowH = rowPadY * 2 + nfm.getAscent() + nfm.getDescent() + px(3) + sfm.getAscent() + sfm.getDescent();
        int buttonsH = px(18) + bfm.getAscent() + bfm.getDescent() + px(14);
        int dialogH = titleH + rowH * NAMES.length + buttonsH;
        // it opens just under the card, so the row he tapped stays in view behind it
        int y = Math.min(Math.max(px(48), top), Math.max(px(48), h - dialogH - px(24)));

        g.setColor(new Color(dark ? 0xFF2B2927 : 0xFFFFFFFF));
        g.fill(new RoundRectangle2D.Float(x, y, dialogW, dialogH, px(6), px(6)));

        g.setFont(titleFont);
        g.setColor(new Color(INK));
        right(g, "الخط", x + dialogW - padX, y + px(20) + tfm.getAscent());
        int ry = y + titleH;

        for (int i = 0; i < NAMES.length; i++) {
            boolean on = i == SELECTED;
            int f = face(i);
            int baseline = ry + rowPadY + nfm.getAscent();

            g.setFont(nameFont);
            g.setColor(new Color(on ? TEAL : INK));
            right(g, NAMES[i], x + dialogW - px(12), baseline);

            g.setFont(sampleFont);
            g.setColor(new Color(on ? TEAL : INK3));
            String sample = "ديسمبر " + Numerals.apply("2026");
            right(g, sample, x + dialogW - px(12),
                    baseline + nfm.getDescent() + px(3) + sfm.getAscent());

            if (on) tick(g, x + px(22), ry + rowH / 2);
            ry += rowH;
            if (i < NAMES.length - 1) {
                g.setColor(new Color(HAIR));
                g.fillRect(x + px(12), ry, dialogW - px(24), Math.max(1, px(1)));
            }
        }

        g.setFont(buttonFont);
        g.setColor(new Color(TEAL));
        g.drawString("إلغاء", x + padX, y + dialogH - px(14) - bfm.getDescent());
    }
}
