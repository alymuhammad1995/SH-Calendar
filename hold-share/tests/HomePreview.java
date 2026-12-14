import com.aly.hijricalendar.HijriCal;
import com.aly.hijricalendar.Numerals;
import com.aly.hijricalendar.Palette;
import com.aly.hijricalendar.Week;
import java.awt.*;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/**
 * The screen the app opens on, top of the page, as 2.16.14 draws it: the title, today's card, the
 * month card with Gregorian leading, and the top of the converter card at the fold.
 *
 * A study drawn from the app's own engine, strings, colours and bundled fonts, at 2x. The phone
 * draws the real thing.
 */
public final class HomePreview {
    static final int SCALE = 2;                 // 2 px per dp
    static final int WIDTH_DP = 412, HEIGHT_DP = 892, GUTTER_DP = 18;
    static final int PAGE_TOP_DP = 26;

    static Font plex, plexBold, interBold;
    static int BG, CARD, INK, INK2, INK3, TEAL, TEAL_WASH, TEAL_TEXT, FIELD;
    static boolean dark;
    static int today;

    public static void main(String[] args) throws Exception {
        Numerals.setArabicIndic(true);
        plex = Font.createFont(Font.TRUETYPE_FONT, new File("res/font/noto_ar_regular.ttf"));
        plexBold = Font.createFont(Font.TRUETYPE_FONT, new File("res/font/noto_ar_bold.ttf"));
        interBold = Font.createFont(Font.TRUETYPE_FONT, new File("res/font/inter_bold.ttf"));
        today = HijriCal.gregToDayNumber(2026, 12, 14);
        render("/downloads/home-21614.png", false);
        render("/downloads/home-21614-dark.png", true);
    }

    static int px(int dp) { return dp * SCALE; }

    static void palette(boolean d) {
        dark = d;
        BG = d ? 0xFF14100F : 0xFFF7F4F2;
        CARD = d ? 0xFF1E1918 : 0xFFFFFFFF;
        INK = d ? 0xFFFCFAF9 : 0xFF17120F;
        INK2 = d ? 0xFFCFC7C3 : 0xFF4A4441;
        INK3 = d ? 0xFFB0A7A3 : 0xFF635C59;
        TEAL = d ? 0xFF7FC0AE : 0xFF2F7D6C;
        TEAL_WASH = d ? 0xFF22302C : 0xFFEAF2EF;
        TEAL_TEXT = d ? 0xFF7FC0AE : 0xFF2A6F60;
        FIELD = d ? 0xFF261F1D : 0xFFF3F0EE;
    }

