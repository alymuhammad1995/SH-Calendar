import com.aly.hijricalendar.HijriCal;
import com.aly.hijricalendar.Numerals;
import com.aly.hijricalendar.Week;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/**
 * The month widget drawn to scale: every size here is the dp the layouts actually use, so a
 * 110dp render is what the widget looks like at its declared minimum and a 155dp render is what a
 * 2x2 gets on a four-column phone.
 *
 * The header letters take the size Android's auto-size would give them: the largest size at or
 * below 10sp whose widest letter still fits inside one column of the grid.
 */
public final class WidgetDpRender {

    static final int INK = 0xFF17120F, RED = 0xFFD32F2F, CARD = 0xFFFFFFFF, BG = 0xFFF7F4F2;
    static final int PAD_DP = 7, TITLE_SP = 13, HEADER_MAX_SP = 10, HEADER_MIN_SP = 7, NUMBER_SP = 11;
    static Font plex;

    public static void main(String[] args) throws Exception {
        plex = Font.createFont(Font.TRUETYPE_FONT, new File("res/font/plex_ar_bold.ttf"));
        int s = 6;   // pixels per dp
        SCALE = s;
        month("/downloads/widget-155dp-hijri-ar.png", false, true, 155, s);
        month("/downloads/widget-155dp-hijri-latin.png", false, false, 155, s);
        month("/downloads/widget-155dp-greg-ar.png", true, true, 155, s);
        month("/downloads/widget-155dp-greg-latin.png", true, false, 155, s);
        month("/downloads/widget-110dp-hijri-ar.png", false, true, 110, s);
        month("/downloads/widget-110dp-greg-ar.png", true, true, 110, s);
    }

    static int SCALE = 6;   // pixels per dp, set once in main

    /** A font at a sp size, in the pixels this render draws a dp with. */
    static Font at(float sp) { return plex.deriveFont(sp * SCALE); }

    /** The size Android's auto-size lands on: biggest size not over the cap that fits the column. */
    static float headerSize(Graphics2D g, boolean arabic, double cellWidthDp) {
        for (float sp = HEADER_MAX_SP; sp >= HEADER_MIN_SP; sp -= 0.5f) {
            g.setFont(at(sp));
            FontMetrics fm = g.getFontMetrics();
            double widest = 0;
            for (int i = 0; i < 7; i++) {
                String letter = HijriCal.weekdayInitial(Week.weekdayAt(6, i), arabic);
                widest = Math.max(widest, fm.stringWidth(letter));
            }
            if (widest / SCALE <= cellWidthDp) return sp;   // measured in px, compared in dp
        }
        return HEADER_MIN_SP;
    }

    static void month(String out, boolean gregorian, boolean arabic, int widthDp, int s) throws Exception {
        Numerals.setArabicIndic(arabic);
        int w = widthDp * s;
        BufferedImage img = new BufferedImage(w, w, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setColor(new Color(BG)); g.fillRect(0, 0, w, w);
        g.setColor(new Color(CARD));
        g.fillRoundRect(0, 0, w, w, 22 * s, 22 * s);

        int pad = PAD_DP * s;
        int today = HijriCal.gregToDayNumber(2026, 12, 14);
        int[] greg = HijriCal.dayNumberToGreg(today);
        int[] h = HijriCal.fromDayNumber(today);
        int monthStart, length;
        String title;
        if (gregorian) {
            monthStart = HijriCal.gregToDayNumber(greg[0], greg[1], 1);
            length = HijriCal.gregMonthLength(greg[0], greg[1]);
            title = HijriCal.gregMonthName(greg[1], arabic) + " " + Numerals.apply(String.valueOf(greg[0]));
            if (!arabic) title = title.toUpperCase();
        } else {
            monthStart = HijriCal.toDayNumber(h[0], h[1], 1);
            length = HijriCal.monthLength(h[0], h[1]);
            title = HijriCal.hijriMonthName(h[1], arabic) + " " + Numerals.apply(String.valueOf(h[0]))
                    + (arabic ? " ه" : " AH");
        }

        // title: 13sp bold, red, on the leading edge of the card
        g.setFont(at(TITLE_SP)); FontMetrics fm = g.getFontMetrics();
        g.setColor(new Color(RED));
        int titleTop = pad;
        int titleBottom = titleTop + fm.getAscent() + fm.getDescent();
        g.drawString(title, arabic ? w - pad - fm.stringWidth(title) : pad, titleTop + fm.getAscent());

        int headerTop = titleBottom + 3 * s;   // the title's 3dp bottom padding
        double cellW = (widthDp - 2 * PAD_DP) / 7.0;
        float hsp = headerSize(g, arabic, cellW);
        g.setFont(at(hsp)); fm = g.getFontMetrics();
        int headerBottom = headerTop + fm.getAscent() + fm.getDescent();
        g.setColor(new Color(INK));
        for (int i = 0; i < 7; i++) {
            String letter = HijriCal.weekdayInitial(Week.weekdayAt(6, i), arabic);
            int col = arabic ? 6 - i : i;
            double cx = pad + (col + 0.5) * cellW * s;
            g.drawString(letter, (float) (cx - fm.stringWidth(letter) / 2.0), headerTop + fm.getAscent());
        }

        int gridTop = headerBottom + 2 * s;
        int offset = Week.offset(HijriCal.weekday(monthStart), 6);
        int rows = (offset + length + 6) / 7;
        double rowH = (w - pad - gridTop) / (double) rows;
        g.setFont(at(NUMBER_SP)); fm = g.getFontMetrics();
        for (int i = 0; i < length; i++) {
            int cell = i + offset;
            int row = cell / 7, colRaw = cell % 7;
            int col = arabic ? 6 - colRaw : colRaw;
            int dayNumber = monthStart + i;
            String label = Numerals.apply(String.valueOf(gregorian
                    ? HijriCal.dayNumberToGreg(dayNumber)[2] : i + 1));
            double cx = pad + (col + 0.5) * cellW * s;
            double cy = gridTop + row * rowH + rowH / 2;
            boolean isToday = dayNumber == today;
            if (isToday) {
                // the app draws today as a fixed-size circle, not a stretched oval: the largest
                // ladder size (13,16,18,21,24,28,32dp) that still fits the cell
                double fitDp = Math.min(cellW, rowH / s);
                double pick = 13;
                for (double size : new double[]{13, 16, 18, 21, 24, 28, 32}) if (size <= fitDp + 0.5) pick = size;
                double d = pick * s;
                g.setColor(new Color(RED));
                g.fill(new java.awt.geom.Ellipse2D.Double(cx - d / 2, cy - d / 2, d, d));
                g.setColor(Color.WHITE);
            } else {
                g.setColor(new Color(INK));
            }
            g.drawString(label, (float) (cx - fm.stringWidth(label) / 2.0),
                    (float) (cy + fm.getAscent() / 2.0 - fm.getDescent() / 2.0));
        }
        g.dispose();
        ImageIO.write(img, "png", new File(out));
        System.out.println(out + "  width " + widthDp + "dp  header " + hsp + "sp  cell " + String.format("%.1f", cellW) + "dp");
    }
}
