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
 * Studies of the two screens this release changes: the iPhone-style month widget and the in-app
 * month card with Gregorian leading. Drawn from the app's own date engine, its own strings and its
 * own colours, at 4x. These are studies, not screenshots: the phone draws the real thing.
 */
public final class MonthPreview {
    static final int RED = Palette.MONTH_RED_LIGHT;
    static final int INK = 0xFF17120F, INK2 = 0xFF4A4441, INK3 = 0xFF635C59;
    static final int TEAL = 0xFF2F7D6C, TEAL_WASH = 0xFFEAF2EF, CARD = 0xFFFFFFFF, BG = 0xFFF7F4F2;

    static Font arabic, latin;

    public static void main(String[] args) throws Exception {
        Numerals.setArabicIndic(true);
        // the face the app ships now: IBM Plex Sans Arabic, bundled under the SIL Open Font License
        arabic = Font.createFont(Font.TRUETYPE_FONT, new File("res/font/plex_ar_regular.ttf"));
        latin = Font.createFont(Font.TRUETYPE_FONT,
                new File("/usr/share/fonts/truetype/liberation2/LiberationSans-Bold.ttf"));

        int today = HijriCal.gregToDayNumber(2026, 12, 14);
        widget("/downloads/widget-month-greg-21614.png", today, true);
        widget("/downloads/widget-month-hijri-21614.png", today, false);
        monthCard("/downloads/month-view-21614.png", today, false);
        monthCard("/downloads/month-view-21614-dark.png", today, true);
        System.out.println("done");
    }

    // ---------- the widget

    static void widget(String out, int today, boolean gregorian) throws Exception {
        int size = 480, pad = 28;
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        aa(g);
        g.setColor(new Color(BG));
        g.fillRect(0, 0, size, size);
        g.setColor(new Color(CARD));
        g.fill(new RoundRectangle2D.Float(0, 0, size, size, 96, 96));

        int[] greg = HijriCal.dayNumberToGreg(today);
        int[] h = HijriCal.fromDayNumber(today);
        int monthStart;
        int length;
        String title;
        if (gregorian) {
            monthStart = HijriCal.gregToDayNumber(greg[0], greg[1], 1);
            length = HijriCal.gregMonthLength(greg[0], greg[1]);
            title = HijriCal.gregMonthName(greg[1], true) + " " + greg[0];
        } else {
            monthStart = HijriCal.toDayNumber(h[0], h[1], 1);
            length = HijriCal.monthLength(h[0], h[1]);
            title = HijriCal.hijriMonthName(h[1], true) + " " + h[0] + " هـ";
        }
        int first = 6; // Saturday, the app's default for Egypt

        g.setFont(arabic.deriveFont(52f));
        FontMetrics fm = g.getFontMetrics();
        g.setColor(new Color(RED));
        String shown = Numerals.apply(title);
        g.drawString(shown, size - pad - fm.stringWidth(shown), pad + fm.getAscent());

        int headerTop = pad + 76;
        g.setFont(arabic.deriveFont(30f));
        fm = g.getFontMetrics();
        g.setColor(new Color(INK3));
        for (int i = 0; i < 7; i++) {
            String letter = HijriCal.weekdayInitial(Week.weekdayAt(first, i), true);
            int cx = pad + (size - 2 * pad) * (6 - i) / 6;   // right to left
            g.drawString(letter, cx - fm.stringWidth(letter) / 2, headerTop + fm.getAscent());
        }

        int offset = Week.offset(HijriCal.weekday(monthStart), first);
        int rows = (offset + length + 6) / 7;
        int gridTop = headerTop + 46;
        int rowHeight = (size - pad - gridTop) / rows;
        g.setFont(arabic.deriveFont(40f));
        fm = g.getFontMetrics();
        for (int i = 0; i < length; i++) {
            int cell = i + offset;
            int row = cell / 7, col = cell % 7;
            int dayNumber = monthStart + i;
            String label = Numerals.apply(String.valueOf(gregorian
                    ? HijriCal.dayNumberToGreg(dayNumber)[2] : i + 1));
            int cx = pad + (size - 2 * pad) * (6 - col) / 6;
            int cy = gridTop + row * rowHeight + rowHeight / 2;
            if (dayNumber == today) {
                int d = 52;
                g.setColor(new Color(RED));
                g.fill(new Ellipse2D.Float(cx - d / 2f, cy - d / 2f, d, d));
                g.setColor(Color.WHITE);
            } else {
                g.setColor(new Color(INK));
            }
            g.drawString(label, cx - fm.stringWidth(label) / 2, cy + fm.getAscent() / 2 - 6);
        }
        g.dispose();
        ImageIO.write(img, "png", new File(out));
        System.out.println("wrote " + out);
    }

    // ---------- the in-app month card