    static void render(String out, boolean d) throws Exception {
        palette(d);
        int w = px(WIDTH_DP), h = px(HEIGHT_DP);
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(new Color(BG));
        g.fillRect(0, 0, w, h);

        int left = px(GUTTER_DP), right = w - px(GUTTER_DP), inner = right - left;
        int y = px(PAGE_TOP_DP);

        // ---- title block: the name, the line under it, the settings chip at the other edge
        g.setFont(interBold.deriveFont(26f * SCALE));
        FontMetrics fm = g.getFontMetrics();
        g.setColor(new Color(INK));
        g.drawString("SH-Calendar", right - fm.stringWidth("SH-Calendar"), y + fm.getAscent());
        g.setFont(plex.deriveFont(12f * SCALE));
        fm = g.getFontMetrics();
        g.setColor(new Color(INK2));
        String sub = "تقويم أم القرى";
        g.drawString(sub, right - fm.stringWidth(sub), y + px(26) + px(2) + fm.getAscent());

        g.setFont(plexBold.deriveFont(12f * SCALE));
        FontMetrics chip = g.getFontMetrics();
        String chipText = "الإعدادات";
        int chipH = px(7) * 2 + chip.getAscent() + chip.getDescent();
        int chipW = px(10) * 2 + px(16) + px(6) + chip.stringWidth(chipText);
        int chipTop = y + px(8);
        g.setColor(new Color(TEAL_WASH));
        g.fill(new RoundRectangle2D.Float(left, chipTop, chipW, chipH, px(10), px(10)));
        // the gear, drawn as the small ring the icon reads as at this size
        int gx = left + px(10) + px(8), gy = chipTop + chipH / 2;
        g.setColor(new Color(TEAL));
        g.setStroke(new BasicStroke(1.6f * SCALE));
        g.draw(new Ellipse2D.Float(gx - px(7), gy - px(7), px(14), px(14)));
        g.fill(new Ellipse2D.Float(gx - px(2), gy - px(2), px(4), px(4)));
        g.drawString(chipText, left + px(10) + px(16) + px(6),
                chipTop + chipH / 2 + chip.getAscent() / 2 - px(2));

        y += px(14 + 26 + 20);

        // ---- today's card
        int[] hh = HijriCal.fromDayNumber(today);
        int[] gg = HijriCal.dayNumberToGreg(today);
        int cardH = px(16) * 2 + px(16) + px(30) + px(20);
        card(g, left, y, inner, cardH);
        int ty = y + px(16);
        g.setFont(plex.deriveFont(12f * SCALE));
        fm = g.getFontMetrics();
        g.setColor(new Color(INK3));
        g.drawString("النهارده", right - px(16) - fm.stringWidth("النهارده"), ty + fm.getAscent());
        ty += px(4 + 18);
        g.setFont(plexBold.deriveFont(21f * SCALE));
        fm = g.getFontMetrics();
        g.setColor(new Color(INK));
        String big = HijriCal.weekdayName(today, true) + " " + HijriCal.formatHijri(hh, true);
        g.drawString(big, right - px(16) - fm.stringWidth(big), ty + fm.getAscent());
        ty += px(4 + 28);
        g.setFont(plex.deriveFont(13f * SCALE));
        fm = g.getFontMetrics();
        g.setColor(new Color(INK2));
        String greg = HijriCal.formatGreg(gg, true);
        g.drawString(greg, right - px(16) - fm.stringWidth(greg), ty + fm.getAscent());
        y += cardH + px(12);

        // ---- the month card
        y = monthCard(g, left, right, inner, y);

        // ---- the top of the converter card, cut at the fold
        int rest = h - y;
        if (rest > px(20)) {
            g.setColor(new Color(CARD));
            g.fill(new RoundRectangle2D.Float(left, y, inner, rest + px(40), px(20), px(20)));
            g.setFont(plexBold.deriveFont(18f * SCALE));
            fm = g.getFontMetrics();
            g.setColor(new Color(INK));
            String t = "تحويل التاريخ";
            g.drawString(t, right - px(16) - fm.stringWidth(t), y + px(16) + fm.getAscent());
            int tabsTop = y + px(16) + px(30);
            int tabsW = inner - px(32);
            g.setColor(new Color(TEAL_WASH));
            g.fill(new RoundRectangle2D.Float(left + px(16), tabsTop, tabsW, px(38), px(12), px(12)));
            g.setFont(plexBold.deriveFont(12f * SCALE));
            fm = g.getFontMetrics();
            String tabA = "من هجري لميلادي", tabB = "من ميلادي لهجري";
            g.setColor(new Color(TEAL_TEXT));
            g.drawString(tabA, right - px(16) - tabsW / 4 - fm.stringWidth(tabA) / 2,
                    tabsTop + px(19) + fm.getAscent() / 2 - px(2));
            g.setColor(new Color(INK2));
            g.drawString(tabB, right - px(16) - tabsW * 3 / 4 - fm.stringWidth(tabB) / 2,
                    tabsTop + px(19) + fm.getAscent() / 2 - px(2));
        }
        g.dispose();
        ImageIO.write(img, "png", new File(out));
        System.out.println("wrote " + out);
    }

    static void card(Graphics2D g, int x, int y, int w, int h) {
        g.setColor(new Color(CARD));
        g.fill(new RoundRectangle2D.Float(x, y, w, h, px(20), px(20)));
    }

