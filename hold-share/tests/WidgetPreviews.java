import com.aly.hijricalendar.HijriCal;
import com.aly.hijricalendar.Numerals;
import com.aly.hijricalendar.Palette;
import com.aly.hijricalendar.Phrases;
import com.aly.hijricalendar.Week;
import java.awt.*;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/**
 * The widget picker's preview images, drawn at twice the size they used to be.
 *
 * The picker shows a preview at whatever size the launcher decides, which on a 4x phone is larger
 * than the old 480px pictures, so they were being stretched. Everything here is drawn from the
 * app's own date engine, strings and colours, at 2x the old sizes: 960 for the month, 752 for the
 * square and 1480x360 for the strip. A launcher now always shrinks them.
 *
 * Run from the project root:  java -cp <classes> WidgetPreviews
 */
public final class WidgetPreviews {
    static final int RED = Palette.MONTH_RED_LIGHT;
    static final int INK = 0xFF17120F, INK2 = 0xFF4A4441, INK3 = 0xFF635C59;
    static final int CARD = 0xFFFFFFFF, BG = 0xFFF7F4F2;
    static final String OUT = "res/drawable-nodpi/";

    static Font arabic, arabicBold;
    static int today;

    public static void main(String[] args) throws Exception {
        Numerals.setArabicIndic(true);
        arabic = Font.createFont(Font.TRUETYPE_FONT, new File("res/font/noto_ar_regular.ttf"));
        arabicBold = Font.createFont(Font.TRUETYPE_FONT, new File("res/font/noto_ar_bold.ttf"));
        today = HijriCal.gregToDayNumber(2026, 12, 14);
        month("widget_preview_month.png", false, 960, 56);
        month("widget_preview_month_greg.png", true, 960, 56);
        square("widget_preview_square.png", false, 752);
        square("widget_preview_square_greg.png", true, 752);
        strip("widget_preview_strip.png", false, 1480, 360);
        strip("widget_preview_strip_greg.png", true, 1480, 360);
    }

    static void aa(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
    }

    static Graphics2D card(Graphics2D g, int w, int h, double radius) {
        g.setColor(new Color(BG));
        g.fillRect(0, 0, w, h);
        g.setColor(new Color(CARD));
        g.fill(new RoundRectangle2D.Float(0, 0, w, h, (float) radius, (float) radius));
        return g;
    }

    static void month(String name, boolean gregorian, int size, int pad) throws Exception {
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        aa(g);
        card(g, size, size, size * 0.2);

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
        int first = 6;   // Saturday, the app's default for Egypt
        double k = size / 480.0;   // the old previews were drawn on a 480px grid

        g.setFont(arabic.deriveFont((float) (52 * k)));
        FontMetrics fm = g.getFontMetrics();
        g.setColor(new Color(RED));
        String shown = Numerals.apply(title);
        g.drawString(shown, size - pad - fm.stringWidth(shown), pad + fm.getAscent());

        int headerTop = pad + (int) (76 * k);
        g.setFont(arabicBold.deriveFont((float) (36.4 * k)));
        fm = g.getFontMetrics();
        g.setColor(new Color(INK));
        for (int i = 0; i < 7; i++) {
            String letter = HijriCal.weekdayInitial(Week.weekdayAt(first, i), true);
            int cx = pad + (size - 2 * pad) * (6 - i) / 6;
            g.drawString(letter, cx - fm.stringWidth(letter) / 2, headerTop + fm.getAscent());
        }

        int offset = Week.offset(HijriCal.weekday(monthStart), first);
        int rows = (offset + length + 6) / 7;
        int gridTop = headerTop + (int) (46 * k);
        int rowHeight = (size - pad - gridTop) / rows;
        g.setFont(arabicBold.deriveFont((float) (40 * k)));   // the day numbers are bold in the layout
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
                int d = (int) (52 * k);
                g.setColor(new Color(RED));
                g.fill(new Ellipse2D.Float(cx - d / 2f, cy - d / 2f, d, d));
                g.setColor(Color.WHITE);
            } else {
                g.setColor(new Color(INK));
            }
            g.drawString(label, cx - fm.stringWidth(label) / 2, cy + fm.getAscent() / 2 - (int) (6 * k));
        }
        g.dispose();
        ImageIO.write(img, "png", new File(OUT + name));
        System.out.println("wrote " + OUT + name);
    }

    static void square(String name, boolean gregorian, int size) throws Exception {
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        aa(g);
        card(g, size, size, size * 0.2);

        int[] greg = HijriCal.dayNumberToGreg(today);
        int[] h = HijriCal.fromDayNumber(today);
        double k = size / 376.0;

        String weekday = HijriCal.weekdayLabel(HijriCal.weekday(today), true);
        String day = Numerals.apply(String.valueOf(gregorian ? greg[2] : h[2]));
        String month = Numerals.apply(gregorian
                ? HijriCal.gregMonthName(greg[1], true) + " " + greg[0]
                : HijriCal.hijriMonthName(h[1], true) + " " + h[0] + " هـ");

        g.setFont(arabic.deriveFont((float) (30 * k)));
        FontMetrics fm = g.getFontMetrics();
        g.setColor(new Color(INK3));
        g.drawString(weekday, size / 2 - fm.stringWidth(weekday) / 2, (int) (size * 0.28));

        g.setFont(arabic.deriveFont((float) (130 * k)));
        fm = g.getFontMetrics();
        g.setColor(new Color(INK));
        g.drawString(day, size / 2 - fm.stringWidth(day) / 2, (int) (size * 0.60));

        g.setFont(arabic.deriveFont((float) (32 * k)));
        fm = g.getFontMetrics();
        g.setColor(new Color(INK2));
        g.drawString(month, size / 2 - fm.stringWidth(month) / 2, (int) (size * 0.85));
        g.dispose();
        ImageIO.write(img, "png", new File(OUT + name));
        System.out.println("wrote " + OUT + name);
    }

    static void strip(String name, boolean gregorian, int w, int h) throws Exception {
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        aa(g);
        card(g, w, h, h * 0.28);

        int[] greg = HijriCal.dayNumberToGreg(today);
        int[] hh = HijriCal.fromDayNumber(today);
        double k = w / 740.0;

        String weekday = HijriCal.weekdayLabel(HijriCal.weekday(today), true);
        String line = weekday + Phrases.mid(true)
                + (gregorian ? HijriCal.formatGreg(greg, true) : HijriCal.formatHijri(hh, true));

        g.setFont(arabic.deriveFont((float) (46 * k)));
        FontMetrics fm = g.getFontMetrics();
        g.setColor(new Color(INK));
        g.drawString(line, w / 2 - fm.stringWidth(line) / 2, h / 2 + fm.getAscent() / 2 - (int) (8 * k));
        g.dispose();
        ImageIO.write(img, "png", new File(OUT + name));
        System.out.println("wrote " + OUT + name);
    }
}
