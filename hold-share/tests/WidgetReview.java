import com.aly.hijricalendar.HijriCal;
import com.aly.hijricalendar.Numerals;
import com.aly.hijricalendar.Week;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/**
 * The month widget, drawn the way the layouts and WidgetSupport draw it now, in the four states he
 * asked to see: Hijri and Gregorian, Arabic and Latin. Header letters are bold at the same weight
 * as the day numbers, which is the change.
 */
public final class WidgetReview {

    static final int INK = 0xFF17120F, INK3 = 0xFF635C59, RED = 0xFFD32F2F, CARD = 0xFFFFFFFF;
    static Font arBold, latBold;
    static int today;

    public static void main(String[] args) throws Exception {
        // the widget layouts set @font/plex_ar and bold, and Plex carries Latin too, so one face
        // draws both letterings here exactly as the widget does
        arBold = Font.createFont(Font.TRUETYPE_FONT, new File("res/font/plex_ar_bold.ttf"));
        latBold = arBold;
        today = HijriCal.gregToDayNumber(2026, 12, 14);
        month("/downloads/widget-2x2-hijri-ar.png", false, true);
        month("/downloads/widget-2x2-hijri-latin.png", false, false);
        month("/downloads/widget-2x2-greg-ar.png", true, true);
        month("/downloads/widget-2x2-greg-latin.png", true, false);
    }

    static void month(String out, boolean gregorian, boolean arabic) throws Exception {
        Numerals.setArabicIndic(arabic);   // the shape of the numerals follows the language here
        int size = 960, pad = 56;
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setColor(new Color(0xFFF7F4F2));
        g.fillRect(0, 0, size, size);
        g.setColor(new Color(CARD));
        g.fillRoundRect(0, 0, size, size, (int) (size * 0.2), (int) (size * 0.2));

        int[] greg = HijriCal.dayNumberToGreg(today);
        int[] h = HijriCal.fromDayNumber(today);
        int monthStart, length;
        String title;
        if (gregorian) {
            monthStart = HijriCal.gregToDayNumber(greg[0], greg[1], 1);
            length = HijriCal.gregMonthLength(greg[0], greg[1]);
            title = HijriCal.gregMonthName(greg[1], arabic) + " " + digits(String.valueOf(greg[0]), arabic);
        } else {
            monthStart = HijriCal.toDayNumber(h[0], h[1], 1);
            length = HijriCal.monthLength(h[0], h[1]);
            title = HijriCal.hijriMonthName(h[1], arabic) + " " + digits(String.valueOf(h[0]), arabic)
                    + (arabic ? " هـ" : " AH");
        }
        int first = 6;   // Saturday, the app's default for Egypt
        double k = size / 480.0;

        g.setFont(face(arabic).deriveFont((float) (52 * k)));
        FontMetrics fm = g.getFontMetrics();
        g.setColor(new Color(RED));
        g.drawString(title, size - pad - fm.stringWidth(title), pad + fm.getAscent());

        int headerTop = pad + (int) (76 * k);
        g.setFont(face(arabic).deriveFont((float) (36.4 * k)));   // 10sp bold, as the layouts now say
        fm = g.getFontMetrics();
        g.setColor(new Color(INK));   // the same ink as the day numbers
        for (int i = 0; i < 7; i++) {
            String letter = HijriCal.weekdayInitial(Week.weekdayAt(first, i), arabic);
            int cx = pad + (size - 2 * pad) * (6 - i) / 6;
            g.drawString(letter, cx - fm.stringWidth(letter) / 2, headerTop + fm.getAscent());
        }

        int offset = Week.offset(HijriCal.weekday(monthStart), first);
        int rows = (offset + length + 6) / 7;
        int gridTop = headerTop + (int) (52 * k);
        int rowHeight = (size - pad - gridTop) / rows;
        g.setFont(face(arabic).deriveFont((float) (40 * k)));   // 11sp bold, the day numbers
        fm = g.getFontMetrics();
        for (int i = 0; i < length; i++) {
            int cell = i + offset;
            int row = cell / 7, col = cell % 7;
            int dayNumber = monthStart + i;
            String label = digits(String.valueOf(gregorian
                    ? HijriCal.dayNumberToGreg(dayNumber)[2] : i + 1), arabic);
            int cx = pad + (size - 2 * pad) * (6 - col) / 6;
            int cy = gridTop + row * rowHeight + rowHeight / 2;
            g.setColor(new Color(INK));
            g.drawString(label, cx - fm.stringWidth(label) / 2, cy + fm.getAscent() / 2 - 6);
        }
        g.dispose();
        ImageIO.write(img, "png", new File(out));
        System.out.println("wrote " + out);
    }

    static Font face(boolean arabic) { return arabic ? arBold : latBold; }

    static String digits(String value, boolean arabic) {
        if (!arabic) return value;
        return Numerals.apply(value);
    }
}