    static int monthCard(Graphics2D g, int left, int right, int inner, int y) {
        int[] gg = HijriCal.dayNumberToGreg(today);
        int monthStart = HijriCal.gregToDayNumber(gg[0], gg[1], 1);
        int length = HijriCal.gregMonthLength(gg[0], gg[1]);
        int first = 6;
        int offset = Week.offset(HijriCal.weekday(monthStart), first);
        int rows = (offset + length + 6) / 7;
        int cellH = px(46);
        int height = px(16) * 2 + px(34) + px(24) + px(46) + px(34) + rows * cellH + px(6);
        card(g, left, y, inner, height);

        int cx = right - px(16), top = y + px(16);
        g.setFont(plexBold.deriveFont(22f * SCALE));
        FontMetrics fm = g.getFontMetrics();
        g.setColor(new Color(INK));
        String title = Numerals.apply(HijriCal.gregMonthName(gg[1], true) + " " + gg[0]);
        g.drawString(title, cx - (inner - px(32) - fm.stringWidth(title)) / 2 - 0, top + fm.getAscent());
        top += px(34);

        int[] firstH = HijriCal.fromDayNumber(monthStart);
        int[] lastH = HijriCal.fromDayNumber(monthStart + length - 1);
        String hijri = firstH[1] == lastH[1]
                ? HijriCal.hijriMonthName(firstH[1], true) + " " + firstH[0] + " هـ"
                : HijriCal.hijriMonthName(firstH[1], true) + " و" + HijriCal.hijriMonthName(lastH[1], true)
                        + " " + firstH[0] + " هـ";
        g.setFont(plex.deriveFont(12f * SCALE));
        fm = g.getFontMetrics();
        g.setColor(new Color(INK2));
        String hs = Numerals.apply(hijri);
        g.drawString(hs, cx - (inner - px(32) - fm.stringWidth(hs)) / 2, top + fm.getAscent());
        top += px(24);

        // the three nav chips
        g.setFont(plexBold.deriveFont(13f * SCALE));
        fm = g.getFontMetrics();
        String[] chips = {"السابق", "النهارده", "التالي"};
        int chipW = px(84), gap = px(8);
        int totalW = 3 * chipW + 2 * gap;
        int startX = cx - px(16) - totalW;
        for (int i = 0; i < 3; i++) {
            int x = startX + (2 - i) * (chipW + gap);
            g.setColor(new Color(TEAL_WASH));
            g.fill(new RoundRectangle2D.Float(x, top, chipW, px(30), px(10), px(10)));
            g.setColor(new Color(TEAL));
            g.drawString(chips[i], x + (chipW - fm.stringWidth(chips[i])) / 2,
                    top + px(30) / 2 + fm.getAscent() / 2 - px(3));
        }
        top += px(46);

        g.setFont(plex.deriveFont(11f * SCALE));
        fm = g.getFontMetrics();
        g.setColor(new Color(INK3));
        float cw = (inner - px(32)) / 7f;
        for (int i = 0; i < 7; i++) {
            String label = HijriCal.weekdayShort(Week.weekdayAt(first, i), true);
            float colX = cx - cw * (i + 0.5f);
            g.drawString(label, colX - fm.stringWidth(label) / 2f, top + fm.getAscent());
        }
        top += px(34);

        for (int i = 0; i < length; i++) {
            int cell = i + offset;
            int row = cell / 7, col = cell % 7;
            int dayNumber = monthStart + i;
            int colX = Math.round(cx - cw * (col + 0.5f));
            int cy = top + row * cellH + cellH / 2;
            int[] dh = HijriCal.dayNumberToGreg(dayNumber);
            int[] dhh = HijriCal.fromDayNumber(dayNumber);
            boolean isToday = dayNumber == today;
            g.setFont(plexBold.deriveFont((isToday ? 16f : 15f) * SCALE));
            FontMetrics b = g.getFontMetrics();
            String big = Numerals.apply(String.valueOf(dh[2]));
            if (isToday) {
                int dd = px(36);
                g.setColor(new Color(TEAL));
                g.fill(new Ellipse2D.Float(colX - dd / 2f, cy - dd / 2f - px(6), dd, dd));
                g.setColor(new Color(dark ? 0xFF0E1A16 : 0xFFFFFFFF));
            } else {
                g.setColor(new Color(INK));
            }
            g.drawString(big, colX - b.stringWidth(big) / 2, cy - px(6) + b.getAscent() / 2 - px(2));
            g.setFont(plex.deriveFont(10f * SCALE));
            FontMetrics sm = g.getFontMetrics();
            String small = Numerals.apply(String.valueOf(dhh[2]));
            if (isToday) {
                int pw = sm.stringWidth(small) + px(8), ph = px(13);
                g.setColor(new Color(dark ? Palette.HIJRI_TODAY_WASH_DARK : Palette.HIJRI_TODAY_WASH_LIGHT));
                g.fill(new RoundRectangle2D.Float(colX - pw / 2f, cy + px(16) - ph / 2f, pw, ph, px(5), px(5)));
                g.setColor(new Color(dark ? Palette.HIJRI_TODAY_TEXT_DARK : Palette.HIJRI_TODAY_TEXT_LIGHT));
            } else {
                g.setColor(new Color(INK3));
            }
            g.drawString(small, colX - sm.stringWidth(small) / 2, cy + px(16) + sm.getAscent() / 2 - px(1));
        }
        return y + height + px(12);
    }
}
