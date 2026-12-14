import com.aly.hijricalendar.HijriCal;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Three studies of the launcher icon on a neutral background. Previews, not screenshots. */
public final class IconPreview {
    static final int SIZE = 512, TILE = 384, INSET = (SIZE - TILE) / 2;
    static final int RED = 0xFFFF3B30, BLACK = 0xFF000000, GREY = 0xFF6E6E73, LIGHT_GREY = 0xFF8E8E93;

    public static void main(String[] args) throws Exception {
        Font bold = Font.createFont(Font.TRUETYPE_FONT,
                new File("/usr/share/fonts/truetype/liberation2/LiberationSans-Bold.ttf"));
        Font arabic = Font.createFont(Font.TRUETYPE_FONT,
                new File("/usr/share/fonts/truetype/noto/NotoSansArabicUI-Bold.ttf"));
        String day = "MON";
        String date = "14";
        // the Hijri line follows the app's numeral setting, which is Arabic-Indic by default
        com.aly.hijricalendar.Numerals.setArabicIndic(true);
        int today = HijriCal.gregToDayNumber(2026, 12, 14);
        int[] h = HijriCal.fromDayNumber(today);
        String hijri = h == null ? "" : HijriCal.formatHijri(h, true);

        // a: the closest match to Apple's icon
        draw(bold, arabic, "/downloads/icon-a-apple.png", day, 0.088f, date, 0.44f, BLACK, null, 0f);
        // b: smaller day name, numeral in a slightly lighter grey
        draw(bold, arabic, "/downloads/icon-b-grey.png", day, 0.072f, date, 0.40f, GREY, null, 0f);
        // c: as a, with the Hijri date in small grey under the numeral
        draw(bold, arabic, "/downloads/icon-c-hijri.png", day, 0.088f, date, 0.38f, BLACK, hijri, 0.030f);
        System.out.println("hijri for 2026-12-14: " + hijri);
    }

    static void draw(Font bold, Font arabic, String out, String day, float dayScale, String date, float dateScale,
                     int dateColour, String hijri, float hijriScale) throws Exception {
        BufferedImage img = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(new Color(0xFFE5E5EA));
        g.fillRect(0, 0, SIZE, SIZE);

        g.setColor(Color.WHITE);
        g.fill(new RoundRectangle2D.Float(INSET, INSET, TILE, TILE, TILE * 0.224f, TILE * 0.224f));

        g.setFont(bold.deriveFont(dayScale * TILE));
        FontMetrics fm = g.getFontMetrics();
        g.setColor(new Color(RED));
        int dayWidth = fm.stringWidth(day);
        int dayBaseline = INSET + Math.round(TILE * 0.20f);
        g.drawString(day, INSET + (TILE - dayWidth) / 2, dayBaseline);

        g.setFont(bold.deriveFont(dateScale * TILE));
        fm = g.getFontMetrics();
        g.setColor(new Color(dateColour));
        int dateWidth = fm.stringWidth(date);
        boolean withHijri = hijri != null && hijri.length() > 0;
        int dateBaseline = INSET + Math.round(TILE * (withHijri ? 0.72f : 0.78f));
        g.drawString(date, INSET + (TILE - dateWidth) / 2, dateBaseline);

        if (withHijri) {
            g.setFont(arabic.deriveFont(hijriScale * TILE));
            fm = g.getFontMetrics();
            g.setColor(new Color(LIGHT_GREY));
            int w = fm.stringWidth(hijri);
            g.drawString(hijri, INSET + (TILE - w) / 2, INSET + Math.round(TILE * 0.88f));
        }
        g.dispose();
        ImageIO.write(img, "png", new File(out));
        System.out.println("wrote " + out);
    }
}