    static void monthCard(String out, int today, boolean dark) throws Exception {
        // the app's own dark palette, the values it paints with
        int bg = dark ? 0xFF14100F : BG;
        int card = dark ? 0xFF1E1918 : CARD;
        int ink = dark ? 0xFFFCFAF9 : INK;
        int ink2 = dark ? 0xFFCFC7C3 : INK2;
        int ink3 = dark ? 0xFFB0A7A3 : INK3;
        int teal = dark ? 0xFF7FC0AE : TEAL;
        int tealWash = dark ? 0xFF22302C : TEAL_WASH;
        int onTeal = dark ? 0xFF0E1A16 : 0xFFFFFFFF;
        int hijriText = dark ? Palette.HIJRI_TODAY_TEXT_DARK : Palette.HIJRI_TODAY_TEXT_LIGHT;
        int hijriWash = dark ? Palette.HIJRI_TODAY_WASH_DARK : Palette.HIJRI_TODAY_WASH_LIGHT;
        int width = 760, pad = 40, cardPad = 36;
        int[] greg = HijriCal.dayNumberToGreg(today);
        int monthStart = HijriCal.gregToDayNumber(greg[0], greg[1], 1);
        int length = HijriCal.gregMonthLength(greg[0], greg[1]);
        int offset = Week.offset(HijriCal.weekday(monthStart), 6);
        int rows = (offset + length + 6) / 7;
        int cellH = 104;
        int height = pad * 2 + cardPad * 2 + 160 + 96 + 50 + rows * cellH + 24;

        BufferedImage img = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        aa(g);
        g.setColor(new Color(bg));
        g.fillRect(0, 0, width, height);
        g.setColor(new Color(card));
        g.fill(new RoundRectangle2D.Float(pad, pad, width - 2 * pad, height - 2 * pad, 40, 40));

        int left = pad + cardPad, right = width - pad - cardPad, inner = right - left;

        g.setFont(arabic.deriveFont(64f));
        FontMetrics fm = g.getFontMetrics();
        String title = Numerals.apply(HijriCal.gregMonthName(greg[1], true) + " " + greg[0]);
        g.setColor(new Color(ink));
        g.drawString(title, left + (inner - fm.stringWidth(title)) / 2, pad + cardPad + fm.getAscent());

        int[] first = HijriCal.fromDayNumber(monthStart);
        int[] last = HijriCal.fromDayNumber(monthStart + length - 1);
        String hijri = first[1] == last[1]
                ? HijriCal.hijriMonthName(first[1], true) + " " + first[0] + " هـ"
                : HijriCal.hijriMonthName(first[1], true) + " و" + HijriCal.hijriMonthName(last[1], true)
                        + " " + first[0] + " هـ";
        g.setFont(arabic.deriveFont(32f));
        fm = g.getFontMetrics();
        g.setColor(new Color(ink2));
        String sub = Numerals.apply(hijri);
        g.drawString(sub, left + (inner - fm.stringWidth(sub)) / 2, pad + cardPad + 116);

        int navTop = pad + cardPad + 160;
        g.setFont(arabic.deriveFont(34f));
        fm = g.getFontMetrics();
        String[] chips = {"السابق", "النهارده", "التالي"};
        int chipW = 150, gap = 18;
        int totalW = 3 * chipW + 2 * gap;
        int cx0 = left + (inner - totalW) / 2;
        for (int i = 0; i < 3; i++) {
            int x = cx0 + i * (chipW + gap);
            g.setColor(new Color(tealWash));
            g.fill(new RoundRectangle2D.Float(x, navTop, chipW, 60, 24, 24));
            g.setColor(new Color(teal));
            g.drawString(chips[i], x + (chipW - fm.stringWidth(chips[i])) / 2, navTop + 42);
        }

        int headerTop = navTop + 96;
        g.setFont(arabic.deriveFont(24f));
        fm = g.getFontMetrics();
        g.setColor(new Color(ink3));
        for (int i = 0; i < 7; i++) {
            String label = HijriCal.weekdayShort(Week.weekdayAt(6, i), true);
            int cx = left + inner * (6 - i) / 6;
            g.drawString(label, cx - fm.stringWidth(label) / 2, headerTop + fm.getAscent());
        }

        int gridTop = headerTop + 50;
        for (int i = 0; i < length; i++) {
            int cell = i + offset;
            int row = cell / 7, col = cell % 7;
            int dayNumber = monthStart + i;
            int cx = left + inner * (6 - col) / 6;
            int cy = gridTop + row * cellH + cellH / 2;
            int[] gh = HijriCal.dayNumberToGreg(dayNumber);
            int[] hh = HijriCal.fromDayNumber(dayNumber);
            boolean isToday = dayNumber == today;
            g.setFont(arabic.deriveFont(isToday ? 36f : 34f));
            FontMetrics big = g.getFontMetrics();
            String bigText = Numerals.apply(String.valueOf(gh[2]));
            if (isToday) {
                int d = 74;
                g.setColor(new Color(teal));
                g.fill(new Ellipse2D.Float(cx - d / 2f, cy - d / 2f - 12, d, d));
                g.setColor(Color.WHITE);
            } else {
                g.setColor(new Color(ink));
            }
            g.drawString(bigText, cx - big.stringWidth(bigText) / 2, cy - 12 + big.getAscent() / 2 - 4);
            g.setFont(arabic.deriveFont(24f));
            FontMetrics small = g.getFontMetrics();
            String smallText = Numerals.apply(String.valueOf(hh[2]));
            if (isToday) {
                // the Hijri half of today, on its warm sand wash
                // the pill is the small line's own height, as the app draws it
                int w = small.stringWidth(smallText) + 18, hgt = 26;
                g.setColor(new Color(hijriWash));
                g.fill(new RoundRectangle2D.Float(cx - w / 2f, cy + 44 - hgt / 2f, w, hgt, 9, 9));
                g.setColor(new Color(hijriText));
            } else {
                g.setColor(new Color(ink3));
            }
            g.drawString(smallText, cx - small.stringWidth(smallText) / 2, cy + 52);
        }

        g.dispose();
        ImageIO.write(img, "png", new File(out));
        System.out.println("wrote " + out);
    }

    static void aa(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
    }
}
